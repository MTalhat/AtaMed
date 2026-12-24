package com.talha.atamed.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.talha.atamed.R
import com.talha.atamed.data.db.OfficialExamEntity
import com.talha.atamed.data.db.ScheduleConflictEntity
import com.talha.atamed.ui.theme.AtaMedColors

@Composable
fun ConflictDialog(
    exam: OfficialExamEntity,
    conflicts: List<ScheduleConflictEntity>,
    onDismiss: () -> Unit,
) {
    val isTurkish = androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language == "tr"

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AtaMedColors.SurfaceContainerHigh,
        title = {
            Column {
                Text(
                    text = stringResource(R.string.conflict_dialog_title),
                    color = AtaMedColors.TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = exam.title,
                    color = AtaMedColors.TextSecondary,
                    fontSize = 12.sp,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                conflicts.forEach { cf ->
                    val sevColor = when (cf.severity) {
                        "HIGH" -> AtaMedColors.ErrorRed
                        "MEDIUM" -> AtaMedColors.WarningAmber
                        else -> AtaMedColors.ChromePrimary
                    }
                    val sevText = when (cf.severity) {
                        "HIGH" -> stringResource(R.string.conflict_severity_high)
                        "MEDIUM" -> stringResource(R.string.conflict_severity_medium)
                        else -> stringResource(R.string.conflict_severity_minor)
                    }

                    Surface(
                        color = AtaMedColors.Background,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, sevColor.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Surface(
                                    color = sevColor.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(6.dp),
                                ) {
                                    Text(
                                        text = sevText,
                                        color = sevColor,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                                Text(
                                    text = cf.category,
                                    color = AtaMedColors.TextSecondary,
                                    fontSize = 11.sp,
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = if (isTurkish) cf.summaryTr else cf.summaryEn,
                                color = AtaMedColors.TextPrimary,
                                fontSize = 13.sp,
                            )
                            Spacer(Modifier.height(8.dp))
                            // Side-by-side comparison cards
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                ComparisonColumn(
                                    title = stringResource(R.string.conflict_source_exam),
                                    value = cf.examScheduleValue.ifBlank { "—" },
                                    modifier = Modifier.weight(1f),
                                )
                                ComparisonColumn(
                                    title = stringResource(R.string.conflict_source_timetable),
                                    value = cf.timetableValue.ifBlank { "—" },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close), color = AtaMedColors.ChromePrimary)
            }
        },
    )
}

@Composable
private fun ComparisonColumn(
    title: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = AtaMedColors.SurfaceElevated,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            Text(
                text = title,
                color = AtaMedColors.TextSecondary,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                color = AtaMedColors.TextPrimary,
                fontSize = 12.sp,
            )
        }
    }
}
