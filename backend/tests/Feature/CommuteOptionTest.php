<?php

namespace Tests\Feature;

use App\Models\User;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Laravel\Sanctum\Sanctum;
use Tests\TestCase;

class CommuteOptionTest extends TestCase
{
    use RefreshDatabase;

    private function userWithCommute(): User
    {
        $user = User::factory()->create();
        $user->commuteOptions()->create(['transport' => 'motorcycle', 'mode' => 'manual', 'manual_minutes' => 30, 'is_primary' => true]);

        return $user;
    }

    public function test_setting_primary_moves_flag(): void
    {
        $user = $this->userWithCommute();
        Sanctum::actingAs($user);

        $this->putJson('/api/commute-options/bus', ['mode' => 'trial', 'manual_minutes' => 45, 'is_primary' => true])
            ->assertOk()
            ->assertJsonPath('data.is_primary', true);

        $this->assertSame(1, $user->commuteOptions()->where('is_primary', true)->count());
        $this->assertFalse($user->commuteOptions()->where('transport', 'motorcycle')->first()->is_primary);
    }

    public function test_primary_option_cannot_be_deleted(): void
    {
        Sanctum::actingAs($this->userWithCommute());

        $this->deleteJson('/api/commute-options/motorcycle')
            ->assertStatus(422);
    }

    public function test_option_upsert_and_delete_non_primary(): void
    {
        $user = $this->userWithCommute();
        Sanctum::actingAs($user);

        $this->putJson('/api/commute-options/walk', ['mode' => 'manual', 'manual_minutes' => 15, 'is_primary' => false])
            ->assertOk();
        $this->assertSame(2, $user->commuteOptions()->count());

        $this->deleteJson('/api/commute-options/walk')->assertNoContent();
        $this->assertSame(1, $user->commuteOptions()->count());
    }

    public function test_unknown_transport_is_not_found(): void
    {
        Sanctum::actingAs($this->userWithCommute());

        $this->putJson('/api/commute-options/rocket', ['mode' => 'manual', 'manual_minutes' => 5, 'is_primary' => false])
            ->assertNotFound();
    }

    public function test_settings_validation_limits(): void
    {
        Sanctum::actingAs(User::factory()->create());

        $this->patchJson('/api/me/settings', ['arrive_early_minutes' => 61])
            ->assertStatus(422)
            ->assertJsonValidationErrors(['arrive_early_minutes']);

        $this->patchJson('/api/me/settings', ['wake_alarm_enabled' => false])
            ->assertOk()
            ->assertJsonPath('data.wake_alarm_enabled', false);
    }
}
