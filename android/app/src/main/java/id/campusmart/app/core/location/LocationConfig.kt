package id.campusmart.app.core.location

object LocationConfig {
    const val MAP_STYLE_URL = "https://tiles.openfreemap.org/styles/liberty"
    const val MAP_ATTRIBUTION = "© OpenFreeMap © OpenMapTiles · Data from OpenStreetMap"
    const val PHOTON_BASE_URL = "https://photon.komoot.io"
    const val PHOTON_USER_AGENT = "CampuSmart-Android/1.0 (student-commute-planner)"
    const val GEOCODING_MIN_QUERY_LENGTH = 3
    const val GEOCODING_THROTTLE_MS = 1100L
    const val DEFAULT_LAT = -6.9175
    const val DEFAULT_LNG = 107.6191
    const val DEFAULT_ZOOM = 13.0
}
