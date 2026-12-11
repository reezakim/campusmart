<?php

namespace Tests\Feature;

use App\Models\User;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Laravel\Sanctum\Sanctum;
use Tests\TestCase;

class ClassSessionTest extends TestCase
{
    use RefreshDatabase;

    private function payload(array $overrides = []): array
    {
        return array_merge([
            'course_name' => 'Struktur Data',
            'day_of_week' => 1,
            'start_time' => '07:00',
            'end_time' => '09:30',
            'room' => 'C-204',
        ], $overrides);
    }

    public function test_user_can_crud_class_sessions(): void
    {
        $user = User::factory()->create();
        Sanctum::actingAs($user);

        $id = $this->postJson('/api/class-sessions', $this->payload())
            ->assertCreated()
            ->assertJsonPath('data.start_time', '07:00')
            ->assertJsonPath('data.end_time', '09:30')
            ->json('data.id');

        $this->getJson('/api/class-sessions')
            ->assertOk()
            ->assertJsonCount(1, 'data');

        $this->patchJson("/api/class-sessions/{$id}", ['room' => 'D-101'])
            ->assertOk()
            ->assertJsonPath('data.room', 'D-101');

        $this->deleteJson("/api/class-sessions/{$id}")->assertNoContent();
        $this->assertDatabaseCount('class_sessions', 0);
    }

    public function test_end_time_must_be_after_start(): void
    {
        Sanctum::actingAs(User::factory()->create());

        $this->postJson('/api/class-sessions', $this->payload(['start_time' => '09:00', 'end_time' => '08:00']))
            ->assertStatus(422)
            ->assertJsonValidationErrors(['end_time']);
    }

    public function test_end_time_is_computed_from_sks(): void
    {
        Sanctum::actingAs(User::factory()->create());

        $this->postJson('/api/class-sessions', [
            'course_name' => 'Basis Data',
            'day_of_week' => 2,
            'start_time' => '07:00',
            'sks' => 3,
        ])->assertCreated()->assertJsonPath('data.end_time', '09:30');
    }

    public function test_overlap_returns_warning_without_rejecting(): void
    {
        $user = User::factory()->create();
        Sanctum::actingAs($user);

        $this->postJson('/api/class-sessions', $this->payload())->assertCreated();

        $this->postJson('/api/class-sessions', $this->payload([
            'course_name' => 'Kalkulus',
            'start_time' => '07:30',
            'end_time' => '09:10',
        ]))
            ->assertCreated()
            ->assertJsonPath('warnings.0.type', 'overlap')
            ->assertJsonPath('warnings.0.message', 'Bentrok dengan Struktur Data (07:00–09:30).');
    }

    public function test_user_cannot_touch_other_users_class(): void
    {
        $owner = User::factory()->create();
        $class = $owner->classSessions()->create([
            'course_name' => 'A', 'day_of_week' => 1, 'start_time' => '07:00:00', 'end_time' => '08:40:00',
        ]);

        Sanctum::actingAs(User::factory()->create());

        $this->patchJson("/api/class-sessions/{$class->id}", ['room' => 'X'])->assertNotFound();
        $this->deleteJson("/api/class-sessions/{$class->id}")->assertNotFound();
        $this->assertDatabaseHas('class_sessions', ['id' => $class->id]);
    }

    public function test_guest_is_rejected(): void
    {
        $this->getJson('/api/class-sessions')->assertUnauthorized();
    }
}
