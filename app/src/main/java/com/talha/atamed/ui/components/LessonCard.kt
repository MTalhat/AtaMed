package com.talha.atamed.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.talha.atamed.R
import com.talha.atamed.domain.SlotKeyFactory
import com.talha.atamed.domain.SlotType
import com.talha.atamed.ui.CardAlarmStatus
import com.talha.atamed.ui.EffectiveLessonCard
import com.talha.atamed.ui.theme.AtaMedColors
import com.talha.atamed.ui.theme.AtaMedDimens
import com.talha.atamed.ui.theme.AtaMedFontFamily
import com.talha.atamed.ui.theme.tabularStyle

private val RAIL_WIDTH = 44.dp
private val RAIL_LINE_WIDTH = 2.dp

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun LessonCardRow(
    item: EffectiveLessonCard,
    isToday: Boolean,
    isLastItem: Boolean,
    nowMinutesOfDay: Int,
    onToggleAlarm: () -> Unit,
    onOpenEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val card = item.card
    val isDark = AtaMedColors.IsDark
    val haptic = LocalHapticFeedback.current

    val targetSubjectInk = if (card.isCanceled) {
        AtaMedColors.ErrorRed
    } else {
        Color(item.subjectTone.inkFor(isDark))
    }
    val subjectInk by animateColorAsState(
        targetValue = targetSubjectInk,
        animationSpec = tween(durationMillis = 180),
        label = "subjectInk",
    )

    val isPast = isToday && nowMinutesOfDay >= card.endMinutes
    val isActive = isToday && nowMinutesOfDay in card.startMinutes until card.endMinutes && !card.isCanceled
    val progress = if (isActive && card.endMinutes > card.startMinutes) {
        ((nowMinutesOfDay - card.startMinutes).toFloat() / (card.endMinutes - card.startMinutes).toFloat())
            .coerceIn(0f, 1f)
    } else {
        0f
    }

    // Neutral substrate under Material You; warm editorial surfaceContainerLow in static mode
    val cardFill = AtaMedColors.lessonTonalFill(accent = subjectInk, isActive = isActive)
    val cardBorder = AtaMedColors.lessonCardBorder(accent = subjectInk)

    // Hue-neutral card text tokens isolate lecture readability from dynamic wallpaper tints
    val textPrimary = AtaMedColors.LessonTextPrimary
    val textSecondary = AtaMedColors.LessonTextSecondary
    val textMuted = AtaMedColors.LessonTextMuted

    val bellTintTarget = when (item.alarmStatus) {
        CardAlarmStatus.MANUAL_ON -> AtaMedColors.AccentGreen
        CardAlarmStatus.AUTO_ON -> AtaMedColors.ChromePrimary
        else -> textSecondary.copy(alpha = 0.65f)
    }
    val bellTint by animateColorAsState(
        targetValue = bellTintTarget,
        animationSpec = tween(durationMillis = 160),
        label = "bellTint",
    )

    val displayTitle = card.topic.ifBlank { card.department }
    val timeRange = "${SlotKeyFactory.formatMinutes(card.startMinutes)} – ${SlotKeyFactory.formatMinutes(card.endMinutes)}"
    val timeMeta = if (card.slotCount > 1) {
        "$timeRange · ${card.slotCount} sa"
    } else {
        "$timeRange · 1 sa"
    }
    val slotTypeLabel = when {
        card.isCanceled -> stringResource(R.string.badge_canceled)
        card.slotType == SlotType.PRACTICAL -> stringResource(R.string.alarm_type_practical)
        card.slotType == SlotType.FIELD -> stringResource(R.string.alarm_type_field)
        card.slotType == SlotType.EXAM -> stringResource(R.string.alarm_type_exam)
        card.slotType == SlotType.HOLIDAY -> stringResource(R.string.badge_holiday)
        card.slotType == SlotType.INDEPENDENT_STUDY -> stringResource(R.string.badge_independent_study)
        card.slotType == SlotType.THEORETIC -> stringResource(R.string.alarm_type_theoretic)
        else -> null
    }

    val cardAlpha = when {
        card.isCanceled -> 0.60f
        isPast -> 0.70f
        else -> 1f
    }

    val connectorColor = subjectInk.copy(alpha = 0.35f)
    val neutralChipBg = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .alpha(cardAlpha),
        verticalAlignment = Alignment.Top,
    ) {
        // Clean Structured timeline rail: ONLY 36dp squircle icon node on continuous 2dp track
        Box(
            modifier = Modifier
                .width(RAIL_WIDTH)
                .fillMaxHeight(),
        ) {
            if (!isLastItem) {
                Canvas(
                    modifier = Modifier
                        .width(RAIL_LINE_WIDTH)
                        .fillMaxHeight()
                        .align(Alignment.TopCenter),
                ) {
                    val startY = 30.dp.toPx()
                    drawLine(
                        color = connectorColor,
                        start = Offset(size.width / 2f, startY),
                        end = Offset(size.width / 2f, size.height),
                        strokeWidth = RAIL_LINE_WIDTH.toPx(),
                    )
                }
            }

            SubjectSquircleNode(
                department = card.department,
                slotType = card.slotType,
                accentColor = subjectInk,
                size = AtaMedDimens.SquircleNodeSize,
                cornerRadius = AtaMedDimens.SquircleNodeRadius,
                iconSize = 19.dp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 10.dp),
            )
        }

        Spacer(Modifier.width(10.dp))

        // Airier 18dp Structured card
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(bottom = if (isLastItem) 0.dp else 10.dp),
        ) {
            Surface(
                color = cardFill,
                shape = RoundedCornerShape(AtaMedDimens.CardRadius),
                border = cardBorder,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(AtaMedDimens.CardRadius))
                    .combinedClickable(
                        onClick = onOpenEdit,
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onOpenEdit()
                        },
                    ),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 14.dp),
                ) {
                    // Tier 1: Top micro-row (time/duration + type pill | Devamsızlık badge + 48dp bell)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FlowRow(
                            modifier = Modifier
                                .weight(1f)
                                .padding(top = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = timeMeta,
                                color = if (card.isCanceled) AtaMedColors.ErrorRed else textSecondary,
                                style = tabularStyle(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                modifier = Modifier.align(Alignment.CenterVertically),
                            )
                            if (!slotTypeLabel.isNullOrBlank()) {
                                Surface(
                                    color = if (card.isCanceled) AtaMedColors.ErrorContainer else neutralChipBg,
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier.align(Alignment.CenterVertically),
                                ) {
                                    Text(
                                        text = slotTypeLabel,
                                        color = if (card.isCanceled) AtaMedColors.OnErrorContainer else textSecondary,
                                        fontFamily = AtaMedFontFamily,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                            }
                        }

                        if (item.hasAbsenceLogged) {
                            Surface(
                                color = AtaMedColors.ErrorContainer,
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.padding(start = 4.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.subtab_absence),
                                    color = AtaMedColors.OnErrorContainer,
                                    fontFamily = AtaMedFontFamily,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                )
                            }
                        }

                        if (item.alarmStatus != CardAlarmStatus.BLOCKED) {
                            val isOn = item.alarmStatus == CardAlarmStatus.MANUAL_ON ||
                                item.alarmStatus == CardAlarmStatus.AUTO_ON
                            Box(contentAlignment = Alignment.Center) {
                                IconButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onToggleAlarm()
                                    },
                                    modifier = Modifier.size(48.dp),
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(
                                            painter = painterResource(
                                                if (isOn) R.drawable.ic_bell else R.drawable.ic_bell_off,
                                            ),
                                            contentDescription = stringResource(R.string.cd_toggle_alarm),
                                            tint = bellTint,
                                            modifier = Modifier.size(17.dp),
                                        )
                                        if (item.alarmTimeLabel != null) {
                                            Text(
                                                text = item.alarmTimeLabel,
                                                color = bellTint,
                                                style = tabularStyle(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            Spacer(Modifier.size(width = 8.dp, height = 10.dp))
                        }
                    }

                    // Tier 2: Hero course title
                    Text(
                        text = displayTitle,
                        color = textPrimary,
                        fontFamily = AtaMedFontFamily,
                        fontSize = 15.5.sp,
                        lineHeight = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textDecoration = if (card.isCanceled) TextDecoration.LineThrough else TextDecoration.None,
                        modifier = Modifier.padding(end = 8.dp),
                    )

                    // Tier 3: Instructor (left) + compact rounded room chip (right)
                    val hasMeta = card.lecturer.isNotBlank() || card.room.isNotBlank()
                    if (hasMeta) {
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(end = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = card.lecturer,
                                color = textSecondary,
                                fontFamily = AtaMedFontFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (card.room.isNotBlank()) {
                                Spacer(Modifier.width(8.dp))
                                val roomOverridden = item.existingOverride?.roomOverride != null
                                Surface(
                                    color = if (roomOverridden) AtaMedColors.WarningContainer else neutralChipBg,
                                    shape = RoundedCornerShape(8.dp),
                                ) {
                                    Text(
                                        text = card.room,
                                        color = if (roomOverridden) AtaMedColors.OnWarningContainer else textSecondary,
                                        style = tabularStyle(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                            }
                        }
                    }

                    if (item.note.isNotBlank()) {
                        Spacer(Modifier.height(5.dp))
                        Text(
                            text = stringResource(R.string.lesson_note_prefix, item.note),
                            color = textMuted,
                            fontFamily = AtaMedFontFamily,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(end = 8.dp),
                        )
                    }

                    if (isActive) {
                        Spacer(Modifier.height(9.dp))
                        LinearProgressIndicator(
                            progress = { progress },
                            color = subjectInk,
                            trackColor = neutralChipBg,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(end = 8.dp)
                                .height(3.dp)
                                .clip(RoundedCornerShape(999.dp)),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun BreakDividerRow(
    gapMinutes: Int,
    modifier: Modifier = Modifier,
) {
    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 7f), 0f)
    val railColor = AtaMedColors.RailLine
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(RAIL_WIDTH)
                .fillMaxHeight(),
        ) {
            Canvas(
                modifier = Modifier
                    .width(RAIL_LINE_WIDTH)
                    .fillMaxHeight()
                    .align(Alignment.Center),
            ) {
                drawLine(
                    color = railColor,
                    start = Offset(size.width / 2f, 0f),
                    end = Offset(size.width / 2f, size.height),
                    strokeWidth = RAIL_LINE_WIDTH.toPx(),
                    pathEffect = dashEffect,
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Surface(
            color = AtaMedColors.SurfaceContainer,
            shape = RoundedCornerShape(999.dp),
        ) {
            Text(
                text = stringResource(R.string.daily_break_minutes, gapMinutes),
                color = AtaMedColors.TextMuted,
                style = tabularStyle(fontSize = 10.5.sp, fontWeight = FontWeight.Medium),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
    }
}
