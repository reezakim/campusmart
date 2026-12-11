<?php

namespace Tests\Feature;

use App\Models\User;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Laravel\Sanctum\Sanctum;
use Tests\TestCase;

class MeTest extends TestCase
{
    use RefreshDatabase;

    public function test_guest_is_rejected(): void
    {
        $this->getJson('/api/me')->assertUnauthorized();
    }

    public function test_me_returns_profile_and_settings(): void
    {
        $user = User::factory()->create(['nickname' => 'Dina']);
        $user->profile()->create(['university' => 'UIN Bandung', 'major' => 'Informatika', 'semester' => 3]);
        $user->settings()->create([]);
        Sanctum::actingAs($user);

        $this->getJson('/api/me')
            ->assertOk()
            ->assertJsonPath('data.id', $user->id)
            ->assertJsonPath('data.nickname', 'Dina')
            ->assertJsonPath('data.profile.university', 'UIN Bandung')
            ->assertJsonPath('data.settings.arrive_early_minutes', 10)
            ->assertJsonPath('data.settings.wake_alarm_enabled', true);
    }

    public function test_update_me_validates_nickname_and_timezone(): void
    {
        Sanctum::actingAs(User::factory()->create());

        $this->patchJson('/api/me', ['nickname' => 'D'])
            ->assertStatus(422)
            ->assertJsonValidationErrors(['nickname']);

        $this->patchJson('/api/me', ['timezone' => 'Europe/London'])
            ->assertStatus(422)
            ->assertJsonValidationErrors(['timezone']);
    }

    public function test_update_me_updates_profile(): void
    {
        $user = User::factory()->create();
        $user->profile()->create(['university' => 'Lama']);
        Sanctum::actingAs($user);

        $this->patchJson('/api/me', [
            'nickname' => 'Dina',
            'timezone' => 'Asia/Makassar',
            'profile' => ['university' => 'UIN Bandung', 'major' => 'Informatika', 'semester' => 3],
        ])->assertOk()
            ->assertJsonPath('data.nickname', 'Dina')
            ->assertJsonPath('data.timezone', 'Asia/Makassar')
            ->assertJsonPath('data.profile.university', 'UIN Bandung');
    }

    public function test_onboarding_cannot_skip_steps(): void
    {
        Sanctum::actingAs(User::factory()->create(['onboarding_step' => 'profile']));

        $this->patchJson('/api/me/onboarding', ['step' => 'routine'])
            ->assertStatus(422)
            ->assertJsonValidationErrors(['step']);
    }

    public function test_onboarding_done_requires_class(): void
    {
        $user = User::factory()->create(['onboarding_step' => 'summary']);
        Sanctum::actingAs($user);

        $this->patchJson('/api/me/onboarding', ['step' => 'done'])->assertStatus(422);

        $user->classSessions()->create([
            'course_name' => 'Struktur Data', 'day_of_week' => 1,
            'start_time' => '07:00:00', 'end_time' => '09:30:00',
        ]);

        $this->patchJson('/api/me/onboarding', ['step' => 'done'])
            ->assertOk()
            ->assertJsonPath('data.onboarding_step', 'done');
    }

    public function test_onboarding_can_move_forward_one_step(): void
    {
        Sanctum::actingAs(User::factory()->create(['onboarding_step' => 'profile']));

        $this->patchJson('/api/me/onboarding', ['step' => 'address'])
            ->assertOk()
            ->assertJsonPath('data.onboarding_step', 'address');
    }

    public function test_logout_revokes_token(): void
    {
        $user = User::factory()->create();
        $token = $user->createToken('test')->plainTextToken;

        $this->withHeader('Authorization', 'Bearer '.$token)->postJson('/api/auth/logout')->assertNoContent();
        $this->assertDatabaseCount('personal_access_tokens', 0);

        $this->app['auth']->forgetGuards();
        $this->withHeader('Authorization', 'Bearer '.$token)->getJson('/api/me')->assertUnauthorized();
    }

    public function test_delete_account_requires_confirm_word(): void
    {
        Sanctum::actingAs(User::factory()->create());

        $this->deleteJson('/api/me', ['confirm' => 'hapus'])
            ->assertStatus(422)
            ->assertJsonValidationErrors(['confirm']);
    }

    public function test_delete_account_removes_user_and_data(): void
    {
        $user = User::factory()->create();
        $user->profile()->create(['university' => 'UIN']);
        $user->settings()->create([]);
        $user->classSessions()->create(['course_name' => 'A', 'day_of_week' => 1, 'start_time' => '07:00:00', 'end_time' => '08:40:00']);
        $token = $user->createToken('test')->plainTextToken;
        Sanctum::actingAs($user);

        $this->deleteJson('/api/me', ['confirm' => 'HAPUS'])->assertNoContent();

        $this->assertDatabaseMissing('users', ['id' => $user->id]);
        $this->assertDatabaseMissing('profiles', ['user_id' => $user->id]);
        $this->assertDatabaseMissing('user_settings', ['user_id' => $user->id]);
        $this->assertDatabaseMissing('class_sessions', ['user_id' => $user->id]);
    }
}
