package com.talha.atamed.ui.screens

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.talha.atamed.R
import com.talha.atamed.data.db.AbsenceLogEntity
import com.talha.atamed.data.db.OfficialCommitteeEntity
import com.talha.atamed.data.db.OfficialExamEntity
import com.talha.atamed.data.db.ScheduleConflictEntity
import com.talha.atamed.domain.SlotKeyFactory
import com.talha.atamed.domain.SlotType
import com.talha.atamed.domain.SubjectColorPalette
import com.talha.atamed.ui.MainUiState
import com.talha.atamed.ui.components.SubjectSquircleNode
import com.talha.atamed.ui.theme.AtaMedColors
import com.talha.atamed.ui.theme.AtaMedDimens
import com.talha.atamed.ui.theme.AtaMedFontFamily
import com.talha.atamed.ui.theme.tabularStyle
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExamsAndAbsenceScreen(
    state: MainUiState,
    selectedSubTab: Int,
    onSelectSubTab: (Int) -> Unit,
    onOpenConflicts: (OfficialExamEntity, List<ScheduleConflictEntity>) -> Unit,
    onUpdateLimits: (committeeCode: String, theoreticMax: Double?, practicalMax: Double?) -> Unit,
    onRemoveAbsenceLog: (AbsenceLogEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    var editingCommittee by remember { mutableStateOf<OfficialCommitteeEntity?>(null) }
    var infoCommittee by remember { mutableStateOf<OfficialCommitteeEntity?>(null) }

    Column(modifier = modifier.fillMaxSize()) {
        val subTabs = listOf(
            0 to stringResource(R.string.subtab_exams),
            1 to stringResource(R.string.subtab_absence),
        )
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
        ) {
            subTabs.forEachIndexed { index, (tabId, label) ->
                SegmentedButton(
                    selected = selectedSubTab == tabId,
                    onClick = { onSelectSubTab(tabId) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = subTabs.size),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = AtaMedColors.ChromePrimaryContainer,
                        activeContentColor = AtaMedColors.ChromeOnPrimaryContainer,
                        inactiveContainerColor = AtaMedColors.SurfaceContainerLow,
                        inactiveContentColor = AtaMedColors.TextSecondary,
                        activeBorderColor = AtaMedColors.ChromePrimary.copy(alpha = 0.35f),
                        inactiveBorderColor = AtaMedColors.Border,
                    ),
                    label = {
                        Text(
                            text = label,
                            fontFamily = AtaMedFontFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    },
                )
            }
        }

        Crossfade(
            targetState = selectedSubTab,
            animationSpec = tween(durationMillis = 150),
            label = "examsAbsenceSubTabCrossfade",
            modifier = Modifier.weight(1f),
        ) { tab ->
            if (tab == 0) {
                ExamsListContent(state, onOpenConflicts)
            } else {
                AbsenceContent(
                    state = state,
                    onEditLimits = { editingCommittee = it },
                    onShowPctInfo = { infoCommittee = it },
                    onRemoveAbsenceLog = onRemoveAbsenceLog,
                )
            }
        }
    }

    editingCommittee?.let { comm ->
        // Refinement #1: Default to excelReported20Pct (e.g. 9h for 1TR Committee #7) to protect students
        val currentTheoLimit = state.absenceLimits
            .firstOrNull { it.committeeCode == comm.committeeCode && it.category == "THEORETIC" }
            ?.maxAbsentHours
            ?: comm.excelReported20Pct
            ?: comm.computedTheoretical20Pct
        val currentPracLimit = state.absenceLimits
            .firstOrNull { it.committeeCode == comm.committeeCode && it.category == "PRACTICAL" }
            ?.maxAbsentHours

        AbsenceLimitDialog(
            committee = comm,
            initialTheoretic = currentTheoLimit,
            initialPractical = currentPracLimit,
            onDismiss = { editingCommittee = null },
            onSave = { theo, prac ->
                onUpdateLimits(comm.committeeCode, theo, prac)
                editingCommittee = null
            },
        )
    }

    infoCommittee?.let { comm ->
        val excelLimit = comm.excelReported20Pct ?: comm.computedTheoretical20Pct
        AlertDialog(
            onDismissRequest = { infoCommittee = null },
            containerColor = AtaMedColors.SurfaceContainerHigh,
            title = {
                Text(
                    text = stringResource(R.string.absence_pct_info_title),
                    color = AtaMedColors.TextPrimary,
                    fontFamily = AtaMedFontFamily,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Text(
                    text = stringResource(
                        R.string.absence_pct_info_body,
                        fmtNum(excelLimit),
                        fmtNum(comm.theoreticalHours),
                        fmtNum(comm.computedTheoretical20Pct),
                    ),
                    color = AtaMedColors.TextSecondary,
                    fontFamily = AtaMedFontFamily,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                )
            },
            confirmButton = {
                TextButton(onClick = { infoCommittee = null }) {
                    Text(
                        text = stringResource(R.string.action_understood),
                        color = AtaMedColors.ChromePrimary,
                        fontFamily = AtaMedFontFamily,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            },
        )
    }
}

@Composable
private fun ExamsListContent(
    state: MainUiState,
    onOpenConflicts: (OfficialExamEntity, List<ScheduleConflictEntity>) -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    val sortedExams = remember(state.exams, state.todayDate) {
        val todayStr = state.todayDate.toString()
        val upcoming = state.exams.filter { it.date >= todayStr }.sortedWith(compareBy({ it.date }, { it.startMinutes }))
        val past = state.exams.filter { it.date < todayStr }.sortedByDescending { it.date }
        upcoming + past
    }

    if (sortedExams.isEmpty()) {
        Column(
            modifier = Modifier.fillMaxSize().padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.exam_no_exams),
                color = AtaMedColors.TextSecondary,
                fontFamily = AtaMedFontFamily,
                fontSize = 13.sp,
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(sortedExams, key = { it.examKey }) { exam ->
            val examDate = runCatching { LocalDate.parse(exam.date) }.getOrNull()
            val days = if (examDate != null) ChronoUnit.DAYS.between(state.todayDate, examDate) else 0L
            val conflicts = exam.conflictIdsCsv
                .split(',')
                .filter { it.isNotBlank() }
                .mapNotNull { state.conflictsById[it] }
            val hasHigh = conflicts.any { it.severity == "HIGH" }
            val hasMedium = conflicts.any { it.severity == "MEDIUM" }

            val cardBorder = if (!AtaMedColors.IsDark && !AtaMedColors.IsDynamicActive) {
                BorderStroke(1.dp, AtaMedColors.Border)
            } else {
                null
            }
            val examNodeColor = if (days < 0L) {
                AtaMedColors.TextMuted
            } else {
                Color(SubjectColorPalette.defaultToneForDepartment("", SlotType.EXAM).inkFor(AtaMedColors.IsDark))
            }

            Surface(
                color = AtaMedColors.SurfaceContainerLow,
                shape = RoundedCornerShape(AtaMedDimens.CardRadius),
                border = cardBorder,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(AtaMedDimens.CardRadius))
                    .clickable(enabled = conflicts.isNotEmpty()) { onOpenConflicts(exam, conflicts) },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    SubjectSquircleNode(
                        department = exam.title,
                        slotType = SlotType.EXAM,
                        accentColor = examNodeColor,
                        size = 34.dp,
                        cornerRadius = 10.dp,
                        iconSize = 18.dp,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top,
                    ) {
                        Text(
                            text = if (exam.committeeCode.isNotBlank()) "${exam.committeeCode} · ${exam.title}" else exam.title,
                            color = if (days < 0L) AtaMedColors.TextSecondary else AtaMedColors.TextPrimary,
                            fontFamily = AtaMedFontFamily,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(10.dp))
                        val (pillBg, pillFg) = when {
                            days < 0L -> AtaMedColors.SurfaceContainerHigh to AtaMedColors.TextMuted
                            days <= 7L -> AtaMedColors.ErrorContainer to AtaMedColors.OnErrorContainer
                            else -> AtaMedColors.WarningContainer to AtaMedColors.OnWarningContainer
                        }
                        Surface(
                            color = pillBg,
                            shape = RoundedCornerShape(6.dp),
                        ) {
                            Text(
                                text = when {
                                    days < 0L -> stringResource(R.string.exam_passed)
                                    days == 0L -> stringResource(R.string.exam_today)
                                    else -> stringResource(R.string.exam_in_days, days.toInt())
                                },
                                color = pillFg,
                                style = tabularStyle(fontSize = 10.5.sp, fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            )
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val dateLabel = examDate?.format(DateTimeFormatter.ofPattern("d MMM yyyy · EEE", locale)) ?: exam.date
                        val timeLabel = "${SlotKeyFactory.formatMinutes(exam.startMinutes)}–${SlotKeyFactory.formatMinutes(exam.endMinutes)}"
                        Text(
                            text = listOf(dateLabel, timeLabel, exam.room).filter { it.isNotBlank() }.joinToString(" · "),
                            color = AtaMedColors.TextSecondary,
                            style = tabularStyle(fontSize = 11.5.sp, fontWeight = FontWeight.Normal),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )

                        if (conflicts.isNotEmpty()) {
                            Spacer(Modifier.width(8.dp))
                            val badgeText = if (conflicts.size == 1) {
                                when (conflicts.first().category) {
                                    "DATE_MISMATCH", "WRONG_YEAR" -> stringResource(R.string.conflict_badge_date)
                                    "TIME_MISMATCH" -> stringResource(R.string.conflict_badge_time)
                                    "ROOM_MISMATCH" -> stringResource(R.string.conflict_badge_room)
                                    "MISSING_IN_TIMETABLE" -> stringResource(R.string.conflict_badge_missing)
                                    else -> stringResource(R.string.conflict_badge_count, 1)
                                }
                            } else {
                                stringResource(R.string.conflict_badge_count, conflicts.size)
                            }
                            val (bg, fg) = when {
                                hasHigh -> AtaMedColors.ErrorContainer to AtaMedColors.OnErrorContainer
                                hasMedium -> AtaMedColors.WarningContainer to AtaMedColors.OnWarningContainer
                                else -> AtaMedColors.SurfaceContainerHigh to AtaMedColors.TextSecondary
                            }
                            Surface(
                                color = bg,
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { onOpenConflicts(exam, conflicts) },
                            ) {
                                Text(
                                    text = badgeText,
                                    color = fg,
                                    fontFamily = AtaMedFontFamily,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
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

@Composable
private fun AbsenceContent(
    state: MainUiState,
    onEditLimits: (OfficialCommitteeEntity) -> Unit,
    onShowPctInfo: (OfficialCommitteeEntity) -> Unit,
    onRemoveAbsenceLog: (AbsenceLogEntity) -> Unit,
) {
    val logsByCommCat = remember(state.absenceLogs) {
        state.absenceLogs.groupBy { it.committeeCode to it.category }
            .mapValues { (_, list) -> list.sumOf { it.hours } }
    }
    val limitsByCommCat = remember(state.absenceLimits) {
        state.absenceLimits.associateBy { it.committeeCode to it.category }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(state.committees, key = { "${it.classCode}_${it.committeeCode}" }) { comm ->
            val theoUsed = logsByCommCat[comm.committeeCode to "THEORETIC"] ?: 0.0
            val pracUsed = logsByCommCat[comm.committeeCode to "PRACTICAL"] ?: 0.0
            // Refinement #1: Default to excelReported20Pct (e.g. 9h for 1TR Committee #7) to protect students
            val theoLimit = limitsByCommCat[comm.committeeCode to "THEORETIC"]?.maxAbsentHours
                ?: comm.excelReported20Pct
                ?: comm.computedTheoretical20Pct
            val pracLimit = limitsByCommCat[comm.committeeCode to "PRACTICAL"]?.maxAbsentHours

            val cardBorder = if (!AtaMedColors.IsDark && !AtaMedColors.IsDynamicActive) {
                BorderStroke(1.dp, AtaMedColors.Border)
            } else {
                null
            }

            Surface(
                color = AtaMedColors.SurfaceContainerLow,
                shape = RoundedCornerShape(AtaMedDimens.CardRadius),
                border = cardBorder,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${comm.committeeCode} · ${comm.title}",
                                color = AtaMedColors.TextPrimary,
                                fontFamily = AtaMedFontFamily,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "T ${fmtNum(comm.theoreticalHours)}h · P ${fmtNum(comm.practicalHours)}h · AKTS ${fmtNum(comm.ects)}",
                                color = AtaMedColors.TextMuted,
                                style = tabularStyle(fontSize = 11.sp, fontWeight = FontWeight.Normal),
                            )
                        }
                        TextButton(onClick = { onEditLimits(comm) }) {
                            Text(
                                text = stringResource(R.string.absence_edit_limits),
                                color = AtaMedColors.ChromePrimary,
                                fontFamily = AtaMedFontFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    AbsenceMeterRow(
                        label = stringResource(R.string.absence_theoretic),
                        used = theoUsed,
                        limit = theoLimit,
                        accent = AtaMedColors.ChromePrimary,
                    )
                    Spacer(Modifier.height(8.dp))
                    AbsenceMeterRow(
                        label = stringResource(R.string.absence_practical),
                        used = pracUsed,
                        limit = pracLimit,
                        accent = AtaMedColors.AccentGreen,
                    )

                    if (comm.hasPctAnomaly && comm.excelReported20Pct != null) {
                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.absence_pct_anomaly_note,
                                    fmtNum(comm.excelReported20Pct),
                                ),
                                color = AtaMedColors.TextSecondary,
                                fontFamily = AtaMedFontFamily,
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = { onShowPctInfo(comm) },
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_info),
                                    contentDescription = stringResource(R.string.cd_absence_info),
                                    tint = AtaMedColors.ChromePrimary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(4.dp))
            HorizontalDivider(color = AtaMedColors.Border)
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.absence_recent_logs).uppercase(Locale.forLanguageTag("tr")),
                color = AtaMedColors.TextSecondary,
                fontFamily = AtaMedFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.5.sp,
            )
        }

        if (state.absenceLogs.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.absence_empty_logs),
                    color = AtaMedColors.TextMuted,
                    fontFamily = AtaMedFontFamily,
                    fontSize = 12.5.sp,
                )
            }
        } else {
            items(state.absenceLogs, key = { it.id }) { log ->
                Surface(
                    color = AtaMedColors.SurfaceContainerLow,
                    shape = RoundedCornerShape(AtaMedDimens.CardRadius),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = log.note.ifBlank { log.slotKey },
                                color = AtaMedColors.TextPrimary,
                                fontFamily = AtaMedFontFamily,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${log.committeeCode} · ${if (log.category == "PRACTICAL") stringResource(R.string.absence_practical) else stringResource(R.string.absence_theoretic)} · ${fmtNum(log.hours)}h",
                                color = AtaMedColors.TextMuted,
                                style = tabularStyle(fontSize = 11.sp, fontWeight = FontWeight.Normal),
                            )
                        }
                        IconButton(
                            onClick = { onRemoveAbsenceLog(log) },
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_delete),
                                contentDescription = stringResource(R.string.cd_delete_absence),
                                tint = AtaMedColors.ErrorRed,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AbsenceMeterRow(
    label: String,
    used: Double,
    limit: Double?,
    accent: Color,
) {
    val ratio = if (limit != null && limit > 0.0) (used / limit).toFloat().coerceIn(0f, 1f) else 0f
    val barColor = when {
        limit != null && used > limit -> AtaMedColors.ErrorRed
        ratio >= 0.8f -> AtaMedColors.WarningAmber
        else -> accent
    }

    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(text = label, color = AtaMedColors.TextSecondary, fontFamily = AtaMedFontFamily, fontSize = 12.sp)
            Text(
                text = if (limit != null) {
                    stringResource(R.string.absence_progress_fmt, fmtNum(used), fmtNum(limit))
                } else {
                    "${fmtNum(used)} · ${stringResource(R.string.absence_limit_unset)}"
                },
                color = if (limit != null && used > limit) AtaMedColors.ErrorRed else AtaMedColors.TextPrimary,
                style = tabularStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
            )
        }
        Spacer(Modifier.height(5.dp))
        LinearProgressIndicator(
            progress = { ratio },
            color = barColor,
            trackColor = AtaMedColors.Border,
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(999.dp)),
        )
    }
}

@Composable
private fun AbsenceLimitDialog(
    committee: OfficialCommitteeEntity,
    initialTheoretic: Double,
    initialPractical: Double?,
    onDismiss: () -> Unit,
    onSave: (theoreticMax: Double?, practicalMax: Double?) -> Unit,
) {
    var theoText by remember { mutableStateOf(fmtNum(initialTheoretic)) }
    var pracText by remember { mutableStateOf(initialPractical?.let { fmtNum(it) }.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AtaMedColors.SurfaceContainerHigh,
        title = {
            Text(
                text = stringResource(R.string.absence_limit_dialog_title, committee.committeeCode),
                color = AtaMedColors.TextPrimary,
                fontFamily = AtaMedFontFamily,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.absence_practical_note),
                    color = AtaMedColors.TextSecondary,
                    fontFamily = AtaMedFontFamily,
                    fontSize = 12.sp,
                )
                OutlinedTextField(
                    value = theoText,
                    onValueChange = { theoText = it },
                    label = { Text(stringResource(R.string.absence_theoretic)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = pracText,
                    onValueChange = { pracText = it },
                    label = { Text(stringResource(R.string.absence_practical)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val theo = theoText.replace(',', '.').toDoubleOrNull()
                    val prac = pracText.replace(',', '.').toDoubleOrNull()
                    onSave(theo, prac)
                },
            ) {
                Text(stringResource(R.string.action_save), color = AtaMedColors.ChromePrimary)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel), color = AtaMedColors.TextSecondary)
            }
        },
    )
}

private fun fmtNum(v: Double): String =
    if (v == v.toLong().toDouble()) v.toLong().toString()
    else String.format(Locale.ROOT, "%.1f", v)
