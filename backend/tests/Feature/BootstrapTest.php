<?php

namespace Tests\Feature;

use App\Models\User;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Laravel\Sanctum\Sanctum;
use Tests\TestCase;

class BootstrapTest extends TestCase
{
    use RefreshDatabase;

    public function test_bootstrap_returns_all_sections(): void
    {
        $user = User::factory()->create();
        $user->profile()->create(['university' => 'UIN']);
        $user->settings()->create([]);
        $user->places()->create(['kind' => 'home', 'label' => 'Kos', 'address' => 'Jl. A No. 1']);
        $user->classSessions()->create(['course_name' => 'A', 'day_of_week' => 1, 'start_time' => '07:00:00', 'end_time' => '08:40:00']);
        $user->routineActivities()->create(['key' => 'shower', 'label' => 'Mandi', 'icon' => 'shower', 'mode' => 'manual', 'manual_minutes' => 20, 'is_enabled' => true, 'sort_order' => 1]);
        $user->commuteOptions()->create(['transport' => 'motorcycle', 'mode' => 'manual', 'manual_minutes' => 30, 'is_primary' => true]);
        $user->trials()->create([
            'client_uuid' => '88888888-8888-4888-8888-888888888888',
            'subject_type' => 'activity', 'subject_key' => 'shower',
            'started_at' => now()->subMinutes(20), 'ended_at' => now(),
            'duration_seconds' => 1200, 'status' => 'kept',
        ]);
        $user->skipDates()->create(['date' => now()->addDays(2)->toDateString()]);
        Sanctum::actingAs($user);

        $this->getJson('/api/bootstrap')
            ->assertOk()
            ->assertJsonStructure(['data' => [
                'user' => ['id', 'email', 'profile', 'settings'],
                'places', 'class_sessions', 'routine_activities', 'commute_options', 'trials', 'skip_dates',
            ]])
            ->assertJsonCount(1, 'data.places')
            ->assertJsonCount(1, 'data.class_sessions')
            ->assertJsonCount(1, 'data.trials')
            ->assertJsonCount(1, 'data.skip_dates');
    }

    public function test_guest_is_rejected(): void
    {
        $this->getJson('/api/bootstrap')->assertUnauthorized();
    }
}
