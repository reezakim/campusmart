<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Factories\HasFactory;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

class UniversityCampus extends Model
{
    use HasFactory;

    protected $fillable = [
        'university_id',
        'name',
        'address',
        'province',
        'regency',
        'lat',
        'lng',
        'coordinate_source',
        'external_reference',
        'is_primary',
        'verified_at',
    ];

    protected function casts(): array
    {
        return [
            'lat' => 'float',
            'lng' => 'float',
            'is_primary' => 'boolean',
            'verified_at' => 'datetime',
        ];
    }

    public function university(): BelongsTo
    {
        return $this->belongsTo(University::class);
    }
}
