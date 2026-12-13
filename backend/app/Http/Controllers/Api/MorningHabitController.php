<?php

namespace App\Http\Controllers\Api;

use App\Http\Controllers\Controller;
use App\Http\Resources\WakeupFeedbackResource;
use App\Models\MorningHabit;
use App\Models\User;
use Carbon\Carbon;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

class MorningHabitController extends Controller
{
    /** @var list<string> */
    private const DEFAULT_HABITS = [
        'Minum air putih',
        'Rapikan tempat tidur',
        'Cek tas & charger',
        'Peregangan singkat',
    ];

    public function index(Request $request): JsonResponse
    {
        $data = $request->validate([
            'date' => ['nullable', 'date_format:Y-m-d'],
        ]);

        /** @var User $user */
        $user = $request->user();
        $timezone = $user->timezone ?: 'Asia/Jakarta';
        $targetDate = isset($data['date'])
            ? Carbon::createFromFormat('Y-m-d', $data['date'], $timezone)->startOfDay()
            : Carbon::today($timezone);
        $targetDateString = $targetDate->toDateString();

        $this->ensureDefaults($user);

        $habits = $user->morningHabits()
            ->orderBy('sort_order')
            ->orderBy('id')
            ->get();

        $activeIds = $habits->where('is_active', true)->pluck('id')->all();
        $activeCount = count($activeIds);

        $todayCompletedIds = $user->morningHabitLogs()
            ->whereDate('log_date', $targetDateString)
            ->pluck('morning_habit_id')
            ->map(fn ($id) => (int) $id)
            ->flip();

        $historyStart = $targetDate->copy()->subDays(59)->toDateString();
        $logs = $user->morningHabitLogs()
            ->whereDate('log_date', '>=', $historyStart)
            ->whereDate('log_date', '<=', $targetDateString)
            ->get(['morning_habit_id', 'log_date']);

        $completedByDate = [];
        foreach ($logs as $log) {
            $dateKey = $log->log_date->format('Y-m-d');
            $habitId = (int) $log->morning_habit_id;
            if (in_array($habitId, $activeIds, true)) {
                $completedByDate[$dateKey][$habitId] = true;
            }
        }

        // Weekly 7 days ending on targetDate
        $weeklyDays = [];
        $weeklyCompleted = 0;
        $weeklyPossible = 0;
        for ($i = 6; $i >= 0; $i--) {
            $d = $targetDate->copy()->subDays($i)->toDateString();
            $done = isset($completedByDate[$d]) ? count($completedByDate[$d]) : 0;
            $weeklyDays[] = [
                'date' => $d,
                'completed' => $done,
                'total' => $activeCount,
            ];
            $weeklyCompleted += $done;
            $weeklyPossible += $activeCount;
        }
        $weeklyRate = $weeklyPossible > 0 ? (int) round(($weeklyCompleted / $weeklyPossible) * 100) : 0;

        // Streak: consecutive days where all active habits were completed (or if today incomplete, count through yesterday)
        $currentStreak = 0;
        if ($activeCount > 0) {
            $cursor = $targetDate->copy();
            $todayDone = isset($completedByDate[$targetDateString]) && count($completedByDate[$targetDateString]) >= $activeCount;
            if (! $todayDone) {
                $cursor->subDay();
            }
            for ($i = 0; $i < 60; $i++) {
                $key = $cursor->toDateString();
                if (isset($completedByDate[$key]) && count($completedByDate[$key]) >= $activeCount) {
                    $currentStreak++;
                    $cursor->subDay();
                } else {
                    break;
                }
            }
        }

        $bestStreak = 0;
        if ($activeCount > 0) {
            $run = 0;
            for ($i = 59; $i >= 0; $i--) {
                $key = $targetDate->copy()->subDays($i)->toDateString();
                if (isset($completedByDate[$key]) && count($completedByDate[$key]) >= $activeCount) {
                    $run++;
                    $bestStreak = max($bestStreak, $run);
                } else {
                    $run = 0;
                }
            }
        }

        $recentFeedbacks = $user->wakeupFeedbacks()
            ->orderByDesc('feedback_date')
            ->limit(7)
            ->get();
        $todayFeedback = $recentFeedbacks->first(fn ($f) => $f->feedback_date?->format('Y-m-d') === $targetDateString);

        return response()->json([
            'data' => [
                'date' => $targetDateString,
                'habits' => $habits->map(fn (MorningHabit $habit) => [
                    'id' => $habit->id,
                    'title' => $habit->title,
                    'sort_order' => (int) $habit->sort_order,
                    'is_active' => (bool) $habit->is_active,
                    'completed_today' => $todayCompletedIds->has((int) $habit->id),
                ])->values(),
                'stats' => [
                    'current_streak' => $currentStreak,
                    'best_streak' => $bestStreak,
                    'weekly_completion_rate' => $weeklyRate,
                    'weekly_days' => $weeklyDays,
                ],
                'today_wakeup_feedback' => $todayFeedback ? (new WakeupFeedbackResource($todayFeedback))->resolve() : null,
                'recent_wakeup_feedbacks' => WakeupFeedbackResource::collection($recentFeedbacks)->resolve(),
            ],
        ]);
    }

    public function store(Request $request): JsonResponse
    {
        $data = $request->validate([
            'title' => ['required', 'string', 'min:1', 'max:80'],
        ]);

        /** @var User $user */
        $user = $request->user();
        if ($user->morningHabits()->count() >= 12) {
            return response()->json([
                'message' => 'Maksimal 12 kebiasaan pagi.',
                'errors' => ['title' => ['Maksimal 12 kebiasaan pagi.']],
            ], 422);
        }

        $nextOrder = ((int) $user->morningHabits()->max('sort_order')) + 1;
        $habit = $user->morningHabits()->create([
            'title' => trim($data['title']),
            'sort_order' => $nextOrder,
            'is_active' => true,
        ]);

        return response()->json([
            'data' => [
                'id' => $habit->id,
                'title' => $habit->title,
                'sort_order' => (int) $habit->sort_order,
                'is_active' => (bool) $habit->is_active,
                'completed_today' => false,
            ],
        ], 201);
    }

    public function update(Request $request, int $id): JsonResponse
    {
        $habit = $request->user()->morningHabits()->findOrFail($id);

        $data = $request->validate([
            'title' => ['sometimes', 'required', 'string', 'min:1', 'max:80'],
            'is_active' => ['sometimes', 'boolean'],
            'sort_order' => ['sometimes', 'integer', 'between:1,50'],
        ]);

        if (isset($data['title'])) {
            $data['title'] = trim($data['title']);
        }

        $habit->update($data);

        return response()->json([
            'data' => [
                'id' => $habit->id,
                'title' => $habit->title,
                'sort_order' => (int) $habit->sort_order,
                'is_active' => (bool) $habit->is_active,
            ],
        ]);
    }

    public function destroy(Request $request, int $id): JsonResponse
    {
        $habit = $request->user()->morningHabits()->findOrFail($id);
        $habit->delete();

        return response()->json(null, 204);
    }

    public function check(Request $request, int $id, string $date): JsonResponse
    {
        $this->validateDate($date);
        $habit = $request->user()->morningHabits()->findOrFail($id);

        $exists = $habit->logs()->whereDate('log_date', $date)->exists();
        if (! $exists) {
            $habit->logs()->create([
                'user_id' => $request->user()->id,
                'log_date' => $date,
                'completed_at' => now()->utc(),
            ]);
        }

        return response()->json(null, 204);
    }

    public function uncheck(Request $request, int $id, string $date): JsonResponse
    {
        $this->validateDate($date);
        $habit = $request->user()->morningHabits()->findOrFail($id);
        $habit->logs()->whereDate('log_date', $date)->delete();

        return response()->json(null, 204);
    }

    private function ensureDefaults(User $user): void
    {
        if ($user->morningHabits()->exists()) {
            return;
        }

        foreach (self::DEFAULT_HABITS as $index => $title) {
            $user->morningHabits()->create([
                'title' => $title,
                'sort_order' => $index + 1,
                'is_active' => true,
            ]);
        }
    }

    private function validateDate(string $date): void
    {
        abort_unless(preg_match('/^\d{4}-\d{2}-\d{2}$/', $date) === 1, 404);
        abort_unless(Carbon::createFromFormat('Y-m-d', $date)?->format('Y-m-d') === $date, 404);
    }
}
