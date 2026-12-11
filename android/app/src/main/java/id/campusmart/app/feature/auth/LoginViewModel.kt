package id.campusmart.app.feature.auth

import android.content.Context
import android.os.Build
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import id.campusmart.app.core.network.ApiResult
import id.campusmart.app.data.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface LoginState {
    data object Idle : LoginState
    data object Loading : LoginState
    data class Error(val message: String) : LoginState
    data class Success(val onboardingStep: String) : LoginState
}

class LoginViewModel(private val authRepository: AuthRepository) : ViewModel() {
    private val _state = MutableStateFlow<LoginState>(LoginState.Idle)
    val state: StateFlow<LoginState> = _state.asStateFlow()

    fun signIn(context: Context) {
        if (_state.value is LoginState.Loading) return
        _state.value = LoginState.Loading

        viewModelScope.launch {
            try {
                val idToken = GoogleSignInHelper(context).signIn()
                if (idToken == null) {
                    _state.value = LoginState.Error("Akun Google tidak ditemukan di HP ini.")
                    return@launch
                }

                when (val result = authRepository.loginWithGoogle(idToken, deviceName())) {
                    is ApiResult.Success -> _state.value = LoginState.Success(result.data.onboardingStep)
                    is ApiResult.HttpError -> _state.value = LoginState.Error(result.message)
                    is ApiResult.NetworkError -> _state.value = LoginState.Error("Tidak ada koneksi. Coba lagi.")
                }
            } catch (_: GetCredentialCancellationException) {
                _state.value = LoginState.Idle
            } catch (_: NoCredentialException) {
                _state.value = LoginState.Error("Belum ada akun Google di HP ini.")
            } catch (e: IllegalStateException) {
                _state.value = LoginState.Error(
                    if (e.message == "missing-client-id") {
                        "Login Google belum dikonfigurasi. Hubungi pengelola aplikasi."
                    } else {
                        "Login Google gagal. Coba lagi."
                    },
                )
            } catch (_: Exception) {
                _state.value = LoginState.Error("Login Google gagal. Coba lagi.")
            }
        }
    }

    fun clearError() {
        if (_state.value is LoginState.Error) _state.value = LoginState.Idle
    }

    private fun deviceName(): String = listOf(Build.MANUFACTURER, Build.MODEL)
        .filter { it.isNotBlank() }
        .joinToString(" ")
        .trim()
        .ifBlank { "Android" }
}
