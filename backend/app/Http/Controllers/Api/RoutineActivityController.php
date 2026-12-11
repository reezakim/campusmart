<?php

namespace App\Http\Controllers\Api;

use App\Http\Controllers\Controller;
use App\Http\Resources\RoutineActivityResource;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Validation\Rule;

class RoutineActivityController extends Controller
{
    private const ICONS = ['shower', 'restaurant', 'checkroom', 'self_improvement', 'task_alt'];

    public function index(Request $request): JsonResponse
    {
        $items = $request->user()->routineActivities()->orderBy('sort_order')->get();

        return response()->json(['data' => RoutineActivityResource::collection($items)->resolve()]);
    }

    public function store(Request $request): JsonResponse
    {
        $data = $request->validate([
            'label' => ['required', 'string', 'min:1', 'max:40'],
            'icon' => ['required', Rule::in(self::ICONS)],
            'manual_minutes' => ['required', 'integer', 'between:0,180'],
        ]);

        $user = $request->user();
        $count = $user->routineActivities()->count();
        if ($count >= 6) {
            return response()->json([
                'message' => 'Maksimal 6 aktivitas.',
                'errors' => ['label' => ['Maksimal 6 aktivitas.']],
            ], 422);
        }

        $existing = $user->routineActivities()->pluck('key')->all();
        $key = null;
        for ($i = 1; $i <= 3; $i++) {
            if (! in_array('custom_'.$i, $existing, true)) {
                $key = 'custom_'.$i;
                break;
            }
        }

        if ($key === null) {
            return response()->json(['message' => 'Maksimal 6 aktivitas.'], 422);
        }

        $activity = $user->routineActivities()->create([
            'key' => $key,
            'label' => $data['label'],
            'icon' => $data['icon'],
            'mode' => 'manual',
            'manual_minutes' => $data['manual_minutes'],
            'is_enabled' => true,
            'sort_order' => $count + 1,
        ]);

        return response()->json(['data' => (new RoutineActivityResource($activity))->resolve()], 201);
    }

    public function update(Request $request, string $key): JsonResponse
    {
        $activity = $request->user()->routineActivities()->where('key', $key)->firstOrFail();

        $data = $request->validate([
            'label' => ['sometimes', 'required', 'string', 'min:1', 'max:40'],
            'icon' => ['sometimes', 'required', Rule::in(self::ICONS)],
            'mode' => ['sometimes', 'required', Rule::in(['manual', 'trial'])],
            'manual_minutes' => ['sometimes', 'required', 'integer', 'between:0,180'],
            'is_enabled' => ['sometimes', 'required', 'boolean'],
            'sort_order' => ['sometimes', 'required', 'integer', 'between:1,6'],
        ]);

        $activity->update($data);

        return response()->json(['data' => (new RoutineActivityResource($activity))->resolve()]);
    }

    public function destroy(Request $request, string $key): JsonResponse
    {
        $activity = $request->user()->routineActivities()->where('key', $key)->firstOrFail();

        if (! str_starts_with($key, 'custom_')) {
            return response()->json([
                'message' => 'Aktivitas bawaan cukup dimatikan.',
                'errors' => ['key' => ['Aktivitas bawaan cukup dimatikan.']],
            ], 422);
        }

        $request->user()->trials()
            ->where('subject_type', 'activity')
            ->where('subject_key', $key)
            ->delete();

        $activity->delete();

        return response()->json(null, 204);
    }
}
