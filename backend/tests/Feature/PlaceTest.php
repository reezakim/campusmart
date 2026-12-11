<?php

namespace Tests\Feature;

use App\Models\User;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Laravel\Sanctum\Sanctum;
use Tests\TestCase;

class PlaceTest extends TestCase
{
    use RefreshDatabase;

    public function test_put_is_idempotent_upsert(): void
    {
        $user = User::factory()->create();
        Sanctum::actingAs($user);

        $this->putJson('/api/places/home', ['label' => 'Kos', 'address' => 'Jl. Merdeka 1'])
            ->assertOk()
            ->assertJsonPath('data.kind', 'home');

        $this->putJson('/api/places/home', ['label' => 'Kos Baru', 'address' => 'Jl. Merdeka 2', 'building' => 'Blok A'])
            ->assertOk()
            ->assertJsonPath('data.label', 'Kos Baru');

        $this->assertSame(1, $user->places()->count());
        $this->assertSame('Blok A', $user->places()->first()->building);
    }

    public function test_unknown_kind_is_not_found(): void
    {
        Sanctum::actingAs(User::factory()->create());

        $this->putJson('/api/places/office', ['label' => 'X', 'address' => 'Jl. Panjang 12'])
            ->assertNotFound();
    }

    public function test_validation_is_indonesian(): void
    {
        Sanctum::actingAs(User::factory()->create());

        $this->putJson('/api/places/home', ['label' => 'Kos', 'address' => 'abc'])
            ->assertStatus(422)
            ->assertJsonValidationErrors(['address']);
    }

    public function test_other_user_place_is_untouched(): void
    {
        $other = User::factory()->create();
        $other->places()->create(['kind' => 'home', 'label' => 'Rumah A', 'address' => 'Jl. A No. 1']);

        Sanctum::actingAs(User::factory()->create());

        $this->putJson('/api/places/home', ['label' => 'Kos B', 'address' => 'Jl. B No. 2'])->assertOk();

        $this->assertSame('Rumah A', $other->places()->first()->label);
        $this->assertSame(1, $other->places()->count());
    }
}
