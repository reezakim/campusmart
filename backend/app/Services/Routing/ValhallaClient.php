<?php

namespace App\Services\Routing;

use Carbon\CarbonInterface;
use Illuminate\Http\Client\ConnectionException;
use Illuminate\Support\Facades\Http;

class ValhallaClient
{
    /** @var array<string, string> */
    public const MODE_COSTING = [
        'motorcycle' => 'motor_scooter',
        'car' => 'auto',
        'bicycle' => 'bicycle',
        'walking' => 'pedestrian',
    ];

    public static function costingFor(string $transportMode): string
    {
        if (! isset(self::MODE_COSTING[$transportMode])) {
            throw new RoutingException('invalid_mode', 'Moda perjalanan tidak didukung.', 422);
        }

        return self::MODE_COSTING[$transportMode];
    }

    /**
     * Query self-hosted Valhalla /route and return normalized route options.
     * Never logs coordinates, addresses, or route geometry.
     *
     * @return list<array<string, mixed>>
     */
    public function plan(
        float $originLat,
        float $originLng,
        float $destLat,
        float $destLng,
        string $transportMode,
        ?CarbonInterface $departAt = null,
        int $alternatives = 2,
    ): array {
        $baseUrl = rtrim((string) config('services.valhalla.base_url', ''), '/');
        if ($baseUrl === '') {
            throw new RoutingException(
                'provider_unconfigured',
                'Layanan rute mandiri (Valhalla) belum dikonfigurasi di server. Kamu tetap bisa memakai estimasi manual atau mode Uji.',
                503,
            );
        }

        $costing = self::costingFor($transportMode);
        $clampedAlternatives = max(0, min(2, $alternatives));

        $payload = [
            'locations' => [
                ['lat' => $originLat, 'lon' => $originLng, 'type' => 'break'],
                ['lat' => $destLat, 'lon' => $destLng, 'type' => 'break'],
            ],
            'costing' => $costing,
            'directions_options' => [
                'units' => 'kilometers',
                'language' => 'id-ID',
            ],
        ];

        // Valhalla does not support alternates when time-dependent date_time is specified.
        if ($departAt !== null) {
            $payload['date_time'] = [
                'type' => 1, // depart_at
                'value' => $departAt->format('Y-m-d\TH:i'),
            ];
        } elseif ($clampedAlternatives > 0) {
            $payload['alternates'] = $clampedAlternatives;
        }

        $timeout = max(2, (int) config('services.valhalla.timeout_seconds', 10));
        $connectTimeout = max(1, (int) config('services.valhalla.connect_timeout_seconds', 3));

        try {
            $response = Http::acceptJson()
                ->asJson()
                ->connectTimeout($connectTimeout)
                ->timeout($timeout)
                ->retry(1, 200, function ($exception) {
                    return $exception instanceof ConnectionException;
                }, false)
                ->post("{$baseUrl}/route", $payload);
        } catch (ConnectionException) {
            throw new RoutingException(
                'timeout',
                'Layanan rute tidak merespons tepat waktu. Coba lagi atau pakai estimasi manual.',
                503,
            );
        }

        if ($response->status() === 400 || $response->status() === 404) {
            $errorData = $response->json();
            $statusCode = is_array($errorData) ? (int) ($errorData['error_code'] ?? 0) : 0;

            // Valhalla error codes 170/171/442 indicate no path or outside coverage tiles.
            if (in_array($statusCode, [170, 171], true)) {
                throw new RoutingException(
                    'unsupported_region',
                    'Lokasi berada di luar cakupan peta rute server saat ini ('.config('services.valhalla.region_label', 'wilayah aktif').').',
                    422,
                );
            }

            $modeHint = $transportMode === 'motorcycle'
                ? 'Rute motor tidak ditemukan untuk titik ini. Coba sesuaikan titik atau pilih moda lain secara manual.'
                : 'Rute tidak ditemukan untuk titik dan moda yang dipilih.';

            throw new RoutingException('no_route', $modeHint, 422);
        }

        if (! $response->successful()) {
            throw new RoutingException(
                'provider_unavailable',
                'Layanan rute sedang tidak tersedia. Kamu tetap bisa memakai estimasi manual atau mode Uji.',
                503,
            );
        }

        $body = $response->json();
        if (! is_array($body) || ! isset($body['trip']) || ! is_array($body['trip'])) {
            throw new RoutingException(
                'invalid_response',
                'Respons layanan rute tidak valid. Coba lagi beberapa saat.',
                503,
            );
        }

        $trips = [$body['trip']];
        if (isset($body['alternates']) && is_array($body['alternates'])) {
            foreach ($body['alternates'] as $alt) {
                if (is_array($alt) && isset($alt['trip']) && is_array($alt['trip'])) {
                    $trips[] = $alt['trip'];
                }
            }
        }

        $normalized = [];
        foreach ($trips as $index => $trip) {
            $parsed = $this->normalizeTrip($trip, $index, $transportMode, $costing);
            if ($parsed !== null) {
                $normalized[] = $parsed;
            }
        }

        if ($normalized === []) {
            throw new RoutingException(
                'no_route',
                'Rute tidak ditemukan untuk titik dan moda yang dipilih.',
                422,
            );
        }

        return $normalized;
    }

    /**
     * @param  array<string, mixed>  $trip
     * @return array<string, mixed>|null
     */
    private function normalizeTrip(array $trip, int $index, string $transportMode, string $costing): ?array
    {
        $summary = $trip['summary'] ?? null;
        $legs = $trip['legs'] ?? null;
        if (! is_array($summary) || ! is_array($legs) || $legs === []) {
            return null;
        }

        $lengthKm = (float) ($summary['length'] ?? 0);
        $durationSeconds = (int) round((float) ($summary['time'] ?? 0));
        $distanceMeters = (int) round($lengthKm * 1000);

        $firstLeg = $legs[0];
        if (! is_array($firstLeg) || ! is_string($firstLeg['shape'] ?? null) || trim($firstLeg['shape']) === '') {
            return null;
        }

        $hasToll = (bool) ($summary['has_toll'] ?? false);
        $hasHighway = (bool) ($summary['has_highway'] ?? false);
        $hasFerry = (bool) ($summary['has_ferry'] ?? false);

        $maneuvers = [];
        if (isset($firstLeg['maneuvers']) && is_array($firstLeg['maneuvers'])) {
            foreach ($firstLeg['maneuvers'] as $m) {
                if (! is_array($m)) {
                    continue;
                }
                if (! empty($m['toll'])) {
                    $hasToll = true;
                }
                if (! empty($m['highway'])) {
                    $hasHighway = true;
                }
                if (! empty($m['ferry'])) {
                    $hasFerry = true;
                }

                $streetNames = [];
                if (isset($m['street_names']) && is_array($m['street_names'])) {
                    $streetNames = array_values(array_filter(array_map('strval', $m['street_names'])));
                }

                $maneuvers[] = [
                    'instruction' => (string) ($m['instruction'] ?? ''),
                    'distance_meters' => (int) round(((float) ($m['length'] ?? 0)) * 1000),
                    'duration_seconds' => (int) round((float) ($m['time'] ?? 0)),
                    'type' => (int) ($m['type'] ?? 0),
                    'begin_shape_index' => (int) ($m['begin_shape_index'] ?? 0),
                    'end_shape_index' => (int) ($m['end_shape_index'] ?? 0),
                    'street_names' => $streetNames,
                ];
            }
        }

        $warnings = [];
        if ($transportMode === 'motorcycle') {
            $warnings[] = 'Profil motor mengikuti data jalan OpenStreetMap; cek rambu akses motor setempat.';
        }
        if ($hasToll) {
            $warnings[] = 'Rute ini melewati jalan tol.';
        }
        if ($hasFerry) {
            $warnings[] = 'Rute ini melibatkan penyeberangan feri.';
        }

        return [
            'route_id' => 'route_'.$index,
            'is_primary' => $index === 0,
            'transport_mode' => $transportMode,
            'costing_profile' => $costing,
            'distance_meters' => $distanceMeters,
            'duration_seconds' => $durationSeconds,
            'baseline_duration_seconds' => $durationSeconds,
            'average_speed_kmh' => RouteFingerprint::plannedAverageSpeedKmh($distanceMeters, $durationSeconds),
            'polyline6' => $firstLeg['shape'],
            'maneuvers' => $maneuvers,
            'has_toll' => $hasToll,
            'has_highway' => $hasHighway,
            'has_ferry' => $hasFerry,
            'warnings' => $warnings,
        ];
    }
}
