<?php

namespace App\Http\Resources;

use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\JsonResource;

class UniversityResource extends JsonResource
{
    public function toArray(Request $request): array
    {
        return [
            'id' => $this->id,
            'npsn' => $this->npsn !== null ? (string) $this->npsn : null,
            'name' => $this->name,
            'institution_type' => $this->institution_type,
            'institution_group' => $this->institution_group,
            'province' => $this->province,
            'regency' => $this->regency,
            'accreditation_status' => $this->accreditation_status,
            'campuses' => $this->whenLoaded(
                'campuses',
                fn () => UniversityCampusResource::collection($this->campuses)->resolve(),
            ),
        ];
    }
}
