package id.campusmart.app.data

import id.campusmart.app.core.network.ApiResult
import id.campusmart.app.core.network.ApiService
import id.campusmart.app.core.network.dto.UniversityCampusDto
import id.campusmart.app.core.network.dto.UniversitySearchResponse
import id.campusmart.app.core.network.safeApiCall
import java.util.concurrent.ConcurrentHashMap

class UniversityRepository(
    private val api: ApiService,
) {
    private val searchCache = ConcurrentHashMap<String, UniversitySearchResponse>()
    private val campusCache = ConcurrentHashMap<Long, List<UniversityCampusDto>>()

    suspend fun search(
        query: String,
        province: String? = null,
        type: String? = null,
        page: Int = 1,
        perPage: Int = 20,
    ): ApiResult<UniversitySearchResponse> {
        val trimmed = query.trim()
        val key = "${trimmed.lowercase()}|${province.orEmpty()}|${type.orEmpty()}|$page|$perPage"
        searchCache[key]?.let { return ApiResult.Success(it) }

        return when (val result = safeApiCall {
            api.searchUniversities(
                q = trimmed.ifEmpty { null },
                province = province?.ifBlank { null },
                type = type?.ifBlank { null },
                perPage = perPage,
                page = page,
            )
        }) {
            is ApiResult.Success -> {
                if (searchCache.size > 60) searchCache.clear()
                searchCache[key] = result.data
                result
            }

            is ApiResult.HttpError -> result
            is ApiResult.NetworkError -> result
        }
    }

    suspend fun campuses(universityId: Long): ApiResult<List<UniversityCampusDto>> {
        campusCache[universityId]?.let { return ApiResult.Success(it) }

        return when (val result = safeApiCall { api.universityCampuses(universityId) }) {
            is ApiResult.Success -> {
                campusCache[universityId] = result.data.data
                ApiResult.Success(result.data.data)
            }

            is ApiResult.HttpError -> result
            is ApiResult.NetworkError -> result
        }
    }
}
