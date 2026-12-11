<?php

namespace App\Http\Controllers\Api;

use App\Http\Controllers\Controller;
use App\Http\Resources\CommuteOptionResource;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Validation\Rule;

class CommuteOptionController extends Controller
{
    public const TRANSPORTS = ['motorcycle', 'car', 'ride_hailing', 'bus', 'train', 'walk', 'bicycle'];

    public function index(Request $request): JsonResponse
    {
        $items = $request->user()->commuteOptions()->orderByDesc('is_primary')->get();

        return response()->json(['data' => CommuteOptionResource::collection($items)->resolve()]);
    }

    public function update(Request $request, string $transport): JsonResponse
    {
        abort_unless(in_array($transport, self::TRANSPORTS, true), 404);

        $data = $request->validate([
            'mode' => ['required', Rule::in(['manual', 'trial'])],
            'manual_minutes' => ['required', 'integer', 'between:1,240'],
            'is_primary' => ['required', 'boolean'],
        ]);

        $user = $request->user();

        if ($data['is_primary']) {
            $user->commuteOptions()->where('transport', '!=', $transport)->update(['is_primary' => false]);
        }

        $option = $user->commuteOptions()->updateOrCreate(
            ['transport' => $transport],
            ['mode' => $data['mode'], 'manual_minutes' => $data['manual_minutes'], 'is_primary' => $data['is_primary']],
        );

        if (! $user->commuteOptions()->where('is_primary', true)->exists()) {
            $option->update(['is_primary' => true]);
        }

        return response()->json(['data' => (new CommuteOptionResource($option->refresh()))->resolve()]);
    }

    public function destroy(Request $request, string $transport): JsonResponse
    {
        $option = $request->user()->commuteOptions()->where('transport', $transport)->firstOrFail();

        if ($option->is_primary) {
            return response()->json([
                'message' => 'Pilih moda utama lain dulu sebelum menghapus moda ini.',
                'errors' => ['transport' => ['Pilih moda utama lain dulu.']],
            ], 422);
        }

        $option->delete();

        return response()->json(null, 204);
    }
}
