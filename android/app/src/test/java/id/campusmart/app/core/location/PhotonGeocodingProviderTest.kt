package id.campusmart.app.core.location

import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class PhotonGeocodingProviderTest {
    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `search parses photon geojson and caches duplicate queries`() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """
                {
                  "features": [
                    {
                      "geometry": { "coordinates": [107.7175, -6.9312] },
                      "properties": {
                        "name": "Jalan A.H. Nasution",
                        "city": "Bandung",
                        "state": "Jawa Barat",
                        "osm_type": "W",
                        "osm_id": 12345
                      }
                    }
                  ]
                }
                """.trimIndent(),
            ),
        )

        val provider = PhotonGeocodingProvider(
            baseUrl = server.url("/").toString(),
            throttleMs = 0L,
        )

        val first = provider.search("Nasution Bandung")
        assertTrue(first is GeocodingResult.Success)
        val places = (first as GeocodingResult.Success).data
        assertEquals(1, places.size)
        assertEquals(-6.9312, places[0].lat, 0.0001)
        assertEquals(107.7175, places[0].lng, 0.0001)
        assertEquals("photon", places[0].source)
        assertEquals("W:12345", places[0].osmReference)

        // Duplicate query must hit cache without making a 2nd HTTP request
        val second = provider.search("  nasution bandung ")
        assertTrue(second is GeocodingResult.Success)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `short query makes no network request and provider failure returns unavailable gracefully`() = runTest {
        val provider = PhotonGeocodingProvider(
            baseUrl = server.url("/").toString(),
            throttleMs = 0L,
        )

        val shortRes = provider.search("ab")
        assertTrue(shortRes is GeocodingResult.Success)
        assertTrue((shortRes as GeocodingResult.Success).data.isEmpty())
        assertEquals(0, server.requestCount)

        server.enqueue(MockResponse().setResponseCode(503))
        val failRes = provider.reverse(-6.9312, 107.7175)
        assertTrue(failRes is GeocodingResult.Unavailable)
    }
}
