<?php

namespace App\Http\Resources;

use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\JsonResource;

class CommuteOptionResource extends JsonResource
{
    public function toArray(Request $request): array
    {
        return [
            'transport' => $this->transport,
            'mode' => $this->mode,
            'manual_minutes' => (int) $this->manual_minutes,
            'is_primary' => (bool) $this->is_primary,
        ];
    }
}
