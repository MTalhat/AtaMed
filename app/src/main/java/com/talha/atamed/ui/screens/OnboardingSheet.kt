package com.talha.atamed.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.talha.atamed.R
import com.talha.atamed.data.model.ClassInfoDto
import com.talha.atamed.ui.theme.AtaMedColors
import com.talha.atamed.ui.theme.AtaMedFontFamily

/**
 * Full-screen onboarding strictly for first-run mandatory class/group selection.
 */
@Composable
fun OnboardingSheet(
    classes: List<ClassInfoDto>,
    initialClass: String,
    initialGroup: String,
    onConfirm: (classCode: String, group: String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AtaMedColors.Background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 28.dp),
    ) {
        Spacer(Modifier.height(24.dp))
        Text(
            text = stringResource(R.string.app_name),
            color = AtaMedColors.ChromePrimary,
            fontFamily = AtaMedFontFamily,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.onboarding_title),
            color = AtaMedColors.TextPrimary,
            fontFamily = AtaMedFontFamily,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.onboarding_subtitle),
            color = AtaMedColors.TextSecondary,
            fontFamily = AtaMedFontFamily,
            fontSize = 14.sp,
        )

        Spacer(Modifier.height(28.dp))

        ClassGroupPickerContent(
            classes = classes,
            initialClass = initialClass,
            initialGroup = initialGroup,
            confirmLabel = stringResource(R.string.action_continue),
            onConfirm = onConfirm,
        )

        Spacer(Modifier.height(20.dp))
        Surface(
            color = AtaMedColors.SurfaceContainerLow,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = stringResource(R.string.unofficial_disclaimer),
                color = AtaMedColors.TextSecondary,
                fontFamily = AtaMedFontFamily,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(14.dp),
            )
        }
    }
}

/**
 * Compact ModalBottomSheet for switching class/group inside the app.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClassGroupPickerSheet(
    classes: List<ClassInfoDto>,
    initialClass: String,
    initialGroup: String,
    onConfirm: (classCode: String, group: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = AtaMedColors.SurfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
        ) {
            Text(
                text = stringResource(R.string.onboarding_change_title),
                color = AtaMedColors.TextPrimary,
                fontFamily = AtaMedFontFamily,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(16.dp))

            ClassGroupPickerContent(
                classes = classes,
                initialClass = initialClass,
                initialGroup = initialGroup,
                confirmLabel = stringResource(R.string.action_save),
                onConfirm = onConfirm,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ClassGroupPickerContent(
    classes: List<ClassInfoDto>,
    initialClass: String,
    initialGroup: String,
    confirmLabel: String,
    onConfirm: (classCode: String, group: String) -> Unit,
) {
    var selectedClass by remember(initialClass, classes) {
        mutableStateOf(
            initialClass.takeIf { c -> classes.any { it.classCode == c } }
                ?: classes.firstOrNull()?.classCode.orEmpty(),
        )
    }
    val activeClassInfo = classes.firstOrNull { it.classCode == selectedClass }
    var selectedGroup by remember(selectedClass, initialGroup) {
        val validLeafs = activeClassInfo?.leafGroups.orEmpty()
        mutableStateOf(
            when {
                initialGroup in validLeafs -> initialGroup
                validLeafs.size == 1 -> validLeafs.first()
                else -> ""
            },
        )
    }

    if (classes.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CircularProgressIndicator(color = AtaMedColors.ChromePrimary)
            Spacer(Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.onboarding_loading),
                color = AtaMedColors.TextSecondary,
                fontFamily = AtaMedFontFamily,
                fontSize = 14.sp,
            )
        }
        return
    }

    Text(
        text = stringResource(R.string.onboarding_class_label),
        color = AtaMedColors.TextSecondary,
        fontFamily = AtaMedFontFamily,
        fontSize = 12.5.sp,
        fontWeight = FontWeight.SemiBold,
    )
    Spacer(Modifier.height(8.dp))
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        classes.forEach { info ->
            val active = info.classCode == selectedClass
            SelectionPill(
                label = info.classCode,
                selected = active,
                onClick = {
                    selectedClass = info.classCode
                    selectedGroup = if (info.leafGroups.size == 1) info.leafGroups.first() else ""
                },
            )
        }
    }

    if (activeClassInfo != null) {
        Spacer(Modifier.height(20.dp))
        Text(
            text = stringResource(R.string.onboarding_group_label),
            color = AtaMedColors.TextSecondary,
            fontFamily = AtaMedFontFamily,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
        )
        if (activeClassInfo.requiresSubGroup) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.onboarding_subgroup_hint),
                color = AtaMedColors.ChromePrimary,
                fontFamily = AtaMedFontFamily,
                fontSize = 11.5.sp,
                lineHeight = 15.sp,
            )
        }
        Spacer(Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            activeClassInfo.leafGroups.forEach { leaf ->
                SelectionPill(
                    label = leaf,
                    selected = selectedGroup == leaf,
                    onClick = { selectedGroup = leaf },
                )
            }
        }
    }

    Spacer(Modifier.height(24.dp))

    val canContinue = selectedClass.isNotBlank() &&
        selectedGroup.isNotBlank() &&
        activeClassInfo?.leafGroups?.contains(selectedGroup) == true

    Button(
        onClick = { onConfirm(selectedClass, selectedGroup) },
        enabled = canContinue,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = AtaMedColors.ChromePrimary,
            contentColor = AtaMedColors.ChromeOnPrimary,
            disabledContainerColor = AtaMedColors.SurfaceContainerHighest,
            disabledContentColor = AtaMedColors.TextMuted,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp),
    ) {
        Text(
            text = confirmLabel,
            fontFamily = AtaMedFontFamily,
            fontSize = 15.5.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun SelectionPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        color = if (selected) AtaMedColors.ChromePrimaryContainer else AtaMedColors.SurfaceContainer,
        shape = RoundedCornerShape(12.dp),
        border = if (selected) {
            BorderStroke(1.5.dp, AtaMedColors.ChromePrimary.copy(alpha = 0.6f))
        } else {
            null
        },
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            color = if (selected) AtaMedColors.ChromeOnPrimaryContainer else AtaMedColors.TextPrimary,
            fontFamily = AtaMedFontFamily,
            fontSize = 15.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 13.dp),
        )
    }
}
