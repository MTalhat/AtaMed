package com.talha.atamed.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.talha.atamed.R
import com.talha.atamed.domain.SlotKeyFactory
import com.talha.atamed.domain.SlotType
import com.talha.atamed.domain.SubjectColorPalette
import com.talha.atamed.ui.BlockEditDraftCommit
import com.talha.atamed.ui.CardAlarmStatus
import com.talha.atamed.ui.EffectiveLessonCard
import com.talha.atamed.ui.theme.AtaMedColors
import com.talha.atamed.ui.theme.AtaMedDimens
import com.talha.atamed.ui.theme.AtaMedFontFamily
import com.talha.atamed.ui.theme.tabularStyle
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BlockEditSheet(
    item: EffectiveLessonCard,
    defaultLeadMinutes: Int,
    onDismiss: () -> Unit,
    onCommitChanges: (BlockEditDraftCommit) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scrollState = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()
    val card = item.card

    // Initial values captured per block key
    val initialAlarmOn = item.alarmStatus == CardAlarmStatus.MANUAL_ON || item.alarmStatus == CardAlarmStatus.AUTO_ON
    val initialLead = item.existingAlarm?.leadMinutes ?: defaultLeadMinutes
    val initialUseExact = item.existingAlarm?.exactOverrideMinutes != null
    val initialExactText = item.existingAlarm?.exactOverrideMinutes?.let { SlotKeyFactory.formatMinutes(it) }.orEmpty()
    val initialCustomLabel = item.existingAlarm?.customLabel.orEmpty()

    val initialCanceled = card.isCanceled
    val initialRoom = item.existingOverride?.roomOverride.orEmpty()
    val initialStartText = SlotKeyFactory.formatMinutes(item.existingOverride?.startOverride ?: item.originalStartMinutes)
    val initialEndText = SlotKeyFactory.formatMinutes(item.existingOverride?.endOverride ?: item.originalEndMinutes)
    val initialNote = item.note

    // Staged local draft for ALL 4 sections (committed atomically via single pinned Kaydet)
    var alarmEnabled by remember(card.alarmSlotKey) { mutableStateOf(initialAlarmOn) }
    var leadMinutes by remember(card.alarmSlotKey) { mutableIntStateOf(initialLead) }
    var useExactTime by remember(card.alarmSlotKey) { mutableStateOf(initialUseExact) }
    var exactTimeText by remember(card.alarmSlotKey) { mutableStateOf(initialExactText) }
    var customLabel by remember(card.alarmSlotKey) { mutableStateOf(initialCustomLabel) }
    var resetAlarmRequested by remember(card.alarmSlotKey) { mutableStateOf(false) }

    var isCanceled by remember(card.alarmSlotKey) { mutableStateOf(initialCanceled) }
    var roomText by remember(card.alarmSlotKey) { mutableStateOf(initialRoom) }
    var startText by remember(card.alarmSlotKey) { mutableStateOf(initialStartText) }
    var endText by remember(card.alarmSlotKey) { mutableStateOf(initialEndText) }
    var noteText by remember(card.alarmSlotKey) { mutableStateOf(initialNote) }
    var resetOverrideRequested by remember(card.alarmSlotKey) { mutableStateOf(false) }

    var stagedAbsence by remember(card.alarmSlotKey) { mutableStateOf(item.hasAbsenceLogged) }

    var previewTone by remember(card.alarmSlotKey) { mutableStateOf(item.subjectTone) }
    var colorChanged by remember(card.alarmSlotKey) { mutableStateOf(false) }
    var stagedColorArgb by remember(card.alarmSlotKey) { mutableStateOf<Long?>(null) }

    var exactTimeError by remember(card.alarmSlotKey) { mutableStateOf<String?>(null) }
    var overrideTimeError by remember(card.alarmSlotKey) { mutableStateOf<String?>(null) }

    val alarmDirty = resetAlarmRequested ||
        alarmEnabled != initialAlarmOn ||
        leadMinutes != initialLead ||
        useExactTime != initialUseExact ||
        exactTimeText.trim() != initialExactText ||
        customLabel.trim() != initialCustomLabel.trim()

    val overrideDirty = resetOverrideRequested ||
        isCanceled != initialCanceled ||
        roomText.trim() != initialRoom.trim() ||
        startText.trim() != initialStartText ||
        endText.trim() != initialEndText ||
        noteText.trim() != initialNote.trim()

    val absenceDirty = stagedAbsence != item.hasAbsenceLogged
    val hasAnyChanges = alarmDirty || overrideDirty || absenceDirty || colorChanged

    val liveHeaderAccent by animateColorAsState(
        targetValue = Color(previewTone.inkFor(AtaMedColors.IsDark)),
        animationSpec = tween(durationMillis = 160),
        label = "sheetHeaderAccent",
    )

    val invalidTimeMsg = stringResource(R.string.edit_invalid_time)
    val leadChoices = listOf(15, 30, 45, 60, 90)
    val categoryLabel = when (card.slotType) {
        SlotType.PRACTICAL, SlotType.FIELD -> stringResource(R.string.absence_practical)
        else -> stringResource(R.string.absence_theoretic)
    }

    // Nested scroll guard placed BETWEEN verticalScroll and ModalBottomSheet:
    // Prevents inner form scrolling/flinging back to top from dragging the sheet downward.
    val sheetScrollGuard = remember(scrollState) {
        object : NestedScrollConnection {
            var innerScrolledInGesture = false

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (scrollState.value > 0 || (available.y < 0f && scrollState.canScrollForward)) {
                    innerScrolledInGesture = true
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (consumed.y != 0f) {
                    innerScrolledInGesture = true
                }
                if (source == NestedScrollSource.UserInput && available.y > 0f &&
                    (innerScrolledInGesture || scrollState.value > 0)
                ) {
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                val wasInner = innerScrolledInGesture
                innerScrolledInGesture = false
                return if (wasInner && available.y > 0f) {
                    Velocity(0f, available.y)
                } else {
                    Velocity.Zero
                }
            }
        }
    }

    LaunchedEffect(scrollState.isScrollInProgress) {
        if (!scrollState.isScrollInProgress) {
            sheetScrollGuard.innerScrolledInGesture = false
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = AtaMedColors.SurfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding(),
        ) {
            // Fixed non-scrolling header with live department squircle icon preview (dragging here dismisses cleanly)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SubjectSquircleNode(
                    department = card.department,
                    slotType = card.slotType,
                    accentColor = liveHeaderAccent,
                    size = AtaMedDimens.SquircleNodeSize,
                    cornerRadius = AtaMedDimens.SquircleNodeRadius,
                    iconSize = 19.dp,
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = card.department,
                            color = liveHeaderAccent,
                            fontFamily = AtaMedFontFamily,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                        AnimatedVisibility(
                            visible = hasAnyChanges,
                            enter = fadeIn(tween(150)),
                            exit = fadeOut(tween(120)),
                        ) {
                            Surface(
                                color = AtaMedColors.ChromePrimaryContainer,
                                shape = RoundedCornerShape(6.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.edit_staged_badge),
                                    color = AtaMedColors.ChromeOnPrimaryContainer,
                                    fontFamily = AtaMedFontFamily,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }
                    Text(
                        text = card.topic.ifBlank { stringResource(R.string.edit_block_title) },
                        color = AtaMedColors.TextPrimary,
                        fontFamily = AtaMedFontFamily,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "${SlotKeyFactory.formatMinutes(item.originalStartMinutes)}–${SlotKeyFactory.formatMinutes(item.originalEndMinutes)} · ${item.originalRoom}",
                        color = AtaMedColors.TextSecondary,
                        style = tabularStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = AtaMedColors.Border)

            // Bounded scrollable body (never drags bottom sheet mid-scroll)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .nestedScroll(sheetScrollGuard)
                    .verticalScroll(scrollState)
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // 1. Alarm Section
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.edit_alarm_section),
                        color = AtaMedColors.TextPrimary,
                        fontFamily = AtaMedFontFamily,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (item.existingAlarm != null && !resetAlarmRequested) {
                        TextButton(
                            onClick = {
                                resetAlarmRequested = true
                                alarmEnabled = item.alarmStatus == CardAlarmStatus.AUTO_ON
                                leadMinutes = defaultLeadMinutes
                                useExactTime = false
                                exactTimeText = ""
                                customLabel = ""
                                exactTimeError = null
                            },
                        ) {
                            Text(stringResource(R.string.action_reset), color = AtaMedColors.TextSecondary, fontSize = 12.5.sp)
                        }
                    }
                }

                if (item.alarmStatus == CardAlarmStatus.BLOCKED && !card.isCanceled) {
                    Text(
                        text = stringResource(R.string.edit_alarm_blocked_note),
                        color = AtaMedColors.TextSecondary,
                        fontFamily = AtaMedFontFamily,
                        fontSize = 12.sp,
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.edit_alarm_enabled),
                            color = AtaMedColors.TextPrimary,
                            fontFamily = AtaMedFontFamily,
                            fontSize = 14.sp,
                        )
                        Switch(
                            checked = alarmEnabled,
                            onCheckedChange = {
                                alarmEnabled = it
                                resetAlarmRequested = false
                            },
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.edit_alarm_exact_toggle),
                            color = AtaMedColors.TextSecondary,
                            fontFamily = AtaMedFontFamily,
                            fontSize = 13.sp,
                        )
                        Switch(
                            checked = useExactTime,
                            onCheckedChange = {
                                useExactTime = it
                                exactTimeError = null
                                resetAlarmRequested = false
                            },
                        )
                    }

                    if (useExactTime) {
                        OutlinedTextField(
                            value = exactTimeText,
                            onValueChange = {
                                exactTimeText = it
                                exactTimeError = null
                                resetAlarmRequested = false
                            },
                            label = { Text(stringResource(R.string.edit_alarm_exact_hint)) },
                            isError = exactTimeError != null,
                            supportingText = exactTimeError?.let { err -> { Text(err) } },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.edit_alarm_lead_label),
                            color = AtaMedColors.TextSecondary,
                            fontFamily = AtaMedFontFamily,
                            fontSize = 12.sp,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            leadChoices.forEach { mins ->
                                val selected = leadMinutes == mins
                                Surface(
                                    color = if (selected) AtaMedColors.ChromePrimaryContainer else AtaMedColors.SurfaceContainerLow,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .heightIn(min = 42.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            leadMinutes = mins
                                            resetAlarmRequested = false
                                        },
                                ) {
                                    Text(
                                        text = stringResource(R.string.edit_alarm_lead_chip, mins),
                                        color = if (selected) AtaMedColors.ChromeOnPrimaryContainer else AtaMedColors.TextPrimary,
                                        fontFamily = AtaMedFontFamily,
                                        fontSize = 12.5.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = customLabel,
                        onValueChange = {
                            customLabel = it
                            resetAlarmRequested = false
                        },
                        label = { Text(stringResource(R.string.edit_alarm_custom_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                HorizontalDivider(color = AtaMedColors.Border)

                // 2. Override Section
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.edit_override_section),
                        color = AtaMedColors.TextPrimary,
                        fontFamily = AtaMedFontFamily,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (item.existingOverride != null && !resetOverrideRequested) {
                        TextButton(
                            onClick = {
                                resetOverrideRequested = true
                                isCanceled = false
                                roomText = ""
                                startText = SlotKeyFactory.formatMinutes(item.originalStartMinutes)
                                endText = SlotKeyFactory.formatMinutes(item.originalEndMinutes)
                                noteText = ""
                                overrideTimeError = null
                            },
                        ) {
                            Text(stringResource(R.string.action_reset), color = AtaMedColors.TextSecondary, fontSize = 12.5.sp)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.edit_canceled_toggle),
                        color = AtaMedColors.ErrorRed,
                        fontFamily = AtaMedFontFamily,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Switch(
                        checked = isCanceled,
                        onCheckedChange = {
                            isCanceled = it
                            resetOverrideRequested = false
                        },
                    )
                }
                OutlinedTextField(
                    value = roomText,
                    onValueChange = {
                        roomText = it
                        resetOverrideRequested = false
                    },
                    label = { Text(stringResource(R.string.edit_room_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = startText,
                        onValueChange = {
                            startText = it
                            overrideTimeError = null
                            resetOverrideRequested = false
                        },
                        label = { Text(stringResource(R.string.edit_start_label)) },
                        isError = overrideTimeError != null,
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = endText,
                        onValueChange = {
                            endText = it
                            overrideTimeError = null
                            resetOverrideRequested = false
                        },
                        label = { Text(stringResource(R.string.edit_end_label)) },
                        isError = overrideTimeError != null,
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (overrideTimeError != null) {
                    Text(
                        text = overrideTimeError.orEmpty(),
                        color = AtaMedColors.ErrorRed,
                        fontFamily = AtaMedFontFamily,
                        fontSize = 12.sp,
                    )
                }
                OutlinedTextField(
                    value = noteText,
                    onValueChange = {
                        noteText = it
                        resetOverrideRequested = false
                    },
                    label = { Text(stringResource(R.string.edit_note_label)) },
                    modifier = Modifier.fillMaxWidth(),
                )

                HorizontalDivider(color = AtaMedColors.Border)

                // 3. Absence Section (staged locally until pinned Kaydet)
                Text(
                    text = stringResource(R.string.edit_absence_section),
                    color = AtaMedColors.TextPrimary,
                    fontFamily = AtaMedFontFamily,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                OutlinedButton(
                    onClick = { stagedAbsence = !stagedAbsence },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.dp,
                        if (stagedAbsence) AtaMedColors.ErrorRed else AtaMedColors.Border,
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (stagedAbsence) AtaMedColors.ErrorContainer else Color.Transparent,
                        contentColor = if (stagedAbsence) AtaMedColors.OnErrorContainer else AtaMedColors.TextPrimary,
                    ),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text(
                        text = if (stagedAbsence) {
                            stringResource(R.string.edit_absence_remove)
                        } else {
                            stringResource(R.string.edit_absence_add, card.slotCount, categoryLabel)
                        },
                        fontFamily = AtaMedFontFamily,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                HorizontalDivider(color = AtaMedColors.Border)

                // 4. Department Color Swatches — balanced 6x2 grid with >=48dp touch targets & centered checkmark
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.edit_color_section),
                        color = AtaMedColors.TextPrimary,
                        fontFamily = AtaMedFontFamily,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    TextButton(
                        onClick = {
                            stagedColorArgb = null
                            colorChanged = true
                            previewTone = SubjectColorPalette.defaultToneForDepartment(card.department, card.slotType)
                        },
                    ) {
                        Text(stringResource(R.string.action_reset), color = AtaMedColors.TextSecondary, fontSize = 12.5.sp)
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SubjectColorPalette.SWATCH_TONES.chunked(6).forEach { rowTones ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            rowTones.forEach { tone ->
                                val swatchColor = Color(tone.inkFor(AtaMedColors.IsDark))
                                val selected = previewTone == tone
                                val checkTint = if (swatchColor.luminance() > 0.45f) {
                                    Color(0xFF141416)
                                } else {
                                    Color.White
                                }
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            previewTone = tone
                                            stagedColorArgb = tone.darkInk
                                            colorChanged = true
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(swatchColor)
                                            .then(
                                                if (selected) {
                                                    Modifier.border(
                                                        width = 2.5.dp,
                                                        color = AtaMedColors.TextPrimary,
                                                        shape = CircleShape,
                                                    )
                                                } else {
                                                    Modifier
                                                },
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (selected) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_check),
                                                contentDescription = null,
                                                tint = checkTint,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
            }

            // Single pinned bottom action bar anchored above navigationBarsPadding()
            Surface(
                color = AtaMedColors.SurfaceContainer,
                tonalElevation = 0.dp,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding(),
                ) {
                    HorizontalDivider(color = AtaMedColors.Border)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(AtaMedDimens.CardRadius),
                            border = BorderStroke(1.dp, AtaMedColors.Border),
                            modifier = Modifier.weight(0.4f).height(48.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.action_cancel),
                                color = AtaMedColors.TextSecondary,
                                fontFamily = AtaMedFontFamily,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Button(
                            onClick = {
                                if (!hasAnyChanges) {
                                    onDismiss()
                                    return@Button
                                }
                                val parsedExact = if (alarmDirty && !resetAlarmRequested && useExactTime &&
                                    !(item.alarmStatus == CardAlarmStatus.BLOCKED && !card.isCanceled)
                                ) {
                                    parseClockMinutes(exactTimeText) ?: run {
                                        exactTimeError = invalidTimeMsg
                                        coroutineScope.launch { scrollState.animateScrollTo(0) }
                                        return@Button
                                    }
                                } else {
                                    null
                                }
                                val sMin = parseClockMinutes(startText)
                                val eMin = parseClockMinutes(endText)
                                if (overrideDirty && !resetOverrideRequested && (sMin == null || eMin == null || sMin >= eMin)) {
                                    overrideTimeError = invalidTimeMsg
                                    return@Button
                                }
                                val startOv = sMin?.takeIf { it != item.originalStartMinutes }
                                val endOv = eMin?.takeIf { it != item.originalEndMinutes }

                                onCommitChanges(
                                    BlockEditDraftCommit(
                                        alarmChanged = alarmDirty && !(item.alarmStatus == CardAlarmStatus.BLOCKED && !card.isCanceled),
                                        resetAlarm = resetAlarmRequested,
                                        alarmEnabled = alarmEnabled,
                                        leadMinutes = leadMinutes,
                                        exactOverrideMinutes = parsedExact,
                                        customLabel = customLabel,
                                        overrideChanged = overrideDirty,
                                        resetOverride = resetOverrideRequested,
                                        isCanceled = isCanceled,
                                        roomOverride = roomText,
                                        startOverride = startOv,
                                        endOverride = endOv,
                                        note = noteText,
                                        absenceChanged = absenceDirty,
                                        logAbsence = stagedAbsence,
                                        colorChanged = colorChanged,
                                        departmentColorArgb = stagedColorArgb,
                                    ),
                                )
                            },
                            shape = RoundedCornerShape(AtaMedDimens.CardRadius),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AtaMedColors.ChromePrimary,
                                contentColor = AtaMedColors.ChromeOnPrimary,
                            ),
                            modifier = Modifier.weight(0.6f).height(48.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.action_save),
                                fontFamily = AtaMedFontFamily,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}

private val CLOCK_REGEX = Regex("^(\\d{2}):(\\d{2})$")

private fun parseClockMinutes(raw: String): Int? {
    val m = CLOCK_REGEX.matchEntire(raw.trim()) ?: return null
    val hh = m.groupValues[1].toIntOrNull() ?: return null
    val mm = m.groupValues[2].toIntOrNull() ?: return null
    if (hh !in 0..23 || mm !in 0..59) return null
    return hh * 60 + mm
}
