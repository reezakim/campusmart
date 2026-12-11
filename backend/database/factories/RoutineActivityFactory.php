<?php

namespace Database\Factories;

use App\Models\RoutineActivity;
use App\Models\User;
use Illuminate\Database\Eloquent\Factories\Factory;

/** @extends Factory<RoutineActivity> */
class RoutineActivityFactory extends Factory
{
    public function definition(): array
    {
        return [
            'user_id' => User::factory(),
            'key' => 'custom_1',
            'label' => 'Jalan pagi',
            'icon' => 'task_alt',
            'mode' => 'manual',
            'manual_minutes' => 10,
            'is_enabled' => true,
            'sort_order' => 4,
        ];
    }
}
