<?php

namespace App\Http\Controllers\Api;

use App\Http\Controllers\Controller;
use App\Http\Requests\SearchUniversitiesRequest;
use App\Http\Resources\UniversityCampusResource;
use App\Http\Resources\UniversityResource;
use App\Models\University;
use Illuminate\Database\Eloquent\Builder;
use Illuminate\Http\JsonResponse;

class UniversityController extends Controller
{
    public function index(SearchUniversitiesRequest $request): JsonResponse
    {
        $validated = $request->validated();
        $rawQuery = isset($validated['q']) ? trim((string) $validated['q']) : null;
        $province = isset($validated['province']) ? trim((string) $validated['province']) : null;
        $type = isset($validated['type']) ? trim((string) $validated['type']) : null;
        $perPage = (int) ($validated['per_page'] ?? 20);
        $page = (int) ($validated['page'] ?? 1);

        $columns = [
            'id',
            'npsn',
            'name',
            'normalized_name',
            'institution_type',
            'institution_group',
            'province',
            'regency',
            'accreditation_status',
        ];

        $query = University::query();

        if ($province !== null && $province !== '') {
            $query->where('province', $province);
        }

        if ($type !== null && $type !== '') {
            $query->where('institution_type', $type);
        }

        if ($rawQuery !== null && $rawQuery !== '') {
            $normalized = University::normalizeName($rawQuery);
            $prefixPattern = "{$normalized}%";
            $containsPattern = "%{$normalized}%";

            $query->where(function (Builder $sub) use ($rawQuery, $containsPattern): void {
                $sub->where('npsn', '=', $rawQuery)
                    ->orWhere('normalized_name', 'like', $containsPattern)
                    ->orWhereRaw('LOWER(province) LIKE ?', [$containsPattern])
                    ->orWhereRaw('LOWER(regency) LIKE ?', [$containsPattern]);
            });

            $query->orderByRaw(
                'CASE
                    WHEN npsn = ? THEN 1
                    WHEN normalized_name = ? THEN 2
                    WHEN normalized_name LIKE ? THEN 3
                    WHEN normalized_name LIKE ? THEN 4
                    ELSE 5
                END ASC',
                [$rawQuery, $normalized, $prefixPattern, $containsPattern],
            );
        }

        $query->orderBy('name')->orderBy('id');

        $paginator = $query->paginate($perPage, $columns, 'page', $page);

        return response()->json([
            'data' => UniversityResource::collection($paginator->items())->resolve(),
            'meta' => [
                'current_page' => $paginator->currentPage(),
                'per_page' => $paginator->perPage(),
                'total' => $paginator->total(),
                'last_page' => $paginator->lastPage(),
            ],
        ]);
    }

    public function show(University $university): JsonResponse
    {
        $university->load(['campuses' => fn ($query) => $query->orderByDesc('is_primary')->orderBy('name')->orderBy('id')]);

        return response()->json([
            'data' => (new UniversityResource($university))->resolve(),
        ]);
    }

    public function campuses(University $university): JsonResponse
    {
        $campuses = $university->campuses()
            ->orderByDesc('is_primary')
            ->orderBy('name')
            ->orderBy('id')
            ->get();

        return response()->json([
            'data' => UniversityCampusResource::collection($campuses)->resolve(),
        ]);
    }
}
