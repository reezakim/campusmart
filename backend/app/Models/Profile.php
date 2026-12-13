<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Factories\HasFactory;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

class Profile extends Model
{
    use HasFactory;

    protected $fillable = ['user_id', 'university_id', 'university', 'faculty', 'major', 'semester'];

    protected function casts(): array
    {
        return [
            'university_id' => 'integer',
            'semester' => 'integer',
        ];
    }

    public function user(): BelongsTo
    {
        return $this->belongsTo(User::class);
    }

    public function universityRecord(): BelongsTo
    {
        return $this->belongsTo(University::class, 'university_id');
    }
}
