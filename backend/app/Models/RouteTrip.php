<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Factories\HasFactory;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

class RouteTrip extends Model
{
    use HasFactory;

    protected $fillable = [
        'user_id',
        'transport_mode',
        'costing_profile',
        'route_fingerprint',
        'origin_place_id',
        'destination_place_id',
        'origin_label',
        'destination_label',
        'planned_distance_meters',
        'planned_duration_seconds',
        'actual_duration_seconds',
        'started_at',
        'completed_at',
        'status',
        'weekday',
        'departure_bucket',
        'estimate_source',
        'consent_for_eta',
    ];

    protected function casts(): array
    {
        return [
            'planned_distance_meters' => 'integer',
            'planned_duration_seconds' => 'integer',
            'actual_duration_seconds' => 'integer',
            'started_at' => 'datetime',
            'completed_at' => 'datetime',
            'weekday' => 'integer',
            'consent_for_eta' => 'boolean',
        ];
    }

    public function user(): BelongsTo
    {
        return $this->belongsTo(User::class);
    }

    public function originPlace(): BelongsTo
    {
        return $this->belongsTo(Place::class, 'origin_place_id');
    }

    public function destinationPlace(): BelongsTo
    {
        return $this->belongsTo(Place::class, 'destination_place_id');
    }
}
