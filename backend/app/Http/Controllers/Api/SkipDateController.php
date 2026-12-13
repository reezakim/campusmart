<?php

namespace App\Http\Controllers\Api;

use App\Http\Controllers\Controller;
use Carbon\Carbon;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

class SkipDateController extends Controller
{
    public function index(Request $request): JsonResponse
    {
        $data = $request->validate([
            'from' => ['nullable', 'date_format:Y-m-d'],
        ]);

        $timezone = $request->user()->timezone ?: 'Asia/Jakarta';
        $from = isset($data['from']) ? Carbon::createFromFormat('Y-m-d', $data['from'], $timezone)->startOfDay() : Carbon::today($timezone);

        $dates = $request->user()->skipDates()
            ->whereDate('date', '>=', $from->toDateString())
            ->orderBy('date')
            ->pluck('date')
            ->map(fn ($date) => $date instanceof \DateTimeInterface ? $date->format('Y-m-d') : substr((string) $date, 0, 10));

        return response()->json(['data' => $dates->values()]);
    }

    public function update(Request $request, string $date): JsonResponse
    {
        $this->validateDate($date);

        if (! $request->user()->skipDates()->whereDate('date', $date)->exists()) {
            $request->user()->skipDates()->create(['date' => $date]);
        }

        return response()->json(null, 204);
    }

    public function destroy(Request $request, string $date): JsonResponse
    {
        $this->validateDate($date);

        $request->user()->skipDates()->whereDate('date', $date)->delete();

        return response()->json(null, 204);
    }

    private function validateDate(string $date): void
    {
        abort_unless(preg_match('/^\d{4}-\d{2}-\d{2}$/', $date) === 1, 404);
        abort_unless(Carbon::createFromFormat('Y-m-d', $date)?->format('Y-m-d') === $date, 404);
    }
}
