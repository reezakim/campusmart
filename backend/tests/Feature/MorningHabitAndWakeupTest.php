<?php

namespace Tests\Feature;

use App\Models\User;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Laravel\Sanctum\Sanctum;
use Tests\TestCase;

class MorningHabitAndWakeupTest extends TestCase
{
    use RefreshDatabase;

    public function test_guest_is_rejected(): void
    {
        $this->getJson('/api/habits')->assertUnauthorized();
        $this->postJson('/api/habits', ['title' => 'Minum air'])->assertUnauthorized();
        $this->getJson('/api/wakeup-feedbacks')->assertUnauthorized();
        $this->putJson('/api/wakeup-feedbacks/2026-12-13', [])->assertUnauthorized();
    }

    public function test_user_can_manage_morning_habits_checklist_and_compute_streak(): void
    {
        $user = User::factory()->create(['timezone' => 'Asia/Jakarta']);
        Sanctum::actingAs($user);

        // Initial GET seeds 4 default habits
        $initial = $this->getJson('/api/habits?date=2026-12-13')
            ->assertOk()
            ->assertJsonCount(4, 'data.habits')
            ->assertJsonPath('data.stats.current_streak', 0)
            ->assertJsonPath('data.stats.weekly_completion_rate', 0);

        $habitIds = array_column($initial->json('data.habits'), 'id');

        // Add custom habit & update it
        $created = $this->postJson('/api/habits', ['title' => 'Baca materi 10 menit'])
            ->assertCreated()
            ->assertJsonPath('data.title', 'Baca materi 10 menit');
        $customId = $created->json('data.id');

        $this->patchJson("/api/habits/{$customId}", ['title' => 'Review catatan'])
            ->assertOk()
            ->assertJsonPath('data.title', 'Review catatan');

        // Delete custom habit so 4 active habits remain for clean streak test
        $this->deleteJson("/api/habits/{$customId}")->assertNoContent();

        // Check all 4 habits for 2026-12-12 and 2026-12-13 (including idempotent double-check)
        foreach (['2026-12-12', '2026-12-13'] as $date) {
            foreach ($habitIds as $id) {
                $this->putJson("/api/habits/{$id}/check/{$date}")->assertNoContent();
            }
        }
        $this->putJson("/api/habits/{$habitIds[0]}/check/2026-12-13")->assertNoContent();

        $this->getJson('/api/habits?date=2026-12-13')
            ->assertOk()
            ->assertJsonPath('data.stats.current_streak', 2)
            ->assertJsonPath('data.stats.best_streak', 2)
            ->assertJsonPath('data.habits.0.completed_today', true);

        // Uncheck one habit today -> streak still counts yesterday (1)
        $this->deleteJson("/api/habits/{$habitIds[0]}/check/2026-12-13")->assertNoContent();

        $this->getJson('/api/habits?date=2026-12-13')
            ->assertOk()
            ->assertJsonPath('data.habits.0.completed_today', false)
            ->assertJsonPath('data.stats.current_streak', 1)
            ->assertJsonPath('data.stats.best_streak', 1);
    }

    public function test_other_user_cannot_touch_morning_habits(): void
    {
        $owner = User::factory()->create();
        $other = User::factory()->create();

        Sanctum::actingAs($owner);
        $habitId = $this->postJson('/api/habits', ['title' => 'Doa pagi'])
            ->assertCreated()
            ->json('data.id');

        Sanctum::actingAs($other);
        $this->patchJson("/api/habits/{$habitId}", ['title' => 'Diubah'])->assertNotFound();
        $this->deleteJson("/api/habits/{$habitId}")->assertNotFound();
        $this->putJson("/api/habits/{$habitId}/check/2026-12-13")->assertNotFound();
        $this->deleteJson("/api/habits/{$habitId}/check/2026-12-13")->assertNotFound();
    }

    public function test_wakeup_feedback_records_delay_and_validates_bounds(): void
    {
        $user = User::factory()->create(['timezone' => 'Asia/Jakarta']);
        Sanctum::actingAs($user);

        // Woke up 12 minutes late
        $this->putJson('/api/wakeup-feedbacks/2026-12-13', [
            'planned_wake_at' => '2026-12-12T22:00:00Z',
            'actual_wake_at' => '2026-12-12T22:12:00Z',
            'note' => 'Sempat tunda sekali',
        ])
            ->assertOk()
            ->assertJsonPath('data.feedback_date', '2026-12-13')
            ->assertJsonPath('data.delay_minutes', 12)
            ->assertJsonPath('data.note', 'Sempat tunda sekali');

        // Idempotent update: woke up 5 minutes early
        $this->putJson('/api/wakeup-feedbacks/2026-12-13', [
            'planned_wake_at' => '2026-12-12T22:00:00Z',
            'actual_wake_at' => '2026-12-12T21:55:00Z',
            'note' => 'Segar',
        ])
            ->assertOk()
            ->assertJsonPath('data.delay_minutes', -5);

        $this->assertDatabaseCount('wakeup_feedbacks', 1);

        // Included in habits response & list endpoint
        $this->getJson('/api/habits?date=2026-12-13')
            ->assertOk()
            ->assertJsonPath('data.today_wakeup_feedback.delay_minutes', -5);

        $this->getJson('/api/wakeup-feedbacks')
            ->assertOk()
            ->assertJsonCount(1, 'data');

        // Absurd >12h delta rejected
        $this->putJson('/api/wakeup-feedbacks/2026-12-14', [
            'planned_wake_at' => '2026-12-13T22:00:00Z',
            'actual_wake_at' => '2026-12-14T15:00:00Z',
        ])->assertStatus(422)->assertJsonValidationErrors(['actual_wake_at']);
    }
}
