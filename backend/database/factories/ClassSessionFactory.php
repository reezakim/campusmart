<?php

namespace Database\Factories;

use App\Models\ClassSession;
use App\Models\User;
use Illuminate\Database\Eloquent\Factories\Factory;

/** @extends Factory<ClassSession> */
class ClassSessionFactory extends Factory
{
    public function definition(): array
    {
        return [
            'user_id' => User::factory(),
            'course_name' => fake()->words(2, true),
            'day_of_week' => fake()->numberBetween(1, 5),
            'start_time' => '07:00:00',
            'end_time' => '09:30:00',
            'room' => 'C-204',
            'lecturer' => null,
            'sks' => 3,
        ];
    }
}
