package id.campusmart.app

import android.app.Application
import id.campusmart.app.alarm.AlarmNotifications

class CampuSmartApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        AlarmNotifications.createChannels(this)
        container = AppContainer(this)
    }
}
