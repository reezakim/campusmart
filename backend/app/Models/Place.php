<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Factories\HasFactory;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

class Place extends Model
{
    use HasFactory;

    protected $fillable = [
        'user_id',
        'kind',
        'label',
        'address',
        'building',
        'lat',
        'lng',
        'coordinate_source',
        'university_id',
        'university_campus_id',
    ];

    protected function casts(): array
    {
        return [
            'lat' => 'float',
            'lng' => 'float',
            'university_id' => 'integer',
            'university_campus_id' => 'integer',
        ];
    }

    public function user(): BelongsTo
    {
        return $this->belongsTo(User::class);
    }

    public function university(): BelongsTo
    {
        return $this->belongsTo(University::class);
    }

    public function universityCampus(): BelongsTo
    {
        return $this->belongsTo(UniversityCampus::class);
    }
}
