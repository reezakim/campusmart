<?php

namespace Tests\Feature;

use App\Models\University;
use App\Models\UniversityCampus;
use App\Models\User;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Laravel\Sanctum\Sanctum;
use Tests\TestCase;

class ProfileUniversityAndLocationTest extends TestCase
{
    use RefreshDatabase;

    public function test_selecting_catalog_university_derives_canonical_name_and_persists_fk(): void
    {
        $user = User::factory()->create();
        Sanctum::actingAs($user);

        $university = University::factory()->create([
            'source_code' => '001058',
            'npsn' => '001058',
            'name' => 'Universitas Teuku Umar',
            'normalized_name' => University::normalizeName('Universitas Teuku Umar'),
        ]);

        $this->patchJson('/api/me', [
            'nickname' => 'Dina',
            'profile' => [
                'university_id' => $university->id,
                'university' => 'Nama Palsu Dari Client',
                'semester' => 4,
            ],
        ])
            ->assertOk()
            ->assertJsonPath('data.profile.university_id', $university->id)
            ->assertJsonPath('data.profile.university', 'Universitas Teuku Umar');

        $this->assertDatabaseHas('profiles', [
            'user_id' => $user->id,
            'university_id' => $university->id,
            'university' => 'Universitas Teuku Umar',
        ]);
    }

    public function test_manual_university_fallback_still_works_and_clears_fk(): void
    {
        $user = User::factory()->create();
        Sanctum::actingAs($user);

        $university = University::factory()->create(['name' => 'Universitas Resmi']);
        $user->profile()->create([
            'university_id' => $university->id,
            'university' => 'Universitas Resmi',
        ]);

        $this->patchJson('/api/me', [
            'profile' => [
                'university_id' => null,
                'university' => 'Kampus Baru Belum Terdaftar',
                'semester' => 2,
            ],
        ])
            ->assertOk()
            ->assertJsonPath('data.profile.university_id', null)
            ->assertJsonPath('data.profile.university', 'Kampus Baru Belum Terdaftar');

        $this->patchJson('/api/me', [
            'profile' => ['university_id' => 999999],
        ])->assertStatus(422)->assertJsonValidationErrors(['profile.university_id']);
    }

    public function test_place_coordinates_persist_and_reject_partial_or_out_of_range_pairs(): void
    {
        $user = User::factory()->create();
        Sanctum::actingAs($user);

        // Paired valid coordinates
        $this->putJson('/api/places/home', [
            'label' => 'Kos Cibiru',
            'address' => 'Jl. A.H. Nasution No. 105, Bandung',
            'lat' => -6.9311234,
            'lng' => 107.7175432,
            'coordinate_source' => 'manual_pin',
        ])
            ->assertOk()
            ->assertJsonPath('data.lat', -6.9311234)
            ->assertJsonPath('data.lng', 107.7175432)
            ->assertJsonPath('data.coordinate_source', 'manual_pin');

        // Partial lat without lng rejected
        $this->putJson('/api/places/home', [
            'label' => 'Kos',
            'address' => 'Jl. Merdeka No. 10',
            'lat' => -6.9,
        ])->assertStatus(422)->assertJsonValidationErrors(['lng']);

        // Partial lng without lat rejected
        $this->putJson('/api/places/home', [
            'label' => 'Kos',
            'address' => 'Jl. Merdeka No. 10',
            'lng' => 107.6,
        ])->assertStatus(422)->assertJsonValidationErrors(['lat']);

        // Out of range rejected
        $this->putJson('/api/places/home', [
            'label' => 'Kos',
            'address' => 'Jl. Merdeka No. 10',
            'lat' => 95.0,
            'lng' => 107.6,
        ])->assertStatus(422)->assertJsonValidationErrors(['lat']);

        $this->putJson('/api/places/home', [
            'label' => 'Kos',
            'address' => 'Jl. Merdeka No. 10',
            'lat' => -6.9,
            'lng' => 185.0,
        ])->assertStatus(422)->assertJsonValidationErrors(['lng']);

        // Old client without coordinates still works
        $this->putJson('/api/places/campus', [
            'label' => 'Kampus',
            'address' => 'Jl. Raya Kampus No. 1',
        ])
            ->assertOk()
            ->assertJsonPath('data.lat', null)
            ->assertJsonPath('data.lng', null)
            ->assertJsonPath('data.coordinate_source', null);
    }

    public function test_campus_place_links_to_university_without_fabricating_catalog_campuses(): void
    {
        $user = User::factory()->create();
        Sanctum::actingAs($user);

        $uniA = University::factory()->create(['name' => 'Universitas A']);
        $uniB = University::factory()->create(['name' => 'Universitas B']);
        $campusB = UniversityCampus::factory()->create(['university_id' => $uniB->id]);

        // Personal campus pin linked to university_id (no catalog campus)
        $this->putJson('/api/places/campus', [
            'label' => 'Kampus A',
            'address' => 'Jl. Kampus A No. 12',
            'building' => 'Gedung Saintek',
            'lat' => -6.9312,
            'lng' => 107.7175,
            'coordinate_source' => 'manual_pin',
            'university_id' => $uniA->id,
            'university_campus_id' => null,
        ])
            ->assertOk()
            ->assertJsonPath('data.university_id', $uniA->id)
            ->assertJsonPath('data.university_campus_id', null);

        // Must NOT fabricate any row in university_campuses
        $this->assertDatabaseCount('university_campuses', 1);

        // Mismatched university_campus_id rejected
        $this->putJson('/api/places/campus', [
            'label' => 'Kampus A',
            'address' => 'Jl. Kampus A No. 12',
            'university_id' => $uniA->id,
            'university_campus_id' => $campusB->id,
        ])->assertStatus(422)->assertJsonValidationErrors(['university_campus_id']);

        // Home cannot attach university_id
        $this->putJson('/api/places/home', [
            'label' => 'Rumah',
            'address' => 'Jl. Rumah No. 12',
            'university_id' => $uniA->id,
        ])->assertStatus(422);

        // Valid verified catalog campus link accepted
        $this->putJson('/api/places/campus', [
            'label' => 'Kampus B',
            'address' => 'Jl. Kampus B No. 20',
            'university_id' => $uniB->id,
            'university_campus_id' => $campusB->id,
        ])
            ->assertOk()
            ->assertJsonPath('data.university_id', $uniB->id)
            ->assertJsonPath('data.university_campus_id', $campusB->id);
    }
}
