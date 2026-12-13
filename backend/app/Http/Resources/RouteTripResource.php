<?php

namespace App\Http\Resources;

use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\JsonResource;

class RouteTripResource extends JsonResource
{
    public function toArray(Request $request): array
    {
        return [
            'id' => $this->id,
            'transport_mode' => $this->transport_mode,
            'costing_profile' => $this->costing_profile,
            'route_fingerprint' => $this->route_fingerprint,
            'origin_place_id' => $this->origin_place_id,
            'destination_place_id' => $this->destination_place_id,
            'origin_label' => $this->origin_label,
            'destination_label' => $this->destination_label,
            'planned_distance_meters' => (int) $this->planned_distance_meters,
            'planned_duration_seconds' => (int) $this->planned_duration_seconds,
            'actual_duration_seconds' => $this->actual_duration_seconds !== null ? (int) $this->actual_duration_seconds : null,
            'started_at' => $this->started_at?->utc()->toIso8601ZuluString(),
            'completed_at' => $this->completed_at?->utc()->toIso8601ZuluString(),
            'status' => $this->status,
            'weekday' => (int) $this->weekday,
            'departure_bucket' => $this->departure_bucket,
            'estimate_source' => $this->estimate_source,
            'consent_for_eta' => (bool) $this->consent_for_eta,
        ];
    }
}
