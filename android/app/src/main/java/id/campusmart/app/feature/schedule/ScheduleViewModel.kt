package id.campusmart.app.feature.schedule

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import id.campusmart.app.core.network.ApiResult
import id.campusmart.app.data.ClassInput
import id.campusmart.app.data.ScheduleRepository
import id.campusmart.app.domain.model.ClassSession
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate

data class ScheduleUiState(
    val isLoading: Boolean = true,
    val selectedDay: DayOfWeek = LocalDate.now().dayOfWeek,
    val classes: List<ClassSession> = emptyList(),
    val dayClasses: List<ClassSession> = emptyList(),
    val firstClassId: Long? = null,
    val saving: Boolean = false,
    val deletingClassId: Long? = null,
    val deleteError: String? = null,
    val message: String? = null,
    val fieldErrors: Map<String, String> = emptyMap(),
)

class ScheduleViewModel(private val repository: ScheduleRepository) : ViewModel() {
    private val _state = MutableStateFlow(ScheduleUiState())
    val state: StateFlow<ScheduleUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            repository.observeClasses().collect { classes ->
                _state.value = _state.value.copy(
                    classes = classes,
                    isLoading = false,
                ).withSelection(_state.value.selectedDay)
            }
        }
        viewModelScope.launch {
            when (val result = repository.refresh()) {
                is ApiResult.NetworkError -> _state.value = _state.value.copy(message = "Tidak ada koneksi. Daftar dari data terakhir.")
                is ApiResult.HttpError -> _state.value = _state.value.copy(message = result.message)
                else -> Unit
            }
        }
    }

    fun selectDay(day: DayOfWeek) {
        _state.value = _state.value.withSelection(day)
    }

    fun save(input: ClassInput, onSaved: () -> Unit = {}) = viewModelScope.launch {
        if (_state.value.saving) return@launch
        _state.value = _state.value.copy(saving = true, fieldErrors = emptyMap())
        when (val result = repository.save(input)) {
            is ApiResult.Success -> {
                _state.value = _state.value.copy(
                    saving = false,
                    message = result.data.firstOrNull()?.message ?: "Kelas disimpan.",
                    fieldErrors = emptyMap(),
                )
                onSaved()
            }

            is ApiResult.HttpError -> _state.value = _state.value.copy(
                saving = false,
                message = result.message,
                fieldErrors = result.fieldErrors,
            )

            is ApiResult.NetworkError -> _state.value = _state.value.copy(
                saving = false,
                message = "Tidak ada koneksi. Perubahan belum tersimpan.",
            )
        }
    }

    fun delete(id: Long, onDeleted: () -> Unit = {}) = viewModelScope.launch {
        if (_state.value.deletingClassId != null) return@launch
        _state.value = _state.value.copy(deletingClassId = id, deleteError = null)
        when (val result = repository.delete(id)) {
            is ApiResult.Success -> {
                _state.value = _state.value.copy(
                    deletingClassId = null,
                    deleteError = null,
                    message = "Kelas dihapus.",
                )
                onDeleted()
            }

            is ApiResult.HttpError -> _state.value = _state.value.copy(
                deletingClassId = null,
                deleteError = result.message,
            )

            is ApiResult.NetworkError -> _state.value = _state.value.copy(
                deletingClassId = null,
                deleteError = "Tidak ada koneksi. Kelas gagal dihapus.",
            )
        }
    }

    fun clearDeleteError() {
        _state.value = _state.value.copy(deleteError = null)
    }

    fun messageShown() {
        _state.value = _state.value.copy(message = null)
    }

    fun clearFieldErrors() {
        _state.value = _state.value.copy(fieldErrors = emptyMap())
    }

    private fun ScheduleUiState.withSelection(day: DayOfWeek): ScheduleUiState {
        val forDay = classes.filter { it.day == day }.sortedBy { it.start }
        return copy(selectedDay = day, dayClasses = forDay, firstClassId = forDay.firstOrNull()?.id)
    }
}
