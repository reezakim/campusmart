package id.campusmart.app.data

import id.campusmart.app.core.database.dao.CsDao
import id.campusmart.app.core.network.ApiResult
import id.campusmart.app.core.network.ApiService
import id.campusmart.app.core.network.dto.OnboardingRequest
import id.campusmart.app.core.network.dto.PlaceRequest
import id.campusmart.app.core.network.dto.ProfileUpdateDto
import id.campusmart.app.core.network.dto.UpdateProfileRequest
import id.campusmart.app.core.network.safeApiCall

class ProfileRepository(
    private val api: ApiService,
    private val dao: CsDao,
) {
    fun observeUser() = dao.observeUser()
    fun observePlaces() = dao.observePlaces()

    suspend fun refreshMe(): ApiResult<Unit> {
        return when (val result = safeApiCall { api.me() }) {
            is ApiResult.Success -> {
                dao.upsertUser(result.data.data.toEntity())
                result.data.data.settings?.let { dao.upsertSettings(it.toEntity()) }
                ApiResult.Success(Unit)
            }

            is ApiResult.HttpError -> result
            is ApiResult.NetworkError -> result
        }
    }

    suspend fun refreshPlaces(): ApiResult<Unit> {
        return when (val result = safeApiCall { api.places() }) {
            is ApiResult.Success -> {
                result.data.data.forEach { dao.upsertPlace(it.toEntity()) }
                ApiResult.Success(Unit)
            }

            is ApiResult.HttpError -> result
            is ApiResult.NetworkError -> result
        }
    }

    suspend fun updateProfile(
        nickname: String?,
        timezone: String?,
        university: String?,
        universityId: Long? = null,
        faculty: String?,
        major: String?,
        semester: Int?,
    ): ApiResult<Unit> {
        val profile = if (university != null || universityId != null) {
            ProfileUpdateDto(
                university = university.orEmpty(),
                universityId = universityId,
                faculty = faculty,
                major = major,
                semester = semester,
            )
        } else {
            null
        }
        return when (val result = safeApiCall {
            api.updateMe(UpdateProfileRequest(nickname, timezone, profile))
        }) {
            is ApiResult.Success -> {
                dao.upsertUser(result.data.data.toEntity())
                result.data.data.settings?.let { dao.upsertSettings(it.toEntity()) }
                ApiResult.Success(Unit)
            }

            is ApiResult.HttpError -> result
            is ApiResult.NetworkError -> result
        }
    }

    suspend fun updateOnboarding(step: String): ApiResult<Unit> {
        return when (val result = safeApiCall { api.updateOnboarding(OnboardingRequest(step)) }) {
            is ApiResult.Success -> {
                dao.upsertUser(result.data.data.toEntity())
                result.data.data.settings?.let { dao.upsertSettings(it.toEntity()) }
                ApiResult.Success(Unit)
            }

            is ApiResult.HttpError -> result
            is ApiResult.NetworkError -> result
        }
    }

    suspend fun savePlace(
        kind: String,
        label: String,
        address: String,
        building: String?,
        lat: Double? = null,
        lng: Double? = null,
        coordinateSource: String? = null,
        universityId: Long? = null,
        universityCampusId: Long? = null,
    ): ApiResult<Unit> {
        val body = PlaceRequest(
            label = label,
            address = address,
            building = building,
            lat = lat,
            lng = lng,
            coordinateSource = if (lat != null && lng != null) coordinateSource else null,
            universityId = if (kind == "campus") universityId else null,
            universityCampusId = if (kind == "campus") universityCampusId else null,
        )
        return when (val result = safeApiCall { api.putPlace(kind, body) }) {
            is ApiResult.Success -> {
                dao.upsertPlace(result.data.data.toEntity())
                ApiResult.Success(Unit)
            }

            is ApiResult.HttpError -> result
            is ApiResult.NetworkError -> result
        }
    }
}
