# CampusMart V2 — Location & University Catalog Specification

- Status: Proposed implementation specification
- Prepared: 13 December 2026
- Scope: university search, campus catalog, user address coordinates, map picker, optional address geocoding
- Out of scope: route calculation, live traffic, navigation, geofencing, background location tracking

## 1. Product outcome

A student should be able to:

1. Search and select their university from a maintained CampusMart catalog instead of typing its name manually.
2. Select a physical campus location when a verified campus record exists.
3. Add a home address by entering text and choosing a point on a map, or by using the device's current location after granting permission.
4. Edit both saved places later from Settings.
5. Continue using CampusMart when a third-party geocoding service is unavailable. Manual address and map-pin selection must remain usable.

The feature must not change the existing morning-time calculation. Coordinates are location metadata only in this phase.

## 2. Current implementation findings

These findings came from the supplied `campusmart-source.zip` snapshot, checked on 13 December 2026. Re-check the current working tree before implementation.

### Backend

- Existing table: `places` with `user_id`, `kind` (`home`/`campus`), `label`, `address`, `building`, `lat`, `lng`.
- `PlaceController::update()` currently validates only label/address/building.
- `PlaceResource` currently omits `lat` and `lng`.
- `Place` model already lists `lat` and `lng` in `$fillable`.
- Existing profile stores `university` as a string in `profiles.university`.
- Existing authenticated API routes include `GET /api/places` and `PUT /api/places/{kind}`.

### Android

- Onboarding step `profile` has a free-text university field.
- Onboarding step `address` has free-text home/campus address fields.
- `PlaceDto`, `PlaceRequest`, `PlaceEntity`, mapper, and repository currently do not transport coordinates.
- Room is currently database version 1 and uses `fallbackToDestructiveMigration()`. Do not let a schema change wipe a real user's local data; add a non-destructive migration for new nullable coordinate fields and reconsider destructive fallback only with a documented reason.
- Android dependency versions are managed in `android/gradle/libs.versions.toml`.

## 3. Provider decision: zero Google billing

### Map rendering

Use MapLibre Native Android. MapLibre is the map renderer; it does not provide the underlying map tiles or address search.

Use OpenFreeMap public tiles as the initial no-API-key tile provider:

```text
https://tiles.openfreemap.org/styles/liberty
```

The public OpenFreeMap service currently states that it is free to use with no map-view/request limit and no API key. Its Terms of Service state that it is provided as-is, without warranties or SLA. Keep the style URL in one configuration point so it can be changed without rewriting the map UI.

Required attribution must be visible and must not be covered by UI controls. Confirm the attribution rendered by MapLibre for the selected style; if it is not sufficient, show the provider's required attribution explicitly:

```text
© OpenFreeMap © OpenMapTiles Data from OpenStreetMap
```

Do not use `tile.openstreetmap.org` as a high-volume application tile backend. Its public tile server is community funded, best-effort, has no SLA, and disallows bulk prefetching. OpenStreetMap data is open; the Foundation's tile infrastructure is not an unlimited free production CDN.

### Geocoding

Use a small `GeocodingProvider` abstraction. Initial optional implementation: Photon public demo API:

```text
https://photon.komoot.io/api/?q={query}&limit=8&lang=en
```

Confirm response shape against the current Photon documentation before coding. Use the provider for an explicit address search or reverse-geocode action only.

Rules:
- Do not send each keystroke to Photon. Search only after an explicit submit or a debounced query after user consent.
- Minimum query length 3 characters; debounce at least 700–900 ms if live suggestions are implemented.
- Apply a conservative application-wide request throttle (start at no more than 1 request/second), cache successful results, and avoid duplicate in-flight requests.
- Do not log query strings, home addresses, exact coordinates, or response payloads containing a user's home.
- Explain in UI that address search is provided by an external open map search service if the user explicitly starts geocoding.
- If Photon is unavailable, keep manual address entry and manual map-pin placement working.
- Photon public demo is fair-use and no-SLA. Add an adapter/config seam so a self-hosted Photon or another provider can replace it later.

Do **not** implement public Nominatim autocomplete. Nominatim's public service policy expressly forbids autocomplete, restricts usage, and asks clients to be able to switch providers.

### Routing is separate

MapLibre + OpenFreeMap + Photon do not calculate routes. No OSRM/Valhalla/GraphHopper or live traffic work is included in this scope. Keep the current manually entered commute minutes and Trial mode unchanged.

## 4. University catalog architecture

The university search must query CampusMart's own MariaDB catalog. It must not call Google Places or Photon for official university names.

Use two separate entities:

- `universities`: institution identity and source metadata.
- `university_campuses`: verified physical campus locations for that institution.

Do not treat a province/regency value from a national institution dataset as the exact location of a campus. A row in `universities` does not automatically create a `university_campuses` row.

Suggested `universities` columns (adjust to the actual inspected XLSX schema and the repository conventions):

| Column | Purpose |
|---|---|
| `id` | Internal primary key |
| `source_system` | e.g. `pddikti` / `kemdiktisaintek` |
| `source_code` | Official source institution code as string |
| `npsn` | NPSN as string, nullable if not present |
| `name` | Official display name |
| `normalized_name` | Lowercase/normalized name used for matching/search |
| `province` | Province from source, nullable |
| `regency` | Kabupaten/kota from source, nullable |
| `accreditation_status` | Nullable; only populate from a source that actually contains it |
| `source_dataset` | Dataset title / version |
| `source_academic_year` | Academic year described by source, nullable |
| `source_published_at` | Source publication date, nullable |
| `source_url` | Source dataset URL |
| `last_imported_at` | Import timestamp |
| `source_metadata` | Optional JSON for useful source fields not promoted to columns |

Use an appropriate unique key based on the actual source identifier (for example `source_system + source_code`). Do not assume names are unique. Keep all official codes as strings to preserve leading zeroes. If the workbook contains several code systems, store them distinctly rather than silently treating one code as another.

Suggested `university_campuses` columns:

| Column | Purpose |
|---|---|
| `id` | Internal primary key |
| `university_id` | Foreign key to `universities` |
| `name` | Verified campus/branch display name |
| `address` | Physical address, nullable until verified |
| `province`, `regency` | Physical campus administrative area |
| `lat`, `lng` | Nullable verified point coordinates |
| `coordinate_source` | `manual`, `photon`, `osm`, or another explicit source |
| `external_reference` | Optional OSM/provider reference |
| `is_primary` | Whether this is the institution's primary campus |
| `verified_at` | Last human verification time, nullable |

Do not bulk fabricate campus branch data or coordinate points. Populate this table only from a source that actually lists physical locations or from manually verified records.

## 5. Profile compatibility

Current `profiles.university` is a text field and existing users may already have values there.

Recommended migration strategy:

1. Add nullable `profiles.university_id` foreign key to `universities`.
2. Keep `profiles.university` as a compatibility/display snapshot for old clients and older profile rows.
3. When a user selects a catalog result, save both `university_id` and the canonical `universities.name` into `profiles.university`.
4. Do not auto-link old profile strings using fuzzy matching. Exact normalized matches may be reported as migration candidates, but should only be linked when unambiguous.
5. Keep a manual fallback such as “Universitas saya tidak ada di daftar”. This preserves access for institutions not yet in the snapshot.
6. Selecting a university must not silently select an unverified campus point. If no campus location exists, ask the user to add the campus point manually.

## 6. User `places` coordinates

Keep the existing `places` table for the user's home/campus endpoints. Extend the current path end-to-end:

1. Backend validation accepts nullable `lat` and `lng` with valid geographic ranges.
2. Require both coordinates together or neither; reject one-sided coordinates.
3. `PlaceResource` returns numeric `lat` and `lng` (or null).
4. `PlaceRequest` and `PlaceDto` transport both fields.
5. `PlaceEntity` stores nullable `Double` values.
6. Room schema migration adds nullable coordinate columns without wiping the local database.
7. Mappers and repository save/refresh paths preserve coordinates.
8. If campus place references a catalog campus, use `university_campus_id` nullable FK or another explicit stable link. Avoid copying an unverified string and pretending it is a catalog record.

The profile's selected university and the user's current campus destination are related but not identical: a student can belong to a university while attending a different campus site.

## 7. API contract proposal

Keep catalog APIs under the existing Sanctum-authenticated API group because current onboarding requires login.

```http
GET /api/universities?q=uin&limit=20
GET /api/universities/{university}/campuses
```

Search behavior:
- `q` required, 2–100 characters after trim.
- `limit` defaults to 20 and is clamped to a safe maximum (20 or 30).
- Search `normalized_name` and useful official aliases only if aliases are backed by data.
- Prefix matches should rank before contains matches; no external network request is needed.
- Return only fields needed by the picker: `id`, `name`, `province`, `regency`, `npsn`, and optional accreditation label.
- Empty query must not return the entire national list.
- Validate that a requested campus belongs to the selected university.

Extend `PATCH /api/me` to accept a selected `university_id` while preserving the old `profile.university` string fallback. Server must derive canonical name from the selected university record rather than trusting a different client-supplied display string.

Extend `PUT /api/places/{kind}` to accept `lat`, `lng`, and optional campus catalog reference only if the selected `kind` and ownership/relationship are valid.

Every new authenticated query must be scoped to the authenticated user where the data is user-owned. National catalogue rows are shared read-only data.

## 8. Android UX flow

### Profile step

- Replace the free-text university field with a searchable autocomplete backed by `GET /api/universities`.
- Show loading, empty, error, and selected states.
- Add “Universitas saya tidak ada di daftar” fallback to a manual text entry.
- Save the canonical university ID plus display name.
- Do not send queries on every keystroke without debounce/cancellation.

### Address step

- Home: label + address text + `Pilih titik di peta` + optional `Gunakan lokasi saat ini`.
- Campus: if selected university has verified campus locations, display those choices. If no verified location exists, show `Pilih titik kampus di peta` and allow address entry.
- Map picker: a draggable pin or tap-to-place marker; return selected latitude/longitude and an optional resolved address.
- Provide a clear/replace action for an incorrect point.
- Location permission is only required for “Use current location”; manual map pin should work without location permission.
- Do not request background location permission.
- Do not track device location continuously.

### Settings

Reuse the same location picker for editing home/campus. Avoid implementing a second, separate address workflow.

## 9. Privacy and security

- Ask for Android location permission only when the user taps `Gunakan lokasi saat ini`.
- Approximate location is sufficient for initial pin centering; do not request fine location unless a concrete requirement proves it necessary.
- No background location, geofence, or movement history in this scope.
- Avoid logging exact coordinates, addresses, or geocoding query strings.
- Do not place private API secrets in Android source. The chosen initial map tile URL does not require a key.
- Validate latitude `-90..90`, longitude `-180..180`, and paired nullability server-side.
- Validate that `university_campus_id` belongs to the submitted `university_id`.

## 10. Non-goals and guardrails

- Do not rewrite existing `places` as a generic POI catalogue.
- Do not delete or rename the current `home` / `campus` place kinds.
- Do not modify `PlanCalculator`, alarm scheduling, routines, or commute estimates merely because coordinates are now available.
- Do not add paid APIs, API keys, Google Cloud billing, paid map providers, or unnecessary dependencies.
- Do not use public OSM tile servers for bulk downloads or offline prefetch. OpenFreeMap has separate published offline download limits; comply with its current ToS if offline map caching is later added.
- Do not commit the raw dataset unless its terms and repository policy permit it. Store source workbook outside git or follow project data policy.

## 11. Definition of done

- University catalog is populated only from verifiable official data or clearly labeled manually curated records.
- Search works offline from the server database when network to external map/geocoder providers is unavailable (the API itself still requires connection).
- Map picker can display a map without a Google key or billing account.
- A user can save and reload address text + coordinates; old users with null coordinates still work.
- User can manually pin a point if Photon is unavailable.
- No regression to onboarding, schedule, routine, alarms, or current commute-minute calculation.
- Backend tests, Android unit tests, Android build, and lint pass, or blockers are precisely reported.
