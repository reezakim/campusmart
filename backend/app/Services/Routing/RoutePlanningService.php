<?php

namespace App\Services\Routing;

use App\Models\User;
use Carbon\Carbon;

class RoutePlanningService
{
    public function __construct(
        private readonly ValhallaClient $valhalla,
        private readonly PersonalRouteEtaEstimator $personalEta,
    ) {}

    /**
     * Plan routes via Valhalla and enrich with opted-in personal historical ETA when enough samples exist.
     *
     * @return array<string, mixed>
     */
    public function planForUser(
        User $user,
        float $originLat,
        float $originLng,
        float $destLat,
        float $destLng,
        string $transportMode,
        ?string $departAtInput = null,
        int $alternatives = 2,
    ): array {
        $timezone = $user->timezone ?: 'Asia/Jakarta';
        $computedAt = Carbon::now('UTC');
        $departAtLocal = $departAtInput !== null
            ? Carbon::parse($departAtInput)->setTimezone($timezone)
            : $computedAt->copy()->setTimezone($timezone);

        $ttlMinutes = max(15, (int) config('services.valhalla.route_ttl_minutes', 180));
        $expiresAt = $computedAt->copy()->addMinutes($ttlMinutes);

        $rawRoutes = $this->valhalla->plan(
            originLat: $originLat,
            originLng: $originLng,
            destLat: $destLat,
            destLng: $destLng,
            transportMode: $transportMode,
            departAt: $departAtInput !== null ? $departAtLocal : null,
            alternatives: $alternatives,
        );

        $fingerprint = RouteFingerprint::forEndpoints($originLat, $originLng, $destLat, $destLng, $transportMode);
        $weekday = (int) $departAtLocal->isoWeekday();
        $bucket = RouteFingerprint::departureBucket($departAtLocal);
        $historical = $this->personalEta->estimate($user, $fingerprint, $transportMode, $weekday, $bucket);

        $routes = [];
        foreach ($rawRoutes as $index => $route) {
            $baselineDuration = (int) $route['baseline_duration_seconds'];
            $effectiveDuration = $baselineDuration;
            $estimateSource = 'routing_baseline';
            $sampleCount = 0;
            $historicalMedian = null;
            $historicalP80 = null;
            $bucketScope = null;

            // Only apply personal historical estimate to primary route when >= min_samples opted-in trips exist
            if ($index === 0 && $historical !== null) {
                $estimateSource = 'historical_personal';
                $sampleCount = $historical['sample_count'];
                $historicalMedian = $historical['median_seconds'];
                $historicalP80 = $historical['p80_seconds'];
                $bucketScope = $historical['bucket_scope'];
                $effectiveDuration = $historicalMedian;
            }

            $arrivalAt = $effectiveDuration > 0
                ? $departAtLocal->copy()->addSeconds($effectiveDuration)->utc()->toIso8601ZuluString()
                : null;

            $routes[] = [
                'route_id' => $route['route_id'],
                'is_primary' => $route['is_primary'],
                'route_fingerprint' => $fingerprint,
                'transport_mode' => $route['transport_mode'],
                'costing_profile' => $route['costing_profile'],
                'distance_meters' => $route['distance_meters'],
                'duration_seconds' => $effectiveDuration,
                'baseline_duration_seconds' => $baselineDuration,
                'average_speed_kmh' => RouteFingerprint::plannedAverageSpeedKmh($route['distance_meters'], $effectiveDuration),
                'arrival_at' => $arrivalAt,
                'polyline6' => $route['polyline6'],
                'maneuvers' => $route['maneuvers'],
                'has_toll' => $route['has_toll'],
                'has_highway' => $route['has_highway'],
                'has_ferry' => $route['has_ferry'],
                'estimate_source' => $estimateSource,
                'sample_count' => $sampleCount,
                'historical_median_seconds' => $historicalMedian,
                'historical_p80_seconds' => $historicalP80,
                'bucket_scope' => $bucketScope,
                'warnings' => $route['warnings'],
            ];
        }

        return [
            'routes' => $routes,
            'region_label' => (string) config('services.valhalla.region_label', 'Jawa (Bandung & Jawa Barat)'),
            'depart_at' => $departAtLocal->copy()->utc()->toIso8601ZuluString(),
            'computed_at' => $computedAt->toIso8601ZuluString(),
            'expires_at' => $expiresAt->toIso8601ZuluString(),
            'live_traffic_available' => false,
        ];
    }
}
