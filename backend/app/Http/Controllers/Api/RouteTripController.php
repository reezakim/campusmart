<?php

namespace App\Http\Controllers\Api;

use App\Http\Controllers\Controller;
use App\Http\Resources\RouteTripResource;
use App\Services\Routing\RouteFingerprint;
use App\Services\Routing\ValhallaClient;
use Carbon\Carbon;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Validation\Rule;

class RouteTripController extends Controller
{
    public function history(Request $request): JsonResponse
    {
        $data = $request->validate([
            'limit' => ['nullable', 'integer', 'between:1,50'],
        ]);

        $trips = $request->user()->routeTrips()
            ->orderByDesc('started_at')
            ->limit((int) ($data['limit'] ?? 30))
            ->get();

        return response()->json([
            'data' => RouteTripResource::collection($trips)->resolve(),
        ]);
    }

    public function store(Request $request): JsonResponse
    {
        $data = $request->validate([
            'transport_mode' => ['required', 'string', Rule::in(['motorcycle', 'car', 'bicycle', 'walking'])],
            'route_fingerprint' => ['required', 'string', 'min:16', 'max:64'],
            'origin_place_id' => ['nullable', 'integer'],
            'destination_place_id' => ['nullable', 'integer'],
            'origin_label' => ['nullable', 'string', 'max:80'],
            'destination_label' => ['nullable', 'string', 'max:80'],
            'planned_distance_meters' => ['required', 'integer', 'min:1', 'max:500000'],
            'planned_duration_seconds' => ['required', 'integer', 'min:1', 'max:86400'],
            'estimate_source' => ['nullable', 'string', Rule::in(['routing_baseline', 'historical_personal'])],
            'consent_for_eta' => ['nullable', 'boolean'],
        ]);

        $user = $request->user();
        $originPlaceId = $this->resolveOwnedPlaceId($user, $data['origin_place_id'] ?? null);
        $destPlaceId = $this->resolveOwnedPlaceId($user, $data['destination_place_id'] ?? null);

        $timezone = $user->timezone ?: 'Asia/Jakarta';
        $startedAtUtc = Carbon::now('UTC');
        $startedAtLocal = $startedAtUtc->copy()->setTimezone($timezone);

        $defaultConsent = (bool) ($user->settings?->route_history_opt_in ?? false);
        $consent = array_key_exists('consent_for_eta', $data) ? (bool) $data['consent_for_eta'] : $defaultConsent;

        $trip = $user->routeTrips()->create([
            'transport_mode' => $data['transport_mode'],
            'costing_profile' => ValhallaClient::costingFor($data['transport_mode']),
            'route_fingerprint' => $data['route_fingerprint'],
            'origin_place_id' => $originPlaceId,
            'destination_place_id' => $destPlaceId,
            'origin_label' => isset($data['origin_label']) ? trim((string) $data['origin_label']) : null,
            'destination_label' => isset($data['destination_label']) ? trim((string) $data['destination_label']) : null,
            'planned_distance_meters' => (int) $data['planned_distance_meters'],
            'planned_duration_seconds' => (int) $data['planned_duration_seconds'],
            'started_at' => $startedAtUtc->toDateTimeString(),
            'status' => 'in_progress',
            'weekday' => (int) $startedAtLocal->isoWeekday(),
            'departure_bucket' => RouteFingerprint::departureBucket($startedAtLocal),
            'estimate_source' => $data['estimate_source'] ?? 'routing_baseline',
            'consent_for_eta' => $consent,
        ]);

        return response()->json([
            'data' => (new RouteTripResource($trip))->resolve(),
        ], 201);
    }

    public function complete(Request $request, int $id): JsonResponse
    {
        $trip = $request->user()->routeTrips()->findOrFail($id);

        $data = $request->validate([
            'status' => ['required', 'string', Rule::in(['completed', 'cancelled'])],
            'actual_duration_seconds' => ['nullable', 'integer', 'min:1', 'max:86400'],
            'consent_for_eta' => ['nullable', 'boolean'],
        ]);

        $completedAt = Carbon::now('UTC');
        $computedSeconds = max(1, (int) $trip->started_at->diffInSeconds($completedAt));
        $actualDuration = $data['status'] === 'completed'
            ? (int) ($data['actual_duration_seconds'] ?? $computedSeconds)
            : null;

        $consent = array_key_exists('consent_for_eta', $data)
            ? (bool) $data['consent_for_eta']
            : (bool) $trip->consent_for_eta;

        // Non-consenting users can navigate and finish without retaining a completed ETA record if they opt out.
        $trip->update([
            'status' => $data['status'],
            'actual_duration_seconds' => $actualDuration,
            'completed_at' => $completedAt->toDateTimeString(),
            'consent_for_eta' => $data['status'] === 'completed' ? $consent : false,
        ]);

        return response()->json([
            'data' => (new RouteTripResource($trip->fresh()))->resolve(),
        ]);
    }

    public function destroy(Request $request, int $id): JsonResponse
    {
        $trip = $request->user()->routeTrips()->findOrFail($id);
        $trip->delete();

        return response()->json(null, 204);
    }

    public function destroyAll(Request $request): JsonResponse
    {
        $request->user()->routeTrips()->delete();

        return response()->json(null, 204);
    }

    private function resolveOwnedPlaceId($user, ?int $placeId): ?int
    {
        if ($placeId === null) {
            return null;
        }

        $place = $user->places()->find($placeId);
        abort_if($place === null, 422, 'Referensi tempat tidak ditemukan pada akunmu.');

        return $place->id;
    }
}
