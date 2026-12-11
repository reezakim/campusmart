<?php

namespace App\Http\Resources;

use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\JsonResource;

class RoutineActivityResource extends JsonResource
{
    public function toArray(Request $request): array
    {
        return [
            'key' => $this->key,
            'label' => $this->label,
            'icon' => $this->icon,
            'mode' => $this->mode,
            'manual_minutes' => (int) $this->manual_minutes,
            'is_enabled' => (bool) $this->is_enabled,
            'sort_order' => (int) $this->sort_order,
        ];
    }
}
