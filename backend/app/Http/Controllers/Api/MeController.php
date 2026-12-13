<?php

namespace App\Http\Controllers\Api;

use App\Http\Controllers\Controller;
use App\Http\Resources\UserResource;
use App\Models\University;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Validation\Rule;

class MeController extends Controller
{
    public function show(Request $request): JsonResponse
    {
        $user = $request->user()->load('profile', 'settings');

        return response()->json(['data' => (new UserResource($user))->resolve()]);
    }

    public function update(Request $request): JsonResponse
    {
        $data = $request->validate([
            'nickname' => ['sometimes', 'required', 'string', 'min:2', 'max:40'],
            'timezone' => ['sometimes', 'required', Rule::in(['Asia/Jakarta', 'Asia/Makassar', 'Asia/Jayapura'])],
            'profile' => ['sometimes', 'array'],
            'profile.university_id' => ['nullable', 'integer', 'exists:universities,id'],
            'profile.university' => ['required_without:profile.university_id', 'nullable', 'string', 'max:180'],
            'profile.faculty' => ['nullable', 'string', 'max:120'],
            'profile.major' => ['nullable', 'string', 'max:120'],
            'profile.semester' => ['nullable', 'integer', 'between:1,14'],
        ]);

        $user = $request->user();
        $user->fill(array_intersect_key($data, array_flip(['nickname', 'timezone'])))->save();

        if (array_key_exists('profile', $data)) {
            $profile = $data['profile'];
            $universityId = $profile['university_id'] ?? null;
            $universityName = $profile['university'] ?? '';

            if ($universityId !== null) {
                $catalogUniversity = University::query()->findOrFail($universityId);
                $universityName = $catalogUniversity->name;
            } elseif (trim((string) $universityName) === '') {
                return response()->json([
                    'message' => 'Universitas wajib diisi.',
                    'errors' => ['profile.university' => ['Universitas wajib diisi.']],
                ], 422);
            }

            $user->profile()->updateOrCreate([], [
                'university_id' => $universityId,
                'university' => trim((string) $universityName),
                'faculty' => $profile['faculty'] ?? null,
                'major' => $profile['major'] ?? null,
                'semester' => $profile['semester'] ?? null,
            ]);
        }

        $user->load('profile', 'settings');

        return response()->json(['data' => (new UserResource($user))->resolve()]);
    }

    public function onboarding(Request $request): JsonResponse
    {
        $data = $request->validate([
            'step' => ['required', Rule::in(['profile', 'address', 'schedule', 'routine', 'commute', 'summary', 'done'])],
        ]);

        $user = $request->user();
        $order = ['profile', 'address', 'schedule', 'routine', 'commute', 'summary', 'done'];
        $current = array_search($user->onboarding_step, $order, true);
        $target = array_search($data['step'], $order, true);

        if ($target > $current + 1) {
            return response()->json([
                'message' => 'Langkah onboarding tidak boleh dilompati.',
                'errors' => ['step' => ['Selesaikan langkah sebelumnya dulu.']],
            ], 422);
        }

        if ($data['step'] === 'done' && ! $user->classSessions()->exists()) {
            return response()->json([
                'message' => 'Tambahkan minimal satu kelas dulu.',
                'errors' => ['step' => ['Tambahkan minimal satu kelas dulu.']],
            ], 422);
        }

        $user->update(['onboarding_step' => $data['step']]);

        return response()->json(['data' => (new UserResource($user->load('profile', 'settings')))->resolve()]);
    }

    public function updateSettings(Request $request): JsonResponse
    {
        $data = $request->validate([
            'arrive_early_minutes' => ['sometimes', 'integer', 'between:0,60'],
            'traffic_buffer_minutes' => ['sometimes', 'integer', 'between:0,60'],
            'wake_grace_minutes' => ['sometimes', 'integer', 'between:0,30'],
            'wake_alarm_enabled' => ['sometimes', 'boolean'],
            'depart_alarm_enabled' => ['sometimes', 'boolean'],
            'depart_reminder_enabled' => ['sometimes', 'boolean'],
            'route_history_opt_in' => ['sometimes', 'boolean'],
        ]);

        $settings = $request->user()->settings()->firstOrCreate([]);
        $settings->update($data);

        return response()->json(['data' => [
            'arrive_early_minutes' => (int) $settings->arrive_early_minutes,
            'traffic_buffer_minutes' => (int) $settings->traffic_buffer_minutes,
            'wake_grace_minutes' => (int) $settings->wake_grace_minutes,
            'wake_alarm_enabled' => (bool) $settings->wake_alarm_enabled,
            'depart_alarm_enabled' => (bool) $settings->depart_alarm_enabled,
            'depart_reminder_enabled' => (bool) $settings->depart_reminder_enabled,
            'route_history_opt_in' => (bool) $settings->route_history_opt_in,
        ]]);
    }

    public function destroy(Request $request): JsonResponse
    {
        $request->validate([
            'confirm' => ['required', 'in:HAPUS'],
        ], [
            'confirm.in' => 'Ketik HAPUS untuk mengonfirmasi.',
        ]);

        $user = $request->user();
        $user->tokens()->delete();
        $user->delete();

        return response()->json(null, 204);
    }
}
