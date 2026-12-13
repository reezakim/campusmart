package id.campusmart.app.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import id.campusmart.app.core.TimeFormatMode
import id.campusmart.app.core.datastore.SessionStore
import id.campusmart.app.core.network.ApiResult
import id.campusmart.app.core.network.dto.UniversityCampusDto
import id.campusmart.app.core.network.dto.UniversityDto
import id.campusmart.app.data.AuthRepository
import id.campusmart.app.data.ProfileRepository
import id.campusmart.app.data.SettingsRepository
import id.campusmart.app.data.UniversityRepository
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
    val universityId: Long? = null,
    val university: String = "",
    val manualUniversityMode: Boolean = false,
    val faculty: String = "",
    val major: String = "",
    val semester: String = "",
    val timezone: String = "Asia/Jakarta",
    val timeFormat: TimeFormatMode = TimeFormatMode.SYSTEM,
    val homeLabel: String = "Rumah",
    val homeAddress: String = "",
    val homeLat: Double? = null,
    val homeLng: Double? = null,
    val homeCoordinateSource: String? = null,
    val campusLabel: String = "Kampus",
    val campusAddress: String = "",
    val campusBuilding: String = "",
    val campusLat: Double? = null,
    val campusLng: Double? = null,
    val campusCoordinateSource: String? = null,
    val selectedCampusId: Long? = null,
    val verifiedCampuses: List<UniversityCampusDto> = emptyList(),
    val settings: Settings = Settings(10, 0, 5),
    val savingProfile: Boolean = false,
    val savingAddress: Boolean = false,
    val message: String? = null,
    val fieldErrors: Map<String, String> = emptyMap(),
)

class SettingsViewModel(
    private val profileRepository: ProfileRepository,
    private val universityRepository: UniversityRepository,
    private val settingsRepository: SettingsRepository,
    private val authRepository: AuthRepository,
    private val sessionStore: SessionStore,
) : ViewModel() {
    private val _state = MutableStateFlow(SettingsUiState(timeFormat = sessionStore.timeFormatCache))
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()

    private var loadedUser = false
    private var loadedPlaces = false

    init {
        viewModelScope.launch {
            sessionStore.timeFormat.collect { mode ->
                _state.value = _state.value.copy(timeFormat = mode)
            }
        }
        viewModelScope.launch {
            profileRepository.observeUser().collect { user ->
                if (user != null && !loadedUser) {
                    loadedUser = true
                    _state.value = _state.value.copy(
                        isLoading = false,
                        name = user.name,
                        email = user.email,
                        nickname = user.nickname.orEmpty(),
                        universityId = user.universityId,
                        university = user.university.orEmpty(),
                        manualUniversityMode = user.universityId == null && !user.university.isNullOrBlank(),
                        faculty = user.faculty.orEmpty(),
                        major = user.major.orEmpty(),
                        semester = user.semester?.toString().orEmpty(),
                        timezone = user.timezone,
                    )
                    user.universityId?.let { loadCampuses(it) }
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
                        homeLat = home?.lat,
                        homeLng = home?.lng,
                        homeCoordinateSource = home?.coordinateSource,
                        campusLabel = campus?.label ?: _state.value.campusLabel,
                        campusAddress = campus?.address.orEmpty(),
                        campusBuilding = campus?.building.orEmpty(),
                        campusLat = campus?.lat,
                        campusLng = campus?.lng,
                        campusCoordinateSource = campus?.coordinateSource,
                        selectedCampusId = campus?.universityCampusId,
                    )
                }
            }
        }
        viewModelScope.launch {
            settingsRepository.observeSettings().collect { settings ->
                _state.value = _state.value.copy(settings = settings)
            }
        }
        viewModelScope.launch {
            profileRepository.refreshMe()
            profileRepository.refreshPlaces()
        }
    }

    private fun loadCampuses(universityId: Long) = viewModelScope.launch {
        when (val res = universityRepository.campuses(universityId)) {
            is ApiResult.Success -> _state.value = _state.value.copy(verifiedCampuses = res.data)
            else -> _state.value = _state.value.copy(verifiedCampuses = emptyList())
        }
    }

    fun selectUniversity(uni: UniversityDto) {
        _state.value = _state.value.copy(
            universityId = uni.id,
            university = uni.name,
            manualUniversityMode = false,
            selectedCampusId = null,
            verifiedCampuses = emptyList(),
            fieldErrors = emptyMap(),
            message = null,
        )
        loadCampuses(uni.id)
    }

    fun selectVerifiedCampus(campus: UniversityCampusDto) {
        _state.value = _state.value.copy(
            selectedCampusId = campus.id,
            campusLabel = campus.name.take(30),
            campusAddress = campus.address ?: _state.value.campusAddress,
            campusLat = campus.lat,
            campusLng = campus.lng,
            campusCoordinateSource = if (campus.lat != null && campus.lng != null) "catalog_campus" else null,
            fieldErrors = emptyMap(),
        )
    }

    fun setTimeFormat(mode: TimeFormatMode) = viewModelScope.launch {
        sessionStore.updateTimeFormat(mode)
        _state.value = _state.value.copy(timeFormat = mode, message = "Format jam diperbarui.")
    }

    fun update(block: (SettingsUiState) -> SettingsUiState) {
        _state.value = block(_state.value).copy(message = null, fieldErrors = emptyMap())
    }

    fun saveProfile() = viewModelScope.launch {
        val s = _state.value
        if (s.savingProfile) return@launch
        val errors = mutableMapOf<String, String>()
        if (s.nickname.isNotBlank() && s.nickname.trim().length < 2) errors["nickname"] = "Nama panggilan minimal 2 huruf."
        if (s.university.isBlank()) errors["university"] = "Universitas wajib diisi."
        val semester = s.semester.toIntOrNull()
        if (semester != null && semester !in 1..14) errors["semester"] = "Semester harus 1 sampai 14."
        if (errors.isNotEmpty()) {
            _state.value = s.copy(fieldErrors = errors)
            return@launch
        }
        _state.value = s.copy(savingProfile = true)
        val result = profileRepository.updateProfile(
            nickname = s.nickname.trim().ifBlank { null },
            timezone = s.timezone,
            university = s.university.trim(),
            universityId = if (s.manualUniversityMode) null else s.universityId,
            faculty = s.faculty.ifBlank { null },
            major = s.major.ifBlank { null },
            semester = semester,
        )
        _state.value = _state.value.copy(savingProfile = false)
        handle(result)
    }

    fun saveAddress() = viewModelScope.launch {
        val s = _state.value
        if (s.savingAddress) return@launch
        if (s.homeAddress.trim().length < 5) {
            _state.value = s.copy(fieldErrors = mapOf("home_address" to "Alamat rumah minimal 5 karakter."))
            return@launch
        }
        if (s.campusAddress.trim().length < 5) {
            _state.value = s.copy(fieldErrors = mapOf("campus_address" to "Alamat kampus minimal 5 karakter."))
            return@launch
        }
        _state.value = s.copy(savingAddress = true)
        val homeResult = profileRepository.savePlace(
            kind = "home",
            label = s.homeLabel.ifBlank { "Rumah" },
            address = s.homeAddress.trim(),
            building = null,
            lat = s.homeLat,
            lng = s.homeLng,
            coordinateSource = s.homeCoordinateSource,
        )
        if (homeResult !is ApiResult.Success) {
            _state.value = _state.value.copy(savingAddress = false)
            handle(homeResult)
            return@launch
        }
        val campusResult = profileRepository.savePlace(
            kind = "campus",
            label = s.campusLabel.ifBlank { "Kampus" },
            address = s.campusAddress.trim(),
            building = s.campusBuilding.ifBlank { null },
            lat = s.campusLat,
            lng = s.campusLng,
            coordinateSource = s.campusCoordinateSource,
            universityId = if (s.manualUniversityMode) null else s.universityId,
            universityCampusId = s.selectedCampusId,
        )
        _state.value = _state.value.copy(savingAddress = false)
        if (campusResult is ApiResult.Success) {
            _state.value = _state.value.copy(message = "Alamat dan koordinat tersimpan.", fieldErrors = emptyMap())
        } else {
            handle(campusResult)
        }
    }

    fun updateSettings(
        arriveEarly: Int? = null,
        trafficBuffer: Int? = null,
        wakeGrace: Int? = null,
        wakeAlarm: Boolean? = null,
        departAlarm: Boolean? = null,
        departReminder: Boolean? = null,
        routeHistoryOptIn: Boolean? = null,
    ) = viewModelScope.launch {
        handle(
            settingsRepository.update(
                arriveEarly = arriveEarly,
                trafficBuffer = trafficBuffer,
                wakeGrace = wakeGrace,
                wakeAlarmEnabled = wakeAlarm,
                departAlarmEnabled = departAlarm,
                departReminderEnabled = departReminder,
                routeHistoryOptIn = routeHistoryOptIn,
            ),
        )
    }

    fun logout(onDone: () -> Unit) = viewModelScope.launch {
        authRepository.logout()
        onDone()
    }

    fun deleteAccount(onDone: () -> Unit) = viewModelScope.launch {
        when (val result = authRepository.deleteAccount("HAPUS")) {
            is ApiResult.Success -> onDone()
            else -> handle(result)
        }
    }

    fun messageShown() {
        _state.value = _state.value.copy(message = null)
    }

    private fun handle(result: ApiResult<*>) {
        when (result) {
            is ApiResult.Success -> _state.value = _state.value.copy(message = "Perubahan tersimpan.", fieldErrors = emptyMap())
            is ApiResult.HttpError -> _state.value = _state.value.copy(message = result.message, fieldErrors = result.fieldErrors)
            is ApiResult.NetworkError -> _state.value = _state.value.copy(message = "Tidak ada koneksi. Perubahan belum tersimpan.")
        }
    }
}
