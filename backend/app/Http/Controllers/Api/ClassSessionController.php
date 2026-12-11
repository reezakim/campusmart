<?php

namespace App\Http\Controllers\Api;

use App\Http\Controllers\Controller;
use App\Http\Requests\StoreClassSessionRequest;
use App\Http\Requests\UpdateClassSessionRequest;
use App\Http\Resources\ClassSessionResource;
use App\Services\ScheduleOverlap;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\AnonymousResourceCollection;

class ClassSessionController extends Controller
{
    public function __construct(private readonly ScheduleOverlap $overlap) {}

    public function index(Request $request): AnonymousResourceCollection
    {
        $sessions = $request->user()->classSessions()
            ->orderBy('day_of_week')
            ->orderBy('start_time')
            ->get();

        return ClassSessionResource::collection($sessions);
    }

    public function store(StoreClassSessionRequest $request): JsonResponse
    {
        $data = $request->validated();
        $data = $this->withEndTime($data);

        if ($data === null) {
            return $this->invalidEndTime();
        }

        $session = $request->user()->classSessions()->create($data);

        return (new ClassSessionResource($session))
            ->additional(['warnings' => $this->overlap->warningsFor($session)])
            ->response()
            ->setStatusCode(201);
    }

    public function update(UpdateClassSessionRequest $request, int $id): JsonResponse
    {
        $session = $request->user()->classSessions()->findOrFail($id);
        $data = $request->validated();

        $merged = array_merge([
            'start_time' => $session->start_time,
            'end_time' => $session->end_time,
            'sks' => $session->sks,
        ], $data);

        if (array_key_exists('sks', $data) && ! array_key_exists('end_time', $data)) {
            $merged['sks'] = $data['sks'];
            $merged['end_time'] = null;
        } elseif (array_key_exists('start_time', $data) && ! array_key_exists('end_time', $data) && $session->sks) {
            $merged['end_time'] = null;
        }

        $normalized = $this->withEndTime($merged);
        if ($normalized === null) {
            return $this->invalidEndTime();
        }

        $session->update($normalized);

        return (new ClassSessionResource($session))
            ->additional(['warnings' => $this->overlap->warningsFor($session)])
            ->response();
    }

    public function destroy(Request $request, int $id): JsonResponse
    {
        $request->user()->classSessions()->findOrFail($id)->delete();

        return response()->json(null, 204);
    }

    /**
     * Fill end_time from sks when missing and verify end > start.
     *
     * @param  array<string, mixed>  $data
     * @return array<string, mixed>|null
     */
    private function withEndTime(array $data): ?array
    {
        $start = (string) $data['start_time'];

        if (empty($data['end_time'])) {
            if (empty($data['sks'])) {
                return null;
            }

            $startAt = new \DateTimeImmutable('1970-01-01 '.$start.':00');
            $endAt = $startAt->modify('+'.((int) $data['sks'] * 50).' minutes');
            if ($endAt->format('Y-m-d') !== '1970-01-01') {
                return null;
            }
            $data['end_time'] = $endAt->format('H:i');
        }

        if (strcmp((string) $data['end_time'], $start) <= 0) {
            return null;
        }

        $data['start_time'] = substr($start, 0, 5).':00';
        $data['end_time'] = substr((string) $data['end_time'], 0, 5).':00';

        return $data;
    }

    private function invalidEndTime(): JsonResponse
    {
        return response()->json([
            'message' => 'Jam selesai harus setelah jam mulai.',
            'errors' => ['end_time' => ['Jam selesai harus setelah jam mulai.']],
        ], 422);
    }
}
