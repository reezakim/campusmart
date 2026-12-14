# CampusMart V2 — Execution Backlog (One Task Per Agent Run)

Use this backlog with `AGENTS.md`. Execute one task, complete its acceptance criteria, run the listed checks, update progress, commit if the repository is under Git, then stop.

## Phase 0 — Guardrails

Before any implementation:
- Read the existing root `AGENTS.md` and related skill files.
- Check the current branch, `git status`, and uncommitted user changes. Never overwrite or discard user changes.
- Read `docs/V2_LOCATION_AND_UNIVERSITY_SPEC.md` and `docs/V2_DATA_SOURCES.md`.
- Keep v1 alarm, schedule, routine, and commute calculations unchanged.

## V2-UNI-01 — Audit and prepare official university catalog

**Goal:** Build the national institution data foundation and a reliable repeatable import path.

**Scope:**
- Inspect the real XLSX headers and source metadata.
- Add `universities` and (if needed by the first verified campus records) `university_campuses` migrations/models.
- Add an idempotent import command with `--dry-run`.
- Preserve source codes as strings and preserve provenance.
- No fake institution or campus rows.

**Acceptance criteria:**
- Migration works on MariaDB and SQLite in-memory tests.
- Dry-run changes no database rows.
- Re-running the same dataset does not duplicate institutions.
- Duplicate/conflicting/missing source codes are reported for review.
- Missing rows in a later dataset are not hard-deleted.
- Feature tests cover valid import, dry-run, duplicate, update, invalid row/file.
- `php artisan test` and `./vendor/bin/pint --test` pass.

**Suggested commit:** `feat(catalog): V2-UNI-01 import official university directory`

## V2-UNI-02 — University search API

**Goal:** Search the local university catalog without external geocoding.

**Endpoints:**
```http
GET /api/universities?q={query}&limit=20
GET /api/universities/{university}/campuses
```

**Acceptance criteria:**
- Search requires `q` length >= 2 after trim.
- Limit is clamped to a safe maximum (20–30).
- Prefix matches rank before substring matches.
- Empty query never returns the entire catalog.
- Response includes only picker fields.
- API requires Sanctum auth, follows existing rate limits, and has Feature tests for auth, empty query, valid search, pagination/limit, invalid query, and campus ownership/relationship.

**Suggested commit:** `feat(api): V2-UNI-02 add university search endpoints`

## V2-UNI-03 — Link profile to catalog and Android search picker

**Goal:** Replace free-text university entry with catalog selection while preserving old profiles.

**Scope:**
- Add nullable `profiles.university_id` FK.
- Keep `profiles.university` text snapshot for backward compatibility.
- Extend `PATCH /api/me` validation and resource.
- Add Android DTO/API/repository/ViewModel/Compose picker states.
- Add manual fallback for a missing institution.
- Store selected internal university ID and canonical name.

**Acceptance criteria:**
- Old profiles with only text still load and display correctly.
- Selecting a catalog result sends the ID; backend derives canonical display name.
- Manual fallback still works.
- Search supports loading, no result, error, and selected states.
- Query cancellation/debounce prevents request spam.
- Tests cover backend FK validation and Android mapping/state logic.
- Backend tests, Android unit tests, build, and lint pass.

**Suggested commit:** `feat(onboarding): V2-UNI-03 select university from catalog`

## V2-MAP-01 — Add MapLibre and OpenFreeMap map surface

**Goal:** Display a map in Android without Google Maps SDK or a Google billing account.

**Scope:**
- Add MapLibre Native Android using the version verified as stable at implementation time.
- Centralize the map style URL in build/config or one provider configuration class.
- Default style URL: `https://tiles.openfreemap.org/styles/liberty`.
- Embed the native MapView safely in Jetpack Compose (e.g. AndroidView) and respect lifecycle.
- Show required attribution and clear loading/error states.

**Acceptance criteria:**
- No Google Maps / Places dependencies or API keys added.
- Map loads on emulator or physical device with internet.
- Map does not crash when Compose recomposes or screen is recreated.
- Map failure has a usable manual fallback.
- Map style URL is not duplicated throughout the codebase.
- `./gradlew testDebugUnitTest`, `assembleDebug`, and `lintDebug` pass.

**Suggested commit:** `feat(map): V2-MAP-01 add MapLibre map surface`

## V2-MAP-02 — Persist home/campus pin coordinates end-to-end

**Goal:** Enable a draggable/tappable map pin and persist coordinates through API and Room.

**Scope:**
- Extend existing backend place validation and resource for paired nullable `lat`/`lng`.
- Keep existing `places` table; columns already exist in the supplied snapshot.
- Add a Room migration from the current schema; do not destructively recreate the DB.
- Extend PlaceDto/PlaceRequest/PlaceEntity/mappers/repository.
- Build reusable location picker for onboarding and settings.
- Support manual pin placement without location permission.
- Add `Use current location` only with just-in-time foreground location permission.

**Acceptance criteria:**
- Old records with null coordinates continue to work.
- Lat/lng both null or both valid; partial pairs are rejected.
- Invalid ranges are rejected server-side.
- Coordinates save, reload from API/bootstrap, and persist in Room.
- The picker returns the exact marker coordinate the user selected.
- No background location permission, tracking, or geofence.
- Tests cover validation, resource, mapper, and Room migration as feasible.
- Backend tests/Pint and Android unit/build/lint pass.

**Suggested commit:** `feat(location): V2-MAP-02 persist selected place coordinates`

## V2-GEO-01 — Add optional Photon geocoding adapter

**Goal:** Let a user explicitly search for an address and convert a result into a pin/address.

**Scope:**
- Create a provider interface, keep HTTP client isolated from ViewModel/UI.
- Add Photon public adapter using documented API response format.
- Search only on explicit user action or user-approved debounced suggestions.
- Add conservative throttling, caching, cancellation, timeouts, and fallback.
- Do not store query text in logs.
- Show provider notice before sending address search query if the product design exposes home-address search.

**Acceptance criteria:**
- Photon failure does not block manual address or map pin.
- Duplicate queries are cached and not repeatedly requested.
- Public Nominatim autocomplete is not used.
- Unit tests use mock HTTP responses; no live API call in test suite.
- No API key or paid dependency required.
- Android unit tests/build/lint pass.

**Suggested commit:** `feat(geocoding): V2-GEO-01 add optional Photon address search`

## V2-QA-01 — Integration QA and documentation

**Goal:** Verify the complete flow without expanding scope.

**Acceptance criteria:**
- New user can search/select university or use manual fallback.
- User can save home and campus address text and coordinates.
- Existing user with null coordinates still opens Settings and can edit locations.
- Catalog search works when Photon is down.
- Manual pin works when Photon is down.
- Map failure leaves manual address entry available.
- No regressions in schedule, morning plan, or alarms.
- Update API docs, architecture decisions, privacy documentation, and progress.

**Suggested commit:** `test(location): V2-QA-01 verify university and location flow`

## Suggested execution order

`V2-UNI-01` → `V2-UNI-02` → `V2-UNI-03` → `V2-MAP-01` → `V2-MAP-02` → `V2-GEO-01` → `V2-QA-01`.

Do not execute all tasks in one Antigravity run. The current first task is `V2-UNI-01`.
