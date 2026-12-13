package id.campusmart.app.core.datastore

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking

private val Context.sessionDataStore by preferencesDataStore(name = "campusmart_session")

class SessionStore(context: Context) {
    private val dataStore = context.applicationContext.sessionDataStore

    @Volatile
    var tokenCache: String? = null
        private set

    @Volatile
    var onboardingStepCache: String = "profile"
        private set

    @Volatile
    var timeFormatCache: id.campusmart.app.core.TimeFormatMode = id.campusmart.app.core.TimeFormatMode.SYSTEM
        private set

    val token: Flow<String?> = dataStore.data.map { it[KEY_TOKEN] }
    val onboardingStep: Flow<String> = dataStore.data.map { it[KEY_ONBOARDING] ?: "profile" }
    val name: Flow<String?> = dataStore.data.map { it[KEY_NAME] }
    val timeFormat: Flow<id.campusmart.app.core.TimeFormatMode> = dataStore.data.map {
        id.campusmart.app.core.TimeFormatMode.fromStorage(it[KEY_TIME_FORMAT])
    }

    init {
        runBlocking { load() }
    }

    suspend fun load() {
        val prefs = dataStore.data.first()
        tokenCache = prefs[KEY_TOKEN]
        onboardingStepCache = prefs[KEY_ONBOARDING] ?: "profile"
        timeFormatCache = id.campusmart.app.core.TimeFormatMode.fromStorage(prefs[KEY_TIME_FORMAT])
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
    }

    suspend fun updateOnboardingStep(step: String) {
        dataStore.edit { it[KEY_ONBOARDING] = step }
        onboardingStepCache = step
    }

    suspend fun updateTimeFormat(mode: id.campusmart.app.core.TimeFormatMode) {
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
    }

    private companion object {
        val KEY_TOKEN = stringPreferencesKey("token")
        val KEY_USER_ID = stringPreferencesKey("user_id")
        val KEY_NAME = stringPreferencesKey("name")
        val KEY_ONBOARDING = stringPreferencesKey("onboarding_step")
        val KEY_TIME_FORMAT = stringPreferencesKey("time_format")
    }
}
