<?php

namespace App\Http\Resources;

use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\JsonResource;

class WakeupFeedbackResource extends JsonResource
{
    public function toArray(Request $request): array
    {
        return [
            'id' => $this->id,
            'feedback_date' => $this->feedback_date?->format('Y-m-d'),
            'planned_wake_at' => $this->planned_wake_at?->utc()->toIso8601ZuluString(),
            'actual_wake_at' => $this->actual_wake_at?->utc()->toIso8601ZuluString(),
            'delay_minutes' => (int) $this->delay_minutes,
            'note' => $this->note,
        ];
    }
}
