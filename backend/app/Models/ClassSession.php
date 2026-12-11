<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Factories\HasFactory;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

class ClassSession extends Model
{
    use HasFactory;

    protected $fillable = ['course_name', 'day_of_week', 'start_time', 'end_time', 'room', 'lecturer', 'sks'];

    protected function casts(): array
    {
        return ['day_of_week' => 'integer', 'sks' => 'integer'];
    }

    public function user(): BelongsTo
    {
        return $this->belongsTo(User::class);
    }
}
