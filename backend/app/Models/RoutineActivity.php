<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Factories\HasFactory;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

class RoutineActivity extends Model
{
    use HasFactory;

    protected $fillable = ['key', 'label', 'icon', 'mode', 'manual_minutes', 'is_enabled', 'sort_order'];

    protected function casts(): array
    {
        return ['manual_minutes' => 'integer', 'is_enabled' => 'boolean', 'sort_order' => 'integer'];
    }

    public function user(): BelongsTo
    {
        return $this->belongsTo(User::class);
    }
}
