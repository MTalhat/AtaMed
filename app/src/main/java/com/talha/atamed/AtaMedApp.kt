package com.talha.atamed

import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import com.talha.atamed.alarm.BlockAlarmScheduler
import com.talha.atamed.alarm.RingPayload
import com.talha.atamed.data.ScheduleRepository
import com.talha.atamed.data.db.AppDatabase
import com.talha.atamed.data.prefs.UserPrefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow

class AppContainer(app: Application) {
    val applicationScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val database: AppDatabase = AppDatabase.getInstance(app)
    val userPrefs: UserPrefs = UserPrefs(app)
    val repository: ScheduleRepository = ScheduleRepository(
        officialDao = database.officialScheduleDao(),
        userDao = database.userStateDao(),
    )
    val activeRing: MutableStateFlow<RingPayload?> = MutableStateFlow(null)
    val alarmScheduler: BlockAlarmScheduler = BlockAlarmScheduler(
        context = app,
        officialDao = database.officialScheduleDao(),
        userDao = database.userStateDao(),
        userPrefs = userPrefs,
        activeRing = activeRing,
    )
}

class AtaMedApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
        container = AppContainer(this)
    }

    private fun createNotificationChannels() {
        val manager = getSystemService(NotificationManager::class.java) ?: return

        val ringChannel = NotificationChannel(
            CHANNEL_ALARM_RING,
            getString(R.string.channel_alarm_ring_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = getString(R.string.channel_alarm_ring_desc)
            // Audio and vibration are managed by AlarmRingService via USAGE_ALARM MediaPlayer + Vibrator.
            setSound(null, null)
            enableVibration(false)
            setBypassDnd(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        val missedChannel = NotificationChannel(
            CHANNEL_MISSED_ALARM,
            getString(R.string.channel_missed_alarm_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = getString(R.string.channel_missed_alarm_desc)
        }

        manager.createNotificationChannel(ringChannel)
        manager.createNotificationChannel(missedChannel)
    }

    companion object {
        const val CHANNEL_ALARM_RING = "atamed_alarm_ring"
        const val CHANNEL_MISSED_ALARM = "atamed_missed_alarm"
    }
}
