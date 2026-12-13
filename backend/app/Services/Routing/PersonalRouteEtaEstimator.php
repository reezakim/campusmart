<?php

namespace App\Services\Routing;

use App\Models\User;

class PersonalRouteEtaEstimator
{
    /**
     * Estimate personal historical duration (median and P80 in seconds) for a user's
     * opted-in completed trips. Returns null when valid sample count is below threshold.
     *
     * @return array{median_seconds: int, p80_seconds: int, sample_count: int, bucket_scope: string}|null
     */
    public function estimate(
        User $user,
        string $routeFingerprint,
        string $transportMode,
        int $weekday,
        string $departureBucket,
        ?int $minSamples = null,
    ): ?array {
        $threshold = max(1, $minSamples ?? (int) config('services.valhalla.history_min_samples', 5));

        $baseQuery = $user->routeTrips()
            ->where('route_fingerprint', $routeFingerprint)
            ->where('transport_mode', $transportMode)
            ->where('status', 'completed')
            ->where('consent_for_eta', true)
            ->whereNotNull('actual_duration_seconds')
            ->whereBetween('actual_duration_seconds', [60, 14400]);

        $exactBucket = (clone $baseQuery)
            ->where('weekday', $weekday)
            ->where('departure_bucket', $departureBucket)
            ->orderByDesc('completed_at')
            ->limit(30)
            ->pluck('actual_duration_seconds')
            ->map(fn ($v) => (int) $v)
            ->all();

        if (count($exactBucket) >= $threshold) {
            return $this->summarize($exactBucket, 'weekday_and_time');
        }

        $timeBucket = (clone $baseQuery)
            ->where('departure_bucket', $departureBucket)
            ->orderByDesc('completed_at')
            ->limit(30)
            ->pluck('actual_duration_seconds')
            ->map(fn ($v) => (int) $v)
            ->all();

        if (count($timeBucket) >= $threshold) {
            return $this->summarize($timeBucket, 'time_of_day');
        }

        $routeAll = $baseQuery
            ->orderByDesc('completed_at')
            ->limit(30)
            ->pluck('actual_duration_seconds')
            ->map(fn ($v) => (int) $v)
            ->all();

        if (count($routeAll) >= $threshold) {
            return $this->summarize($routeAll, 'route_overall');
        }

        return null;
    }

    /**
     * @param  list<int>  $samples
     * @return array{median_seconds: int, p80_seconds: int, sample_count: int, bucket_scope: string}
     */
    public function summarize(array $samples, string $bucketScope): array
    {
        sort($samples, SORT_NUMERIC);

        return [
            'median_seconds' => $this->percentile($samples, 0.50),
            'p80_seconds' => $this->percentile($samples, 0.80),
            'sample_count' => count($samples),
            'bucket_scope' => $bucketScope,
        ];
    }

    /** @param list<int> $sorted */
    public function percentile(array $sorted, float $p): int
    {
        $n = count($sorted);
        if ($n === 0) {
            return 0;
        }
        if ($n === 1) {
            return $sorted[0];
        }

        // Deterministic linear-interpolated percentile (matching standard R-7 / Excel PERCENTILE.INC)
        $index = ($n - 1) * $p;
        $lower = (int) floor($index);
        $upper = (int) ceil($index);
        if ($lower === $upper) {
            return $sorted[$lower];
        }

        $weight = $index - $lower;

        return (int) round($sorted[$lower] + ($sorted[$upper] - $sorted[$lower]) * $weight);
    }
}
