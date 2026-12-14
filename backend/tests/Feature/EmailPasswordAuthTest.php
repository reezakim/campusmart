<?php

namespace Tests\Feature;

use App\Models\User;
use App\Services\Auth\GoogleIdentity;
use App\Services\Auth\GoogleTokenVerifier;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Support\Facades\Log;
use Tests\TestCase;

class EmailPasswordAuthTest extends TestCase
{
    use RefreshDatabase;

    public function test_register_creates_user_with_defaults_and_returns_token(): void
    {
        Log::spy();

        $response = $this->postJson('/api/auth/register', [
            'name' => 'Dina Mahasiswa',
            'email' => 'Dina@Example.com',
            'password' => 'Rahasia123!',
            'password_confirmation' => 'Rahasia123!',
            'device_name' => 'Infinix Note 12',
        ]);

        $response->assertStatus(201)
            ->assertJsonPath('data.is_new_user', true)
            ->assertJsonPath('data.user.email', 'dina@example.com')
            ->assertJsonPath('data.user.name', 'Dina Mahasiswa')
            ->assertJsonPath('data.user.onboarding_step', 'profile');

        $this->assertNotEmpty($response->json('data.token'));
        $this->assertArrayNotHasKey('password', $response->json('data.user'));

        $user = User::where('email', 'dina@example.com')->firstOrFail();
        $this->assertNull($user->google_sub);
        $this->assertNotNull($user->profile);
        $this->assertNotNull($user->settings);
        $this->assertCount(3, $user->routineActivities);
        $this->assertCount(1, $user->commuteOptions);
    }

    public function test_register_rejects_duplicate_email_and_weak_password(): void
    {
        User::factory()->create(['email' => 'dina@example.com', 'password' => 'Rahasia123!']);

        $this->postJson('/api/auth/register', [
            'name' => 'Dina',
            'email' => 'dina@example.com',
            'password' => '123',
            'password_confirmation' => '456',
        ])
            ->assertStatus(422)
            ->assertJsonValidationErrors(['email', 'password']);
    }

    public function test_register_respects_allowed_email_domains(): void
    {
        config(['services.google.allowed_email_domains' => 'student.uinsgd.ac.id']);

        $this->postJson('/api/auth/register', [
            'name' => 'Dina',
            'email' => 'dina@gmail.com',
            'password' => 'Rahasia123!',
            'password_confirmation' => 'Rahasia123!',
        ])->assertStatus(403);
    }

    public function test_login_succeeds_and_rejects_wrong_password(): void
    {
        $this->postJson('/api/auth/register', [
            'name' => 'Dina',
            'email' => 'dina@example.com',
            'password' => 'Rahasia123!',
            'password_confirmation' => 'Rahasia123!',
        ])->assertStatus(201);

        $this->postJson('/api/auth/login', [
            'email' => 'dina@example.com',
            'password' => 'SalahPassword',
        ])->assertStatus(422)->assertJsonValidationErrors(['email']);

        $login = $this->postJson('/api/auth/login', [
            'email' => 'DINA@example.com',
            'password' => 'Rahasia123!',
            'device_name' => 'CampusMart Web',
        ]);

        $login->assertOk()
            ->assertJsonPath('data.is_new_user', false)
            ->assertJsonPath('data.user.email', 'dina@example.com');
        $this->assertNotEmpty($login->json('data.token'));

        // Token works for protected endpoint
        $token = $login->json('data.token');
        $this->withToken($token)->getJson('/api/me')->assertOk();
    }

    public function test_google_only_user_gets_clear_error_on_password_login(): void
    {
        User::factory()->create([
            'google_sub' => 'sub-google-only',
            'email' => 'google@example.com',
            'password' => null,
        ]);

        $this->postJson('/api/auth/login', [
            'email' => 'google@example.com',
            'password' => 'Rahasia123!',
        ])
            ->assertStatus(422)
            ->assertJsonFragment(['message' => 'Akun ini terdaftar lewat Google. Gunakan tombol Masuk dengan Google.']);
    }

    public function test_google_login_links_existing_email_password_account(): void
    {
        $this->postJson('/api/auth/register', [
            'name' => 'Dina',
            'email' => 'dina@example.com',
            'password' => 'Rahasia123!',
            'password_confirmation' => 'Rahasia123!',
        ])->assertStatus(201);

        $mock = $this->createMock(GoogleTokenVerifier::class);
        $mock->method('verify')->willReturn(new GoogleIdentity(
            sub: 'sub-linked-123',
            email: 'dina@example.com',
            name: 'Dina Google',
            picture: 'https://example.com/p.jpg',
            emailVerified: true,
        ));
        $this->app->instance(GoogleTokenVerifier::class, $mock);

        $this->postJson('/api/auth/google', ['id_token' => 'fake-token'])
            ->assertOk()
            ->assertJsonPath('data.is_new_user', false)
            ->assertJsonPath('data.user.email', 'dina@example.com');

        $this->assertEquals(1, User::where('email', 'dina@example.com')->count());
        $this->assertEquals('sub-linked-123', User::where('email', 'dina@example.com')->first()->google_sub);
    }
}
