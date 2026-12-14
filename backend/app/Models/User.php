<?php

namespace App\Models;

use Database\Factories\UserFactory;
use Illuminate\Database\Eloquent\Factories\HasFactory;
use Illuminate\Database\Eloquent\Relations\HasMany;
use Illuminate\Database\Eloquent\Relations\HasOne;
use Illuminate\Foundation\Auth\User as Authenticatable;
use Laravel\Sanctum\HasApiTokens;

class User extends Authenticatable
{
    /** @use HasFactory<UserFactory> */
    use HasApiTokens, HasFactory;

    protected $fillable = ['google_sub', 'email', 'password', 'name', 'nickname', 'avatar_url', 'timezone', 'onboarding_step', 'last_login_at'];

    protected $hidden = ['password'];

    protected function casts(): array
    {
        return [
            'password' => 'hashed',
            'last_login_at' => 'datetime',
        ];
    }

    public function profile(): HasOne
    {
        return $this->hasOne(Profile::class);
    }

    public function settings(): HasOne
    {
        return $this->hasOne(UserSetting::class);
    }

    public function places(): HasMany
    {
        return $this->hasMany(Place::class);
    }

    public function classSessions(): HasMany
    {
        return $this->hasMany(ClassSession::class);
    }

    public function routineActivities(): HasMany
    {
        return $this->hasMany(RoutineActivity::class);
    }

    public function commuteOptions(): HasMany
    {
        return $this->hasMany(CommuteOption::class);
    }

    public function trials(): HasMany
    {
        return $this->hasMany(DurationTrial::class);
    }

    public function skipDates(): HasMany
    {
        return $this->hasMany(SkipDate::class);
    }

    public function morningHabits(): HasMany
    {
        return $this->hasMany(MorningHabit::class);
    }

    public function morningHabitLogs(): HasMany
    {
        return $this->hasMany(MorningHabitLog::class);
    }

    public function wakeupFeedbacks(): HasMany
    {
        return $this->hasMany(WakeupFeedback::class);
    }

    public function routeTrips(): HasMany
    {
        return $this->hasMany(RouteTrip::class);
    }
}
