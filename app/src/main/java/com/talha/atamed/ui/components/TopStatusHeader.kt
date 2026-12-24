package com.talha.atamed.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.talha.atamed.R
import com.talha.atamed.alarm.ScheduleResult
import com.talha.atamed.data.db.OfficialCommitteeEntity
import com.talha.atamed.domain.ExamKind
import com.talha.atamed.ui.HeaderExamCountdown
import com.talha.atamed.ui.MainTab
import com.talha.atamed.ui.theme.AtaMedColors
import com.talha.atamed.ui.theme.AtaMedDimens
import com.talha.atamed.ui.theme.AtaMedFontFamily
import com.talha.atamed.ui.theme.tabularStyle
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun TopStatusHeader(
    activeTab: MainTab,
    selectedClass: String,
    selectedGroup: String,
    displayedDate: LocalDate,
    todayDate: LocalDate,
    weekStart: LocalDate,
    weekNumber: Int?,
    activeCommittee: OfficialCommitteeEntity?,
    activeCommitteeAbsenceUsed: Double,
    activeCommitteeAbsenceLimit: Double?,
    totalAbsenceHours: Double,
    nextExam: HeaderExamCountdown?,
    nextAlarmResult: ScheduleResult?,
    onClassGroupClick: () -> Unit,
    onTodayClick: () -> Unit,
    onExamBannerClick: () -> Unit,
    onAbsenceSummaryClick: () -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val locale = LocalConfiguration.current.locales[0]
    val showTodayButton = when (activeTab) {
        MainTab.DAILY -> displayedDate != todayDate
        MainTab.WEEKLY -> todayDate.isBefore(weekStart) || todayDate.isAfter(weekStart.plusDays(6))
        MainTab.EXAMS -> false
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
    ) {
        // Persistent compact top action row: class/group chip + contextual Today pill + Settings gear
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            if (selectedClass.isNotBlank() && selectedGroup.isNotBlank()) {
                Surface(
                    color = AtaMedColors.ChromePrimaryContainer,
                    shape = RoundedCornerShape(AtaMedDimens.PillRadius),
                    modifier = Modifier
                        .clip(RoundedCornerShape(AtaMedDimens.PillRadius))
                        .clickable(onClick = onClassGroupClick),
                ) {
                    Row(
                        modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "$selectedClass · $selectedGroup",
                            color = AtaMedColors.ChromeOnPrimaryContainer,
                            style = tabularStyle(fontSize = 12.5.sp, fontWeight = FontWeight.Bold),
                        )
                        Spacer(Modifier.width(3.dp))
                        Icon(
                            painter = painterResource(R.drawable.ic_chevron_down),
                            contentDescription = stringResource(R.string.cd_filter_class_group),
                            tint = AtaMedColors.ChromeOnPrimaryContainer,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            } else {
                Spacer(Modifier.width(1.dp))
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                AnimatedVisibility(
                    visible = showTodayButton,
                    enter = fadeIn(tween(150)) + scaleIn(tween(150), initialScale = 0.9f),
                    exit = fadeOut(tween(120)) + scaleOut(tween(120), targetScale = 0.9f),
                ) {
                    Surface(
                        color = AtaMedColors.SurfaceContainerHigh,
                        shape = RoundedCornerShape(AtaMedDimens.PillRadius),
                        modifier = Modifier
                            .padding(end = 4.dp)
                            .clip(RoundedCornerShape(AtaMedDimens.PillRadius))
                            .clickable(onClick = onTodayClick),
                    ) {
                        Text(
                            text = stringResource(R.string.action_today),
                            color = AtaMedColors.ChromePrimary,
                            fontFamily = AtaMedFontFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
                IconButton(
                    onClick = onSettingsClick,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_settings),
                        contentDescription = stringResource(R.string.action_settings),
                        tint = AtaMedColors.TextSecondary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }

        Spacer(Modifier.height(2.dp))

        when (activeTab) {
            MainTab.DAILY -> {
                val datePart = displayedDate.format(DateTimeFormatter.ofPattern("d MMMM", locale))
                val weekdayPart = displayedDate.format(DateTimeFormatter.ofPattern("EEEE", locale))
                val splitHeadline = buildAnnotatedString {
                    withStyle(
                        SpanStyle(
                            color = AtaMedColors.TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                        ),
                    ) {
                        append(datePart)
                    }
                    append("  ")
                    withStyle(
                        SpanStyle(
                            color = AtaMedColors.TextSecondary,
                            fontWeight = FontWeight.Normal,
                        ),
                    ) {
                        append(weekdayPart)
                    }
                }
                Text(
                    text = splitHeadline,
                    fontFamily = AtaMedFontFamily,
                    fontSize = 22.sp,
                    letterSpacing = (-0.4).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(end = 10.dp),
                )

                if (activeCommittee != null || nextExam != null) {
                    Spacer(Modifier.height(6.dp))
                    val committeeText = activeCommittee?.let {
                        stringResource(R.string.daily_committee_title, it.committeeCode, it.title)
                    }
                    val examKindLabel = nextExam?.exam?.kind?.let { raw ->
                        when (ExamKind.fromNameOrOther(raw)) {
                            ExamKind.PRACTICAL -> stringResource(R.string.alarm_type_practical)
                            ExamKind.THEORETIC -> stringResource(R.string.alarm_type_theoretic)
                            ExamKind.YOK_OR_OTHER -> stringResource(R.string.alarm_type_exam)
                        }
                    }
                    val countdownText = if (nextExam != null && examKindLabel != null) {
                        if (nextExam.daysRemaining <= 0L) {
                            stringResource(R.string.daily_exam_short_today, examKindLabel)
                        } else {
                            stringResource(R.string.daily_exam_short_days, examKindLabel, nextExam.daysRemaining.toInt())
                        }
                    } else {
                        null
                    }
                    val hasConflict = nextExam?.conflicts?.isNotEmpty() == true

                    val annotated = buildAnnotatedString {
                        if (!committeeText.isNullOrBlank()) {
                            withStyle(SpanStyle(color = AtaMedColors.TextSecondary)) {
                                append(committeeText)
                            }
                        }
                        if (!countdownText.isNullOrBlank()) {
                            if (!committeeText.isNullOrBlank()) {
                                withStyle(SpanStyle(color = AtaMedColors.TextMuted)) {
                                    append(" · ")
                                }
                            }
                            withStyle(
                                SpanStyle(
                                    color = AtaMedColors.WarningAmber,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum",
                                ),
                            ) {
                                append(countdownText)
                            }
                            if (hasConflict) {
                                append(" ")
                                appendInlineContent("warn", "[!]")
                            }
                        }
                    }

                    val inlineContent = mapOf(
                        "warn" to InlineTextContent(
                            Placeholder(12.sp, 12.sp, PlaceholderVerticalAlign.Center),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_warning),
                                contentDescription = stringResource(R.string.cd_conflict_details),
                                tint = AtaMedColors.WarningAmber,
                                modifier = Modifier.size(11.dp),
                            )
                        },
                    )

                    Surface(
                        color = AtaMedColors.SurfaceContainer,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .padding(end = 10.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(enabled = nextExam != null, onClick = onExamBannerClick),
                    ) {
                        Text(
                            text = annotated,
                            inlineContent = inlineContent,
                            fontFamily = AtaMedFontFamily,
                            fontSize = 11.5.sp,
                            lineHeight = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
            }

            MainTab.WEEKLY -> {
                val weekEnd = weekStart.plusDays(4)
                val sameMonth = weekStart.month == weekEnd.month
                val rangeText = if (sameMonth) {
                    val monthYear = weekEnd.format(DateTimeFormatter.ofPattern("MMMM yyyy", locale))
                    "${weekStart.dayOfMonth}–${weekEnd.dayOfMonth} $monthYear"
                } else {
                    val fmt = DateTimeFormatter.ofPattern("d MMM", locale)
                    "${weekStart.format(fmt)} – ${weekEnd.format(fmt)}"
                }
                val splitWeek = buildAnnotatedString {
                    withStyle(
                        SpanStyle(
                            color = AtaMedColors.TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                        ),
                    ) {
                        append(rangeText)
                    }
                    if (weekNumber != null) {
                        append("  ")
                        withStyle(
                            SpanStyle(
                                color = AtaMedColors.TextSecondary,
                                fontWeight = FontWeight.Normal,
                                fontFeatureSettings = "tnum",
                            ),
                        ) {
                            append(stringResource(R.string.weekly_header_with_num, "", weekNumber).removePrefix(" · "))
                        }
                    }
                }
                Text(
                    text = splitWeek,
                    fontFamily = AtaMedFontFamily,
                    fontSize = 21.sp,
                    letterSpacing = (-0.4).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(end = 10.dp),
                )
                activeCommittee?.let { comm ->
                    Spacer(Modifier.height(6.dp))
                    Surface(
                        color = AtaMedColors.SurfaceContainer,
                        shape = RoundedCornerShape(999.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.daily_committee_title, comm.committeeCode, comm.title),
                            color = AtaMedColors.TextSecondary,
                            fontFamily = AtaMedFontFamily,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
            }

            MainTab.EXAMS -> {
                Text(
                    text = stringResource(R.string.exams_header_title),
                    color = AtaMedColors.TextPrimary,
                    fontFamily = AtaMedFontFamily,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp,
                    modifier = Modifier.padding(end = 10.dp),
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // Contextual summary pill 1: Next exam countdown
                    val nextLabel = if (nextExam != null) {
                        val kindText = when (ExamKind.fromNameOrOther(nextExam.exam.kind)) {
                            ExamKind.PRACTICAL -> stringResource(R.string.alarm_type_practical)
                            ExamKind.THEORETIC -> stringResource(R.string.alarm_type_theoretic)
                            ExamKind.YOK_OR_OTHER -> stringResource(R.string.alarm_type_exam)
                        }
                        if (nextExam.daysRemaining <= 0L) {
                            stringResource(R.string.exams_summary_next_today, kindText)
                        } else {
                            stringResource(R.string.exams_summary_next_days, kindText, nextExam.daysRemaining.toInt())
                        }
                    } else {
                        stringResource(R.string.exams_summary_none)
                    }
                    Surface(
                        color = if (nextExam != null) AtaMedColors.WarningContainer else AtaMedColors.SurfaceContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onExamBannerClick),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = nextLabel,
                                color = if (nextExam != null) AtaMedColors.OnWarningContainer else AtaMedColors.TextSecondary,
                                style = tabularStyle(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    // Contextual summary pill 2: Absence standing
                    val absenceLabel = if (activeCommittee != null && activeCommitteeAbsenceLimit != null) {
                        stringResource(
                            R.string.exams_summary_absence_comm,
                            activeCommittee.committeeCode,
                            fmtHeaderNum(activeCommitteeAbsenceUsed),
                            fmtHeaderNum(activeCommitteeAbsenceLimit),
                        )
                    } else {
                        stringResource(R.string.exams_summary_absence_total, fmtHeaderNum(totalAbsenceHours))
                    }
                    val overLimit = activeCommitteeAbsenceLimit != null &&
                        activeCommitteeAbsenceUsed > activeCommitteeAbsenceLimit
                    Surface(
                        color = if (overLimit) AtaMedColors.ErrorContainer else AtaMedColors.SurfaceContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onAbsenceSummaryClick),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = absenceLabel,
                                color = if (overLimit) AtaMedColors.OnErrorContainer else AtaMedColors.TextPrimary,
                                style = tabularStyle(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        if (activeTab != MainTab.EXAMS && nextAlarmResult?.exactAlarmPermissionMissing == true) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.daily_alarm_perm_missing),
                color = AtaMedColors.ErrorRed,
                fontFamily = AtaMedFontFamily,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .padding(end = 10.dp)
                    .clickable(onClick = onSettingsClick),
            )
        }
    }
}

private fun fmtHeaderNum(v: Double): String =
    if (v == v.toLong().toDouble()) v.toLong().toString()
    else String.format(Locale.ROOT, "%.1f", v)
