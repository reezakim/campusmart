<?php

namespace Database\Factories;

use App\Models\SkipDate;
use App\Models\User;
use Illuminate\Database\Eloquent\Factories\Factory;

/** @extends Factory<SkipDate> */
class SkipDateFactory extends Factory
{
    public function definition(): array
    {
        return [
            'user_id' => User::factory(),
            'date' => now()->addDay()->toDateString(),
        ];
    }
}
