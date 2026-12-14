package id.campusmart.app.data

import id.campusmart.app.alarm.AlarmScheduler
import id.campusmart.app.core.database.dao.CsDao
import id.campusmart.app.core.datastore.SessionStore
import id.campusmart.app.core.network.ApiResult
import id.campusmart.app.core.network.ApiService
import id.campusmart.app.core.network.dto.DeleteAccountRequest
import id.campusmart.app.core.network.dto.EmailLoginRequest
import id.campusmart.app.core.network.dto.EmailRegisterRequest
import id.campusmart.app.core.network.dto.GoogleLoginData
import id.campusmart.app.core.network.dto.GoogleLoginRequest
import id.campusmart.app.core.network.dto.UserDto
import id.campusmart.app.core.network.safeApiCall

class AuthRepository(
    private val api: ApiService,
    private val sessionStore: SessionStore,
    private val dao: CsDao,
    private val alarmScheduler: AlarmScheduler,
) {
    val hasSession: Boolean get() = !sessionStore.tokenCache.isNullOrBlank()

    suspend fun loginWithGoogle(idToken: String, deviceName: String): ApiResult<UserDto> =
        handleAuthResponse(safeApiCall { api.googleLogin(GoogleLoginRequest(idToken, deviceName)) })

    suspend fun loginWithEmail(email: String, password: String, deviceName: String): ApiResult<UserDto> =
        handleAuthResponse(safeApiCall { api.emailLogin(EmailLoginRequest(email.trim(), password, deviceName)) })

    suspend fun registerWithEmail(
        name: String,
        email: String,
        password: String,
        passwordConfirmation: String,
        deviceName: String,
    ): ApiResult<UserDto> = handleAuthResponse(
        safeApiCall {
            api.emailRegister(
                EmailRegisterRequest(
                    name = name.trim(),
                    email = email.trim(),
                    password = password,
                    passwordConfirmation = passwordConfirmation,
                    deviceName = deviceName,
                ),
            )
        },
    )

    private suspend fun handleAuthResponse(
        result: ApiResult<id.campusmart.app.core.network.dto.DataResponse<GoogleLoginData>>,
    ): ApiResult<UserDto> = when (result) {
        is ApiResult.Success -> {
            val data = result.data.data
            sessionStore.saveSession(data.token, data.user.id, data.user.name, data.user.onboardingStep)
            dao.upsertUser(data.user.toEntity())
            data.user.settings?.let { dao.upsertSettings(it.toEntity()) }
            ApiResult.Success(data.user)
        }

        is ApiResult.HttpError -> result
        is ApiResult.NetworkError -> result
    }

    suspend fun refreshMe(): ApiResult<UserDto> {
        return when (val result = safeApiCall { api.me() }) {
            is ApiResult.Success -> {
                val user = result.data.data
                sessionStore.updateOnboardingStep(user.onboardingStep)
                dao.upsertUser(user.toEntity())
                user.settings?.let { dao.upsertSettings(it.toEntity()) }
                ApiResult.Success(user)
            }

            is ApiResult.HttpError -> {
                if (result.code == 401) clearLocalSession()
                result
            }

            is ApiResult.NetworkError -> result
        }
    }

    suspend fun logout() {
        safeApiCall { api.logout() }
        clearLocalSession()
    }

    suspend fun deleteAccount(confirm: String): ApiResult<Unit> {
        return when (val result = safeApiCall { api.deleteAccount(DeleteAccountRequest(confirm)) }) {
            is ApiResult.Success -> {
                clearLocalSession()
                ApiResult.Success(Unit)
            }

            is ApiResult.HttpError -> result
            is ApiResult.NetworkError -> result
        }
    }

    suspend fun clearLocalSession() {
        dao.clearAll()
        sessionStore.clear()
    }
}
