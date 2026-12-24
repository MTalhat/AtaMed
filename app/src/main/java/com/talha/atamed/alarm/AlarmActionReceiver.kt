package com.talha.atamed.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.talha.atamed.AtaMedApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AlarmActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val app = context.applicationContext as? AtaMedApp ?: return
        val pendingResult = goAsync()

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                when (action) {
                    ACTION_DISMISS -> app.container.alarmScheduler.dismissAlarm()
                    ACTION_SNOOZE -> {
                        val slotKey = intent.getStringExtra(AlarmRingService.EXTRA_SLOT_KEY).orEmpty()
                        val title = intent.getStringExtra(AlarmRingService.EXTRA_TITLE).orEmpty()
                        val room = intent.getStringExtra(AlarmRingService.EXTRA_ROOM).orEmpty()
                        val typeHint = intent.getStringExtra(AlarmRingService.EXTRA_TYPE_HINT).orEmpty()
                        app.container.alarmScheduler.snoozeAlarm(
                            slotKey = slotKey,
                            title = title,
                            room = room,
                            typeHint = typeHint,
                        )
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_DISMISS = "com.talha.atamed.alarm.ACTION_DISMISS"
        const val ACTION_SNOOZE = "com.talha.atamed.alarm.ACTION_SNOOZE"
    }
}
