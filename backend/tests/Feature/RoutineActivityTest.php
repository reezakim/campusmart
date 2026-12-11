<?php

namespace Tests\Feature;

use App\Models\User;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Laravel\Sanctum\Sanctum;
use Tests\TestCase;

class RoutineActivityTest extends TestCase
{
    use RefreshDatabase;

    private function userWithDefaults(): User
    {
        $user = User::factory()->create();
        foreach ([
            ['key' => 'shower', 'label' => 'Mandi', 'icon' => 'shower', 'manual_minutes' => 20, 'sort_order' => 1],
            ['key' => 'breakfast', 'label' => 'Sarapan', 'icon' => 'restaurant', 'manual_minutes' => 15, 'sort_order' => 2],
            ['key' => 'dress', 'label' => 'Bersiap', 'icon' => 'checkroom', 'manual_minutes' => 10, 'sort_order' => 3],
        ] as $row) {
            $user->routineActivities()->create($row + ['mode' => 'manual', 'is_enabled' => true]);
        }

        return $user;
    }

    public function test_user_can_read_and_update_activity(): void
    {
        $user = $this->userWithDefaults();
        Sanctum::actingAs($user);

        $this->getJson('/api/routine-activities')
            ->assertOk()
            ->assertJsonCount(3, 'data')
            ->assertJsonPath('data.0.key', 'shower');

        $this->patchJson('/api/routine-activities/shower', ['mode' => 'trial', 'manual_minutes' => 25])
            ->assertOk()
            ->assertJsonPath('data.mode', 'trial')
            ->assertJsonPath('data.manual_minutes', 25);
    }

    public function test_can_add_three_custom_activities_but_not_seventh(): void
    {
        $user = $this->userWithDefaults();
        Sanctum::actingAs($user);

        foreach ([4, 5, 6] as $n) {
            $this->postJson('/api/routine-activities', [
                'label' => 'Custom '.$n, 'icon' => 'task_alt', 'manual_minutes' => 10,
            ])->assertCreated();
        }

        $this->assertSame(6, $user->routineActivities()->count());
        $this->assertTrue($user->routineActivities()->where('key', 'custom_3')->exists());

        $this->postJson('/api/routine-activities', [
            'label' => 'Ketujuh', 'icon' => 'task_alt', 'manual_minutes' => 10,
        ])
            ->assertStatus(422)
            ->assertJsonPath('message', 'Maksimal 6 aktivitas.');
    }

    public function test_default_activity_cannot_be_deleted(): void
    {
        Sanctum::actingAs($this->userWithDefaults());

        $this->deleteJson('/api/routine-activities/shower')
            ->assertStatus(422)
            ->assertJsonPath('message', 'Aktivitas bawaan cukup dimatikan.');
    }

    public function test_deleting_custom_activity_deletes_its_trials(): void
    {
        $user = $this->userWithDefaults();
        Sanctum::actingAs($user);

        $this->postJson('/api/routine-activities', [
            'label' => 'Sholat', 'icon' => 'self_improvement', 'manual_minutes' => 10,
        ])->assertCreated();

        $user->trials()->create([
            'client_uuid' => '11111111-1111-4111-8111-111111111111',
            'subject_type' => 'activity', 'subject_key' => 'custom_1',
            'started_at' => now()->subMinutes(10), 'ended_at' => now(),
            'duration_seconds' => 600, 'status' => 'kept',
        ]);

        $this->deleteJson('/api/routine-activities/custom_1')->assertNoContent();

        $this->assertDatabaseMissing('duration_trials', ['subject_key' => 'custom_1']);
        $this->assertDatabaseMissing('routine_activities', ['key' => 'custom_1']);
    }

    public function test_other_user_activity_is_not_found(): void
    {
        $this->userWithDefaults();
        Sanctum::actingAs(User::factory()->create());

        $this->patchJson('/api/routine-activities/shower', ['label' => 'X'])->assertNotFound();
    }
}
