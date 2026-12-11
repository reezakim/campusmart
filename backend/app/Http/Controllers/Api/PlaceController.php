<?php

namespace App\Http\Controllers\Api;

use App\Http\Controllers\Controller;
use App\Http\Resources\PlaceResource;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

class PlaceController extends Controller
{
    public function index(Request $request): JsonResponse
    {
        return response()->json([
            'data' => PlaceResource::collection($request->user()->places()->orderBy('id')->get())->resolve(),
        ]);
    }

    public function update(Request $request, string $kind): JsonResponse
    {
        abort_unless(in_array($kind, ['home', 'campus'], true), 404);

        $data = $request->validate([
            'label' => ['required', 'string', 'min:1', 'max:40'],
            'address' => ['required', 'string', 'min:5', 'max:255'],
            'building' => ['nullable', 'string', 'max:80'],
        ]);

        $place = $request->user()->places()->updateOrCreate(
            ['kind' => $kind],
            ['label' => $data['label'], 'address' => $data['address'], 'building' => $data['building'] ?? null],
        );

        return response()->json(['data' => (new PlaceResource($place))->resolve()]);
    }
}
