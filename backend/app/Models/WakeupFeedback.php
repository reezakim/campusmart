<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Factories\HasFactory;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

class WakeupFeedback extends Model
{
    use HasFactory;

    protected $table = 'wakeup_feedbacks';

    protected $fillable = [
        'user_id',
        'feedback_date',
        'planned_wake_at',
        'actual_wake_at',
        'delay_minutes',
        'note',
    ];

    protected function casts(): array
    {
        return [
            'feedback_date' => 'date',
            'planned_wake_at' => 'datetime',
            'actual_wake_at' => 'datetime',
            'delay_minutes' => 'integer',
        ];
    }

    public function user(): BelongsTo
    {
        return $this->belongsTo(User::class);
    }
}
