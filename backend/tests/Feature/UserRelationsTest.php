<?php

namespace Tests\Feature;

use App\Models\User;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Tests\TestCase;

class UserRelationsTest extends TestCase
{
    use RefreshDatabase;

    public function test_user_has_all_relations(): void
    {
        $user = User::factory()->create();
        $user->profile()->create(['university' => 'UIN']);
        $user->settings()->create([]);
        $user->places()->create(['kind' => 'home', 'label' => 'Kos', 'address' => 'Jl. A No. 1']);
        $user->classSessions()->create(['course_name' => 'A', 'day_of_week' => 1, 'start_time' => '07:00:00', 'end_time' => '08:40:00']);
        $user->routineActivities()->create(['key' => 'shower', 'label' => 'Mandi', 'icon' => 'shower', 'mode' => 'manual', 'manual_minutes' => 20, 'is_enabled' => true, 'sort_order' => 1]);
        $user->commuteOptions()->create(['transport' => 'motorcycle', 'mode' => 'manual', 'manual_minutes' => 30, 'is_primary' => true]);
        $user->trials()->create([
            'client_uuid' => '99999999-9999-4999-8999-999999999999',
            'subject_type' => 'activity', 'subject_key' => 'shower',
            'started_at' => now()->subMinutes(20), 'ended_at' => now(),
            'duration_seconds' => 1200, 'status' => 'kept',
        ]);
        $user->skipDates()->create(['date' => '2026-12-15']);

        $fresh = User::with(['profile', 'settings', 'places', 'classSessions', 'routineActivities', 'commuteOptions', 'trials', 'skipDates'])->findOrFail($user->id);

        $this->assertSame('UIN', $fresh->profile->university);
        $this->assertSame(10, $fresh->settings->arrive_early_minutes);
        $this->assertCount(1, $fresh->places);
        $this->assertCount(1, $fresh->classSessions);
        $this->assertCount(1, $fresh->routineActivities);
        $this->assertCount(1, $fresh->commuteOptions);
        $this->assertCount(1, $fresh->trials);
        $this->assertCount(1, $fresh->skipDates);
        $this->assertTrue($fresh->commuteOptions->first()->is_primary);
    }
}
