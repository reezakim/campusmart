<?php

namespace App\Http\Controllers\Api;

use App\Http\Controllers\Controller;
use App\Http\Resources\WakeupFeedbackResource;
use Carbon\Carbon;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

class WakeupFeedbackController extends Controller
{
    public function index(Request $request): JsonResponse
    {
        $data = $request->validate([
            'limit' => ['nullable', 'integer', 'between:1,60'],
        ]);

        $items = $request->user()->wakeupFeedbacks()
            ->orderByDesc('feedback_date')
            ->limit((int) ($data['limit'] ?? 14))
            ->get();

        return response()->json([
            'data' => WakeupFeedbackResource::collection($items)->resolve(),
        ]);
    }

    public function upsert(Request $request, string $date): JsonResponse
    {
        abort_unless(preg_match('/^\d{4}-\d{2}-\d{2}$/', $date) === 1, 404);
        abort_unless(Carbon::createFromFormat('Y-m-d', $date)?->format('Y-m-d') === $date, 404);

        $data = $request->validate([
            'planned_wake_at' => ['required', 'date'],
            'actual_wake_at' => ['required', 'date'],
            'note' => ['nullable', 'string', 'max:160'],
        ]);

        $planned = Carbon::parse($data['planned_wake_at'])->utc();
        $actual = Carbon::parse($data['actual_wake_at'])->utc();
        $delayMinutes = (int) round(($actual->getTimestamp() - $planned->getTimestamp()) / 60);

        if ($delayMinutes < -720 || $delayMinutes > 720) {
            return response()->json([
                'message' => 'Selisih waktu bangun tidak boleh melebihi 12 jam.',
                'errors' => ['actual_wake_at' => ['Selisih waktu bangun tidak boleh melebihi 12 jam.']],
            ], 422);
        }

        $existing = $request->user()->wakeupFeedbacks()
            ->whereDate('feedback_date', $date)
            ->first();

        $payload = [
            'planned_wake_at' => $planned->toDateTimeString(),
            'actual_wake_at' => $actual->toDateTimeString(),
            'delay_minutes' => $delayMinutes,
            'note' => isset($data['note']) ? trim((string) $data['note']) : null,
        ];

        if ($existing !== null) {
            $existing->update($payload);
            $feedback = $existing->fresh();
        } else {
            $feedback = $request->user()->wakeupFeedbacks()->create($payload + ['feedback_date' => $date]);
        }

        return response()->json([
            'data' => (new WakeupFeedbackResource($feedback))->resolve(),
        ]);
    }
}
