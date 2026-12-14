package id.campusmart.app.core.datastore

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import id.campusmart.app.core.TimeFormatMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private val Context.sessionDataStore by preferencesDataStore(name = "campusmart_session")

/**
 * Non-blocking session store backed by Preferences DataStore.
 * Does NOT call runBlocking in constructor; callers gate startup via [ready] / [ensureLoaded].
 */
class SessionStore(context: Context) {
    private val dataStore = context.applicationContext.sessionDataStore
    private val loadMutex = Mutex()

    private val _ready = MutableStateFlow(false)
    val ready: StateFlow<Boolean> = _ready.asStateFlow()

    @Volatile
    var tokenCache: String? = null
        private set

    @Volatile
    var onboardingStepCache: String = "profile"
        private set

    @Volatile
    var timeFormatCache: TimeFormatMode = TimeFormatMode.SYSTEM
        private set

    val token: Flow<String?> = dataStore.data
        .catch { emit(androidx.datastore.preferences.core.emptyPreferences()) }
        .map { it[KEY_TOKEN] }

    val onboardingStep: Flow<String> = dataStore.data
        .catch { emit(androidx.datastore.preferences.core.emptyPreferences()) }
        .map { it[KEY_ONBOARDING] ?: "profile" }

    val name: Flow<String?> = dataStore.data
        .catch { emit(androidx.datastore.preferences.core.emptyPreferences()) }
        .map { it[KEY_NAME] }

    val timeFormat: Flow<TimeFormatMode> = dataStore.data
        .catch { emit(androidx.datastore.preferences.core.emptyPreferences()) }
        .map { TimeFormatMode.fromStorage(it[KEY_TIME_FORMAT]) }

    /**
     * Loads initial session snapshot off the main thread once. Safe to call concurrently.
     * Falls back cleanly to logged-out defaults if DataStore fails to read.
     */
    suspend fun ensureLoaded() {
        if (_ready.value) return
        loadMutex.withLock {
            if (_ready.value) return
            withContext(Dispatchers.IO) {
                runCatching { load() }.onFailure {
                    tokenCache = null
                    onboardingStepCache = "profile"
                    timeFormatCache = TimeFormatMode.SYSTEM
                }
                _ready.value = true
            }
        }
    }

    suspend fun load() {
        val prefs = dataStore.data
            .catch { emit(androidx.datastore.preferences.core.emptyPreferences()) }
            .first()
        tokenCache = prefs[KEY_TOKEN]
        onboardingStepCache = prefs[KEY_ONBOARDING] ?: "profile"
        timeFormatCache = TimeFormatMode.fromStorage(prefs[KEY_TIME_FORMAT])
    }

    suspend fun saveSession(token: String, userId: Long, name: String, onboardingStep: String) {
        dataStore.edit { prefs ->
            prefs[KEY_TOKEN] = token
            prefs[KEY_USER_ID] = userId.toString()
            prefs[KEY_NAME] = name
            prefs[KEY_ONBOARDING] = onboardingStep
        }
        tokenCache = token
        onboardingStepCache = onboardingStep
        _ready.value = true
    }

    suspend fun updateOnboardingStep(step: String) {
        dataStore.edit { it[KEY_ONBOARDING] = step }
        onboardingStepCache = step
    }

    suspend fun updateTimeFormat(mode: TimeFormatMode) {
        dataStore.edit { it[KEY_TIME_FORMAT] = mode.storageValue }
        timeFormatCache = mode
    }

    suspend fun clear() {
        dataStore.edit { prefs ->
            val keepFormat = prefs[KEY_TIME_FORMAT]
            prefs.clear()
            if (keepFormat != null) prefs[KEY_TIME_FORMAT] = keepFormat
        }
        tokenCache = null
        onboardingStepCache = "profile"
        _ready.value = true
    }

    fun resolveStartDestination(): String = when {
        tokenCache.isNullOrBlank() -> "login"
        onboardingStepCache != "done" -> "onboarding/$onboardingStepCache"
        else -> "home"
    }

    private companion object {
        val KEY_TOKEN = stringPreferencesKey("token")
        val KEY_USER_ID = stringPreferencesKey("user_id")
        val KEY_NAME = stringPreferencesKey("name")
        val KEY_ONBOARDING = stringPreferencesKey("onboarding_step")
        val KEY_TIME_FORMAT = stringPreferencesKey("time_format")
    }
}
