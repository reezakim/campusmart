<?php

namespace Database\Factories;

use App\Models\User;
use Illuminate\Database\Eloquent\Factories\Factory;
use Illuminate\Support\Str;

/**
 * @extends Factory<User>
 */
class UserFactory extends Factory
{
    public function definition(): array
    {
        return [
            'google_sub' => Str::random(21),
            'name' => fake()->name(),
            'email' => fake()->unique()->safeEmail(),
            'nickname' => fake()->firstName(),
            'avatar_url' => null,
            'timezone' => 'Asia/Jakarta',
            'onboarding_step' => 'profile',
            'last_login_at' => now(),
        ];
    }
}
