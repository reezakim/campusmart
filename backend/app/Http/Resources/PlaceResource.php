<?php

namespace App\Http\Resources;

use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\JsonResource;

class PlaceResource extends JsonResource
{
    public function toArray(Request $request): array
    {
        return [
            'id' => $this->id,
            'kind' => $this->kind,
            'label' => $this->label,
            'address' => $this->address,
            'building' => $this->building,
            'lat' => $this->lat !== null ? (float) $this->lat : null,
            'lng' => $this->lng !== null ? (float) $this->lng : null,
            'coordinate_source' => $this->coordinate_source,
            'university_id' => $this->university_id,
            'university_campus_id' => $this->university_campus_id,
        ];
    }
}
