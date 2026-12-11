<?php

namespace Database\Factories;

use App\Models\DurationTrial;
use App\Models\User;
use Illuminate\Database\Eloquent\Factories\Factory;
use Illuminate\Support\Str;

/** @extends Factory<DurationTrial> */
class DurationTrialFactory extends Factory
{
    public function definition(): array
    {
        $start = now()->subMinutes(20);
        $end = now();

        return [
            'user_id' => User::factory(),
            'client_uuid' => (string) Str::uuid(),
            'subject_type' => 'activity',
            'subject_key' => 'shower',
            'started_at' => $start,
            'ended_at' => $end,
            'duration_seconds' => 1200,
            'status' => 'kept',
        ];
    }
}
