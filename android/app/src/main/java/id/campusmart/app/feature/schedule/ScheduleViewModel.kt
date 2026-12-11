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
        when (val result = repository.save(input)) {
            is ApiResult.Success -> {
                _state.value = _state.value.copy(
                    message = result.data.firstOrNull()?.message ?: "Kelas disimpan.",
                    fieldErrors = emptyMap(),
                )
                onSaved()
            }

            is ApiResult.HttpError -> _state.value = _state.value.copy(message = result.message, fieldErrors = result.fieldErrors)
            is ApiResult.NetworkError -> _state.value = _state.value.copy(message = "Tidak ada koneksi. Perubahan belum tersimpan.")
        }
    }

    fun delete(id: Long) = viewModelScope.launch {
        when (val result = repository.delete(id)) {
            is ApiResult.Success -> _state.value = _state.value.copy(message = "Kelas dihapus.")
            is ApiResult.HttpError -> _state.value = _state.value.copy(message = result.message)
            is ApiResult.NetworkError -> _state.value = _state.value.copy(message = "Tidak ada koneksi. Perubahan belum tersimpan.")
        }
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
