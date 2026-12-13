<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Factories\HasFactory;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

class MorningHabitLog extends Model
{
    use HasFactory;

    protected $fillable = ['user_id', 'morning_habit_id', 'log_date', 'completed_at'];

    protected function casts(): array
    {
        return [
            'log_date' => 'date',
            'completed_at' => 'datetime',
        ];
    }

    public function user(): BelongsTo
    {
        return $this->belongsTo(User::class);
    }

    public function habit(): BelongsTo
    {
        return $this->belongsTo(MorningHabit::class, 'morning_habit_id');
    }
}
