package com.talha.atamed.alarm

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.talha.atamed.AtaMedApp
import com.talha.atamed.R
import com.talha.atamed.data.prefs.ThemeMode
import com.talha.atamed.ui.theme.AtaMedColors
import com.talha.atamed.ui.theme.AtaMedTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.format.DateTimeFormatter

class AlarmRingActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        // Prevent accidental back press from hiding a ringing class alarm on the lock screen.
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = Unit
        })

        val app = application as AtaMedApp
        if (app.container.activeRing.value == null) {
            finish()
            return
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                app.container.activeRing.collect { payload ->
                    if (payload == null) {
                        finish()
                    }
                }
            }
        }

        setContent {
            AtaMedTheme(
                themeMode = ThemeMode.DARK,
                useDynamicColor = false,
                animateThemeChanges = false,
            ) {
                val active by app.container.activeRing.collectAsState()
                var actionDispatched by remember { mutableStateOf(false) }
                val payload = active
                if (payload != null) {
                    AlarmRingScreen(
                        payload = payload,
                        actionsEnabled = !actionDispatched,
                        onDismiss = {
                            if (actionDispatched) return@AlarmRingScreen
                            actionDispatched = true
                            app.container.applicationScope.launch {
                                app.container.alarmScheduler.dismissAlarm()
                            }
                            finish()
                        },
                        onSnooze = {
                            if (actionDispatched) return@AlarmRingScreen
                            actionDispatched = true
                            app.container.applicationScope.launch {
                                app.container.alarmScheduler.snoozeAlarm(
                                    slotKey = payload.slotKey,
                                    title = payload.title,
                                    room = payload.room,
                                    typeHint = payload.typeHint,
                                )
                            }
                            finish()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun AlarmRingScreen(
    payload: RingPayload,
    actionsEnabled: Boolean,
    onDismiss: () -> Unit,
    onSnooze: () -> Unit,
) {
    val context = LocalContext.current
    var clockText by remember { mutableStateOf(LocalTime.now().format(CLOCK_FMT)) }

    LaunchedEffect(Unit) {
        while (true) {
            clockText = LocalTime.now().format(CLOCK_FMT)
            delay(15_000L)
        }
    }

    val typeLabel = AlarmLabelFormatter.typeLabel(context, payload.typeHint)
    val needsLabCoat = AlarmLabelFormatter.isLabCoatRequired(payload.typeHint)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AtaMedColors.Background)
            .padding(horizontal = 24.dp, vertical = 48.dp),
    ) {
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (payload.isSnooze) {
                Surface(
                    color = AtaMedColors.WarningAmber.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, AtaMedColors.WarningAmber.copy(alpha = 0.4f)),
                ) {
                    Text(
                        text = stringResource(R.string.alarm_snoozed_badge),
                        color = AtaMedColors.WarningAmber,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                }
                Spacer(Modifier.height(16.dp))
            }

            Text(
                text = clockText,
                color = AtaMedColors.TextPrimary,
                fontSize = 68.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(20.dp))

            Text(
                text = payload.title,
                color = AtaMedColors.TextPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))

            Surface(
                color = AtaMedColors.Surface,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, AtaMedColors.Border),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = payload.room.ifBlank { stringResource(R.string.alarm_room_unknown) },
                        color = AtaMedColors.AccentBlue,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (typeLabel != null) {
                        Text(
                            text = "·  $typeLabel",
                            color = AtaMedColors.TextSecondary,
                            fontSize = 15.sp,
                        )
                    }
                    if (needsLabCoat) {
                        Surface(
                            color = AtaMedColors.AccentGreen.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(999.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.alarm_lab_coat_hint),
                                color = AtaMedColors.AccentGreen,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedButton(
                onClick = onSnooze,
                enabled = actionsEnabled,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, AtaMedColors.Border),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = AtaMedColors.Surface,
                    contentColor = AtaMedColors.TextPrimary,
                ),
            ) {
                Text(
                    text = stringResource(R.string.alarm_snooze, payload.snoozeMinutes),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Button(
                onClick = onDismiss,
                enabled = actionsEnabled,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AtaMedColors.AccentBlue,
                    contentColor = AtaMedColors.Background,
                ),
            ) {
                Text(
                    text = stringResource(R.string.alarm_dismiss),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

private val CLOCK_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
