package com.talha.atamed.alarm

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.talha.atamed.AtaMedApp
import com.talha.atamed.MainActivity
import com.talha.atamed.R
import com.talha.atamed.data.prefs.UserPrefs
import com.talha.atamed.domain.SlotType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

object AlarmLabelFormatter {
    fun typeLabel(context: Context, typeHint: String): String? = when (typeHint) {
        SlotType.PRACTICAL.name -> context.getString(R.string.alarm_type_practical)
        SlotType.FIELD.name -> context.getString(R.string.alarm_type_field)
        SlotType.EXAM.name -> context.getString(R.string.alarm_type_exam)
        SlotType.THEORETIC.name -> context.getString(R.string.alarm_type_theoretic)
        else -> null
    }

    fun isLabCoatRequired(typeHint: String): Boolean = typeHint == SlotType.PRACTICAL.name

    fun buildDetailLine(context: Context, room: String, typeHint: String): String {
        val parts = mutableListOf<String>()
        parts.add(room.ifBlank { context.getString(R.string.alarm_room_unknown) })
        typeLabel(context, typeHint)?.let { parts.add(it) }
        if (isLabCoatRequired(typeHint)) {
            parts.add(context.getString(R.string.alarm_lab_coat_hint))
        }
        return parts.joinToString(" · ")
    }
}

class AlarmRingService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler = Handler(Looper.getMainLooper())

    private var wakeLock: PowerManager.WakeLock? = null
    private var mediaPlayer: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var audioManager: AudioManager? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var ringGeneration: Long = 0L
    private var autoSilenceRunnable: Runnable? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_RING) {
            stopRinging(clearActiveRing = true)
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val slotKey = intent?.getStringExtra(EXTRA_SLOT_KEY).orEmpty()
        val title = intent?.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { getString(R.string.app_name) }
        val room = intent?.getStringExtra(EXTRA_ROOM).orEmpty()
        val typeHint = intent?.getStringExtra(EXTRA_TYPE_HINT).orEmpty()
        val triggerMillis = intent?.getLongExtra(EXTRA_TRIGGER_MILLIS, 0L) ?: 0L
        val isSnooze = intent?.getBooleanExtra(EXTRA_IS_SNOOZE, false) ?: false
        val initialSnoozeMinutes = intent?.getIntExtra(
            EXTRA_SNOOZE_MINUTES,
            UserPrefs.DEFAULT_SNOOZE_MINUTES,
        ) ?: UserPrefs.DEFAULT_SNOOZE_MINUTES

        val app = application as AtaMedApp
        val generation = ++ringGeneration
        val payload = RingPayload(
            slotKey = slotKey,
            title = title,
            room = room,
            typeHint = typeHint,
            triggerMillis = triggerMillis,
            isSnooze = isSnooze,
            snoozeMinutes = initialSnoozeMinutes,
            generation = generation,
        )

        // Reset any prior playback cleanly before starting the new alarm.
        stopRinging(clearActiveRing = false)
        app.container.activeRing.value = payload

        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        } else {
            0
        }
        val initialNotification = buildRingNotification(payload)
        ServiceCompat.startForeground(this, NOTIFICATION_ID_RING, initialNotification, fgsType)

        acquireWakeLock()
        startAlarmAudioAndVibration()
        scheduleAutoSilence(payload)

        // Refresh notification & Activity snooze label from DataStore without delaying startForeground().
        serviceScope.launch {
            val prefsSnoozeMinutes = app.container.userPrefs.settings.first().snoozeMinutes.coerceAtLeast(1)
            if (ringGeneration == generation && prefsSnoozeMinutes != initialSnoozeMinutes) {
                val updated = payload.copy(snoozeMinutes = prefsSnoozeMinutes)
                app.container.activeRing.value = updated
                val nm = getSystemService(NotificationManager::class.java)
                try {
                    nm?.notify(NOTIFICATION_ID_RING, buildRingNotification(updated))
                } catch (_: SecurityException) {
                    // Notification permission revoked; ringing still continues safely.
                }
            }
        }

        return START_NOT_STICKY
    }

    override fun onDestroy() {
        stopRinging(clearActiveRing = false)
        val app = application as? AtaMedApp
        val active = app?.container?.activeRing?.value
        if (active != null && active.generation == ringGeneration) {
            app.container.activeRing.value = null
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun acquireWakeLock() {
        val pm = getSystemService(PowerManager::class.java) ?: return
        val wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "AtaMed:AlarmRingWakeLock")
        wl.setReferenceCounted(false)
        wl.acquire(WAKELOCK_TIMEOUT_MS)
        wakeLock = wl
    }

    private fun startAlarmAudioAndVibration() {
        val alarmAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val am = getSystemService(AudioManager::class.java)
        audioManager = am
        if (am != null) {
            val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(alarmAttributes)
                .setWillPauseWhenDucked(false)
                .setOnAudioFocusChangeListener { /* Alarm holds focus until dismissed or timed out */ }
                .build()
            audioFocusRequest = request
            am.requestAudioFocus(request)
        }

        val uriCandidates = listOfNotNull(
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE),
        )
        for (uri in uriCandidates) {
            val mp = MediaPlayer()
            try {
                mp.setAudioAttributes(alarmAttributes)
                mp.setDataSource(this, uri)
                mp.isLooping = true
                mp.prepare()
                mp.start()
                mediaPlayer = mp
                break
            } catch (_: Exception) {
                mp.release()
            }
        }

        val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Vibrator::class.java)
        }
        vibrator = vib
        try {
            if (vib?.hasVibrator() == true) {
                vib.vibrate(VibrationEffect.createWaveform(longArrayOf(0L, 600L, 400L), 0))
            }
        } catch (_: Exception) {
            // Gracefully continue without vibration on unsupported hardware.
        }
    }

    private fun scheduleAutoSilence(payload: RingPayload) {
        val runnable = Runnable {
            if (ringGeneration != payload.generation) return@Runnable
            postMissedAlarmNotification(payload)
            stopRinging(clearActiveRing = true)
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)

            val app = application as AtaMedApp
            val pendingStopId = payload.generation
            serviceScope.launch {
                try {
                    app.container.alarmScheduler.rescheduleNextAlarm()
                } finally {
                    mainHandler.post {
                        if (ringGeneration == pendingStopId) {
                            stopSelf()
                        }
                    }
                }
            }
        }
        autoSilenceRunnable = runnable
        mainHandler.postDelayed(runnable, AUTO_SILENCE_MS)
    }

    private fun stopRinging(clearActiveRing: Boolean) {
        autoSilenceRunnable?.let { mainHandler.removeCallbacks(it) }
        autoSilenceRunnable = null

        mediaPlayer?.let { mp ->
            try {
                if (mp.isPlaying) mp.stop()
            } catch (_: Exception) {
            } finally {
                mp.release()
            }
        }
        mediaPlayer = null

        try {
            vibrator?.cancel()
        } catch (_: Exception) {
        }
        vibrator = null

        audioFocusRequest?.let { req ->
            try {
                audioManager?.abandonAudioFocusRequest(req)
            } catch (_: Exception) {
            }
        }
        audioFocusRequest = null

        wakeLock?.let { wl ->
            try {
                if (wl.isHeld) wl.release()
            } catch (_: Exception) {
            }
        }
        wakeLock = null

        if (clearActiveRing) {
            (application as? AtaMedApp)?.container?.activeRing?.value = null
        }
    }

    private fun buildRingNotification(payload: RingPayload): Notification {
        val detail = AlarmLabelFormatter.buildDetailLine(this, payload.room, payload.typeHint)
        val notificationManager = getSystemService(NotificationManager::class.java)
        val canFullScreen = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            notificationManager?.canUseFullScreenIntent() == true
        } else {
            true
        }

        val activityIntent = Intent(this, AlarmRingActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_SLOT_KEY, payload.slotKey)
            putExtra(EXTRA_TITLE, payload.title)
            putExtra(EXTRA_ROOM, payload.room)
            putExtra(EXTRA_TYPE_HINT, payload.typeHint)
            putExtra(EXTRA_TRIGGER_MILLIS, payload.triggerMillis)
            putExtra(EXTRA_IS_SNOOZE, payload.isSnooze)
            putExtra(EXTRA_SNOOZE_MINUTES, payload.snoozeMinutes)
        }
        val activityPi = PendingIntent.getActivity(
            this,
            REQUEST_CODE_FULL_SCREEN,
            activityIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val dismissIntent = Intent(this, AlarmActionReceiver::class.java).apply {
            action = AlarmActionReceiver.ACTION_DISMISS
        }
        val dismissPi = PendingIntent.getBroadcast(
            this,
            REQUEST_CODE_DISMISS,
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val snoozeIntent = Intent(this, AlarmActionReceiver::class.java).apply {
            action = AlarmActionReceiver.ACTION_SNOOZE
            putExtra(EXTRA_SLOT_KEY, payload.slotKey)
            putExtra(EXTRA_TITLE, payload.title)
            putExtra(EXTRA_ROOM, payload.room)
            putExtra(EXTRA_TYPE_HINT, payload.typeHint)
        }
        val snoozePi = PendingIntent.getBroadcast(
            this,
            REQUEST_CODE_SNOOZE,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val titleText = if (canFullScreen) {
            payload.title
        } else {
            getString(R.string.alarm_notification_fallback_title, payload.title)
        }

        val builder = NotificationCompat.Builder(this, AtaMedApp.CHANNEL_ALARM_RING)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setContentTitle(titleText)
            .setContentText(detail)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(activityPi)
            .addAction(0, getString(R.string.alarm_dismiss), dismissPi)
            .addAction(
                0,
                getString(R.string.alarm_snooze, payload.snoozeMinutes),
                snoozePi,
            )

        if (canFullScreen) {
            builder.setFullScreenIntent(activityPi, true)
        }

        return builder.build()
    }

    private fun postMissedAlarmNotification(payload: RingPayload) {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        val detail = AlarmLabelFormatter.buildDetailLine(this, payload.room, payload.typeHint)
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPi = PendingIntent.getActivity(
            this,
            REQUEST_CODE_MISSED_OPEN,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(this, AtaMedApp.CHANNEL_MISSED_ALARM)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setContentTitle(getString(R.string.alarm_missed_title))
            .setContentText(getString(R.string.alarm_missed_body, payload.title, detail))
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(getString(R.string.alarm_missed_body, payload.title, detail)),
            )
            .setAutoCancel(true)
            .setContentIntent(openPi)
            .build()
        try {
            nm.notify(NOTIFICATION_ID_MISSED, notification)
        } catch (_: SecurityException) {
            // POST_NOTIFICATIONS denied; ignore safely.
        }
    }

    companion object {
        const val ACTION_START_RING = "com.talha.atamed.alarm.START_RING"
        const val ACTION_STOP_RING = "com.talha.atamed.alarm.STOP_RING"

        const val EXTRA_SLOT_KEY = "extra_slot_key"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_ROOM = "extra_room"
        const val EXTRA_TYPE_HINT = "extra_type_hint"
        const val EXTRA_TRIGGER_MILLIS = "extra_trigger_millis"
        const val EXTRA_IS_SNOOZE = "extra_is_snooze"
        const val EXTRA_SNOOZE_MINUTES = "extra_snooze_minutes"

        const val NOTIFICATION_ID_RING = 4101
        const val NOTIFICATION_ID_MISSED = 4102

        const val AUTO_SILENCE_MS = 5 * 60 * 1000L
        const val WAKELOCK_TIMEOUT_MS = 6 * 60 * 1000L

        private const val REQUEST_CODE_FULL_SCREEN = 4102
        private const val REQUEST_CODE_DISMISS = 4103
        private const val REQUEST_CODE_SNOOZE = 4104
        private const val REQUEST_CODE_MISSED_OPEN = 4105
    }
}
