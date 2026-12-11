<?php

namespace Tests\Feature;

use App\Models\User;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Laravel\Sanctum\Sanctum;
use Tests\TestCase;

class TrialTest extends TestCase
{
    use RefreshDatabase;

    private function userWithSubject(): User
    {
        $user = User::factory()->create();
        $user->routineActivities()->create([
            'key' => 'shower', 'label' => 'Mandi', 'icon' => 'shower',
            'mode' => 'manual', 'manual_minutes' => 20, 'is_enabled' => true, 'sort_order' => 1,
        ]);
        $user->commuteOptions()->create([
            'transport' => 'motorcycle', 'mode' => 'manual', 'manual_minutes' => 30, 'is_primary' => true,
        ]);

        return $user;
    }

    private function trial(string $uuid, string $start, string $end): array
    {
        return [
            'client_uuid' => $uuid,
            'subject_type' => 'activity',
            'subject_key' => 'shower',
            'started_at' => $start,
            'ended_at' => $end,
            'status' => 'kept',
        ];
    }

    public function test_batch_saves_three_and_is_idempotent(): void
    {
        $user = $this->userWithSubject();
        Sanctum::actingAs($user);

        $trials = [
            $this->trial('11111111-1111-4111-8111-111111111111', '2026-12-10T22:00:00Z', '2026-12-10T22:20:00Z'),
            $this->trial('22222222-2222-4222-8222-222222222222', '2026-12-10T22:00:00Z', '2026-12-10T22:22:00Z'),
            $this->trial('33333333-3333-4333-8333-333333333333', '2026-12-10T22:00:00Z', '2026-12-10T22:24:00Z'),
        ];

        $this->postJson('/api/trials/batch', ['trials' => $trials])
            ->assertOk()
            ->assertJsonCount(3, 'data.saved')
            ->assertJsonCount(0, 'data.duplicates');

        $this->postJson('/api/trials/batch', ['trials' => $trials])
            ->assertOk()
            ->assertJsonCount(0, 'data.saved')
            ->assertJsonCount(3, 'data.duplicates');

        $this->assertDatabaseCount('duration_trials', 3);
    }

    public function test_short_trial_is_stored_as_discarded(): void
    {
        $user = $this->userWithSubject();
        Sanctum::actingAs($user);

        $this->postJson('/api/trials/batch', ['trials' => [
            $this->trial('44444444-4444-4444-8444-444444444444', '2026-12-10T22:00:00Z', '2026-12-10T22:00:30Z'),
        ]])->assertOk();

        $this->assertDatabaseHas('duration_trials', ['duration_seconds' => 30, 'status' => 'discarded']);
    }

    public function test_foreign_subject_is_rejected(): void
    {
        Sanctum::actingAs($this->userWithSubject());

        $item = $this->trial('55555555-5555-4555-8555-555555555555', '2026-12-10T22:00:00Z', '2026-12-10T22:20:00Z');
        $item['subject_key'] = 'not-mine';

        $this->postJson('/api/trials/batch', ['trials' => [$item]])
            ->assertOk()
            ->assertJsonCount(1, 'data.rejected');
    }

    public function test_trial_list_patch_and_delete(): void
    {
        $user = $this->userWithSubject();
        $trial = $user->trials()->create([
            'client_uuid' => '66666666-6666-4666-8666-666666666666',
            'subject_type' => 'activity', 'subject_key' => 'shower',
            'started_at' => now()->subMinutes(20), 'ended_at' => now(),
            'duration_seconds' => 1200, 'status' => 'kept',
        ]);
        Sanctum::actingAs($user);

        $this->getJson('/api/trials?subject_type=activity&subject_key=shower&limit=20')
            ->assertOk()
            ->assertJsonPath('data.0.client_uuid', $trial->client_uuid)
            ->assertJsonPath('data.0.duration_seconds', 1200);

        $this->patchJson('/api/trials/'.$trial->client_uuid, ['status' => 'discarded'])
            ->assertOk()
            ->assertJsonPath('data.status', 'discarded');

        $this->deleteJson('/api/trials/'.$trial->client_uuid)->assertNoContent();
        $this->assertDatabaseCount('duration_trials', 0);
    }

    public function test_other_user_trial_is_not_found(): void
    {
        $owner = $this->userWithSubject();
        $owner->trials()->create([
            'client_uuid' => '77777777-7777-4777-8777-777777777777',
            'subject_type' => 'activity', 'subject_key' => 'shower',
            'started_at' => now()->subMinutes(20), 'ended_at' => now(),
            'duration_seconds' => 1200, 'status' => 'kept',
        ]);
        Sanctum::actingAs($this->userWithSubject());

        $this->patchJson('/api/trials/77777777-7777-4777-8777-777777777777', ['status' => 'discarded'])
            ->assertNotFound();
        $this->deleteJson('/api/trials/77777777-7777-4777-8777-777777777777')->assertNotFound();
    }
}
