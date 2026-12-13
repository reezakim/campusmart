package id.campusmart.app.feature.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import id.campusmart.app.core.database.entity.UserEntity
import id.campusmart.app.core.datastore.SessionStore
import id.campusmart.app.core.network.ApiResult
import id.campusmart.app.core.network.dto.UniversityCampusDto
import id.campusmart.app.core.network.dto.UniversityDto
import id.campusmart.app.data.ClassInput
import id.campusmart.app.data.CommuteRepository
import id.campusmart.app.data.ProfileRepository
import id.campusmart.app.data.RoutineRepository
import id.campusmart.app.data.ScheduleRepository
import id.campusmart.app.data.SettingsRepository
import id.campusmart.app.data.UniversityRepository
import id.campusmart.app.domain.Estimator
import id.campusmart.app.domain.Insight
import id.campusmart.app.domain.InsightEngine
import id.campusmart.app.domain.InsightInput
import id.campusmart.app.domain.PlanCalculator
import id.campusmart.app.domain.model.ClassSession
import id.campusmart.app.domain.model.CommuteOption
import id.campusmart.app.domain.model.DayPlan
import id.campusmart.app.domain.model.Estimate
import id.campusmart.app.domain.model.Mode
import id.campusmart.app.domain.model.RoutineActivity
import id.campusmart.app.domain.model.Settings
import id.campusmart.app.domain.model.Trial
import id.campusmart.app.feature.routine.ActivityRow
import id.campusmart.app.feature.routine.CommuteRow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

val onboardingOrder = listOf("profile", "address", "schedule", "routine", "commute", "summary")

data class OnboardingUiState(
    val step: String = "profile",
    val nickname: String = "",
    val universityId: Long? = null,
    val university: String = "",
    val manualUniversityMode: Boolean = false,
    val faculty: String = "",
    val major: String = "",
    val semester: String = "1",
    val timezone: String = "Asia/Jakarta",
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
    val classes: List<ClassSession> = emptyList(),
    val activities: List<ActivityRow> = emptyList(),
    val commutes: List<CommuteRow> = emptyList(),
    val settings: Settings = Settings(10, 0, 5),
    val plan: DayPlan? = null,
    val insights: List<Insight> = emptyList(),
    val saving: Boolean = false,
    val deletingClassId: Long? = null,
    val deleteClassError: String? = null,
    val message: String? = null,
    val fieldErrors: Map<String, String> = emptyMap(),
) {
    val stepIndex: Int get() = onboardingOrder.indexOf(step).coerceAtLeast(0)
    val classCount: Int get() = classes.size
}

class OnboardingViewModel(
    initialStep: String,
    private val profileRepository: ProfileRepository,
    private val universityRepository: UniversityRepository,
    private val scheduleRepository: ScheduleRepository,
    private val routineRepository: RoutineRepository,
    private val commuteRepository: CommuteRepository,
    private val settingsRepository: SettingsRepository,
    private val sessionStore: SessionStore,
) : ViewModel() {
    private val _state = MutableStateFlow(
        OnboardingUiState(step = if (initialStep in onboardingOrder) initialStep else "profile"),
    )
    val state: StateFlow<OnboardingUiState> = _state.asStateFlow()

    private var user: UserEntity? = null
    private var classes: List<ClassSession> = emptyList()
    private var activities: List<RoutineActivity> = emptyList()
    private var trials: List<Trial> = emptyList()
    private var commutes: List<CommuteOption> = emptyList()
    private var settings: Settings = Settings(10, 0, 5)
    private var formLoaded = false

    init {
        viewModelScope.launch {
            profileRepository.observeUser().collect { entity ->
                user = entity
                if (entity != null && !formLoaded) {
                    formLoaded = true
                    _state.value = _state.value.copy(
                        nickname = entity.nickname ?: entity.name.substringBefore(" "),
                        universityId = entity.universityId,
                        university = entity.university.orEmpty(),
                        manualUniversityMode = entity.universityId == null && !entity.university.isNullOrBlank(),
                        faculty = entity.faculty.orEmpty(),
                        major = entity.major.orEmpty(),
                        semester = (entity.semester ?: 1).toString(),
                        timezone = entity.timezone,
                    )
                    entity.universityId?.let { loadCampuses(it) }
                }
            }
        }
        viewModelScope.launch {
            profileRepository.observePlaces().collect { places ->
                val home = places.firstOrNull { it.kind == "home" }
                val campus = places.firstOrNull { it.kind == "campus" }
                _state.value = _state.value.copy(
                    homeLabel = home?.label ?: _state.value.homeLabel,
                    homeAddress = if (_state.value.homeAddress.isBlank()) home?.address.orEmpty() else _state.value.homeAddress,
                    homeLat = _state.value.homeLat ?: home?.lat,
                    homeLng = _state.value.homeLng ?: home?.lng,
                    homeCoordinateSource = _state.value.homeCoordinateSource ?: home?.coordinateSource,
                    campusLabel = campus?.label ?: _state.value.campusLabel,
                    campusAddress = if (_state.value.campusAddress.isBlank()) campus?.address.orEmpty() else _state.value.campusAddress,
                    campusBuilding = if (_state.value.campusBuilding.isBlank()) campus?.building.orEmpty() else _state.value.campusBuilding,
                    campusLat = _state.value.campusLat ?: campus?.lat,
                    campusLng = _state.value.campusLng ?: campus?.lng,
                    campusCoordinateSource = _state.value.campusCoordinateSource ?: campus?.coordinateSource,
                    selectedCampusId = _state.value.selectedCampusId ?: campus?.universityCampusId,
                )
            }
        }
        viewModelScope.launch { scheduleRepository.observeClasses().collect { classes = it; recompute() } }
        viewModelScope.launch { routineRepository.observeActivities().collect { activities = it; recompute() } }
        viewModelScope.launch { routineRepository.observeTrials().collect { trials = it; recompute() } }
        viewModelScope.launch { commuteRepository.observeCommute().collect { commutes = it; recompute() } }
        viewModelScope.launch { settingsRepository.observeSettings().collect { settings = it; recompute() } }
        viewModelScope.launch {
            profileRepository.refreshMe()
            profileRepository.refreshPlaces()
            scheduleRepository.refresh()
            routineRepository.refresh()
            commuteRepository.refresh()
        }
    }

    private fun loadCampuses(universityId: Long) = viewModelScope.launch {
        when (val result = universityRepository.campuses(universityId)) {
            is ApiResult.Success -> _state.value = _state.value.copy(verifiedCampuses = result.data)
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

    fun updateField(block: (OnboardingUiState) -> OnboardingUiState) {
        _state.value = block(_state.value).copy(message = null, fieldErrors = emptyMap())
    }

    fun saveProfile(onNext: (String) -> Unit) = viewModelScope.launch {
        val s = _state.value
        if (s.saving) return@launch
        val errors = mutableMapOf<String, String>()
        if (s.nickname.trim().length < 2) errors["nickname"] = "Nama panggilan minimal 2 huruf."
        if (s.university.trim().isBlank()) errors["university"] = "Universitas wajib diisi."
        val semester = s.semester.toIntOrNull()
        if (semester == null || semester !in 1..14) errors["semester"] = "Semester harus 1 sampai 14."
        if (errors.isNotEmpty()) {
            _state.value = s.copy(fieldErrors = errors)
            return@launch
        }
        _state.value = s.copy(saving = true, message = null, fieldErrors = emptyMap())
        val saved = profileRepository.updateProfile(
            nickname = s.nickname.trim(),
            timezone = s.timezone,
            university = s.university.trim(),
            universityId = if (s.manualUniversityMode) null else s.universityId,
            faculty = s.faculty.ifBlank { null },
            major = s.major.ifBlank { null },
            semester = semester,
        )
        if (saved !is ApiResult.Success) {
            handleError(saved)
            return@launch
        }
        advanceToStep("address", onNext)
    }

    fun saveAddress(onNext: (String) -> Unit) = viewModelScope.launch {
        val s = _state.value
        if (s.saving) return@launch
        val errors = mutableMapOf<String, String>()
        if (s.homeAddress.trim().length < 5) errors["home_address"] = "Alamat rumah minimal 5 karakter."
        if (s.campusAddress.trim().length < 5) errors["campus_address"] = "Alamat kampus minimal 5 karakter."
        if (errors.isNotEmpty()) {
            _state.value = s.copy(fieldErrors = errors)
            return@launch
        }
        _state.value = s.copy(saving = true, message = null, fieldErrors = emptyMap())
        val home = profileRepository.savePlace(
            kind = "home",
            label = s.homeLabel.ifBlank { "Rumah" },
            address = s.homeAddress.trim(),
            building = null,
            lat = s.homeLat,
            lng = s.homeLng,
            coordinateSource = s.homeCoordinateSource,
        )
        if (home !is ApiResult.Success) {
            handleError(home)
            return@launch
        }
        val campus = profileRepository.savePlace(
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
        if (campus !is ApiResult.Success) {
            handleError(campus)
            return@launch
        }
        advanceToStep("schedule", onNext)
    }

    fun saveClass(input: ClassInput, onSaved: () -> Unit) = viewModelScope.launch {
        when (val result = scheduleRepository.save(input)) {
            is ApiResult.Success -> {
                onSaved()
                _state.value = _state.value.copy(message = result.data.firstOrNull()?.message ?: "Kelas disimpan.")
            }

            is ApiResult.HttpError -> _state.value = _state.value.copy(message = result.message, fieldErrors = result.fieldErrors)
            is ApiResult.NetworkError -> _state.value = _state.value.copy(message = "Tidak ada koneksi. Perubahan belum tersimpan.")
        }
    }

    fun deleteClass(id: Long, onDeleted: () -> Unit = {}) = viewModelScope.launch {
        if (_state.value.deletingClassId != null) return@launch
        _state.value = _state.value.copy(deletingClassId = id, deleteClassError = null)
        when (val result = scheduleRepository.delete(id)) {
            is ApiResult.Success -> {
                _state.value = _state.value.copy(deletingClassId = null, deleteClassError = null, message = "Kelas dihapus.")
                onDeleted()
            }

            is ApiResult.HttpError -> _state.value = _state.value.copy(deletingClassId = null, deleteClassError = result.message)
            is ApiResult.NetworkError -> _state.value = _state.value.copy(deletingClassId = null, deleteClassError = "Tidak ada koneksi. Kelas gagal dihapus.")
        }
    }

    fun clearDeleteClassError() {
        _state.value = _state.value.copy(deleteClassError = null)
    }

    fun advanceFromSchedule(onNext: (String) -> Unit) = viewModelScope.launch {
        if (_state.value.saving) return@launch
        if (classes.isEmpty()) {
            _state.value = _state.value.copy(message = "Tambah minimal satu kelas dulu ya.")
            return@launch
        }
        _state.value = _state.value.copy(saving = true, message = null, fieldErrors = emptyMap())
        advanceToStep("routine", onNext)
    }

    fun advanceFromRoutine(onNext: (String) -> Unit) = viewModelScope.launch {
        if (_state.value.saving) return@launch
        _state.value = _state.value.copy(saving = true, message = null, fieldErrors = emptyMap())
        advanceToStep("commute", onNext)
    }

    fun advanceFromCommute(onNext: (String) -> Unit) = viewModelScope.launch {
        if (_state.value.saving) return@launch
        if (commutes.none { it.isPrimary }) {
            _state.value = _state.value.copy(message = "Pilih satu moda perjalanan sebagai utama.")
            return@launch
        }
        _state.value = _state.value.copy(saving = true, message = null, fieldErrors = emptyMap())
        advanceToStep("summary", onNext)
    }

    fun finish(onDone: suspend () -> Unit) = viewModelScope.launch {
        if (_state.value.saving) return@launch
        _state.value = _state.value.copy(saving = true, message = null, fieldErrors = emptyMap())
        when (val result = profileRepository.updateOnboarding("done")) {
            is ApiResult.Success -> {
                sessionStore.updateOnboardingStep("done")
                _state.value = _state.value.copy(saving = false)
                onDone()
            }

            else -> handleError(result)
        }
    }

    fun setActivityMode(activity: RoutineActivity, trial: Boolean) = viewModelScope.launch {
        routineRepository.update(activity.key, mode = if (trial) "trial" else "manual")
    }

    fun setActivityMinutes(activity: RoutineActivity, minutes: Int) = viewModelScope.launch {
        routineRepository.update(activity.key, manualMinutes = minutes)
    }

    fun addActivity(label: String, minutes: Int) = viewModelScope.launch {
        when (val result = routineRepository.add(label, "custom", minutes)) {
            is ApiResult.HttpError -> _state.value = _state.value.copy(message = result.message)
            is ApiResult.NetworkError -> _state.value = _state.value.copy(message = "Tidak ada koneksi. Perubahan belum tersimpan.")
            else -> Unit
        }
    }

    fun addCommute(transport: String, minutes: Int) = viewModelScope.launch {
        commuteRepository.save(transport, "manual", minutes, commutes.isEmpty())
    }

    fun setPrimaryCommute(option: CommuteOption) = viewModelScope.launch {
        commuteRepository.save(option.transport, if (option.mode == Mode.TRIAL) "trial" else "manual", option.manualMinutes, true)
    }

    fun updateCommute(option: CommuteOption, mode: String?, minutes: Int?) = viewModelScope.launch {
        commuteRepository.save(
            option.transport,
            mode ?: if (option.mode == Mode.TRIAL) "trial" else "manual",
            minutes ?: option.manualMinutes,
            option.isPrimary,
        )
    }

    fun messageShown() {
        _state.value = _state.value.copy(message = null)
    }

    private suspend fun advanceToStep(next: String, onNext: (String) -> Unit) {
        when (val result = profileRepository.updateOnboarding(next)) {
            is ApiResult.Success -> {
                sessionStore.updateOnboardingStep(next)
                _state.value = _state.value.copy(saving = false, message = null, fieldErrors = emptyMap())
                onNext(next)
            }

            else -> handleError(result)
        }
    }

    private fun handleError(result: ApiResult<*>) {
        when (result) {
            is ApiResult.HttpError -> _state.value = _state.value.copy(message = result.message, fieldErrors = result.fieldErrors, saving = false)
            is ApiResult.NetworkError -> _state.value = _state.value.copy(message = "Tidak ada koneksi. Coba lagi.", saving = false)
            is ApiResult.Success -> _state.value = _state.value.copy(saving = false)
        }
    }

    private fun zone(): ZoneId = runCatching { ZoneId.of(user?.timezone ?: "Asia/Jakarta") }
        .getOrDefault(ZoneId.of("Asia/Jakarta"))

    private fun recompute() {
        val activityRows = activities.map { activity ->
            val related = trials.filter { it.subjectType == "activity" && it.subjectKey == activity.key }
            ActivityRow(activity, Estimator.estimate(activity.mode, activity.manualMinutes, related), related)
        }
        val commuteRows = commutes.map { option ->
            val related = trials.filter { it.subjectType == "commute" && it.subjectKey == option.transport }
            CommuteRow(option, Estimator.estimate(option.mode, option.manualMinutes, related), related)
        }

        val primary = commutes.firstOrNull { it.isPrimary }
        val commuteEstimate = Estimator.estimate(primary?.mode ?: Mode.MANUAL, primary?.manualMinutes ?: 30, emptyList())
        val calculator = PlanCalculator(classes, activityRows.map { it.activity to it.estimate }, commuteEstimate, settings, emptySet())
        val now = LocalDateTime.now(zone())
        val plan = calculator.nextPlans(now, 8).firstOrNull()
        val insights = InsightEngine.generate(
            InsightInput(
                classes = classes,
                plans = calculator.nextPlans(now, 8),
                activities = activityRows.map { it.activity to it.estimate },
                commute = primary?.let { it to commuteEstimate },
                commuteTrialCount = 0,
                exactAlarmGranted = true,
                totalPrepMinutes = activityRows.filter { it.activity.enabled }.sumOf { it.estimate.minutes },
                today = LocalDate.now(zone()),
            ),
        )

        _state.value = _state.value.copy(
            classes = classes,
            activities = activityRows,
            commutes = commuteRows,
            settings = settings,
            plan = plan,
            insights = insights,
        )
    }
}
