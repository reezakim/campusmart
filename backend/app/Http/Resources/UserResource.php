<?php

namespace App\Http\Resources;

use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\JsonResource;

class UserResource extends JsonResource
{
    public function toArray(Request $request): array
    {
        $profile = $this->profile;

        return [
            'id' => $this->id,
            'email' => $this->email,
            'name' => $this->name,
            'nickname' => $this->nickname,
            'avatar_url' => $this->avatar_url,
            'timezone' => $this->timezone,
            'onboarding_step' => $this->onboarding_step,
            'profile' => $profile ? [
                'university_id' => $profile->university_id,
                'university' => $profile->university,
                'faculty' => $profile->faculty,
                'major' => $profile->major,
                'semester' => $profile->semester,
            ] : null,
            'settings' => $this->whenLoaded('settings', fn () => [
                'arrive_early_minutes' => (int) $this->settings->arrive_early_minutes,
                'traffic_buffer_minutes' => (int) $this->settings->traffic_buffer_minutes,
                'wake_grace_minutes' => (int) $this->settings->wake_grace_minutes,
                'wake_alarm_enabled' => (bool) $this->settings->wake_alarm_enabled,
                'depart_alarm_enabled' => (bool) $this->settings->depart_alarm_enabled,
                'depart_reminder_enabled' => (bool) $this->settings->depart_reminder_enabled,
                'route_history_opt_in' => (bool) $this->settings->route_history_opt_in,
            ]),
        ];
    }
}
