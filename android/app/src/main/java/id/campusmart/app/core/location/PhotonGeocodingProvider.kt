package id.campusmart.app.core.location

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class PhotonGeocodingProvider(
    private val baseUrl: String = LocationConfig.PHOTON_BASE_URL,
    private val throttleMs: Long = LocationConfig.GEOCODING_THROTTLE_MS,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build(),
    private val clockMs: () -> Long = { System.currentTimeMillis() },
) : GeocodingProvider {

    private val json = Json { ignoreUnknownKeys = true }
    private val searchCache = ConcurrentHashMap<String, List<GeocodingPlace>>()
    private val reverseCache = ConcurrentHashMap<String, GeocodingPlace?>()
    private val throttleMutex = Mutex()
    private var lastRequestAtMs = 0L

    override suspend fun search(query: String, limit: Int): GeocodingResult<List<GeocodingPlace>> {
        val trimmed = query.trim()
        if (trimmed.length < LocationConfig.GEOCODING_MIN_QUERY_LENGTH) {
            return GeocodingResult.Success(emptyList())
        }

        val clampedLimit = limit.coerceIn(1, 10)
        val cacheKey = "${trimmed.lowercase(Locale.ROOT)}|$clampedLimit"
        searchCache[cacheKey]?.let { return GeocodingResult.Success(it) }

        val url = "${baseUrl.trimEnd('/')}/api".toHttpUrlOrNull()
            ?.newBuilder()
            ?.addQueryParameter("q", trimmed)
            ?.addQueryParameter("limit", clampedLimit.toString())
            ?.addQueryParameter("lang", "default")
            ?.build()
            ?: return GeocodingResult.Unavailable("Layanan pencarian alamat tidak tersedia.")

        return when (val body = executeGet(url.toString())) {
            is GeocodingResult.Success -> {
                val parsed = parseFeatureCollection(body.data)
                if (searchCache.size > 60) searchCache.clear()
                searchCache[cacheKey] = parsed
                GeocodingResult.Success(parsed)
            }

            is GeocodingResult.Unavailable -> body
        }
    }

    override suspend fun reverse(lat: Double, lng: Double): GeocodingResult<GeocodingPlace?> {
        if (lat !in -90.0..90.0 || lng !in -180.0..180.0) {
            return GeocodingResult.Unavailable("Koordinat tidak valid.")
        }

        val cacheKey = String.format(Locale.US, "%.4f,%.4f", lat, lng)
        if (reverseCache.containsKey(cacheKey)) {
            return GeocodingResult.Success(reverseCache[cacheKey])
        }

        val url = "${baseUrl.trimEnd('/')}/reverse".toHttpUrlOrNull()
            ?.newBuilder()
            ?.addQueryParameter("lat", String.format(Locale.US, "%.6f", lat))
            ?.addQueryParameter("lon", String.format(Locale.US, "%.6f", lng))
            ?.addQueryParameter("lang", "default")
            ?.build()
            ?: return GeocodingResult.Unavailable("Layanan pencarian alamat tidak tersedia.")

        return when (val body = executeGet(url.toString())) {
            is GeocodingResult.Success -> {
                val place = parseFeatureCollection(body.data).firstOrNull()
                if (reverseCache.size > 60) reverseCache.clear()
                reverseCache[cacheKey] = place
                GeocodingResult.Success(place)
            }

            is GeocodingResult.Unavailable -> body
        }
    }

    private suspend fun executeGet(url: String): GeocodingResult<String> {
        throttleMutex.withLock {
            val now = clockMs()
            val wait = throttleMs - (now - lastRequestAtMs)
            if (lastRequestAtMs > 0L && wait > 0L) {
                delay(wait)
            }
            lastRequestAtMs = clockMs()
        }

        return withContext(Dispatchers.IO) {
            try {
                // Intentionally never log query, URL, coordinates, or payloads containing personal addresses.
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", LocationConfig.PHOTON_USER_AGENT)
                    .header("Accept", "application/json")
                    .get()
                    .build()

                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        return@withContext GeocodingResult.Unavailable(
                            "Pencarian alamat sedang sibuk. Kamu tetap bisa ketik alamat dan pilih titik di peta secara manual.",
                        )
                    }
                    val text = response.body?.string().orEmpty()
                    GeocodingResult.Success(text)
                }
            } catch (_: IOException) {
                GeocodingResult.Unavailable(
                    "Layanan pencarian alamat tidak terjangkau. Kamu tetap bisa isi alamat dan geser pin di peta secara manual.",
                )
            }
        }
    }

    private fun parseFeatureCollection(raw: String): List<GeocodingPlace> {
        val collection = runCatching { json.decodeFromString(PhotonCollectionDto.serializer(), raw) }
            .getOrNull() ?: return emptyList()

        return collection.features.mapNotNull { feature ->
            val coords = feature.geometry?.coordinates ?: return@mapNotNull null
            if (coords.size < 2) return@mapNotNull null
            val lng = coords[0]
            val lat = coords[1]
            if (lat !in -90.0..90.0 || lng !in -180.0..180.0) return@mapNotNull null

            val p = feature.properties ?: PhotonPropertiesDto()
            val streetLine = listOfNotNull(p.street, p.housenumber).joinToString(" ").trim().ifBlank { null }
            val title = p.name?.trim()?.ifBlank { null }
                ?: streetLine
                ?: p.city?.trim()?.ifBlank { null }
                ?: p.county?.trim()?.ifBlank { null }
                ?: "Titik terpilih"

            val parts = listOfNotNull(
                p.name?.trim()?.ifBlank { null },
                streetLine,
                p.district?.trim()?.ifBlank { null },
                p.city?.trim()?.ifBlank { null } ?: p.county?.trim()?.ifBlank { null },
                p.state?.trim()?.ifBlank { null },
            ).distinct()

            val address = parts.joinToString(", ").ifBlank { title }
            val osmRef = if (p.osmType != null && p.osmId != null) "${p.osmType}:${p.osmId}" else null

            GeocodingPlace(
                title = title,
                address = address,
                lat = lat,
                lng = lng,
                source = "photon",
                osmReference = osmRef,
            )
        }
    }

    @Serializable
    private data class PhotonCollectionDto(
        val features: List<PhotonFeatureDto> = emptyList(),
    )

    @Serializable
    private data class PhotonFeatureDto(
        val geometry: PhotonGeometryDto? = null,
        val properties: PhotonPropertiesDto? = null,
    )

    @Serializable
    private data class PhotonGeometryDto(
        val coordinates: List<Double> = emptyList(),
    )

    @Serializable
    private data class PhotonPropertiesDto(
        val name: String? = null,
        val street: String? = null,
        val housenumber: String? = null,
        val district: String? = null,
        val city: String? = null,
        val county: String? = null,
        val state: String? = null,
        val country: String? = null,
        @kotlinx.serialization.SerialName("osm_id") val osmId: Long? = null,
        @kotlinx.serialization.SerialName("osm_type") val osmType: String? = null,
    )
}
