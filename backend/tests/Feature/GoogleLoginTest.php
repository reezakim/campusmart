<?php

namespace Tests\Feature;

use App\Exceptions\InvalidGoogleToken;
use App\Models\User;
use App\Services\Auth\GoogleIdentity;
use App\Services\Auth\GoogleTokenVerifier;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Support\Facades\Log;
use Mockery;
use Tests\TestCase;

class GoogleLoginTest extends TestCase
{
    use RefreshDatabase;

    private function fakeVerifier(GoogleIdentity $identity): void
    {
        $this->mock(GoogleTokenVerifier::class, function ($mock) use ($identity) {
            $mock->shouldReceive('verify')->andReturn($identity);
        });
    }

    private function identity(array $overrides = []): GoogleIdentity
    {
        return new GoogleIdentity(
            sub: $overrides['sub'] ?? 'google-sub-1',
            email: $overrides['email'] ?? 'dina@example.com',
            name: $overrides['name'] ?? 'Dina Pratiwi',
            picture: 'https://example.com/a.png',
            emailVerified: true,
        );
    }

    public function test_new_user_is_created_with_defaults(): void
    {
        $this->fakeVerifier($this->identity());

        $response = $this->postJson('/api/auth/google', ['id_token' => 'token', 'device_name' => 'Pixel 7']);

        $response->assertOk()
            ->assertJsonPath('data.is_new_user', true)
            ->assertJsonPath('data.user.nickname', null)
            ->assertJsonPath('data.user.onboarding_step', 'profile')
            ->assertJsonStructure(['data' => ['token', 'is_new_user', 'user' => ['id', 'email', 'settings', 'profile']]]);

        $user = User::where('google_sub', 'google-sub-1')->firstOrFail();
        $this->assertSame(1, $user->profile()->count());
        $this->assertSame(1, $user->settings()->count());
        $this->assertSame(3, $user->routineActivities()->count());
        $this->assertSame(1, $user->commuteOptions()->count());
        $this->assertTrue($user->commuteOptions()->first()->is_primary);
        $this->assertSame(30, $user->commuteOptions()->first()->manual_minutes);
        $this->assertDatabaseHas('personal_access_tokens', ['name' => 'android:Pixel 7']);
    }

    public function test_second_login_does_not_duplicate_defaults(): void
    {
        $this->fakeVerifier($this->identity());
        $this->postJson('/api/auth/google', ['id_token' => 'token'])->assertOk();

        $response = $this->postJson('/api/auth/google', ['id_token' => 'token']);
        $response->assertOk()->assertJsonPath('data.is_new_user', false);

        $this->assertSame(1, User::count());
        $this->assertSame(3, User::first()->routineActivities()->count());
    }

    public function test_domain_outside_allowlist_is_forbidden(): void
    {
        config()->set('services.google.allowed_email_domains', 'student.ac.id, dosen.ac.id');
        $this->fakeVerifier($this->identity(['email' => 'dina@gmail.com']));

        $this->postJson('/api/auth/google', ['id_token' => 'token'])
            ->assertForbidden()
            ->assertJsonPath('message', 'Gunakan email kampus kamu.');
    }

    public function test_domain_inside_allowlist_is_accepted(): void
    {
        config()->set('services.google.allowed_email_domains', 'student.ac.id');
        $this->fakeVerifier($this->identity(['email' => 'dina@student.ac.id']));

        $this->postJson('/api/auth/google', ['id_token' => 'token'])->assertOk();
    }

    public function test_invalid_token_is_unauthorized(): void
    {
        $this->mock(GoogleTokenVerifier::class, function ($mock) {
            $mock->shouldReceive('verify')->andThrow(new InvalidGoogleToken);
        });

        $this->postJson('/api/auth/google', ['id_token' => 'bad'])
            ->assertUnauthorized()
            ->assertJsonPath('message', 'Login Google gagal. Coba lagi.');
    }

    public function test_id_token_is_not_written_to_log(): void
    {
        Log::spy();
        $this->fakeVerifier($this->identity());

        $this->postJson('/api/auth/google', ['id_token' => 'secret-token-value'])->assertOk();

        foreach (['debug', 'info', 'warning', 'error'] as $level) {
            Log::shouldNotHaveReceived($level, [Mockery::on(
                fn ($message) => is_string($message) && str_contains($message, 'secret-token-value'),
            )]);
        }
    }

    public function test_token_is_required(): void
    {
        $this->postJson('/api/auth/google', [])
            ->assertStatus(422)
            ->assertJsonValidationErrors(['id_token']);
    }
}
