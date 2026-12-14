# CampusMart V2 — Route Planning, Navigation & ETA Specification

- Status: Implementation specification / addendum to the existing V2 location specification
- Prepared: 14 December 2026
- Scope: routing, alternate routes, route preview, turn-by-turn navigation, GPS quality, ETA, commute history, and route-aware departure planning
- Existing map stack: MapLibre Native + OpenFreeMap style + OpenStreetMap-derived data + Photon geocoding
- Routing decision: self-hosted Valhalla, isolated behind Laravel
- Cost objective: no Google Maps Platform, Google Places, or paid routing API dependency

> This document extends `docs/V2_LOCATION_AND_UNIVERSITY_SPEC.md`. It does not replace the existing university catalog, map picker, or geocoding decisions. Read the current repository before implementation; the source snapshot is a baseline, not a substitute for inspecting the current working tree.

## 1. Product outcome

CampusMart should provide a practical route experience for students travelling from home/kos to campus or another saved destination.

A user should be able to:

1. Open a dedicated **Rute** menu.
2. Select an origin and destination from saved places, or choose points on the map.
3. Select a travel mode: motorcycle, car, bicycle, or walking.
4. Preview the route on the existing MapLibre map.
5. Compare the available route alternatives by distance and estimated duration.
6. See the departure estimate, estimated arrival time, and the average planned speed implied by route distance and route duration.
7. Start a navigation session with current device location, route line, next maneuver, distance to maneuver, remaining distance, and ETA.
8. Receive a reroute suggestion when they clearly deviate from the route.
9. Finish a trip and optionally save a privacy-conscious commute observation.
10. Use a route-derived commute estimate in CampusMart's class departure / alarm planning when the estimate is valid; otherwise fall back to the current manual or trial-based estimate.

The product must clearly distinguish **route estimate**, **historical estimate**, and **live traffic**. Never label a baseline routing result as live traffic.

## 2. Audit of the supplied source snapshot

The following was verified in `campusmart-source(1).zip`. Re-check the latest working tree before coding.

### 2.1 Existing map and geocoding components

- `android/app/src/main/java/id/campusmart/app/core/location/LocationConfig.kt`
  - Map style: `https://tiles.openfreemap.org/styles/liberty`
  - Attribution string: `© OpenFreeMap © OpenMapTiles · Data from OpenStreetMap`
  - Photon base URL: `https://photon.komoot.io`
- `core/location/PhotonGeocodingProvider.kt` already implements the geocoding abstraction/provider.
- `feature/location/MapLocationPickerDialog.kt` already contains the map picker.
- MapLibre is already included through the version catalog dependency `libs.maplibre.android`.
- Do not add a second map renderer or rebuild the existing location picker without first identifying a concrete gap.

### 2.2 GPS quality problem identified in the snapshot

`DeviceLocationHelper.kt` currently:

- Checks only `ACCESS_COARSE_LOCATION`.
- Tries `NETWORK_PROVIDER`, then `PASSIVE_PROVIDER`, then `GPS_PROVIDER`.
- Returns the first fresh location callback without checking `Location.accuracy`, age, or whether the result is suitable for navigation.
- Falls back to the newest last-known location without a maximum-age or accuracy threshold.

The manifest currently declares `ACCESS_COARSE_LOCATION` but not `ACCESS_FINE_LOCATION`. This is insufficient for reliable turn-by-turn navigation.

### 2.3 Existing commute and alarm calculation

- `domain/Estimator.kt` calculates a commute estimate from a manual duration or the median of the last five kept `DurationTrial` records.
- `PlanCalculator.commuteEstimate()` consumes `CommuteOption` + commute trials.
- `PlanCalculator` uses the resulting commute minutes plus `settings.trafficBuffer` to calculate departure and wake-up times.
- Laravel already has `places`, `commute_options`, and `duration_trials`.
- `duration_trials` stores generic activity/commute stopwatch measurements. It does not store origin/destination, route geometry, transport mode as a structured route mode, road segments, or traffic observations.

Do not overload generic `DurationTrial` records with GPS route tracks. Build a separate and explicitly consented route-trip history model if the implementation requires it.

## 3. Architecture decision

Keep the current map stack and add a routing service:

```text
Android / Jetpack Compose
  ├── MapLibre Native (existing renderer)
  ├── OpenFreeMap style (existing style provider)
  ├── Device location provider (upgrade for precise foreground navigation)
  ├── Photon (existing optional address geocoding)
  └── Route UI / navigation session
          |
          | authenticated CampusMart API
          v
Laravel API
  ├── RouteController
  ├── RoutePlanningService
  ├── ValhallaClient (private HTTP client)
  ├── ETA / historical commute estimator
  └── privacy-conscious trip history
          |
          | private Docker/network endpoint; do not expose publicly
          v
Self-hosted Valhalla
  └── OpenStreetMap PBF -> routing graph tiles -> route/directions API
```

Laravel is the application gateway. Android must not know the internal Valhalla host or call an unauthenticated public demo server directly. The routing service should be accessible only from the backend network or through a protected internal gateway.

## 4. Routing engine and travel modes

Use **Valhalla** as the initial routing engine. It is open-source and supports route summaries, route geometry, maneuver instructions, and several costing models.

Initial costing mapping:

| CampusMart mode | Valhalla costing | Notes |
|---|---|---|
| Motorcycle | `motor_scooter` | Initial default for Indonesian motorbike journeys. Validate on real Bandung/West Java routes because OSM access tags and country-specific road rules may be incomplete. |
| Car | `auto` | Standard motor-vehicle routing. |
| Bicycle | `bicycle` | Bicycle-aware routing. |
| Walking | `pedestrian` | Walking route. |

Do not silently map a motorcycle journey to `auto` if `motor_scooter` fails. Return a clear no-route result or show an explicitly labelled fallback profile only after the user chooses it. Valhalla documents `motorcycle` costing as beta; do not make it the default until tested and accepted.

Valhalla `motor_scooter` has a top-speed option and access-specific behavior. Its defaults may avoid some higher-class roads unless country configuration allows them. Validate route quality with known local test pairs before deciding whether to tune `top_speed`, `use_primary`, road access handling, or costing configuration. Do not invent local road access rules.

### 4.1 Routing response data used by the app

Normalize the provider response into CampusMart's own DTO. Use, where available:

- Route distance in meters or kilometers.
- Estimated duration in seconds.
- Route geometry.
- Maneuvers / instruction text.
- Maneuver distance and duration.
- Route warnings and toll/highway/ferry indicators if returned.
- Route option identifier and costing profile.

Valhalla route legs include a shape and maneuvers. Valhalla encoded route polylines use **six-digit precision**; decoding with five-digit precision will place the geometry incorrectly. Prefer a GeoJSON output format if supported by the chosen API response mode; otherwise decode using precision 6 and add tests.

### 4.2 Alternate routes

Request up to two alternatives where Valhalla can provide them. The API may return fewer alternatives or none. Alternatives are not supported for multipoint routes or time-dependent routes according to the current API documentation. Do not promise that alternatives always exist. When alternatives are unavailable, render the primary route only.

## 5. Traffic and ETA truthfulness

There are three distinct ETA levels:

### Level 1 — Routing baseline (required)

Valhalla computes a route and estimated duration using its routing graph, road attributes, and configured speed/costing model. This is the first deliverable.

- It is not live traffic.
- It may differ from actual conditions because OSM road data, speed tags, access tags, and routing assumptions may be incomplete or stale.
- Label it `Estimasi rute` or `Estimasi normal`, not `Traffic real-time`.

### Level 2 — CampusMart historical commute estimate (required after trip data exists)

Use opt-in completed trips to produce a personal historical estimate for a similar route, transport mode, weekday, and departure-time bucket.

- Start with personal history belonging to the same user.
- Use median duration as the typical estimate and P80 as a safer departure-planning estimate after enough samples exist.
- Define and document a minimum sample threshold. Initial recommendation: at least 5 valid completed observations for a matching bucket; below that threshold fall back to routing baseline.
- Do not merge users' trip observations or show population predictions unless users explicitly opt into anonymous aggregation and the implementation has privacy review.
- Keep sample count visible (e.g. `Berdasarkan 6 perjalanan`) so the user understands confidence.
- Historical estimates are not live traffic.

### Level 3 — Live traffic (optional future capability; do not fake in this implementation)

Valhalla can consume externally supplied live traffic overlays and historical traffic profiles, but it does not provide the traffic feed itself. Live traffic requires a legitimate data provider or an independently operated collection pipeline with adequate coverage and consent.

For this implementation:

- Do not scrape Google Maps, Waze, or other closed products.
- Do not claim live traffic if no licensed/legitimate live traffic feed is configured.
- Keep a provider interface / extension point for a future traffic feed, but do not block the core route feature on it.

## 6. Speed values and UI meaning

CampusMart must never confuse these three values:

1. **Planned average speed**: route distance divided by Valhalla's estimated route duration. Derive it mathematically and label it `Kecepatan rata-rata estimasi`. It is not a posted speed limit or a live speed reading.
2. **Current GPS speed**: the device's `Location.speed` (meters/second converted to km/h), shown only when the location fix and speed accuracy are reliable enough. Smooth noisy readings and hide the value when confidence is poor.
3. **Road speed limit**: only show if the routing provider returns a valid speed-limit attribute and coverage is verified. It is not required for this release.

Formula for planned average speed:

```text
average_speed_kmh = route_distance_m / route_duration_seconds * 3.6
```

If route duration is zero, null, invalid, or the route is incomplete, do not show a speed value.

## 7. GPS and Android navigation behavior

### 7.1 Permission model

- Keep approximate location usable for map centering and manual place selection.
- Request precise foreground location only when the user starts route navigation or explicitly asks for a precise current location.
- Add `ACCESS_FINE_LOCATION` alongside `ACCESS_COARSE_LOCATION`.
- Use the platform location stack or Google Play services Fused Location Provider as a device-location library only. This is **not** Google Maps Platform, Places, Directions, or Geocoding and does not create Maps Platform billing.
- Support devices without Google Play services with a platform `LocationManager` fallback if feasible.
- Do not request `ACCESS_BACKGROUND_LOCATION` for this feature.

### 7.2 Location quality gates

Create a typed location fix model containing at least:

- latitude / longitude
- horizontal accuracy in meters
- fix timestamp / age
- speed and speed accuracy when available
- bearing when available
- provider/source

Reject or mark degraded fixes that are too old, inaccurate, or implausible. Use configurable thresholds and test them. A suggested starting point for turn-by-turn UI is to mark a fix degraded when it is older than 10 seconds or horizontal accuracy is worse than 50 meters; do not discard the user from the map solely because the fix is temporarily degraded. These are product thresholds, not universal GPS guarantees.

Do not return the first available network location blindly. Prefer a fresh high-accuracy fix, compare candidate fixes by accuracy and age, and expose degraded state.

### 7.3 Navigation session

- Navigation location updates run only after explicit user action to start navigation.
- Use a foreground service with a persistent notification while navigating, with service type `location` and the required foreground-service permissions for the target Android version.
- Do not request background location permission as a shortcut.
- Stop updates and remove the foreground notification when the user ends navigation.
- Respect lifecycle, battery, permission revocation, app process death, and notification denial.
- Add a clear `Akhiri navigasi` action.

Suggested update behavior should balance battery and responsiveness. Use high accuracy while navigating, but choose interval/distance settings based on device testing. Do not poll at an unnecessarily high rate when the user is stationary.

### 7.4 Off-route and rerouting

- Compare a quality-approved current location fix to the active route geometry.
- Apply hysteresis: require multiple consecutive off-route fixes before rerouting, to avoid GPS jitter causing repeated requests.
- Start with a configurable off-route threshold around 40–60 meters, adjusted by current reported accuracy.
- Do not trigger a reroute when location quality is poor.
- Cancel stale requests; only the latest navigation session may update the route.
- Display a short status such as `Mencari rute baru…`.

## 8. UX and screens

### 8.1 Dedicated Rute entry

Add a visible `Rute` destination from the existing navigation/home UI without redesigning unrelated screens.

Route planning screen fields:

- Origin: saved home place by default; editable.
- Destination: saved campus place by default; editable.
- Transport mode: motorcycle / car / bicycle / walking.
- Departure choice: depart now or choose departure time.
- Search/route action.

If a saved place has no coordinates, guide the user to edit the place and set a pin. Do not geocode silently in the background.

### 8.2 Route preview

Show:

- Map with selected origin and destination markers.
- Primary route polyline and alternate polylines where available.
- Distance.
- Estimated duration.
- Estimated arrival time.
- Planned average speed estimate.
- Route characteristics where actually returned (e.g. toll/highway/ferry).
- Data source and estimate confidence label.
- Button `Mulai navigasi`.

Allow users to tap a route card to highlight that geometry. Keep the route summary accessible without covering map attribution.

### 8.3 Active navigation screen

Show:

- Current location marker and heading when available.
- Active route line.
- Next maneuver icon/text.
- Distance to next maneuver.
- Remaining distance and ETA.
- Current GPS speed only when reliable; otherwise hide it.
- GPS quality state (`GPS akurat`, `Mencari GPS`, `Lokasi kurang akurat`).
- End navigation action.

Voice guidance is a follow-on enhancement. If implemented, use Android TextToSpeech with Indonesian system voice availability checks. Do not assume every device has an Indonesian TTS voice.

## 9. Laravel API contract (proposed; align with existing API conventions)

All endpoints must be under the existing `auth:sanctum` protected API group and use the repository's normal JSON envelope / error format.

### 9.1 Route planning

```http
POST /api/routes/plan
```

Request proposal:

```json
{
  "origin": { "lat": -6.9, "lng": 107.6 },
  "destination": { "lat": -6.95, "lng": 107.65 },
  "transport_mode": "motorcycle",
  "depart_at": null,
  "alternatives": 2
}
```

Rules:

- Validate coordinate ranges and require both origin and destination.
- Restrict `transport_mode` to an explicit allowlist.
- Validate departure time and timezone semantics; do not silently interpret a local time as UTC.
- Cap alternatives to a safe small number (0–2).
- Apply route planning rate limits distinct from ordinary read endpoints if needed.
- Call Valhalla using a server-side client and private `VALHALLA_BASE_URL` configuration.
- Set strict connect/read timeouts and handle upstream failures.
- Do not log request coordinates, route shape, or home address.
- Return normalized route DTOs, not raw unfiltered Valhalla payloads.

### 9.2 Navigation trip lifecycle

Use explicit endpoints or a well-defined equivalent to create and finish a route trip. Suggested contract:

```http
POST /api/route-trips
POST /api/route-trips/{id}/complete
GET  /api/route-trips/history
DELETE /api/route-trips/{id}
```

Store only data necessary for route history and opt-in ETA learning. Do not upload a continuous GPS breadcrumb trace by default.

### 9.3 Normalized route response

Return a stable CampusMart-owned schema with:

- `route_id` / stable alternative identifier for the response
- `distance_meters`
- `duration_seconds`
- `average_speed_kmh`
- `arrival_at` (only if a valid departure timestamp is known)
- `geometry` in GeoJSON LineString or a clearly specified polyline6 field
- `maneuvers[]` with `instruction`, `distance_meters`, `duration_seconds`, `type`, and geometry index bounds if available
- `has_toll`, `has_highway`, `has_ferry` when supplied by the provider
- `estimate_source`: `routing_baseline` or `historical_personal`
- `sample_count` and confidence metadata when using historical data
- `warnings[]`

## 10. Data model and privacy

Inspect the existing `places`, `commute_options`, and `duration_trials` models before proposing new tables.

Recommended separate model for route history (names may follow repository conventions):

- `route_trips`: user, transport mode, origin/destination place references where applicable, start/end timestamps, distance, expected duration, actual duration, completion status, route fingerprint, estimate source, user consent/retention state.
- If personal ETA bucketing is needed, store derived aggregates or query completed trip summaries by route fingerprint + mode + weekday + departure-time bucket.

Privacy requirements:

- Do not store raw GPS breadcrumb paths by default.
- Do not emit precise coordinates or route JSON into Laravel logs, crash reports, analytics, or test snapshots.
- Exact home location and commuting patterns are sensitive. Explain trip-history use and request explicit opt-in before storing completed route observations for ETA learning.
- Provide a way to delete a user's route history and derived personal aggregates.
- Do not share, sell, or aggregate user routes across accounts without separate explicit opt-in and privacy review.
- Use foreign keys and ownership checks on every trip endpoint.
- Keep the trip history retention policy documented.

## 11. Route-aware alarm and departure planning

The existing `PlanCalculator` depends on commute estimates and adds the user's `trafficBuffer`. Preserve its current behavior as fallback.

Integration policy:

1. Add route-derived commute estimates as a distinct source type; do not overload the current generic stopwatch trials.
2. Prefer a fresh route estimate for the selected home-to-campus pair and correct transport mode when available.
3. If no route estimate exists, routing is offline, route coverage is missing, coordinates are absent, or the estimate is stale, use the existing `Estimator` behavior (manual/trial based).
4. Do not double-add traffic. The current `trafficBuffer` remains a user-configured safety buffer unless a documented product decision changes it.
5. If a personalized historical P80 estimate exists and has enough samples, use it as the planning estimate; otherwise use the routing baseline.
6. Keep the ETA source visible in the app and ensure alarm rescheduling occurs only when a relevant estimate changes.
7. Add regression tests proving that users without coordinates still receive the old manual/trial plan.

## 12. Routing server deployment and OSM data

- Run Valhalla as a separate Docker service or separate routing host. Do not build large routing graph tiles on a latency-sensitive Laravel web container.
- Expose Valhalla only on the private Docker network / private host network; do not expose port 8002 publicly without access control.
- Keep the OSM PBF extract and generated Valhalla tiles in dedicated persistent volumes / paths outside Git.
- Never commit PBF extracts, Valhalla graph tiles, or generated routing cache files.
- Make the routing region configurable. For initial validation, use a region that includes the actual target routes (e.g. Bandung / West Java); expand coverage only after measuring disk, RAM, build time, and route quality. Do not claim nationwide routing when only a regional extract is installed.
- Record PBF source, extract region, download timestamp, and OSM replication/update strategy.
- Add health checks and a clear unavailable state.
- Benchmark server resource use before deploying the graph on the existing CampusMart host. If it is too constrained, use a separate low-cost/self-managed routing node; routing software is free, compute/storage/network are not necessarily free.

## 13. Testing and acceptance criteria

### GPS

- Permission denied / approximate-only / precise granted states are tested.
- Fresh accurate fix is preferred over stale or low-accuracy fixes.
- Stale fix is never represented as live current location.
- Navigation can continue with temporary GPS degradation and clearly indicates the degraded state.
- Location updates stop when navigation ends.

### Routing

- Known origin/destination pairs return a route or a clear no-route response.
- Motorcycle profile is validated on several real local OSM routes (including small roads and larger roads); inspect whether access rules are sensible.
- Car, bicycle, and pedestrian mode mapping is tested.
- Route geometry decodes at the correct precision and aligns with the MapLibre map.
- Distance, duration, ETA, and planned average speed calculations are unit tested.
- Alternate route absence is handled without UI errors.
- Valhalla timeout/unavailable/malformed responses do not crash Android.
- No public demo server is used as a production dependency.

### Navigation

- Maneuver progress advances as the user moves along the route.
- GPS jitter does not cause repeated reroutes.
- Off-route detection waits for multiple quality-approved fixes.
- Reroute requests are cancelled/coalesced and stale responses are ignored.
- Foreground service notification is present during active navigation and removed afterward.
- Permission revocation, app backgrounding, process interruption, and end-navigation are handled.

### Historical ETA and privacy

- Only opted-in completed trips contribute to personal ETA.
- Low sample count falls back to routing baseline.
- Median / P80 calculations have deterministic tests.
- User can view and delete saved commute history.
- No exact coordinates or breadcrumb paths appear in logs.

### Integration/regression

- Route-derived estimates are consumed by the existing departure planner only when valid and fresh.
- Manual/trial commute calculation still works without place coordinates or routing service.
- Existing alarms, schedules, routines, onboarding, Room migrations, and university selection remain functional.
- Laravel tests, Pint, Android unit tests, build, lint, and relevant Room migration tests pass.

## 14. Definition of done

The route feature is done only when a user can select home and campus, request a motorcycle route, compare available alternatives, see a route line and ETA, start navigation, receive maneuver guidance, finish the trip, and see a truthful estimate source.

A screenshot of a map alone is not completion. A successful Valhalla HTTP request alone is not completion. The entire Android → Laravel → Valhalla → Android flow must work and be tested.

## 15. Official technical references

- [Valhalla documentation](https://valhalla.github.io/valhalla/)
- [Valhalla Route API reference](https://valhalla.github.io/valhalla/api/route/api-reference/)
- [Valhalla Turn-by-Turn overview](https://valhalla.github.io/valhalla/api/turn-by-turn/overview/)
- [Valhalla speed and traffic model](https://valhalla.github.io/valhalla/speeds/)
- [Valhalla historical traffic concepts](https://valhalla.github.io/valhalla/traffic/)
- [Android location permissions](https://developer.android.com/develop/sensors-and-location/location/permissions)
- [Android foreground service types — location](https://developer.android.com/develop/background-work/services/foreground-services#location)
- [Fused Location Provider priority reference](https://developers.google.com/android/reference/com/google/android/gms/location/Priority)
- [OpenStreetMap copyright and attribution](https://www.openstreetmap.org/copyright)
- [OpenFreeMap](https://openfreemap.org/)
