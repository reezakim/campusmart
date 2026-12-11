package id.campusmart.app.data

import id.campusmart.app.core.database.dao.CsDao
import id.campusmart.app.core.network.ApiResult
import id.campusmart.app.core.network.ApiService
import id.campusmart.app.core.network.dto.OnboardingRequest
import id.campusmart.app.core.network.dto.PlaceRequest
import id.campusmart.app.core.network.dto.ProfileUpdateDto
import id.campusmart.app.core.network.dto.UpdateProfileRequest
import id.campusmart.app.core.network.safeApiCall
import kotlinx.coroutines.flow.Flow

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

    suspend fun updateProfile(
        nickname: String?,
        timezone: String?,
        university: String?,
        faculty: String?,
        major: String?,
        semester: Int?,
    ): ApiResult<Unit> {
        val profile = if (university != null) {
            ProfileUpdateDto(university, faculty, major, semester)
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

    suspend fun savePlace(kind: String, label: String, address: String, building: String?): ApiResult<Unit> {
        return when (val result = safeApiCall { api.putPlace(kind, PlaceRequest(label, address, building)) }) {
            is ApiResult.Success -> {
                dao.upsertPlace(result.data.data.toEntity())
                ApiResult.Success(Unit)
            }

            is ApiResult.HttpError -> result
            is ApiResult.NetworkError -> result
        }
    }
}
