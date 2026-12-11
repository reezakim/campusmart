<?php

namespace App\Http\Resources;

use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\JsonResource;

class TrialResource extends JsonResource
{
    public function toArray(Request $request): array
    {
        return [
            'client_uuid' => $this->client_uuid,
            'subject_type' => $this->subject_type,
            'subject_key' => $this->subject_key,
            'started_at' => $this->started_at?->utc()->toIso8601ZuluString(),
            'ended_at' => $this->ended_at?->utc()->toIso8601ZuluString(),
            'duration_seconds' => (int) $this->duration_seconds,
            'status' => $this->status,
        ];
    }
}
