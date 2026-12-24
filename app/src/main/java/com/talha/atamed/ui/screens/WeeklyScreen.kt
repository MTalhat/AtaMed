package com.talha.atamed.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.talha.atamed.R
import com.talha.atamed.domain.DayTimelineItem
import com.talha.atamed.domain.SlotKeyFactory
import com.talha.atamed.ui.CardAlarmStatus
import com.talha.atamed.ui.MainUiState
import com.talha.atamed.ui.components.SubjectSquircleNode
import com.talha.atamed.ui.components.WeekStripBar
import com.talha.atamed.ui.theme.AtaMedColors
import com.talha.atamed.ui.theme.AtaMedDimens
import com.talha.atamed.ui.theme.AtaMedFontFamily
import com.talha.atamed.ui.theme.tabularStyle
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WeeklyScreen(
    state: MainUiState,
    onSelectDate: (LocalDate) -> Unit,
    onSelectDateAndOpenDaily: (LocalDate) -> Unit,
    onPrevWeek: () -> Unit,
    onNextWeek: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val locale = LocalConfiguration.current.locales[0]
    var collapsedDate by remember(state.weekStart) { mutableStateOf<LocalDate?>(null) }

    // Re-selecting a previously collapsed day always opens expanded (still zero scroll/focus).
    LaunchedEffect(state.selectedDate) {
        collapsedDate = null
    }

    Column(modifier = modifier.fillMaxSize()) {
        WeekStripBar(
            days = state.weekOverviews,
            selectedDate = state.selectedDate,
            todayDate = state.todayDate,
            minBoundDate = state.minBoundDate,
            maxBoundDate = state.maxBoundDate,
            onSelectDate = { date ->
                collapsedDate = null
                if (date != state.selectedDate) {
                    onSelectDate(date)
                }
            },
            onPrevWeek = onPrevWeek,
            onNextWeek = onNextWeek,
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(state.weekOverviews, key = { _, it -> it.date.toString() }) { _, day ->
                val isSelected = day.date == state.selectedDate
                val isToday = day.date == state.todayDate
                val isExpanded = isSelected && collapsedDate != day.date
                val dayCards = state.dayCache[day.date]?.schedule?.items
                    ?.filterIsInstance<DayTimelineItem.LessonCard>()
                    .orEmpty()

                val containerColor = if (isSelected) {
                    AtaMedColors.SurfaceContainerHigh
                } else {
                    AtaMedColors.SurfaceContainerLow
                }

                val cardBorder = if (!AtaMedColors.IsDark && !AtaMedColors.IsDynamicActive && !isSelected) {
                    BorderStroke(1.dp, AtaMedColors.Border)
                } else {
                    null
                }

                Surface(
                    color = containerColor,
                    shape = RoundedCornerShape(AtaMedDimens.CardRadius),
                    border = cardBorder,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(AtaMedDimens.CardRadius))
                        .clickable {
                            if (isSelected) {
                                collapsedDate = if (collapsedDate == day.date) null else day.date
                            } else {
                                collapsedDate = null
                                onSelectDate(day.date)
                            }
                        },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                    ) {
                        // Single crisp selection accent bar (no competing borders for Today vs Selected)
                        if (isSelected) {
                            Box(
                                modifier = Modifier
                                    .padding(start = 6.dp, top = 10.dp, bottom = 10.dp)
                                    .width(AtaMedDimens.AccentBarWidth)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(AtaMedColors.ChromePrimary),
                            )
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(
                                    start = if (isSelected) 10.dp else 14.dp,
                                    end = 12.dp,
                                    top = 12.dp,
                                    bottom = 12.dp,
                                ),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(
                                        text = day.date.format(DateTimeFormatter.ofPattern("EEEE · d MMM", locale)),
                                        color = AtaMedColors.TextPrimary,
                                        style = tabularStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (isToday) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(5.dp)
                                                    .clip(CircleShape)
                                                    .background(AtaMedColors.ChromePrimary),
                                            )
                                            Text(
                                                text = stringResource(R.string.weekly_today_badge),
                                                color = AtaMedColors.ChromePrimary,
                                                fontFamily = AtaMedFontFamily,
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (day.hasExam) {
                                        Surface(
                                            color = AtaMedColors.WarningContainer,
                                            shape = RoundedCornerShape(6.dp),
                                        ) {
                                            Text(
                                                text = stringResource(R.string.weekly_exam_marker),
                                                color = AtaMedColors.OnWarningContainer,
                                                fontFamily = AtaMedFontFamily,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                    if (day.hasHoliday) {
                                        Text(
                                            text = stringResource(R.string.weekly_holiday_marker),
                                            color = AtaMedColors.TextMuted,
                                            fontFamily = AtaMedFontFamily,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                    if (day.hasConflict) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_warning),
                                            contentDescription = stringResource(R.string.cd_conflict_details),
                                            tint = AtaMedColors.WarningAmber,
                                            modifier = Modifier.size(13.dp),
                                        )
                                    }
                                    if (day.hasArmedAlarm) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_bell),
                                            contentDescription = null,
                                            tint = AtaMedColors.AccentGreen,
                                            modifier = Modifier.size(13.dp),
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.height(3.dp))
                            if (day.totalSlotCount == 0) {
                                Text(
                                    text = stringResource(R.string.weekly_no_classes),
                                    color = AtaMedColors.TextMuted,
                                    fontFamily = AtaMedFontFamily,
                                    fontSize = 11.5.sp,
                                )
                            } else {
                                val timeRange = if (day.firstStartMinutes != null && day.lastEndMinutes != null) {
                                    "${SlotKeyFactory.formatMinutes(day.firstStartMinutes)}–${SlotKeyFactory.formatMinutes(day.lastEndMinutes)}"
                                } else {
                                    ""
                                }
                                Text(
                                    text = "${stringResource(R.string.weekly_slot_count, day.totalSlotCount)} · $timeRange",
                                    color = AtaMedColors.TextSecondary,
                                    style = tabularStyle(fontSize = 11.5.sp, fontWeight = FontWeight.Normal),
                                )
                                if (!isExpanded && day.departments.isNotEmpty()) {
                                    Spacer(Modifier.height(6.dp))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        day.departments.forEach { (dept, tone) ->
                                            val ink = Color(tone.inkFor(AtaMedColors.IsDark))
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(5.dp)
                                                        .clip(CircleShape)
                                                        .background(ink),
                                                )
                                                Spacer(Modifier.width(5.dp))
                                                Text(
                                                    text = dept,
                                                    color = AtaMedColors.TextSecondary,
                                                    fontFamily = AtaMedFontFamily,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Inline expandable mini-timeline (smoothly avoids jarring jumps out to Günlük)
                            AnimatedVisibility(
                                visible = isExpanded && dayCards.isNotEmpty(),
                                enter = expandVertically(tween(180, easing = FastOutSlowInEasing)) + fadeIn(tween(150)),
                                exit = shrinkVertically(tween(150, easing = FastOutSlowInEasing)) + fadeOut(tween(110)),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    HorizontalDivider(color = AtaMedColors.Border)
                                    dayCards.forEach { c ->
                                        val eff = state.dayCache[day.date]?.cardsByKey?.get(c.alarmSlotKey)
                                        val ink = eff?.let { Color(it.subjectTone.inkFor(AtaMedColors.IsDark)) }
                                            ?: AtaMedColors.ChromePrimary
                                        val alarmOn = eff?.alarmStatus == CardAlarmStatus.MANUAL_ON ||
                                            eff?.alarmStatus == CardAlarmStatus.AUTO_ON
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Text(
                                                text = SlotKeyFactory.formatMinutes(c.startMinutes),
                                                color = AtaMedColors.TextSecondary,
                                                style = tabularStyle(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                                            )
                                            SubjectSquircleNode(
                                                department = c.department,
                                                slotType = c.slotType,
                                                accentColor = ink,
                                                size = 24.dp,
                                                cornerRadius = 7.dp,
                                                iconSize = 13.dp,
                                            )
                                            Text(
                                                text = c.topic.ifBlank { c.department },
                                                color = AtaMedColors.TextPrimary,
                                                fontFamily = AtaMedFontFamily,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f),
                                            )
                                            if (c.room.isNotBlank()) {
                                                Text(
                                                    text = c.room,
                                                    color = AtaMedColors.TextMuted,
                                                    style = tabularStyle(fontSize = 10.5.sp, fontWeight = FontWeight.Medium),
                                                    maxLines = 1,
                                                )
                                            }
                                            if (alarmOn) {
                                                Icon(
                                                    painter = painterResource(R.drawable.ic_bell),
                                                    contentDescription = null,
                                                    tint = AtaMedColors.AccentGreen,
                                                    modifier = Modifier.size(12.dp),
                                                )
                                            }
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End,
                                    ) {
                                        TextButton(onClick = { onSelectDateAndOpenDaily(day.date) }) {
                                            Text(
                                                text = stringResource(R.string.weekly_open_daily),
                                                color = AtaMedColors.ChromePrimary,
                                                fontFamily = AtaMedFontFamily,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                            Spacer(Modifier.width(2.dp))
                                            Icon(
                                                painter = painterResource(R.drawable.ic_chevron_right),
                                                contentDescription = null,
                                                tint = AtaMedColors.ChromePrimary,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
