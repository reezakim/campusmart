<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Factories\HasFactory;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\HasMany;

class University extends Model
{
    use HasFactory;

    /** @var list<string> */
    public const INSTITUTION_TYPES = [
        'Sekolah Tinggi',
        'Universitas',
        'Akademi',
        'Institut',
        'Politeknik',
        'Akademi Komunitas',
    ];

    protected $fillable = [
        'source_system',
        'source_code',
        'npsn',
        'name',
        'normalized_name',
        'institution_type',
        'institution_group',
        'institution_group_code',
        'province',
        'regency',
        'accreditation_status',
        'source_dataset',
        'source_academic_year',
        'source_published_at',
        'source_url',
        'last_imported_at',
        'source_metadata',
    ];

    protected function casts(): array
    {
        return [
            'source_published_at' => 'date',
            'last_imported_at' => 'datetime',
            'source_metadata' => 'array',
        ];
    }

    public function campuses(): HasMany
    {
        return $this->hasMany(UniversityCampus::class);
    }

    public static function normalizeName(string $name): string
    {
        $lower = mb_strtolower(trim($name), 'UTF-8');
        $clean = preg_replace('/[^\p{L}\p{N}]+/u', ' ', $lower) ?? $lower;

        return trim(preg_replace('/\s+/u', ' ', $clean) ?? $clean);
    }
}
