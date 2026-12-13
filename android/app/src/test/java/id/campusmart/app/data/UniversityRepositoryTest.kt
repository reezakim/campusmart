package id.campusmart.app.data

import id.campusmart.app.core.network.ApiResult
import id.campusmart.app.core.network.ApiService
import id.campusmart.app.core.network.NetworkModule
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

class UniversityRepositoryTest {
    private lateinit var server: MockWebServer
    private lateinit var api: ApiService
    private lateinit var repository: UniversityRepository

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        api = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .addConverterFactory(NetworkModule.json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(ApiService::class.java)
        repository = UniversityRepository(api)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `search preserves leading zero npsn, pagination meta, and caches repeated request`() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """
                {
                  "data": [
                    {
                      "id": 4250,
                      "npsn": "001058",
                      "name": "Universitas Teuku Umar",
                      "institution_type": "Universitas",
                      "institution_group": "Negeri",
                      "province": "Prov. Aceh",
                      "regency": "Kab. Aceh Barat",
                      "accreditation_status": "Baik Sekali"
                    }
                  ],
                  "meta": {
                    "current_page": 1,
                    "per_page": 20,
                    "total": 1,
                    "last_page": 1
                  }
                }
                """.trimIndent(),
            ),
        )

        val first = repository.search("001058")
        assertTrue(first is ApiResult.Success)
        val payload = (first as ApiResult.Success).data
        assertEquals(1, payload.meta.total)
        assertEquals("001058", payload.data[0].npsn)
        assertEquals("Universitas Teuku Umar", payload.data[0].name)

        // Cached repeat does not hit server again
        val second = repository.search("001058")
        assertTrue(second is ApiResult.Success)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `campuses endpoint returns empty list when unverified and handles server error`() = runTest {
        server.enqueue(MockResponse().setBody("""{"data": []}"""))
        val res = repository.campuses(4250L)
        assertTrue(res is ApiResult.Success)
        assertTrue((res as ApiResult.Success).data.isEmpty())

        server.enqueue(MockResponse().setResponseCode(422).setBody("""{"message":"Kata kunci pencarian minimal 2 karakter."}"""))
        val err = repository.search("a")
        assertTrue(err is ApiResult.HttpError)
        assertEquals(422, (err as ApiResult.HttpError).code)
    }
}
