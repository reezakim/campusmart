<?php

namespace Tests\Feature;

use App\Models\University;
use App\Models\UniversityCampus;
use App\Models\User;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Support\Facades\DB;
use Laravel\Sanctum\Sanctum;
use Tests\TestCase;

class UniversitySearchApiTest extends TestCase
{
    use RefreshDatabase;

    public function test_guest_is_rejected_and_other_routes_remain_protected(): void
    {
        $university = University::factory()->create();

        $this->getJson('/api/universities?q=universitas')->assertUnauthorized();
        $this->getJson("/api/universities/{$university->id}")->assertUnauthorized();
        $this->getJson("/api/universities/{$university->id}/campuses")->assertUnauthorized();
        $this->getJson('/api/me')->assertUnauthorized();
        $this->getJson('/api/places')->assertUnauthorized();
    }

    public function test_search_by_partial_university_name_and_response_omits_internal_metadata(): void
    {
        Sanctum::actingAs(User::factory()->create());

        University::factory()->create([
            'source_code' => '001058',
            'npsn' => '001058',
            'name' => 'Universitas Teuku Umar',
            'normalized_name' => University::normalizeName('Universitas Teuku Umar'),
            'institution_type' => 'Universitas',
            'institution_group' => 'Negeri',
            'province' => 'Prov. Aceh',
            'regency' => 'Kab. Aceh Barat',
            'accreditation_status' => 'Baik Sekali',
            'source_metadata' => [
                'sheet' => 'Sheet1',
                'extra_columns' => ['website' => 'utu.ac.id', 'email' => 'info@utu.ac.id'],
            ],
        ]);

        University::factory()->create([
            'source_code' => '035008',
            'npsn' => '035008',
            'name' => 'Politeknik LP3I Jakarta',
            'normalized_name' => University::normalizeName('Politeknik LP3I Jakarta'),
            'institution_type' => 'Politeknik',
            'institution_group' => 'Swasta',
            'province' => 'Prov. D.K.I. Jakarta',
            'regency' => 'Kota Jakarta Pusat',
            'accreditation_status' => null,
        ]);

        $response = $this->getJson('/api/universities?q=teuku')
            ->assertOk()
            ->assertJsonPath('meta.total', 1)
            ->assertJsonPath('meta.current_page', 1)
            ->assertJsonPath('meta.per_page', 20)
            ->assertJsonPath('meta.last_page', 1)
            ->assertJsonPath('data.0.npsn', '001058')
            ->assertJsonPath('data.0.name', 'Universitas Teuku Umar')
            ->assertJsonPath('data.0.institution_type', 'Universitas')
            ->assertJsonPath('data.0.institution_group', 'Negeri')
            ->assertJsonPath('data.0.province', 'Prov. Aceh')
            ->assertJsonPath('data.0.regency', 'Kab. Aceh Barat')
            ->assertJsonPath('data.0.accreditation_status', 'Baik Sekali');

        $item = $response->json('data.0');
        $this->assertArrayNotHasKey('source_metadata', $item);
        $this->assertArrayNotHasKey('source_code', $item);
        $this->assertArrayNotHasKey('source_dataset', $item);
        $this->assertArrayNotHasKey('normalized_name', $item);
        $this->assertArrayNotHasKey('website', $item);
        $this->assertArrayNotHasKey('email', $item);
        $this->assertArrayNotHasKey('campuses', $item);
    }

    public function test_search_by_exact_npsn_preserves_leading_zero_as_string(): void
    {
        Sanctum::actingAs(User::factory()->create());

        University::factory()->create([
            'source_code' => '001058',
            'npsn' => '001058',
            'name' => 'Universitas Teuku Umar',
            'normalized_name' => University::normalizeName('Universitas Teuku Umar'),
            'accreditation_status' => null,
        ]);

        University::factory()->create([
            'source_code' => '101058',
            'npsn' => '101058',
            'name' => 'Universitas Lain 001058',
            'normalized_name' => University::normalizeName('Universitas Lain 001058'),
        ]);

        $response = $this->getJson('/api/universities?q=001058')
            ->assertOk()
            ->assertJsonPath('meta.total', 2)
            ->assertJsonPath('data.0.npsn', '001058')
            ->assertJsonPath('data.0.accreditation_status', null);

        $this->assertIsString($response->json('data.0.npsn'));
    }

    public function test_case_whitespace_and_punctuation_normalization_matches_importer(): void
    {
        Sanctum::actingAs(User::factory()->create());

        University::factory()->create([
            'source_code' => '201001',
            'npsn' => '201001',
            'name' => 'UIN Sunan Gunung Djati - Bandung',
            'normalized_name' => University::normalizeName('UIN Sunan Gunung Djati - Bandung'),
        ]);

        $this->getJson('/api/universities?q='.urlencode('   uin   SUNAN  gunung   djati  '))
            ->assertOk()
            ->assertJsonPath('meta.total', 1)
            ->assertJsonPath('data.0.npsn', '201001');
    }

    public function test_province_and_institution_type_filters(): void
    {
        Sanctum::actingAs(User::factory()->create());

        University::factory()->create([
            'source_code' => '041001',
            'npsn' => '041001',
            'name' => 'Universitas Bandung Barat',
            'normalized_name' => University::normalizeName('Universitas Bandung Barat'),
            'institution_type' => 'Universitas',
            'province' => 'Prov. Jawa Barat',
        ]);

        University::factory()->create([
            'source_code' => '045001',
            'npsn' => '045001',
            'name' => 'Politeknik Negeri Bandung',
            'normalized_name' => University::normalizeName('Politeknik Negeri Bandung'),
            'institution_type' => 'Politeknik',
            'province' => 'Prov. Jawa Barat',
        ]);

        University::factory()->create([
            'source_code' => '035001',
            'npsn' => '035001',
            'name' => 'Politeknik Negeri Jakarta',
            'normalized_name' => University::normalizeName('Politeknik Negeri Jakarta'),
            'institution_type' => 'Politeknik',
            'province' => 'Prov. D.K.I. Jakarta',
        ]);

        $this->getJson('/api/universities?province='.urlencode('Prov. Jawa Barat'))
            ->assertOk()
            ->assertJsonPath('meta.total', 2);

        $this->getJson('/api/universities?type=Politeknik')
            ->assertOk()
            ->assertJsonPath('meta.total', 2);

        $this->getJson('/api/universities?province='.urlencode('Prov. Jawa Barat').'&type=Politeknik')
            ->assertOk()
            ->assertJsonPath('meta.total', 1)
            ->assertJsonPath('data.0.npsn', '045001');
    }

    public function test_ranking_priority_and_deterministic_pagination(): void
    {
        Sanctum::actingAs(User::factory()->create());

        // Rank 5: matches via regency only
        $regencyMatch = University::factory()->create([
            'source_code' => '040005',
            'npsn' => '040005',
            'name' => 'Akademi Teknologi Siliwangi',
            'normalized_name' => University::normalizeName('Akademi Teknologi Siliwangi'),
            'province' => 'Prov. Jawa Barat',
            'regency' => 'Kota Bandung',
        ]);

        // Rank 4: partial substring match in name
        $partialB = University::factory()->create([
            'source_code' => '040004',
            'npsn' => '040004',
            'name' => 'Institut Teknologi Bandung',
            'normalized_name' => University::normalizeName('Institut Teknologi Bandung'),
            'province' => 'Prov. Jawa Barat',
            'regency' => 'Kota Bandung',
        ]);

        $partialA = University::factory()->create([
            'source_code' => '040003',
            'npsn' => '040003',
            'name' => 'Akademi Seni Bandung',
            'normalized_name' => University::normalizeName('Akademi Seni Bandung'),
            'province' => 'Prov. Jawa Barat',
            'regency' => 'Kota Bandung',
        ]);

        // Rank 3: prefix match
        $prefixMatch = University::factory()->create([
            'source_code' => '040002',
            'npsn' => '040002',
            'name' => 'Bandung Institute of Design',
            'normalized_name' => University::normalizeName('Bandung Institute of Design'),
            'province' => 'Prov. Jawa Barat',
            'regency' => 'Kota Bandung',
        ]);

        // Rank 2: exact normalized name match
        $exactMatch = University::factory()->create([
            'source_code' => '040001',
            'npsn' => '040001',
            'name' => 'Bandung',
            'normalized_name' => University::normalizeName('Bandung'),
            'province' => 'Prov. Jawa Barat',
            'regency' => 'Kota Bandung',
        ]);

        $page1 = $this->getJson('/api/universities?q=bandung&per_page=2&page=1')
            ->assertOk()
            ->assertJsonPath('meta.total', 5)
            ->assertJsonPath('meta.per_page', 2)
            ->assertJsonPath('meta.current_page', 1)
            ->assertJsonPath('meta.last_page', 3);

        $this->assertSame([$exactMatch->id, $prefixMatch->id], array_column($page1->json('data'), 'id'));

        $page2 = $this->getJson('/api/universities?q=bandung&per_page=2&page=2')->assertOk();
        $this->assertSame([$partialA->id, $partialB->id], array_column($page2->json('data'), 'id'));

        $page3 = $this->getJson('/api/universities?q=bandung&per_page=2&page=3')->assertOk();
        $this->assertSame([$regencyMatch->id], array_column($page3->json('data'), 'id'));
    }

    public function test_pagination_max_per_page_limit_and_query_efficiency(): void
    {
        Sanctum::actingAs(User::factory()->create());

        University::factory()->count(55)->create();

        DB::flushQueryLog();
        DB::enableQueryLog();

        $response = $this->getJson('/api/universities?per_page=50&page=1')
            ->assertOk()
            ->assertJsonPath('meta.total', 55)
            ->assertJsonPath('meta.per_page', 50)
            ->assertJsonPath('meta.last_page', 2)
            ->assertJsonCount(50, 'data');

        $queries = DB::getQueryLog();
        DB::disableQueryLog();

        $this->assertCount(2, $queries);
        $this->assertStringNotContainsString('source_metadata', $queries[1]['query']);
        $this->assertCount(50, $response->json('data'));

        $this->getJson('/api/universities?per_page=51')
            ->assertStatus(422)
            ->assertJsonValidationErrors(['per_page']);
    }

    public function test_empty_result_behavior(): void
    {
        Sanctum::actingAs(User::factory()->create());

        University::factory()->create([
            'name' => 'Universitas Indonesia',
            'normalized_name' => University::normalizeName('Universitas Indonesia'),
        ]);

        $this->getJson('/api/universities?q=tidakadadimanapun')
            ->assertOk()
            ->assertJsonPath('data', [])
            ->assertJsonPath('meta.total', 0)
            ->assertJsonPath('meta.current_page', 1)
            ->assertJsonPath('meta.last_page', 1);
    }

    public function test_validation_errors_for_malformed_and_too_short_queries(): void
    {
        Sanctum::actingAs(User::factory()->create());

        $this->getJson('/api/universities?q=')
            ->assertStatus(422)
            ->assertJsonValidationErrors(['q']);

        $this->getJson('/api/universities?q=a')
            ->assertStatus(422)
            ->assertJsonValidationErrors(['q']);

        $this->getJson('/api/universities?q='.urlencode('---'))
            ->assertStatus(422)
            ->assertJsonValidationErrors(['q']);

        $this->getJson('/api/universities?q='.str_repeat('a', 101))
            ->assertStatus(422)
            ->assertJsonValidationErrors(['q']);

        $this->getJson('/api/universities?type=KampusFiktif')
            ->assertStatus(422)
            ->assertJsonValidationErrors(['type']);

        $this->getJson('/api/universities?per_page=0')
            ->assertStatus(422)
            ->assertJsonValidationErrors(['per_page']);

        $this->getJson('/api/universities?per_page=abc')
            ->assertStatus(422)
            ->assertJsonValidationErrors(['per_page']);

        $this->getJson('/api/universities?page=0')
            ->assertStatus(422)
            ->assertJsonValidationErrors(['page']);
    }

    public function test_detail_and_campuses_endpoints_return_empty_campuses_and_no_placeholders(): void
    {
        Sanctum::actingAs(User::factory()->create());

        $withoutCampuses = University::factory()->create([
            'source_code' => '001058',
            'npsn' => '001058',
            'name' => 'Universitas Teuku Umar',
            'normalized_name' => University::normalizeName('Universitas Teuku Umar'),
            'source_metadata' => ['extra_columns' => ['website' => 'utu.ac.id']],
        ]);

        $withCampus = University::factory()->create([
            'source_code' => '001002',
            'npsn' => '001002',
            'name' => 'Universitas Contoh Kampus',
            'normalized_name' => University::normalizeName('Universitas Contoh Kampus'),
        ]);

        UniversityCampus::factory()->create([
            'university_id' => $withCampus->id,
            'name' => 'Kampus Utama',
            'address' => 'Jl. Contoh No. 1',
            'lat' => null,
            'lng' => null,
            'is_primary' => true,
        ]);

        $detailResponse = $this->getJson("/api/universities/{$withoutCampuses->id}")
            ->assertOk()
            ->assertJsonPath('data.id', $withoutCampuses->id)
            ->assertJsonPath('data.npsn', '001058')
            ->assertJsonPath('data.campuses', []);

        $this->assertArrayNotHasKey('source_metadata', $detailResponse->json('data'));

        $this->getJson("/api/universities/{$withoutCampuses->id}/campuses")
            ->assertOk()
            ->assertJsonPath('data', []);

        $this->getJson("/api/universities/{$withCampus->id}/campuses")
            ->assertOk()
            ->assertJsonCount(1, 'data')
            ->assertJsonPath('data.0.name', 'Kampus Utama')
            ->assertJsonPath('data.0.lat', null)
            ->assertJsonPath('data.0.lng', null);

        $this->getJson('/api/universities/999999')->assertNotFound();
        $this->getJson('/api/universities/999999/campuses')->assertNotFound();
    }
}
