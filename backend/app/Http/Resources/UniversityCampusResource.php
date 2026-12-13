<?php

namespace App\Http\Resources;

use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\JsonResource;

class UniversityCampusResource extends JsonResource
{
    public function toArray(Request $request): array
    {
        return [
            'id' => $this->id,
            'name' => $this->name,
            'address' => $this->address,
            'province' => $this->province,
            'regency' => $this->regency,
            'lat' => $this->lat,
            'lng' => $this->lng,
            'coordinate_source' => $this->coordinate_source,
            'is_primary' => (bool) $this->is_primary,
            'verified_at' => $this->verified_at?->utc()->toIso8601ZuluString(),
        ];
    }
}
