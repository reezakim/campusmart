# CampusMart V2 — Route & Navigation Execution Backlog

- Status: Implementation backlog
- Depends on: existing V2 map/location implementation and university integration
- Execution style: complete all tasks in order in one coordinated agent run; do not stop after each item to ask for permission

This backlog extends `docs/V2_EXECUTION_BACKLOG.md`. The old backlog says one task per agent run because its original scope explicitly excluded routing. This addendum supersedes that execution limitation for the route/navigation work only. Preserve all previous completed tasks and user changes.

## Phase 0 — Audit, guardrails, and baseline

- Read root `AGENTS.md`, project skills, `docs/ARCHITECTURE.md`, `docs/API.md`, `docs/DECISIONS.md`, `docs/PROGRESS.md`, `docs/V2_LOCATION_AND_UNIVERSITY_SPEC.md`, `docs/V2_PROVIDER_DECISION.md`, and the route documents in this pack.
- Inspect `git status`, branch, latest commits, uncommitted files, existing Android location components, backend place/trial/commute models, Docker Compose, Room schema/version, and server deployment resources.
- Do not overwrite, reset, clean, or discard user changes.
- Record baseline tests and Android build before modifying code.
- Confirm current map dependencies are already present; do not duplicate MapLibre or Photon.

## V2-ROUTE-01 — Upgrade precise foreground location

Goal: Fix GPS quality for a route/navigation use case.

Tasks:
- Add fine location permission alongside coarse location.
- Implement just-in-time permission UX: approximate permission remains sufficient for map browsing; precise foreground permission is requested for navigation.
- Replace provider-first `DeviceLocationHelper` behavior with a quality-aware location abstraction.
- Prefer fresh high-accuracy fixes and inspect age/accuracy; do not blindly return network or stale last-known locations.
- Add speed, speed accuracy (where available), bearing, timestamp, and accuracy to a typed location fix.
- Support devices with and without Google Play services.
- Do not request background location permission.

Acceptance:
- Permission denied, approximate-only, precise granted, provider disabled, stale fix, poor accuracy, and no-GPS cases are handled.
- Tests cover fix ranking, age, accuracy, and coordinate bounds.
- No stale fix is displayed as current GPS.

## V2-ROUTE-02 — Provision self-hosted Valhalla

Goal: Make the routing engine available privately and repeatably.

Tasks:
- Verify the current official Valhalla Docker image/build/deployment instructions and pin a specific supported version or digest; do not guess image tags.
- Add a Compose service or a separate deployment manifest/profile for Valhalla.
- Keep the service on a private network; do not expose port 8002 publicly by default.
- Add health check, persistent routing graph volume, configurable PBF path/region, and documented update/rebuild process.
- Start with a development/QA extract covering Bandung and its commonly used surrounding routes. Do not claim nationwide coverage until the graph contains and passes tests for those regions.
- Measure CPU, RAM, disk, tile build time, and route latency before deciding whether it can share the existing VPS.
- Keep PBF and graph files outside Git and outside the Laravel source volume.
- Make Laravel's `VALHALLA_BASE_URL` environment variable configurable.

Acceptance:
- Backend container can reach Valhalla through private service networking.
- Valhalla `/status` or the verified health endpoint reports ready.
- A known Bandung-area test route returns a valid response.
- No public unauthenticated routing endpoint is exposed.
- Deployment and OSM data provenance are documented.

## V2-ROUTE-03 — Laravel routing gateway and normalized DTO

Goal: Expose secure CampusMart-owned route APIs.

Tasks:
- Add a Valhalla HTTP client/service with timeout, retry policy for safe transient failures, response validation, and circuit/unavailable handling.
- Add authenticated `POST /api/routes/plan`.
- Validate coordinate ranges, transport mode, optional departure time/timezone, and alternatives count.
- Map CampusMart modes to the documented Valhalla costings.
- Normalize route summary, geometry, maneuvers, warnings, and provider estimate source into an app-owned response schema.
- Add rate limiting appropriate for route computation.
- Never log precise coordinates, home addresses, complete route geometry, or raw sensitive provider payloads.
- Return safe client errors for no route, unsupported region, timeout, and provider unavailable.

Acceptance:
- Auth and ownership/rate-limit tests pass.
- `motor_scooter`, `auto`, `bicycle`, and `pedestrian` mapping is tested.
- Malformed and unavailable Valhalla responses are handled.
- Tests use mocked HTTP; CI tests do not depend on a running live router.

## V2-ROUTE-04 — Route planning UI and alternatives

Goal: Add a dedicated Route menu while reusing the existing MapLibre surface.

Tasks:
- Add a `Rute` entry point in the existing navigation/home architecture.
- Default origin to user's saved home and destination to saved campus, if coordinates exist.
- Let user swap/edit origin and destination.
- Add transport-mode selection and departure-time choice.
- Render route geometry as a MapLibre line layer; do not draw the route as a straight line between endpoints.
- Draw origin/destination markers and alternative route geometries.
- Show distance, duration, arrival time, planned average speed, estimate source, and warnings.
- Support zero, one, or multiple returned routes.
- Provide clear empty/error states for missing coordinates and unsupported map coverage.

Acceptance:
- A user can plan a trip end-to-end from saved places.
- Selecting an alternative updates the highlighted route and summary.
- Route GeoJSON/polyline is decoded accurately and aligned with the map.
- Attribution remains visible.
- Manual address and pin editing still work if Photon or map tiles fail.

## V2-ROUTE-05 — Turn-by-turn navigation session

Goal: Let a user follow the selected route.

Tasks:
- Add explicit Start Navigation and End Navigation controls.
- Add a location foreground service with correct location service type and required foreground service permissions for the app target SDK.
- Start high-accuracy location updates only after the user explicitly starts navigation.
- Show active route, current location, next maneuver, maneuver distance, remaining distance/time, ETA, GPS state, and reliable current GPS speed when available.
- Track progress along the route using maneuver shape indexes or map matching where necessary.
- Implement quality-aware off-route detection with configurable threshold and multiple-fix hysteresis.
- Coalesce/cancel reroute requests and ignore stale responses.
- Stop service and location updates when navigation ends.
- Add lifecycle and permission revocation handling.
- Voice/TTS guidance is optional and must verify Indonesian voice availability; it must not block the visual turn-by-turn release.

Acceptance:
- Navigation works while app is foreground and backgrounded with the foreground notification visible.
- No background location permission is requested.
- GPS jitter does not repeatedly trigger rerouting.
- Ending navigation always stops updates and notification.
- Tests cover state transitions and off-route logic.

## V2-ROUTE-06 — Route trip history and personal ETA

Goal: Improve ETA using real completed journeys without pretending it is live traffic.

Tasks:
- Add a dedicated route trip model/table; do not overload generic `duration_trials`.
- Request explicit opt-in for saving trip observations for personal ETA learning.
- Store minimal trip summary (mode, start/end timestamps, route fingerprint, distance, planned duration, actual duration, status, optional saved-place references).
- Do not store raw GPS breadcrumbs by default.
- Derive weekday/time-of-day buckets and calculate median/P80 only with a minimum sample threshold.
- Start with a threshold of at least 5 matching observations; make threshold configurable and document it.
- Fall back to baseline route estimate when data is insufficient.
- Add history view and delete controls.

Acceptance:
- Non-consenting users can navigate without trip data being saved for learning.
- Only valid completed trips contribute.
- Tests verify median/P80 and insufficient-sample fallback.
- Deletion removes trip records and associated derived personal estimates.

## V2-ROUTE-07 — Integrate route estimate into class departure planning

Goal: Make the new route calculation useful to the existing wake/depart alarm system.

Tasks:
- Add route-based estimate source without removing manual/trial estimator modes.
- Prefer a fresh estimate for the selected home/campus pair and matching transport mode.
- Keep a freshness TTL and fallback to `Estimator` when absent, stale, route service unavailable, place coordinates missing, or route coverage unsupported.
- Preserve the user's configurable traffic buffer; avoid double-counting any route buffer.
- Make estimate source visible in schedule/home summary.
- Reschedule alarms only when the effective commute estimate changes.

Acceptance:
- Existing manual/trial plans remain identical for users without valid route estimates.
- Route-derived commute time updates departure/wake time as intended.
- Alarm regression tests pass.

## V2-ROUTE-08 — QA, performance, deployment, and docs

Goal: Ensure production-safe integrated behavior.

Tasks:
- Test known Bandung/West Java origin-destination pairs for motorcycle/car/walking/bicycle.
- Manually compare routes with local road knowledge and report data gaps to OSM rather than silently hacking route output.
- Benchmark route request latency and router memory/CPU under expected development load.
- Validate OSM attribution and OpenFreeMap terms.
- Test no internet, Photon down, Valhalla down, map tiles down, no coordinates, no permission, approximate-only, poor GPS, and GPS lost while navigating.
- Update existing `docs/ARCHITECTURE.md`, `docs/API.md`, `docs/DECISIONS.md`, `docs/DEPLOY.md`, `docs/PRD.md`, `docs/PROGRESS.md`, and `docs/SPRINT_PLAN.md`; do not create duplicate general architecture docs.
- Update privacy/data retention documentation.
- Keep route server operations separate from Laravel if host resources are insufficient.

Acceptance:
- Backend PHPUnit suite and Pint pass.
- Android unit tests, assembleDebug, lintDebug, and relevant instrumentation/Room migration tests pass.
- Docker Compose config validates.
- End-to-end test covers Android → Laravel → Valhalla → Android route preview.
- Navigation session lifecycle and route history are tested.
- No existing university, onboarding, alarm, routine, schedule, or location-picker regressions.

## Required execution behavior

Execute all phases in dependency order in one coordinated run. Do not stop after every V2-ROUTE item to ask for approval. If a deployment credential, insufficient server resource, unavailable OSM extract, or other external dependency blocks live deployment, complete all code and local tests that can be completed, document the exact blocker, and continue other independent tasks.

Do not claim production routing is operational until the self-hosted Valhalla instance is deployed, healthy, covered for the target region, and verified from the Android app.
