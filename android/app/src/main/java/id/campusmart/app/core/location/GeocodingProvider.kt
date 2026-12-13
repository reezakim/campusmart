package id.campusmart.app.core.location

data class GeocodingPlace(
    val title: String,
    val address: String,
    val lat: Double,
    val lng: Double,
    val source: String = "photon",
    val osmReference: String? = null,
)

sealed interface GeocodingResult<out T> {
    data class Success<T>(val data: T) : GeocodingResult<T>
    data class Unavailable(val message: String) : GeocodingResult<Nothing>
}

interface GeocodingProvider {
    suspend fun search(query: String, limit: Int = 8): GeocodingResult<List<GeocodingPlace>>
    suspend fun reverse(lat: Double, lng: Double): GeocodingResult<GeocodingPlace?>
}
