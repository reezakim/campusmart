package id.campusmart.app.core.network

import id.campusmart.app.core.network.dto.ErrorBodyDto
import kotlinx.serialization.json.Json
import retrofit2.Response

sealed interface ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>
    data class HttpError(
        val code: Int,
        val message: String,
        val fieldErrors: Map<String, String> = emptyMap(),
    ) : ApiResult<Nothing>

    data class NetworkError(val cause: Throwable? = null) : ApiResult<Nothing>
}

private val errorJson = Json { ignoreUnknownKeys = true }

@Suppress("UNCHECKED_CAST")
suspend fun <T> safeApiCall(block: suspend () -> Response<T>): ApiResult<T> {
    return try {
        val response = block()
        val body = response.body()
        if (response.isSuccessful) {
            when {
                body != null -> ApiResult.Success(body)
                response.code() == 204 || response.code() == 205 -> ApiResult.Success(Unit as T)
                else -> ApiResult.HttpError(
                    code = response.code(),
                    message = defaultMessage(response.code()),
                )
            }
        } else {
            val raw = response.errorBody()?.string().orEmpty()
            val parsed = runCatching { errorJson.decodeFromString<ErrorBodyDto>(raw) }.getOrNull()
            ApiResult.HttpError(
                code = response.code(),
                message = parsed?.message ?: defaultMessage(response.code()),
                fieldErrors = parsed?.errors?.mapValues { it.value.firstOrNull().orEmpty() }.orEmpty(),
            )
        }
    } catch (e: Exception) {
        ApiResult.NetworkError(e)
    }
}

private fun defaultMessage(code: Int): String = when (code) {
    401 -> "Sesi kamu sudah berakhir. Silakan masuk lagi."
    403 -> "Kamu tidak punya akses ke data ini."
    404 -> "Data tidak ditemukan."
    429 -> "Terlalu banyak percobaan. Coba sebentar lagi."
    else -> "Terjadi masalah di server. Coba lagi."
}
