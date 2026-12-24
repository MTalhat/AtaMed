package com.talha.atamed.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.talha.atamed.AtaMedApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != ACTION_ALARM_TRIGGER) return

        val slotKey = intent.getStringExtra(AlarmRingService.EXTRA_SLOT_KEY).orEmpty()
        val title = intent.getStringExtra(AlarmRingService.EXTRA_TITLE).orEmpty()
        val room = intent.getStringExtra(AlarmRingService.EXTRA_ROOM).orEmpty()
        val typeHint = intent.getStringExtra(AlarmRingService.EXTRA_TYPE_HINT).orEmpty()
        val triggerMillis = intent.getLongExtra(AlarmRingService.EXTRA_TRIGGER_MILLIS, 0L)
        val isSnooze = intent.getBooleanExtra(AlarmRingService.EXTRA_IS_SNOOZE, false)

        val serviceIntent = Intent(context, AlarmRingService::class.java).apply {
            action = AlarmRingService.ACTION_START_RING
            putExtra(AlarmRingService.EXTRA_SLOT_KEY, slotKey)
            putExtra(AlarmRingService.EXTRA_TITLE, title)
            putExtra(AlarmRingService.EXTRA_ROOM, room)
            putExtra(AlarmRingService.EXTRA_TYPE_HINT, typeHint)
            putExtra(AlarmRingService.EXTRA_TRIGGER_MILLIS, triggerMillis)
            putExtra(AlarmRingService.EXTRA_IS_SNOOZE, isSnooze)
        }
        ContextCompat.startForegroundService(context, serviceIntent)

        // Only clear snooze if THIS exact fired alarm was the active snoozed alarm.
        if (isSnooze) {
            val app = context.applicationContext as? AtaMedApp ?: return
            val pendingResult = goAsync()
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                try {
                    val currentSnooze = app.container.userPrefs.settings.first().snooze
                    if (currentSnooze != null && currentSnooze.triggerMillis == triggerMillis) {
                        app.container.userPrefs.clearSnooze()
                    }
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }

    companion object {
        const val ACTION_ALARM_TRIGGER = "com.talha.atamed.alarm.TRIGGER"
    }
}
