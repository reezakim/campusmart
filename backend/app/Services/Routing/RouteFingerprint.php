<?php

namespace App\Services\Routing;

use Carbon\CarbonInterface;

class RouteFingerprint
{
    public static function forEndpoints(
        float $originLat,
        float $originLng,
        float $destLat,
        float $destLng,
        string $transportMode,
    ): string {
        // Round to ~110 m grid so minor GPS drift at home/campus groups into the same commute bucket
        // without exposing raw exact coordinates in the fingerprint.
        $normalized = sprintf(
            '%.3f,%.3f->%.3f,%.3f|%s',
            round($originLat, 3),
            round($originLng, 3),
            round($destLat, 3),
            round($destLng, 3),
            strtolower($transportMode),
        );

        return hash('sha256', $normalized);
    }

    public static function departureBucket(CarbonInterface $localTime): string
    {
        $hour = (int) $localTime->hour;

        return match (true) {
            $hour >= 4 && $hour < 6 => 'early_morning',
            $hour >= 6 && $hour < 9 => 'morning_rush',
            $hour >= 9 && $hour < 15 => 'midday',
            $hour >= 15 && $hour < 19 => 'evening_rush',
            default => 'night',
        };
    }

    public static function plannedAverageSpeedKmh(int $distanceMeters, int $durationSeconds): ?float
    {
        if ($distanceMeters <= 0 || $durationSeconds <= 0) {
            return null;
        }

        return round(($distanceMeters / $durationSeconds) * 3.6, 1);
    }
}
