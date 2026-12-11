<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Factories\HasFactory;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

class CommuteOption extends Model
{
    use HasFactory;

    protected $fillable = ['transport', 'mode', 'manual_minutes', 'is_primary'];

    protected function casts(): array
    {
        return ['manual_minutes' => 'integer', 'is_primary' => 'boolean'];
    }

    public function user(): BelongsTo
    {
        return $this->belongsTo(User::class);
    }
}
