package com.talha.atamed.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.talha.atamed.ui.DayOverviewItem
import com.talha.atamed.ui.theme.AtaMedColors
import com.talha.atamed.ui.theme.AtaMedDimens
import com.talha.atamed.ui.theme.AtaMedFontFamily
import com.talha.atamed.ui.theme.tabularStyle
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters

@Composable
fun WeekStripBar(
    days: List<DayOverviewItem>,
    selectedDate: LocalDate,
    todayDate: LocalDate,
    minBoundDate: LocalDate?,
    maxBoundDate: LocalDate?,
    onSelectDate: (LocalDate) -> Unit,
    onPrevWeek: () -> Unit,
    onNextWeek: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val weekStart = selectedDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val weekEnd = weekStart.plusDays(6)
    val canGoPrev = minBoundDate == null || weekStart.isAfter(minBoundDate)
    val canGoNext = maxBoundDate == null || weekEnd.isBefore(maxBoundDate)
    val locale = LocalConfiguration.current.locales[0]
    val swipeThresholdPx = with(LocalDensity.current) { 48.dp.toPx() }
    val haptic = LocalHapticFeedback.current
    var dragAccum by remember { mutableFloatStateOf(0f) }

    val pillSpring = spring<Float>(dampingRatio = 0.82f, stiffness = 450f)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(selectedDate, canGoPrev, canGoNext) {
                detectHorizontalDragGestures(
                    onDragStart = { dragAccum = 0f },
                    onDragCancel = { dragAccum = 0f },
                    onDragEnd = {
                        when {
                            dragAccum <= -swipeThresholdPx && canGoNext -> {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onNextWeek()
                            }
                            dragAccum >= swipeThresholdPx && canGoPrev -> {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onPrevWeek()
                            }
                        }
                        dragAccum = 0f
                    },
                    onHorizontalDrag = { _, dragAmount ->
                        dragAccum += dragAmount
                    },
                )
            }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        days.forEach { day ->
            val isSelected = day.date == selectedDate
            val isToday = day.date == todayDate
            val isOutOfBounds = (minBoundDate != null && day.date.isBefore(minBoundDate)) ||
                (maxBoundDate != null && day.date.isAfter(maxBoundDate))

            val pillScale by animateFloatAsState(
                targetValue = if (isSelected) 1.04f else 1f,
                animationSpec = pillSpring,
                label = "dayPillScale",
            )
            val pillBg by animateColorAsState(
                targetValue = if (isSelected) AtaMedColors.ChromePrimaryContainer else AtaMedColors.SurfaceContainer,
                animationSpec = tween(durationMillis = 170),
                label = "dayPillBg",
            )
            val dayLabelColor by animateColorAsState(
                targetValue = when {
                    isOutOfBounds -> AtaMedColors.TextSecondary.copy(alpha = 0.4f)
                    isSelected -> AtaMedColors.ChromeOnPrimaryContainer.copy(alpha = 0.85f)
                    else -> AtaMedColors.TextMuted
                },
                animationSpec = tween(durationMillis = 170),
                label = "dayLabelColor",
            )
            val dayNumColor by animateColorAsState(
                targetValue = when {
                    isOutOfBounds -> AtaMedColors.TextSecondary.copy(alpha = 0.4f)
                    isSelected -> AtaMedColors.ChromeOnPrimaryContainer
                    isToday -> AtaMedColors.ChromePrimary
                    else -> AtaMedColors.TextPrimary
                },
                animationSpec = tween(durationMillis = 170),
                label = "dayNumColor",
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .graphicsLayer {
                        scaleX = pillScale
                        scaleY = pillScale
                    }
                    .heightIn(min = 56.dp)
                    .clip(RoundedCornerShape(AtaMedDimens.WeekPillRadius))
                    .background(pillBg)
                    .clickable(enabled = !isOutOfBounds) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectDate(day.date)
                    }
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = day.date.dayOfWeek
                        .getDisplayName(TextStyle.SHORT, locale)
                        .replace(".", "")
                        .take(3)
                        .uppercase(locale),
                    color = dayLabelColor,
                    fontFamily = AtaMedFontFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.5.sp,
                    maxLines = 1,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = day.date.dayOfMonth.toString(),
                    color = dayNumColor,
                    style = tabularStyle(
                        fontSize = 14.5.sp,
                        fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                    ),
                )
                Spacer(Modifier.height(4.dp))
                // Subtle 4dp dot indicator for scheduled lectures/exams/today/alarm
                Box(
                    modifier = Modifier.height(5.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val dotColor = when {
                        isToday && isSelected -> AtaMedColors.ChromeOnPrimaryContainer
                        isToday -> AtaMedColors.ChromePrimary
                        day.hasExam -> AtaMedColors.WarningAmber
                        day.hasArmedAlarm -> AtaMedColors.AccentGreen
                        day.totalSlotCount > 0 -> AtaMedColors.TextMuted.copy(alpha = 0.55f)
                        else -> null
                    }
                    if (dotColor != null) {
                        Box(
                            modifier = Modifier
                                .size(4.dp)
                                .clip(CircleShape)
                                .background(dotColor),
                        )
                    }
                }
            }
        }
    }
}
