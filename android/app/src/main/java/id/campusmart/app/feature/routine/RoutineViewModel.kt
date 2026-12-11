package id.campusmart.app.feature.routine

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import id.campusmart.app.core.database.entity.SettingsEntity
import id.campusmart.app.core.network.ApiResult
import id.campusmart.app.data.CommuteRepository
import id.campusmart.app.data.RoutineRepository
import id.campusmart.app.data.SettingsRepository
import id.campusmart.app.data.TrialRepository
import id.campusmart.app.domain.Estimator
import id.campusmart.app.domain.model.CommuteOption
import id.campusmart.app.domain.model.Estimate
import id.campusmart.app.domain.model.Mode
import id.campusmart.app.domain.model.RoutineActivity
import id.campusmart.app.domain.model.Settings
import id.campusmart.app.domain.model.Trial
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class ActivityRow(
    val activity: RoutineActivity,
    val estimate: Estimate,
    val trials: List<Trial>,
)

data class CommuteRow(
    val option: CommuteOption,
    val estimate: Estimate,
    val trials: List<Trial>,
)

data class RoutineUiState(
    val isLoading: Boolean = true,
    val activities: List<ActivityRow> = emptyList(),
    val commutes: List<CommuteRow> = emptyList(),
    val settings: Settings = Settings(10, 0, 5),
    val message: String? = null,
    val history: HistoryState? = null,
)

data class HistoryState(
    val title: String,
    val subjectType: String,
    val subjectKey: String,
    val trials: List<Trial>,
)

class RoutineViewModel(
    private val routineRepository: RoutineRepository,
    private val commuteRepository: CommuteRepository,
    private val settingsRepository: SettingsRepository,
    private val trialRepository: TrialRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(RoutineUiState())
    val state: StateFlow<RoutineUiState> = _state.asStateFlow()

    private var activities: List<RoutineActivity> = emptyList()
    private var trials: List<Trial> = emptyList()
    private var commutes: List<CommuteOption> = emptyList()
    private var settings: Settings = Settings(10, 0, 5)
    private var loaded = false

    init {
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
            routineRepository.refresh()
            commuteRepository.refresh()
            settingsRepository.refreshSkipDates()
            loaded = true
            recompute()
        }
    }

    fun setMode(activity: RoutineActivity, trial: Boolean) = viewModelScope.launch {
        run(routineRepository.update(activity.key, mode = if (trial) "trial" else "manual"))
    }

    fun setMinutes(activity: RoutineActivity, minutes: Int) = viewModelScope.launch {
        run(routineRepository.update(activity.key, manualMinutes = minutes))
    }

    fun toggleEnabled(activity: RoutineActivity, enabled: Boolean) = viewModelScope.launch {
        run(routineRepository.update(activity.key, isEnabled = enabled))
    }

    fun addActivity(label: String, icon: String, minutes: Int) = viewModelScope.launch {
        run(routineRepository.add(label, icon, minutes))
    }

    fun deleteActivity(activity: RoutineActivity) = viewModelScope.launch {
        run(routineRepository.delete(activity.key))
    }

    fun addCommute(transport: String, mode: String, minutes: Int) = viewModelScope.launch {
        run(commuteRepository.save(transport, mode, minutes, commutes.isEmpty()))
    }

    fun updateCommute(option: CommuteOption, mode: String? = null, minutes: Int? = null) = viewModelScope.launch {
        run(
            commuteRepository.save(
                transport = option.transport,
                mode = mode ?: if (option.mode == Mode.TRIAL) "trial" else "manual",
                manualMinutes = minutes ?: option.manualMinutes,
                isPrimary = option.isPrimary,
            ),
        )
    }

    fun setPrimary(option: CommuteOption) = viewModelScope.launch {
        run(commuteRepository.save(option.transport, if (option.mode == Mode.TRIAL) "trial" else "manual", option.manualMinutes, true))
    }

    fun deleteCommute(option: CommuteOption) = viewModelScope.launch {
        run(commuteRepository.delete(option.transport))
    }

    fun updateSettings(arriveEarly: Int? = null, trafficBuffer: Int? = null, wakeGrace: Int? = null) = viewModelScope.launch {
        run(settingsRepository.update(arriveEarly = arriveEarly, trafficBuffer = trafficBuffer, wakeGrace = wakeGrace))
    }

    fun openHistory(title: String, subjectType: String, subjectKey: String) {
        val filtered = trials.filter { it.subjectType == subjectType && it.subjectKey == subjectKey }
        _state.value = _state.value.copy(history = HistoryState(title, subjectType, subjectKey, filtered))
    }

    fun closeHistory() {
        _state.value = _state.value.copy(history = null)
    }

    fun discardTrial(trial: Trial) = viewModelScope.launch {
        val uuid = trialUuid(trial) ?: return@launch
        run(trialRepository.updateStatus(uuid, "discarded"))
        _state.value.history?.let { openHistory(it.title, it.subjectType, it.subjectKey) }
    }

    fun deleteTrial(trial: Trial) = viewModelScope.launch {
        val uuid = trialUuid(trial) ?: return@launch
        run(trialRepository.delete(uuid))
        _state.value.history?.let { openHistory(it.title, it.subjectType, it.subjectKey) }
    }

    fun messageShown() {
        _state.value = _state.value.copy(message = null)
    }

    private fun trialUuid(trial: Trial): String? {
        // clientUuid disimpan pada entity, dicari lewat pasangan subjek + waktu selesai.
        return trial.clientUuid
    }

    private suspend fun run(result: ApiResult<*>) {
        when (result) {
            is ApiResult.NetworkError -> _state.value = _state.value.copy(message = "Tidak ada koneksi. Perubahan belum tersimpan.")
            is ApiResult.HttpError -> _state.value = _state.value.copy(message = result.message)
            else -> Unit
        }
        recompute()
    }

    private fun recompute() {
        val activityRows = activities.map { activity ->
            val related = trials.filter { it.subjectType == "activity" && it.subjectKey == activity.key }
            ActivityRow(
                activity = activity,
                estimate = Estimator.estimate(activity.mode, activity.manualMinutes, related),
                trials = related,
            )
        }
        val commuteRows = commutes.map { option ->
            val related = trials.filter { it.subjectType == "commute" && it.subjectKey == option.transport }
            CommuteRow(
                option = option,
                estimate = Estimator.estimate(option.mode, option.manualMinutes, related),
                trials = related,
            )
        }
        _state.value = _state.value.copy(
            isLoading = !loaded && activities.isEmpty(),
            activities = activityRows,
            commutes = commuteRows,
            settings = settings,
        )
        _state.value.history?.let { history ->
            val filtered = trials.filter { it.subjectType == history.subjectType && it.subjectKey == history.subjectKey }
            _state.value = _state.value.copy(history = history.copy(trials = filtered))
        }
    }
}
