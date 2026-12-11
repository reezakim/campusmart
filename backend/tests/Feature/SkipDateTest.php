<?php

namespace Tests\Feature;

use App\Models\User;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Laravel\Sanctum\Sanctum;
use Tests\TestCase;

class SkipDateTest extends TestCase
{
    use RefreshDatabase;

    public function test_put_is_idempotent_and_list_filters_from(): void
    {
        $user = User::factory()->create();
        Sanctum::actingAs($user);

        $this->putJson('/api/skip-dates/2026-12-15')->assertNoContent();
        $this->putJson('/api/skip-dates/2026-12-15')->assertNoContent();
        $this->putJson('/api/skip-dates/2026-12-20')->assertNoContent();

        $this->assertSame(2, $user->skipDates()->count());

        $this->getJson('/api/skip-dates?from=2026-12-16')
            ->assertOk()
            ->assertExactJson(['data' => ['2026-12-20']]);
    }

    public function test_delete_removes_date(): void
    {
        $user = User::factory()->create();
        Sanctum::actingAs($user);

        $this->putJson('/api/skip-dates/2026-12-15')->assertNoContent();
        $this->deleteJson('/api/skip-dates/2026-12-15')->assertNoContent();

        $this->assertSame(0, $user->skipDates()->count());
    }

    public function test_other_user_dates_are_untouched(): void
    {
        $other = User::factory()->create();
        $other->skipDates()->create(['date' => '2026-12-15']);

        Sanctum::actingAs(User::factory()->create());
        $this->deleteJson('/api/skip-dates/2026-12-15')->assertNoContent();

        $this->assertSame(1, $other->skipDates()->count());
    }
}
