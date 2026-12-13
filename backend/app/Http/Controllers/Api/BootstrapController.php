<?php

namespace App\Http\Controllers\Api;

use App\Http\Controllers\Controller;
use App\Http\Resources\ClassSessionResource;
use App\Http\Resources\CommuteOptionResource;
use App\Http\Resources\PlaceResource;
use App\Http\Resources\RoutineActivityResource;
use App\Http\Resources\TrialResource;
use App\Http\Resources\UserResource;
use App\Models\DurationTrial;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

class BootstrapController extends Controller
{
    public function show(Request $request): JsonResponse
    {
        $user = $request->user()->load('profile', 'settings');

        $trials = $user->trials()
            ->where('status', 'kept')
            ->orderByDesc('ended_at')
            ->get()
            ->groupBy(fn (DurationTrial $trial) => $trial->subject_type.'|'.$trial->subject_key)
            ->flatMap(fn ($group) => $group->take(30))
            ->sortByDesc('ended_at')
            ->values();

        $today = now($user->timezone ?: 'Asia/Jakarta');
        $skipDates = $user->skipDates()
            ->whereDate('date', '>=', $today->toDateString())
            ->whereDate('date', '<=', $today->copy()->addDays(60)->toDateString())
            ->orderBy('date')
            ->pluck('date')
            ->map(fn ($date) => $date instanceof \DateTimeInterface ? $date->format('Y-m-d') : substr((string) $date, 0, 10))
            ->values();

        return response()->json(['data' => [
            'user' => (new UserResource($user))->resolve(),
            'places' => PlaceResource::collection($user->places()->orderBy('id')->get())->resolve(),
            'class_sessions' => ClassSessionResource::collection($user->classSessions()->orderBy('day_of_week')->orderBy('start_time')->get())->resolve(),
            'routine_activities' => RoutineActivityResource::collection($user->routineActivities()->orderBy('sort_order')->get())->resolve(),
            'commute_options' => CommuteOptionResource::collection($user->commuteOptions()->orderByDesc('is_primary')->get())->resolve(),
            'trials' => TrialResource::collection($trials)->resolve(),
            'skip_dates' => $skipDates,
        ]]);
    }
}
