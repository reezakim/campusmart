<?php

namespace App\Actions;

use App\Models\User;
use App\Services\Auth\GoogleIdentity;
use Illuminate\Support\Facades\DB;

class CreateNewUser
{
    public function execute(GoogleIdentity $identity): User
    {
        return DB::transaction(function () use ($identity) {
            $user = User::create([
                'google_sub' => $identity->sub,
                'email' => $identity->email,
                'name' => $identity->name,
                'avatar_url' => $identity->picture,
                'timezone' => 'Asia/Jakarta',
                'onboarding_step' => 'profile',
                'last_login_at' => now(),
            ]);

            $user->profile()->create([
                'university' => '',
                'faculty' => null,
                'major' => null,
                'semester' => null,
            ]);

            $user->settings()->create([
                'arrive_early_minutes' => 10,
                'traffic_buffer_minutes' => 0,
                'wake_grace_minutes' => 5,
                'wake_alarm_enabled' => true,
                'depart_alarm_enabled' => true,
                'depart_reminder_enabled' => true,
            ]);

            $defaults = [
                ['key' => 'shower', 'label' => 'Mandi', 'icon' => 'shower', 'manual_minutes' => 20, 'sort_order' => 1],
                ['key' => 'breakfast', 'label' => 'Sarapan', 'icon' => 'restaurant', 'manual_minutes' => 15, 'sort_order' => 2],
                ['key' => 'dress', 'label' => 'Bersiap', 'icon' => 'checkroom', 'manual_minutes' => 10, 'sort_order' => 3],
            ];

            foreach ($defaults as $activity) {
                $user->routineActivities()->create($activity + ['mode' => 'manual', 'is_enabled' => true]);
            }

            $user->commuteOptions()->create([
                'transport' => 'motorcycle',
                'mode' => 'manual',
                'manual_minutes' => 30,
                'is_primary' => true,
            ]);

            return $user;
        });
    }
}
