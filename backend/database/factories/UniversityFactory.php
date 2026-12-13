<?php

namespace Database\Factories;

use App\Models\University;
use Illuminate\Database\Eloquent\Factories\Factory;

/** @extends Factory<University> */
class UniversityFactory extends Factory
{
    public function definition(): array
    {
        $name = 'Universitas '.fake()->unique()->city();

        return [
            'source_system' => 'pddikti',
            'source_code' => str_pad((string) fake()->unique()->numberBetween(1000, 999999), 6, '0', STR_PAD_LEFT),
            'npsn' => str_pad((string) fake()->unique()->numberBetween(1000, 999999), 6, '0', STR_PAD_LEFT),
            'name' => $name,
            'normalized_name' => University::normalizeName($name),
            'institution_type' => 'Universitas',
            'institution_group' => 'Negeri',
            'institution_group_code' => 'PTN',
            'province' => 'Prov. Jawa Barat',
            'regency' => 'Kota Bandung',
            'accreditation_status' => 'Unggul',
            'source_dataset' => 'TEST ONLY Fixture Dataset',
            'source_academic_year' => '2024',
            'source_published_at' => '2026-04-13',
            'source_url' => 'https://data.kemdiktisaintek.go.id/dataset/perguruan-tinggi',
            'last_imported_at' => now(),
            'source_metadata' => null,
        ];
    }
}
