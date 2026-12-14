package id.campusmart.app.feature.trial

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import id.campusmart.app.core.database.dao.CsDao
import id.campusmart.app.core.database.entity.TrialEntity
import id.campusmart.app.core.network.ApiResult
import id.campusmart.app.data.CommuteRepository
import id.campusmart.app.data.RoutineRepository
import id.campusmart.app.data.TrialRepository
import id.campusmart.app.domain.Estimator
import id.campusmart.app.domain.model.CommuteOption
import id.campusmart.app.domain.model.Estimate
import id.campusmart.app.domain.model.EstimateSource
import id.campusmart.app.domain.model.Mode
import id.campusmart.app.domain.model.RoutineActivity
import id.campusmart.app.domain.model.Trial
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

internal object TrialElapsedTicker {
    fun elapsedSeconds(startedAtMs: Long, nowMs: Long): Long =
        ((nowMs - startedAtMs) / 1000L).coerceAtLeast(0L)
}

data class TrialSubject(val key: String, val label: String)

data class TrialUiState(
    val loading: Boolean = true,
    val subjectType: String = "activity",
    val subjects: List<TrialSubject> = emptyList(),
    val index: Int = 0,
    val startedAt: Long? = null,
    val elapsedSeconds: Long = 0,
    val estimate: Estimate = Estimate(0, EstimateSource.NOT_TESTED, 0),
    val lastTrial: TrialEntity? = null,
    val askConfirm: Boolean = false,
    val finished: Boolean = false,
    val message: String? = null,
) {
    val current: TrialSubject? get() = subjects.getOrNull(index)
    val total: Int get() = subjects.size
}

@OptIn(ExperimentalCoroutinesApi::class)
class TrialViewModel(
    private val trialRepository: TrialRepository,
    private val routineRepository: RoutineRepository,
    private val commuteRepository: CommuteRepository,
    private val dao: CsDao,
    private val subjectType: String,
) : ViewModel() {
    private val _state = MutableStateFlow(TrialUiState(subjectType = subjectType))
    val state: StateFlow<TrialUiState> = _state.asStateFlow()

    private var activities: List<RoutineActivity> = emptyList()
    private var trials: List<Trial> = emptyList()
    private var commutes: List<CommuteOption> = emptyList()

    init {
        viewModelScope.launch {
            routineRepository.observeActivities().collect { activities = it; computeSubjects() }
        }
        viewModelScope.launch {
            routineRepository.observeTrials().collect { trials = it; updateEstimate() }
        }
        viewModelScope.launch {
            commuteRepository.observeCommute().collect { commutes = it; computeSubjects() }
        }
        viewModelScope.launch {
            trialRepository.observeActiveTimer().collect { timer ->
                if (timer != null && timer.subjectType == subjectType) {
                    _state.value = _state.value.copy(startedAt = timer.startedAt, elapsedSeconds = (System.currentTimeMillis() - timer.startedAt) / 1000)
                } else if (_state.value.startedAt != null && !_state.value.askConfirm && !_state.value.finished) {
                    _state.value = _state.value.copy(startedAt = null)
                }
            }
        }
        viewModelScope.launch {
            routineRepository.refresh()
            commuteRepository.refresh()
            trialRepository.refresh(subjectType)
            _state.value = _state.value.copy(loading = false)
            computeSubjects()
        }
        // Conditional ticker: zero wakeups when stopwatch is idle (startedAt == null).
        viewModelScope.launch {
            _state
                .map { it.startedAt }
                .distinctUntilChanged()
                .flatMapLatest { started ->
                    if (started == null) {
                        emptyFlow()
                    } else {
                        flow {
                            while (true) {
                                emit(TrialElapsedTicker.elapsedSeconds(started, System.currentTimeMillis()))
                                delay(1000)
                            }
                        }
                    }
                }
                .collect { elapsed ->
                    _state.value = _state.value.copy(elapsedSeconds = elapsed)
                }
        }
    }

    fun startCurrent() = viewModelScope.launch {
        val current = _state.value.current ?: return@launch
        if (_state.value.startedAt != null) return@launch
        trialRepository.start(subjectType, current.key, current.label)
        val timer = dao.activeTimer()
        _state.value = _state.value.copy(startedAt = timer?.startedAt ?: System.currentTimeMillis(), elapsedSeconds = 0)
    }

    fun finishCurrent() = viewModelScope.launch {
        val current = _state.value.current
        val estimate = _state.value.estimate
        val trial = trialRepository.finish() ?: return@launch
        val suspicious = current != null && estimate.minutes > 0 &&
            trial.durationSeconds > estimate.minutes * 60L * 2
        if (suspicious) {
            _state.value = _state.value.copy(lastTrial = trial, askConfirm = true, startedAt = null)
        } else {
            advance(trial.durationSeconds)
        }
    }

    fun keepSuspicious() {
        val trial = _state.value.lastTrial
        _state.value = _state.value.copy(askConfirm = false, lastTrial = null)
        advance(trial?.durationSeconds ?: 0)
    }

    fun discardSuspicious() = viewModelScope.launch {
        val trial = _state.value.lastTrial
        if (trial != null) {
            when (val result = trialRepository.updateStatus(trial.clientUuid, "discarded")) {
                is ApiResult.HttpError -> _state.value = _state.value.copy(message = result.message)
                is ApiResult.NetworkError -> _state.value = _state.value.copy(message = "Tidak ada koneksi. Perubahan belum tersimpan.")
                else -> Unit
            }
        }
        _state.value = _state.value.copy(askConfirm = false, lastTrial = null)
        advance(0)
    }

    fun skipCurrent() = viewModelScope.launch {
        trialRepository.cancel()
        _state.value = _state.value.copy(startedAt = null)
        advance(0)
    }

    fun cancelAll() = viewModelScope.launch {
        trialRepository.cancel()
        _state.value = _state.value.copy(startedAt = null, finished = true, message = "Uji dibatalkan.")
    }

    fun messageShown() {
        _state.value = _state.value.copy(message = null)
    }

    private fun advance(durationSeconds: Long) {
        val next = _state.value.index + 1
        if (next >= _state.value.subjects.size) {
            _state.value = _state.value.copy(
                startedAt = null,
                finished = true,
                message = if (durationSeconds > 0) "Uji tersimpan. Estimasi diperbarui." else null,
            )
            return
        }
        _state.value = _state.value.copy(index = next, startedAt = null, elapsedSeconds = 0)
        updateEstimate()
        startCurrent()
    }

    private fun computeSubjects() {
        val subjects = if (subjectType == "commute") {
            commutes.filter { it.isPrimary }.map { TrialSubject(it.transport, transportLabel(it.transport)) }
        } else {
            activities.filter { it.enabled && it.mode == Mode.TRIAL }
                .sortedBy { it.sortOrder }
                .map { TrialSubject(it.key, it.label) }
        }
        val stillValid = subjects.isNotEmpty() && _state.value.index < subjects.size
        _state.value = _state.value.copy(
            subjects = subjects,
            index = if (_state.value.index < subjects.size) _state.value.index else 0,
            loading = false,
            finished = _state.value.finished || subjects.isEmpty(),
        )
        updateEstimate()
        if (stillValid && _state.value.startedAt == null && !_state.value.finished) {
            // Timer dimulai dari tombol pengguna supaya tidak mengejutkan.
        }
    }

    private fun updateEstimate() {
        val current = _state.value.current ?: return
        val estimate = if (subjectType == "commute") {
            val option = commutes.firstOrNull { it.transport == current.key } ?: return
            Estimator.estimate(
                option.mode,
                option.manualMinutes,
                trials.filter { it.subjectType == "commute" && it.subjectKey == current.key },
            )
        } else {
            val activity = activities.firstOrNull { it.key == current.key } ?: return
            Estimator.estimate(
                activity.mode,
                activity.manualMinutes,
                trials.filter { it.subjectType == "activity" && it.subjectKey == current.key },
            )
        }
        _state.value = _state.value.copy(estimate = estimate)
    }
}

private fun transportLabel(transport: String): String = when (transport) {
    "motorcycle" -> "Motor"
    "car" -> "Mobil"
    "public_transport" -> "Transportasi umum"
    "bicycle" -> "Sepeda"
    "walk" -> "Jalan kaki"
    else -> transport
}
