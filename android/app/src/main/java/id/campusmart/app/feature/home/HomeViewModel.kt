package id.campusmart.app.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import id.campusmart.app.core.database.entity.SettingsEntity
import id.campusmart.app.core.database.entity.UserEntity
import id.campusmart.app.core.network.ApiResult
import id.campusmart.app.data.BootstrapRepository
import id.campusmart.app.data.CommuteRepository
import id.campusmart.app.data.RoutineRepository
import id.campusmart.app.data.ScheduleRepository
import id.campusmart.app.data.SettingsRepository
import id.campusmart.app.domain.Estimator
import id.campusmart.app.domain.Insight
import id.campusmart.app.domain.InsightEngine
import id.campusmart.app.domain.InsightInput
import id.campusmart.app.domain.PlanCalculator
import id.campusmart.app.domain.model.ClassSession
import id.campusmart.app.domain.model.CommuteOption
import id.campusmart.app.domain.model.DayPlan
import id.campusmart.app.domain.model.Estimate
import id.campusmart.app.domain.model.RoutineActivity
import id.campusmart.app.domain.model.Settings
import id.campusmart.app.domain.model.Trial
import id.campusmart.app.domain.model.Mode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

data class ActivityEstimateRow(val activity: RoutineActivity, val estimate: Estimate)

data class HomeUiState(
    val isLoading: Boolean = true,
    val userName: String = "kamu",
    val todayPlan: DayPlan? = null,
    val nextPlan: DayPlan? = null,
    val insights: List<Insight> = emptyList(),
    val activityEstimates: List<ActivityEstimateRow> = emptyList(),
    val skipTomorrow: Boolean = false,
    val offline: Boolean = false,
    val message: String? = null,
)

class HomeViewModel(
    private val bootstrapRepository: BootstrapRepository,
    private val scheduleRepository: ScheduleRepository,
    private val routineRepository: RoutineRepository,
    private val commuteRepository: CommuteRepository,
    private val settingsRepository: SettingsRepository,
    private val userFlow: kotlinx.coroutines.flow.Flow<UserEntity?>,
    private val dao: id.campusmart.app.core.database.dao.CsDao,
) : ViewModel() {
    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    private var classes: List<ClassSession> = emptyList()
    private var activities: List<RoutineActivity> = emptyList()
    private var trials: List<Trial> = emptyList()
    private var commutes: List<CommuteOption> = emptyList()
    private var settings: Settings = Settings(10, 0, 5)
    private var skipDates: Set<LocalDate> = emptySet()
    private var user: UserEntity? = null
    private var loaded = 0

    init {
        viewModelScope.launch {
            scheduleRepository.observeClasses().collect { classes = it; recompute() }
        }
        viewModelScope.launch {
            routineRepository.observeActivities().collect { activities = it; recompute() }
        }
        viewModelScope.launch {
            routineRepository.observeTrials().collect { trials = it; recompute() }
        }
        viewModelScope.launch {
            commuteRepository.observeCommute().collect { commutes = it; recompute() }
        }
        viewModelScope.launch {
            settingsRepository.observeSettings().collect { settings = it; recompute() }
        }
        viewModelScope.launch {
            settingsRepository.observeSkipDates().collect { skipDates = it; recompute() }
        }
        viewModelScope.launch {
            userFlow.collect { user = it; loaded++; recompute() }
        }
        viewModelScope.launch { refresh() }
    }

    fun refresh() = viewModelScope.launch {
        when (val result = bootstrapRepository.refresh()) {
            is ApiResult.Success -> _state.value = _state.value.copy(offline = false)
            is ApiResult.NetworkError -> _state.value = _state.value.copy(offline = true)
            is ApiResult.HttpError -> _state.value = _state.value.copy(message = result.message)
        }
    }

    fun toggleSkipTomorrow() = viewModelScope.launch {
        val tomorrow = LocalDate.now(zone())
        when (val result = settingsRepository.setSkipDate(tomorrow, tomorrow !in skipDates)) {
            is ApiResult.HttpError -> _state.value = _state.value.copy(message = result.message)
            is ApiResult.NetworkError -> _state.value = _state.value.copy(message = "Tidak ada koneksi. Perubahan belum tersimpan.")
            else -> Unit
        }
    }

    fun messageShown() {
        _state.value = _state.value.copy(message = null)
    }

    private fun zone(): ZoneId = runCatching { ZoneId.of(user?.timezone ?: "Asia/Jakarta") }
        .getOrDefault(ZoneId.of("Asia/Jakarta"))

    private fun recompute() {
        val zone = zone()
        val now = LocalDateTime.now(zone)
        val estimateRows = activities.map { activity ->
            val activityTrials = trials.filter {
                it.subjectType == "activity" && it.subjectKey == activity.key
            }
            ActivityEstimateRow(activity, Estimator.estimate(activity.mode, activity.manualMinutes, activityTrials))
        }
        val primary = commutes.firstOrNull { it.isPrimary }
        val commuteTrials = trials.filter {
            it.subjectType == "commute" && it.subjectKey == (primary?.transport ?: "motorcycle")
        }
        val commuteEstimate = Estimator.estimate(
            primary?.mode ?: Mode.MANUAL,
            primary?.manualMinutes ?: 30,
            commuteTrials,
        )
        val calculator = PlanCalculator(classes, estimateRows.map { it.activity to it.estimate }, commuteEstimate, settings, skipDates)
        val today = calculator.planFor(now.toLocalDate())
        val upcoming = calculator.nextPlans(now, 8)

        val insights = InsightEngine.generate(
            InsightInput(
                classes = classes,
                plans = upcoming,
                activities = estimateRows.map { it.activity to it.estimate },
                commute = primary?.let { it to commuteEstimate },
                commuteTrialCount = commuteTrials.count { it.kept },
                exactAlarmGranted = true,
                totalPrepMinutes = estimateRows.filter { it.activity.enabled }.sumOf { it.estimate.minutes },
                today = now.toLocalDate(),
            ),
        )

        _state.value = _state.value.copy(
            isLoading = loaded == 0,
            userName = user?.nickname?.takeIf { it.isNotBlank() } ?: user?.name ?: "kamu",
            todayPlan = today,
            nextPlan = upcoming.firstOrNull(),
            insights = insights,
            activityEstimates = estimateRows,
            skipTomorrow = now.toLocalDate().plusDays(1) in skipDates,
        )
    }
}
