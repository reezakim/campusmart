<?php

namespace App\Http\Controllers\Api;

use App\Http\Controllers\Controller;
use App\Http\Resources\TrialResource;
use App\Models\DurationTrial;
use Carbon\Carbon;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;
use Illuminate\Validation\Rule;
use Throwable;

class TrialController extends Controller
{
    public function index(Request $request): JsonResponse
    {
        $data = $request->validate([
            'subject_type' => ['nullable', Rule::in(['activity', 'commute'])],
            'subject_key' => ['nullable', 'string', 'max:32'],
            'limit' => ['nullable', 'integer', 'between:1,100'],
        ]);

        $query = $request->user()->trials()->orderByDesc('ended_at');
        if (isset($data['subject_type'])) {
            $query->where('subject_type', $data['subject_type']);
        }
        if (isset($data['subject_key'])) {
            $query->where('subject_key', $data['subject_key']);
        }

        $items = $query->limit($data['limit'] ?? 20)->get();

        return response()->json(['data' => TrialResource::collection($items)->resolve()]);
    }

    public function batch(Request $request): JsonResponse
    {
        $payload = $request->validate([
            'trials' => ['required', 'array', 'min:1', 'max:50'],
            'trials.*.client_uuid' => ['required', 'uuid'],
            'trials.*.subject_type' => ['required', Rule::in(['activity', 'commute'])],
            'trials.*.subject_key' => ['required', 'string', 'max:32'],
            'trials.*.started_at' => ['required', 'date'],
            'trials.*.ended_at' => ['required', 'date'],
            'trials.*.status' => ['nullable', Rule::in(['kept', 'discarded'])],
        ]);

        $user = $request->user();
        $saved = [];
        $duplicates = [];
        $rejected = [];

        DB::transaction(function () use ($payload, $user, &$saved, &$duplicates, &$rejected) {
            foreach ($payload['trials'] as $item) {
                $uuid = $item['client_uuid'];

                $existing = DurationTrial::where('client_uuid', $uuid)->first();
                if ($existing) {
                    if ((int) $existing->user_id === (int) $user->id) {
                        $duplicates[] = $uuid;
                    } else {
                        $rejected[] = ['client_uuid' => $uuid, 'message' => 'Uji ini bukan milikmu.'];
                    }

                    continue;
                }

                try {
                    $started = Carbon::parse($item['started_at'])->utc();
                    $ended = Carbon::parse($item['ended_at'])->utc();
                } catch (Throwable) {
                    $rejected[] = ['client_uuid' => $uuid, 'message' => 'Waktu tidak valid.'];

                    continue;
                }

                if ($ended->lessThanOrEqualTo($started)) {
                    $rejected[] = ['client_uuid' => $uuid, 'message' => 'Waktu selesai harus setelah waktu mulai.'];

                    continue;
                }

                if (! $this->subjectOwned($user, $item['subject_type'], $item['subject_key'])) {
                    $rejected[] = ['client_uuid' => $uuid, 'message' => 'Subjek uji tidak ditemukan.'];

                    continue;
                }

                $seconds = (int) $started->diffInSeconds($ended);
                $status = $item['status'] ?? 'kept';
                if ($seconds < 60 || $seconds > 3 * 3600) {
                    $status = 'discarded';
                }

                $user->trials()->create([
                    'client_uuid' => $uuid,
                    'subject_type' => $item['subject_type'],
                    'subject_key' => $item['subject_key'],
                    'started_at' => $started->toDateTimeString(),
                    'ended_at' => $ended->toDateTimeString(),
                    'duration_seconds' => $seconds,
                    'status' => $status,
                ]);

                $saved[] = $uuid;
            }
        });

        return response()->json(['data' => compact('saved', 'duplicates', 'rejected')]);
    }

    public function update(Request $request, string $clientUuid): JsonResponse
    {
        $trial = $request->user()->trials()->where('client_uuid', $clientUuid)->firstOrFail();

        $data = $request->validate([
            'status' => ['required', Rule::in(['kept', 'discarded'])],
        ]);

        $trial->update(['status' => $data['status']]);

        return response()->json(['data' => (new TrialResource($trial))->resolve()]);
    }

    public function destroy(Request $request, string $clientUuid): JsonResponse
    {
        $request->user()->trials()->where('client_uuid', $clientUuid)->firstOrFail()->delete();

        return response()->json(null, 204);
    }

    private function subjectOwned($user, string $type, string $key): bool
    {
        return match ($type) {
            'activity' => $user->routineActivities()->where('key', $key)->exists(),
            'commute' => $user->commuteOptions()->where('transport', $key)->exists(),
            default => false,
        };
    }
}
