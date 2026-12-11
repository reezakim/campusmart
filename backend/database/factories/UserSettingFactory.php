<?php

namespace Database\Factories;

use App\Models\User;
use App\Models\UserSetting;
use Illuminate\Database\Eloquent\Factories\Factory;

/** @extends Factory<UserSetting> */
class UserSettingFactory extends Factory
{
    public function definition(): array
    {
        return [
            'user_id' => User::factory(),
            'arrive_early_minutes' => 10,
            'traffic_buffer_minutes' => 0,
            'wake_grace_minutes' => 5,
            'wake_alarm_enabled' => true,
            'depart_alarm_enabled' => true,
            'depart_reminder_enabled' => true,
        ];
    }
}
