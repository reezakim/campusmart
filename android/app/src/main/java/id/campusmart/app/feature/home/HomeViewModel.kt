package id.campusmart.app.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import id.campusmart.app.core.database.dao.CsDao
import id.campusmart.app.core.database.entity.PlaceEntity
import id.campusmart.app.core.database.entity.UserEntity
import id.campusmart.app.core.network.ApiResult
import id.campusmart.app.core.network.dto.WakeupFeedbackDto
import id.campusmart.app.data.BootstrapRepository
import id.campusmart.app.data.CommuteRepository
import id.campusmart.app.data.HabitRepository
import id.campusmart.app.data.RoutineRepository
import id.campusmart.app.data.ScheduleRepository
import id.campusmart.app.data.SettingsRepository
import id.campusmart.app.data.toDomain
import id.campusmart.app.domain.CachedRouteEstimate
import id.campusmart.app.domain.Estimator
import id.campusmart.app.domain.Insight
import id.campusmart.app.domain.InsightEngine
import id.campusmart.app.domain.InsightInput
import id.campusmart.app.domain.PlanCalculator
import id.campusmart.app.domain.RouteCommuteResolver
import id.campusmart.app.domain.WakeupFeedbackFormatter
import id.campusmart.app.domain.model.ClassSession
import id.campusmart.app.domain.model.CommuteOption
import id.campusmart.app.domain.model.DayPlan
import id.campusmart.app.domain.model.Estimate
import id.campusmart.app.domain.model.RoutineActivity
import id.campusmart.app.domain.model.Settings
import id.campusmart.app.domain.model.Trial
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

data class ActivityEstimateRow(val activity: RoutineActivity, val estimate: Estimate)

data class HomeUiState(
    val isLoading: Boolean = true,
    val userName: String = "kamu",
    val todayPlan: DayPlan? = null,
    val nextPlan: DayPlan? = null,
    val insights: List<Insight> = emptyList(),
    val activityEstimates: List<ActivityEstimateRow> = emptyList(),
    val commuteEstimate: Estimate? = null,
    val skipTomorrow: Boolean = false,
    val skipTomorrowBusy: Boolean = false,
    val todayWakeupFeedback: WakeupFeedbackDto? = null,
    val habitCompletedToday: Int = 0,
    val habitTotalToday: Int = 0,
    val habitStreak: Int = 0,
    val offline: Boolean = false,
    val message: String? = null,
)

private data class HomeCoreInputs(
    val classes: List<ClassSession>,
    val activities: List<RoutineActivity>,
    val trials: List<Trial>,
    val commutes: List<CommuteOption>,
    val settings: Settings,
)

private data class HomeAuxInputs(
    val places: List<PlaceEntity>,
    val routeEstimates: List<CachedRouteEstimate>,
    val skipDates: Set<LocalDate>,
    val user: UserEntity?,
)

private data class ComputedHomeSnapshot(
    val userName: String,
    val todayPlan: DayPlan?,
    val nextPlan: DayPlan?,
    val insights: List<Insight>,
    val activityEstimates: List<ActivityEstimateRow>,
    val commuteEstimate: Estimate,
    val skipTomorrow: Boolean,
    val skipDates: Set<LocalDate>,
    val userTimezone: String,
)

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(
    private val bootstrapRepository: BootstrapRepository,
    private val scheduleRepository: ScheduleRepository,
    private val routineRepository: RoutineRepository,
    private val commuteRepository: CommuteRepository,
    private val settingsRepository: SettingsRepository,
    private val habitRepository: HabitRepository,
    private val userFlow: Flow<UserEntity?>,
    private val dao: CsDao,
) : ViewModel() {
    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    @Volatile
    private var latestSkipDates: Set<LocalDate> = emptySet()

    @Volatile
    private var latestTimezone: String = "Asia/Jakarta"

    init {
        val coreFlow = combine(
            scheduleRepository.observeClasses(),
            routineRepository.observeActivities(),
            routineRepository.observeTrials(),
            commuteRepository.observeCommute(),
            settingsRepository.observeSettings(),
            ::HomeCoreInputs,
        )
        val auxFlow = combine(
            dao.observePlaces(),
            dao.observeRouteEstimates().map { list -> list.map { it.toDomain() } },
            settingsRepository.observeSkipDates(),
            userFlow,
            ::HomeAuxInputs,
        )

        viewModelScope.launch {
            combine(coreFlow, auxFlow) { core, aux -> core to aux }
                .mapLatest { (core, aux) -> computeSnapshot(core, aux) }
                .flowOn(Dispatchers.Default)
                .collect { snap ->
                    latestSkipDates = snap.skipDates
                    latestTimezone = snap.userTimezone
                    _state.value = _state.value.copy(
                        isLoading = false,
                        userName = snap.userName,
                        todayPlan = snap.todayPlan,
                        nextPlan = snap.nextPlan,
                        insights = snap.insights,
                        activityEstimates = snap.activityEstimates,
                        commuteEstimate = snap.commuteEstimate,
                        skipTomorrow = snap.skipTomorrow,
                    )
                }
        }
        viewModelScope.launch { refresh() }
    }

    fun refresh() = viewModelScope.launch {
        when (val result = bootstrapRepository.refresh()) {
            is ApiResult.Success -> _state.value = _state.value.copy(offline = false)
            is ApiResult.NetworkError -> _state.value = _state.value.copy(offline = true)
            is ApiResult.HttpError -> _state.value = _state.value.copy(message = result.message)
        }
        refreshHabitsSummary()
    }

    private suspend fun refreshHabitsSummary() {
        val today = LocalDate.now(zone())
        when (val res = habitRepository.fetchDashboard(today)) {
            is ApiResult.Success -> {
                val active = res.data.habits.filter { it.isActive }
                _state.value = _state.value.copy(
                    habitCompletedToday = active.count { it.completedToday },
                    habitTotalToday = active.size,
                    habitStreak = res.data.stats.currentStreak,
                    todayWakeupFeedback = res.data.todayWakeupFeedback,
                )
            }

            else -> Unit
        }
    }

    fun toggleSkipTomorrow() = viewModelScope.launch {
        if (_state.value.skipTomorrowBusy) return@launch
        val userZone = zone()
        val tomorrow = WakeupFeedbackFormatter.tomorrowInZone(userZone)
        val shouldSkip = tomorrow !in latestSkipDates
        _state.value = _state.value.copy(skipTomorrowBusy = true)
        when (val result = settingsRepository.setSkipDate(tomorrow, shouldSkip)) {
            is ApiResult.Success -> _state.value = _state.value.copy(
                skipTomorrowBusy = false,
                message = if (shouldSkip) "Alarm besok dilewati." else "Alarm besok diaktifkan kembali.",
            )

            is ApiResult.HttpError -> _state.value = _state.value.copy(skipTomorrowBusy = false, message = result.message)
            is ApiResult.NetworkError -> _state.value = _state.value.copy(
                skipTomorrowBusy = false,
                message = "Tidak ada koneksi. Perubahan belum tersimpan.",
            )
        }
    }

    fun recordWakeupFeedback(actualWakeTime: LocalTime, note: String? = null) = viewModelScope.launch {
        val userZone = zone()
        val today = LocalDate.now(userZone)
        val plannedLocal = _state.value.todayPlan?.wakeAt ?: LocalDateTime.of(today, LocalTime.of(5, 30))
        val actualLocal = LocalDateTime.of(today, actualWakeTime)
        val plannedInstant = plannedLocal.atZone(userZone).toInstant()
        val actualInstant = actualLocal.atZone(userZone).toInstant()

        when (val res = habitRepository.saveWakeupFeedback(today, plannedInstant, actualInstant, note)) {
            is ApiResult.Success -> _state.value = _state.value.copy(
                todayWakeupFeedback = res.data,
                message = "Catatan bangun tersimpan: ${WakeupFeedbackFormatter.formatDelta(res.data.delayMinutes)}.",
            )

            is ApiResult.HttpError -> _state.value = _state.value.copy(message = res.message)
            is ApiResult.NetworkError -> _state.value = _state.value.copy(message = "Tidak ada koneksi. Catatan bangun belum tersimpan.")
        }
    }

    fun messageShown() {
        _state.value = _state.value.copy(message = null)
    }

    private fun zone(): ZoneId = runCatching { ZoneId.of(latestTimezone) }
        .getOrDefault(ZoneId.of("Asia/Jakarta"))

    private fun computeSnapshot(core: HomeCoreInputs, aux: HomeAuxInputs): ComputedHomeSnapshot {
        val tz = aux.user?.timezone ?: "Asia/Jakarta"
        val zone = runCatching { ZoneId.of(tz) }.getOrDefault(ZoneId.of("Asia/Jakarta"))
        val now = LocalDateTime.now(zone)

        val estimateRows = core.activities.map { activity ->
            val activityTrials = core.trials.filter {
                it.subjectType == "activity" && it.subjectKey == activity.key
            }
            ActivityEstimateRow(activity, Estimator.estimate(activity.mode, activity.manualMinutes, activityTrials))
        }
        val primary = core.commutes.firstOrNull { it.isPrimary }
        val commuteTrials = core.trials.filter {
            it.subjectType == "commute" && it.subjectKey == (primary?.transport ?: "motorcycle")
        }
        val homePlace = aux.places.firstOrNull { it.kind == "home" }
        val campusPlace = aux.places.firstOrNull { it.kind == "campus" }
        val homeCoords = if (homePlace?.lat != null && homePlace.lng != null) homePlace.lat to homePlace.lng else null
        val campusCoords = if (campusPlace?.lat != null && campusPlace.lng != null) campusPlace.lat to campusPlace.lng else null
        val expectedRouteMode = primary?.transport?.let(RouteCommuteResolver::toRouteMode)
        val matchingRoute = expectedRouteMode?.let { mode ->
            aux.routeEstimates.firstOrNull { it.transportMode == mode }
        }
        val commuteEstimate = RouteCommuteResolver.resolve(
            primaryOption = primary,
            trials = commuteTrials,
            cachedRoute = matchingRoute,
            homeCoords = homeCoords,
            campusCoords = campusCoords,
            nowMs = System.currentTimeMillis(),
        )
        val calculator = PlanCalculator(
            core.classes,
            estimateRows.map { it.activity to it.estimate },
            commuteEstimate,
            core.settings,
            aux.skipDates,
        )
        val today = calculator.planFor(now.toLocalDate())
        val upcoming = calculator.nextPlans(now, 8)

        val insights = InsightEngine.generate(
            InsightInput(
                classes = core.classes,
                plans = upcoming,
                activities = estimateRows.map { it.activity to it.estimate },
                commute = primary?.let { it to commuteEstimate },
                commuteTrialCount = commuteTrials.count { it.kept },
                exactAlarmGranted = true,
                totalPrepMinutes = estimateRows.filter { it.activity.enabled }.sumOf { it.estimate.minutes },
                today = now.toLocalDate(),
            ),
        )

        return ComputedHomeSnapshot(
            userName = aux.user?.nickname?.takeIf { it.isNotBlank() } ?: aux.user?.name ?: "kamu",
            todayPlan = today,
            nextPlan = upcoming.firstOrNull(),
            insights = insights,
            activityEstimates = estimateRows,
            commuteEstimate = commuteEstimate,
            skipTomorrow = now.toLocalDate().plusDays(1) in aux.skipDates,
            skipDates = aux.skipDates,
            userTimezone = tz,
        )
    }
}
