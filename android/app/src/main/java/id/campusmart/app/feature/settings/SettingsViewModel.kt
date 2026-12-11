package id.campusmart.app.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import id.campusmart.app.core.network.ApiResult
import id.campusmart.app.data.AuthRepository
import id.campusmart.app.data.ProfileRepository
import id.campusmart.app.data.SettingsRepository
import id.campusmart.app.domain.model.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class SettingsUiState(
    val isLoading: Boolean = true,
    val name: String = "",
    val email: String = "",
    val nickname: String = "",
    val university: String = "",
    val faculty: String = "",
    val major: String = "",
    val semester: String = "",
    val timezone: String = "Asia/Jakarta",
    val homeLabel: String = "Rumah",
    val homeAddress: String = "",
    val campusLabel: String = "Kampus",
    val campusAddress: String = "",
    val campusBuilding: String = "",
    val settings: Settings = Settings(10, 0, 5),
    val message: String? = null,
    val fieldErrors: Map<String, String> = emptyMap(),
)

class SettingsViewModel(
    private val profileRepository: ProfileRepository,
    private val settingsRepository: SettingsRepository,
    private val authRepository: AuthRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(SettingsUiState())
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()

    private var loadedUser = false
    private var loadedPlaces = false

    init {
        viewModelScope.launch {
            profileRepository.observeUser().collect { user ->
                if (user != null && !loadedUser) {
                    loadedUser = true
                    _state.value = _state.value.copy(
                        isLoading = false,
                        name = user.name,
                        email = user.email,
                        nickname = user.nickname.orEmpty(),
                        university = user.university.orEmpty(),
                        faculty = user.faculty.orEmpty(),
                        major = user.major.orEmpty(),
                        semester = user.semester?.toString().orEmpty(),
                        timezone = user.timezone,
                    )
                }
            }
        }
        viewModelScope.launch {
            profileRepository.observePlaces().collect { places ->
                if (!loadedPlaces && places.isNotEmpty()) {
                    loadedPlaces = true
                    val home = places.firstOrNull { it.kind == "home" }
                    val campus = places.firstOrNull { it.kind == "campus" }
                    _state.value = _state.value.copy(
                        homeLabel = home?.label ?: _state.value.homeLabel,
                        homeAddress = home?.address.orEmpty(),
                        campusLabel = campus?.label ?: _state.value.campusLabel,
                        campusAddress = campus?.address.orEmpty(),
                        campusBuilding = campus?.building.orEmpty(),
                    )
                }
            }
        }
        viewModelScope.launch {
            settingsRepository.observeSettings().collect { settings ->
                _state.value = _state.value.copy(settings = settings)
            }
        }
        viewModelScope.launch { profileRepository.refreshMe() }
    }

    fun update(block: (SettingsUiState) -> SettingsUiState) {
        _state.value = block(_state.value).copy(message = null, fieldErrors = emptyMap())
    }

    fun saveProfile() = viewModelScope.launch {
        val s = _state.value
        val errors = mutableMapOf<String, String>()
        if (s.nickname.isNotBlank() && s.nickname.trim().length < 2) errors["nickname"] = "Nama panggilan minimal 2 huruf."
        if (s.university.isBlank()) errors["university"] = "Universitas wajib diisi."
        val semester = s.semester.toIntOrNull()
        if (semester != null && semester !in 1..14) errors["semester"] = "Semester harus 1 sampai 14."
        if (errors.isNotEmpty()) {
            _state.value = s.copy(fieldErrors = errors)
            return@launch
        }
        handle(
            profileRepository.updateProfile(
                nickname = s.nickname.trim().ifBlank { null },
                timezone = s.timezone,
                university = s.university.trim(),
                faculty = s.faculty.ifBlank { null },
                major = s.major.ifBlank { null },
                semester = semester,
            ),
        )
    }

    fun saveAddress() = viewModelScope.launch {
        val s = _state.value
        if (s.homeAddress.trim().length < 5) {
            _state.value = s.copy(fieldErrors = mapOf("home_address" to "Alamat rumah minimal 5 karakter."))
            return@launch
        }
        if (s.campusAddress.trim().length < 5) {
            _state.value = s.copy(fieldErrors = mapOf("campus_address" to "Alamat kampus minimal 5 karakter."))
            return@launch
        }
        handle(profileRepository.savePlace("home", s.homeLabel.ifBlank { "Rumah" }, s.homeAddress.trim(), null))
        handle(
            profileRepository.savePlace(
                "campus",
                s.campusLabel.ifBlank { "Kampus" },
                s.campusAddress.trim(),
                s.campusBuilding.ifBlank { null },
            ),
        )
        _state.value = _state.value.copy(message = "Alamat tersimpan.")
    }

    fun updateSettings(
        arriveEarly: Int? = null,
        trafficBuffer: Int? = null,
        wakeGrace: Int? = null,
        wakeAlarm: Boolean? = null,
        departAlarm: Boolean? = null,
        departReminder: Boolean? = null,
    ) = viewModelScope.launch {
        handle(
            settingsRepository.update(
                arriveEarly = arriveEarly,
                trafficBuffer = trafficBuffer,
                wakeGrace = wakeGrace,
                wakeAlarmEnabled = wakeAlarm,
                departAlarmEnabled = departAlarm,
                departReminderEnabled = departReminder,
            ),
        )
    }

    fun logout(onDone: () -> Unit) = viewModelScope.launch {
        authRepository.logout()
        onDone()
    }

    fun deleteAccount(onDone: () -> Unit) = viewModelScope.launch {
        handle(authRepository.deleteAccount("HAPUS"))
        if (_state.value.message == null) onDone()
    }

    fun messageShown() {
        _state.value = _state.value.copy(message = null)
    }

    private suspend fun handle(result: ApiResult<*>) {
        when (result) {
            is ApiResult.Success -> _state.value = _state.value.copy(message = "Perubahan tersimpan.", fieldErrors = emptyMap())
            is ApiResult.HttpError -> _state.value = _state.value.copy(message = result.message, fieldErrors = result.fieldErrors)
            is ApiResult.NetworkError -> _state.value = _state.value.copy(message = "Tidak ada koneksi. Perubahan belum tersimpan.")
        }
    }
}
