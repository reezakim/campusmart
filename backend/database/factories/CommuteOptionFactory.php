<?php

namespace Database\Factories;

use App\Models\CommuteOption;
use App\Models\User;
use Illuminate\Database\Eloquent\Factories\Factory;

/** @extends Factory<CommuteOption> */
class CommuteOptionFactory extends Factory
{
    public function definition(): array
    {
        return [
            'user_id' => User::factory(),
            'transport' => 'motorcycle',
            'mode' => 'manual',
            'manual_minutes' => 30,
            'is_primary' => true,
        ];
    }
}
