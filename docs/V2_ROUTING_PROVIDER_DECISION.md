# ADR — Routing Engine for CampusMart

- Decision: use self-hosted Valhalla behind Laravel
- Status: Recommended / approve as implementation baseline
- Date: 14 December 2026

## Context

The current CampusMart Android app already uses MapLibre Native, OpenFreeMap's Liberty style, OpenStreetMap-derived map data, and Photon for geocoding. Those components render a map and search addresses; they do not calculate routes or provide traffic conditions.

The requested feature requires route calculation, alternate routes where available, distance, duration, turn instructions, and a navigation session. It must not depend on Google Maps Platform billing or a paid directions API.

## Decision

1. Keep MapLibre Native as the Android map renderer.
2. Keep the configured OpenFreeMap style for initial map tiles, subject to its public-service terms and availability.
3. Keep Photon as the existing optional geocoding provider; Photon is not a routing engine.
4. Add Valhalla as a self-hosted routing engine.
5. Place Valhalla behind Laravel using a private service URL. Android calls the authenticated CampusMart API, not Valhalla directly.
6. Start with Valhalla `motor_scooter` for motorcycle, `auto` for car, `bicycle` for bicycle, and `pedestrian` for walking. Validate local route quality before release.
7. Build ETA levels in this order: routing baseline, personal historical commute estimate, and only later live traffic if a legitimate feed is available.

## Why Valhalla

Valhalla is open-source and designed for route planning and turn-by-turn directions. Its route response includes trip summary data, leg geometry, and maneuver instructions. Its costing models include `motor_scooter`, `auto`, `bicycle`, and `pedestrian`; `motorcycle` exists but is documented as beta. The `motor_scooter` profile includes scooter-specific behavior and a configurable top speed.

The engine can consume historical speed profiles and live traffic overlays, but those datasets must be supplied by the operator. Valhalla does not magically generate live traffic data from the OpenStreetMap road graph.

## Why not use OSRM as the first choice

OSRM is a valid open-source alternative and supports custom profiles. Its bundled profiles are car, bicycle, and foot; a motorcycle profile would require custom profile work and validation. Valhalla has a more directly relevant `motor_scooter` costing model for CampusMart's Indonesian motorcycle use case.

OSRM remains a future alternative if operational benchmarks show Valhalla is too heavy or route quality is inadequate.

## Important limitations

- Open-source software has no license fee, but compute, RAM, storage, bandwidth, backups, and operations may cost money.
- Do not use a public Valhalla demo instance as a production backend. It may be useful for manual experiments only, subject to its terms and availability.
- OSM coverage and access tags can be incomplete or stale, especially for small roads, alleys, one-way restrictions, gates, private roads, and motorcycle access. Route quality must be validated against real local journeys.
- `motor_scooter` behavior may avoid some higher road classes by default unless the country configuration allows them. Tune only after observing local route results.
- Valhalla alternate routes may be absent, and current API constraints do not support alternatives for multipoint or time-dependent routes. The UI must tolerate fewer or zero alternatives.
- A route duration is an estimate, not a guarantee. It is not live traffic unless a traffic feed is actually configured.
- `motorcycle` is documented as beta; do not select it as the default without testing.

## Cost policy

- No Google Maps SDK, Google Places, Google Directions, Google Geocoding, or paid routing API in this feature.
- Self-host Valhalla. Do not assume self-hosting is zero-cost: measure the available VPS/server resources first.
- Use a configurable OSM PBF extract and persistent graph volume. Do not commit PBF or graph tile files.
- If the existing web host is too small, run Valhalla on a separate private node rather than jeopardizing Laravel/MariaDB.
- Keep provider base URLs in environment configuration; never hardcode server addresses throughout the code.

## Consequences

Positive:
- No per-route API charge from a commercial directions provider.
- Route planning and maneuvers are under CampusMart's control.
- Route engine can be replaced without changing Compose UI if Laravel returns a stable DTO.
- Future historical traffic data can be loaded if a legitimate data pipeline exists.

Negative:
- CampusMart must operate and update the routing graph.
- OSM data quality and update cadence become operational responsibilities.
- Route quality needs local verification and feedback handling.
- Traffic prediction quality starts at baseline and improves only with legitimate observed data.

## References

- [Valhalla API](https://valhalla.github.io/valhalla/api/)
- [Valhalla Route API](https://valhalla.github.io/valhalla/api/route/api-reference/)
- [Valhalla speeds and traffic](https://valhalla.github.io/valhalla/speeds/)
- [OSRM profiles](https://project-osrm.org/docs/v26.4.0/profiles)
- [OpenStreetMap copyright and attribution](https://www.openstreetmap.org/copyright)
