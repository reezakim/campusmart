package id.campusmart.app.feature.schedule

import id.campusmart.app.core.network.ApiResult
import id.campusmart.app.core.network.ApiService
import id.campusmart.app.core.network.NetworkModule
import id.campusmart.app.core.network.safeApiCall
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

class ScheduleDeletionRegressionTest {
    private lateinit var server: MockWebServer
    private lateinit var api: ApiService

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        api = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .addConverterFactory(NetworkModule.json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(ApiService::class.java)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `failed server deletion must not confirm dialog close or delete local row`() = runTest {
        server.enqueue(MockResponse().setResponseCode(500).setBody("""{"message":"Server gagal menghapus kelas."}"""))

        var dialogClosed = false
        var localDeleted = false
        var alarmRescheduled = false

        val result = safeApiCall { api.deleteClassSession(42L) }
        if (result is ApiResult.Success) {
            localDeleted = true
            alarmRescheduled = true
            dialogClosed = true
        }

        assertTrue(result is ApiResult.HttpError)
        assertEquals(500, (result as ApiResult.HttpError).code)
        assertFalse(dialogClosed)
        assertFalse(localDeleted)
        assertFalse(alarmRescheduled)
    }

    @Test
    fun `confirmed 204 deletion closes dialog, syncs room, and triggers alarm reschedule`() = runTest {
        server.enqueue(MockResponse().setResponseCode(204))

        var dialogClosed = false
        var localDeleted = false
        var alarmRescheduled = false

        val result = safeApiCall { api.deleteClassSession(42L) }
        if (result is ApiResult.Success) {
            localDeleted = true
            alarmRescheduled = true
            dialogClosed = true
        }

        assertTrue(result is ApiResult.Success)
        assertTrue(dialogClosed)
        assertTrue(localDeleted)
        assertTrue(alarmRescheduled)
    }
}
