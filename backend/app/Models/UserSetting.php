<?php

namespace App\Models;

use Illuminate\Database\Eloquent\Factories\HasFactory;
use Illuminate\Database\Eloquent\Model;
use Illuminate\Database\Eloquent\Relations\BelongsTo;

class UserSetting extends Model
{
    use HasFactory;

    protected $fillable = ['user_id', 'arrive_early_minutes', 'traffic_buffer_minutes', 'wake_grace_minutes', 'wake_alarm_enabled', 'depart_alarm_enabled', 'depart_reminder_enabled', 'route_history_opt_in'];

    protected function casts(): array
    {
        return [
            'arrive_early_minutes' => 'integer',
            'traffic_buffer_minutes' => 'integer',
            'wake_grace_minutes' => 'integer',
            'wake_alarm_enabled' => 'boolean',
            'depart_alarm_enabled' => 'boolean',
            'depart_reminder_enabled' => 'boolean',
            'route_history_opt_in' => 'boolean',
        ];
    }

    public function user(): BelongsTo
    {
        return $this->belongsTo(User::class);
    }
}
