<?php

namespace App\Http\Controllers\Api;

use App\Http\Controllers\Controller;
use App\Services\Routing\RoutePlanningService;
use App\Services\Routing\RoutingException;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Validation\Rule;

class RouteController extends Controller
{
    public function plan(Request $request, RoutePlanningService $planner): JsonResponse
    {
        $data = $request->validate([
            'origin' => ['required', 'array'],
            'origin.lat' => ['required', 'numeric', 'between:-90,90'],
            'origin.lng' => ['required', 'numeric', 'between:-180,180'],
            'destination' => ['required', 'array'],
            'destination.lat' => ['required', 'numeric', 'between:-90,90'],
            'destination.lng' => ['required', 'numeric', 'between:-180,180'],
            'transport_mode' => ['required', 'string', Rule::in(['motorcycle', 'car', 'bicycle', 'walking'])],
            'depart_at' => ['nullable', 'date'],
            'alternatives' => ['nullable', 'integer', 'between:0,2'],
        ], [
            'transport_mode.in' => 'Moda perjalanan harus motorcycle, car, bicycle, atau walking.',
            'alternatives.between' => 'Jumlah rute alternatif harus antara 0 sampai 2.',
        ]);

        try {
            $result = $planner->planForUser(
                user: $request->user(),
                originLat: (float) $data['origin']['lat'],
                originLng: (float) $data['origin']['lng'],
                destLat: (float) $data['destination']['lat'],
                destLng: (float) $data['destination']['lng'],
                transportMode: (string) $data['transport_mode'],
                departAtInput: isset($data['depart_at']) ? (string) $data['depart_at'] : null,
                alternatives: (int) ($data['alternatives'] ?? 2),
            );
        } catch (RoutingException $e) {
            return response()->json([
                'message' => $e->getMessage(),
                'error_code' => $e->errorCode,
            ], $e->httpStatus);
        }

        return response()->json(['data' => $result]);
    }
}
