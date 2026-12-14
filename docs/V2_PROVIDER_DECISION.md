# ADR — Free-first map and geocoding providers for CampusMart

- Decision date: 13 December 2026
- Status: Accepted for V2 prototype / early production, subject to provider terms review before significant scale

## Context

CampusMart needs a map picker and address selection flow. The owner has requested a solution with no Google Maps Platform billing and minimal operational cost.

## Decision

- Map renderer: MapLibre Native Android.
- Initial map tiles/style: OpenFreeMap public instance.
- Map data attribution: OpenStreetMap / OpenMapTiles / OpenFreeMap as required by the selected style and renderer.
- Address geocoding: optional Photon provider adapter.
- Official university search: CampusMart's local institutional catalog sourced from official XLSX datasets, not a geocoding API.
- Manual address entry and manual pin placement are mandatory fallbacks.

## Why not Google Places

Google Maps SDK for Android currently has an unlimited no-cost usage SKU when used without a map ID, but Google documentation still requires billing to be enabled for the project. Places services have separate SKU pricing and no-cost monthly usage caps; usage above those caps can be billed. That does not satisfy a strict no-billing requirement.

## Why not public OSM Nominatim for autocomplete

Nominatim's public service policy explicitly prohibits autocomplete and restricts usage. Do not use it for type-ahead address search.

## Trade-offs

- MapLibre itself is free/open-source; a tile source is still required.
- OpenFreeMap public tiles currently have no per-view charge or API key, but are provided as-is without SLA. It can change or be discontinued; centralize the style URL and keep a replacement path.
- Photon public demo is a community service and can throttle heavy usage; it has no availability guarantee. Keep a provider interface, cache results, throttle requests, and preserve manual fallback.
- OpenStreetMap-derived data can have gaps. Users must be able to correct pin position and address.
- Search results should not claim official completeness unless the source snapshot and its date are shown or tracked.

## Operational rules

1. Do not use Google Maps, Places, Directions, or Geocoding APIs in this implementation.
2. Do not embed secrets in Android; the initial tile style requires no API key.
3. Centralize tile URL and geocoding base URL.
4. Show required attribution.
5. Do not log personal address search terms or exact home coordinates.
6. Do not make Photon or OpenFreeMap availability a hard prerequisite for onboarding.
7. Re-check public provider ToS before release and whenever provider terms change.

## References

- Google Maps SDK Android usage and billing: https://developers.google.com/maps/documentation/android-sdk/usage-and-billing
- Google Maps Platform pricing overview: https://developers.google.com/maps/billing-and-pricing/overview
- Google Places Android usage and billing: https://developers.google.com/maps/documentation/places/android-sdk/usage-and-billing
- MapLibre Native: https://github.com/maplibre/maplibre-native
- OpenFreeMap: https://openfreemap.org/
- OpenFreeMap quick start: https://openfreemap.org/quick_start/
- OpenFreeMap terms: https://openfreemap.org/tos/
- OpenStreetMap tile policy: https://operations.osmfoundation.org/policies/tiles/
- Nominatim usage policy: https://operations.osmfoundation.org/policies/nominatim/
- Photon source: https://github.com/komoot/photon
