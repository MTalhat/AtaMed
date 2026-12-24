package com.talha.atamed.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.talha.atamed.R
import com.talha.atamed.domain.DayTimelineItem
import com.talha.atamed.domain.SlotKeyFactory
import com.talha.atamed.ui.DayOverviewItem
import com.talha.atamed.ui.DayStateCache
import com.talha.atamed.ui.EffectiveLessonCard
import com.talha.atamed.ui.MainUiState
import com.talha.atamed.ui.components.BreakDividerRow
import com.talha.atamed.ui.components.LessonCardRow
import com.talha.atamed.ui.components.WeekStripBar
import com.talha.atamed.ui.theme.AtaMedColors
import com.talha.atamed.ui.theme.AtaMedDimens
import com.talha.atamed.ui.theme.AtaMedFontFamily
import com.talha.atamed.ui.theme.tabularStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import kotlin.math.abs

@Composable
fun DailyScreen(
    state: MainUiState,
    onPreviewDateChanged: (LocalDate) -> Unit,
    onSelectDate: (LocalDate) -> Unit,
    onPrevWeek: () -> Unit,
    onNextWeek: () -> Unit,
    onToggleAlarm: (EffectiveLessonCard) -> Unit,
    onEditCard: (LocalDate, EffectiveLessonCard) -> Unit,
    modifier: Modifier = Modifier,
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var nowMinutes by remember(state.activeZone) {
        val now = LocalTime.now(state.activeZone)
        mutableIntStateOf(now.hour * 60 + now.minute)
    }

    LaunchedEffect(lifecycleOwner, state.activeZone) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val now = LocalTime.now(state.activeZone)
                nowMinutes = now.hour * 60 + now.minute
                delay(30_000L)
            }
        }
    }

    // Deterministic calendar-day pager domain bounded by schedule min/max dates
    val firstDate = remember(state.minBoundDate, state.selectedDate) {
        state.minBoundDate ?: state.selectedDate.minusDays(30)
    }
    val lastDate = remember(state.maxBoundDate, state.selectedDate, firstDate) {
        val raw = state.maxBoundDate ?: state.selectedDate.plusDays(30)
        if (raw.isBefore(firstDate)) firstDate else raw
    }
    val pageCount = remember(firstDate, lastDate) {
        (ChronoUnit.DAYS.between(firstDate, lastDate).toInt() + 1).coerceAtLeast(1)
    }
    val initialPage = remember(firstDate, pageCount) {
        ChronoUnit.DAYS.between(firstDate, state.selectedDate).toInt().coerceIn(0, pageCount - 1)
    }

    val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { pageCount })
    val latestSelectedDate by rememberUpdatedState(state.selectedDate)
    val latestOnSelectDate by rememberUpdatedState(onSelectDate)
    val latestOnPreview by rememberUpdatedState(onPreviewDateChanged)

    // Visually track pagerState.targetPage in top header and WeekStripBar mid-swipe
    val previewDate = remember(firstDate, pagerState.targetPage, pageCount) {
        firstDate.plusDays(pagerState.targetPage.coerceIn(0, pageCount - 1).toLong())
    }
    LaunchedEffect(previewDate) {
        latestOnPreview(previewDate)
    }

    // Commit ViewModel selection strictly on settledPage to prevent mid-drag Room churn
    LaunchedEffect(pagerState, firstDate, pageCount) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { settled ->
                val d = firstDate.plusDays(settled.coerceIn(0, pageCount - 1).toLong())
                if (d != latestSelectedDate) {
                    latestOnSelectDate(d)
                }
            }
    }

    // External selection changes (WeekStripBar tap, Today pill, Haftalık jump):
    // Guarded with !isScrollInProgress to prevent double-bounce animations.
    LaunchedEffect(state.selectedDate, firstDate, pageCount) {
        val targetIdx = ChronoUnit.DAYS.between(firstDate, state.selectedDate).toInt().coerceIn(0, pageCount - 1)
        if (!pagerState.isScrollInProgress && pagerState.currentPage != targetIdx) {
            if (abs(pagerState.currentPage - targetIdx) <= 14) {
                pagerState.animateScrollToPage(targetIdx)
            } else {
                pagerState.scrollToPage(targetIdx)
            }
        }
    }

    // Derive visible WeekStripBar days from previewDate + dayCache so cross-week swipes stay populated
    val previewWeekStart = previewDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val previewWeekDays = remember(previewWeekStart, previewDate, state.dayCache, state.weekOverviews) {
        if (previewWeekStart == state.weekStart && state.weekOverviews.isNotEmpty()) {
            state.weekOverviews
        } else {
            DayStateCache.buildWeekDays(
                weekStart = previewWeekStart,
                selectedDate = previewDate,
                hasSlotsForDate = { d -> (state.dayCache[d]?.schedule?.totalSlotCount ?: 0) > 0 },
            ).map { d ->
                state.dayCache[d]?.overview ?: DayOverviewItem(
                    date = d,
                    totalSlotCount = 0,
                    firstStartMinutes = null,
                    lastEndMinutes = null,
                    departments = emptyList(),
                    hasExam = false,
                    hasHoliday = false,
                    hasConflict = false,
                    hasArmedAlarm = false,
                )
            }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        WeekStripBar(
            days = previewWeekDays,
            selectedDate = previewDate,
            todayDate = state.todayDate,
            minBoundDate = state.minBoundDate,
            maxBoundDate = state.maxBoundDate,
            onSelectDate = onSelectDate,
            onPrevWeek = onPrevWeek,
            onNextWeek = onNextWeek,
        )

        val previewDayUi = state.dayCache[previewDate]
        val previewSchedule = previewDayUi?.schedule
        val totalSlotsFromCards = previewSchedule?.items
            ?.filterIsInstance<DayTimelineItem.LessonCard>()
            ?.sumOf { it.slotCount } ?: 0

        if (totalSlotsFromCards > 0 && previewSchedule?.firstStartMinutes != null && previewSchedule.lastEndMinutes != null) {
            Text(
                text = stringResource(
                    R.string.daily_slot_summary,
                    totalSlotsFromCards,
                    SlotKeyFactory.formatMinutes(previewSchedule.firstStartMinutes),
                    SlotKeyFactory.formatMinutes(previewSchedule.lastEndMinutes),
                ),
                color = AtaMedColors.TextSecondary,
                style = tabularStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        } else {
            Spacer(Modifier.height(4.dp))
        }

        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 1,
            key = { index -> firstDate.plusDays(index.toLong()).toEpochDay() },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) { page ->
            val pageDate = firstDate.plusDays(page.toLong())
            val dayUi = state.dayCache[pageDate]
            val isToday = pageDate == state.todayDate

            when {
                dayUi == null -> {
                    // Only reachable on a cold boot or a jump far outside the 21-day cache window;
                    // avoids flashing "Ders yok" before Room emits.
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = AtaMedColors.ChromePrimary)
                    }
                }

                dayUi.schedule.items.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Surface(
                            color = AtaMedColors.SurfaceContainerLow,
                            shape = RoundedCornerShape(AtaMedDimens.CardRadius),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    text = stringResource(R.string.daily_empty_title),
                                    color = AtaMedColors.TextPrimary,
                                    fontFamily = AtaMedFontFamily,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = stringResource(R.string.daily_empty_subtitle),
                                    color = AtaMedColors.TextSecondary,
                                    fontFamily = AtaMedFontFamily,
                                    fontSize = 12.sp,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 12.dp, end = 14.dp, top = 4.dp, bottom = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(0.dp),
                    ) {
                        itemsIndexed(
                            items = dayUi.schedule.items,
                            key = { _, item ->
                                when (item) {
                                    is DayTimelineItem.LessonCard -> "card_${item.alarmSlotKey}"
                                    is DayTimelineItem.BreakDivider -> "break_${item.startMinutes}_${item.endMinutes}"
                                }
                            },
                        ) { index, item ->
                            when (item) {
                                is DayTimelineItem.LessonCard -> {
                                    val effective = dayUi.cardsByKey[item.alarmSlotKey]
                                    if (effective != null) {
                                        LessonCardRow(
                                            item = effective,
                                            isToday = isToday,
                                            isLastItem = index == dayUi.schedule.items.lastIndex,
                                            nowMinutesOfDay = nowMinutes,
                                            onToggleAlarm = { onToggleAlarm(effective) },
                                            onOpenEdit = { onEditCard(pageDate, effective) },
                                        )
                                    }
                                }

                                is DayTimelineItem.BreakDivider -> {
                                    BreakDividerRow(gapMinutes = item.gapMinutes)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
