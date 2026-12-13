<?php

namespace App\Http\Controllers\Api;

use App\Http\Controllers\Controller;
use App\Http\Resources\PlaceResource;
use App\Models\UniversityCampus;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Validation\Rule;

class PlaceController extends Controller
{
    private const COORDINATE_SOURCES = [
        'manual_pin',
        'photon',
        'gps',
        'catalog_campus',
        'osm',
        'manual',
    ];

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
            'lat' => ['nullable', 'numeric', 'between:-90,90', 'required_with:lng'],
            'lng' => ['nullable', 'numeric', 'between:-180,180', 'required_with:lat'],
            'coordinate_source' => ['nullable', 'string', Rule::in(self::COORDINATE_SOURCES)],
            'university_id' => ['nullable', 'integer', 'exists:universities,id'],
            'university_campus_id' => ['nullable', 'integer', 'exists:university_campuses,id'],
        ], [
            'lat.required_with' => 'Latitude dan longitude harus diisi bersamaan.',
            'lng.required_with' => 'Latitude dan longitude harus diisi bersamaan.',
            'lat.between' => 'Latitude harus antara -90 sampai 90.',
            'lng.between' => 'Longitude harus antara -180 sampai 180.',
        ]);

        $lat = array_key_exists('lat', $data) && $data['lat'] !== null ? (float) $data['lat'] : null;
        $lng = array_key_exists('lng', $data) && $data['lng'] !== null ? (float) $data['lng'] : null;
        $coordinateSource = ($lat !== null && $lng !== null) ? ($data['coordinate_source'] ?? null) : null;
        $universityId = $data['university_id'] ?? null;
        $universityCampusId = $data['university_campus_id'] ?? null;

        if ($kind === 'home' && ($universityId !== null || $universityCampusId !== null)) {
            return response()->json([
                'message' => 'Referensi universitas hanya berlaku untuk lokasi kampus.',
                'errors' => ['university_campus_id' => ['Referensi universitas hanya berlaku untuk lokasi kampus.']],
            ], 422);
        }

        if ($universityCampusId !== null) {
            $campus = UniversityCampus::query()->findOrFail($universityCampusId);
            if ($universityId !== null && (int) $campus->university_id !== (int) $universityId) {
                return response()->json([
                    'message' => 'Kampus tidak cocok dengan universitas yang dipilih.',
                    'errors' => ['university_campus_id' => ['Kampus tidak cocok dengan universitas yang dipilih.']],
                ], 422);
            }
            $universityId = $campus->university_id;
        }

        $attributes = [
            'label' => $data['label'],
            'address' => $data['address'],
            'building' => $data['building'] ?? null,
        ];

        if ($request->hasAny(['lat', 'lng', 'coordinate_source'])) {
            $attributes['lat'] = $lat;
            $attributes['lng'] = $lng;
            $attributes['coordinate_source'] = $coordinateSource;
        }

        if ($kind === 'campus' && $request->hasAny(['university_id', 'university_campus_id'])) {
            $attributes['university_id'] = $universityId;
            $attributes['university_campus_id'] = $universityCampusId;
        }

        $place = $request->user()->places()->updateOrCreate(
            ['kind' => $kind],
            $attributes,
        );

        return response()->json(['data' => (new PlaceResource($place))->resolve()]);
    }
}
