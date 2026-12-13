<?php

namespace Database\Factories;

use App\Models\University;
use App\Models\UniversityCampus;
use Illuminate\Database\Eloquent\Factories\Factory;

/** @extends Factory<UniversityCampus> */
class UniversityCampusFactory extends Factory
{
    public function definition(): array
    {
        return [
            'university_id' => University::factory(),
            'name' => 'Kampus Utama',
            'address' => 'Jl. Pendidikan No. 1',
            'province' => 'Prov. Jawa Barat',
            'regency' => 'Kota Bandung',
            'lat' => null,
            'lng' => null,
            'coordinate_source' => null,
            'external_reference' => null,
            'is_primary' => true,
            'verified_at' => null,
        ];
    }
}
