package com.talha.atamed.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.talha.atamed.R
import com.talha.atamed.data.IncomingFilePreview
import com.talha.atamed.ui.theme.AtaMedColors

@Composable
fun ImportPreviewSheet(
    preview: IncomingFilePreview,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onCancel,
        containerColor = AtaMedColors.SurfaceContainerHigh,
        title = {
            Text(
                text = when (preview) {
                    is IncomingFilePreview.Xlsx -> stringResource(R.string.import_xlsx_title)
                    is IncomingFilePreview.Backup -> stringResource(R.string.import_backup_title)
                },
                color = AtaMedColors.TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when (preview) {
                    is IncomingFilePreview.Xlsx -> {
                        val b = preview.bundle
                        Text(
                            text = b.sourceFileName,
                            color = AtaMedColors.ChromePrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = stringResource(
                                R.string.import_meta_line,
                                b.academicYear,
                                b.slots.size,
                                b.exams.size,
                                b.conflicts.size,
                            ),
                            color = AtaMedColors.TextPrimary,
                            fontSize = 13.sp,
                        )
                        Text(
                            text = stringResource(R.string.import_preserve_note),
                            color = AtaMedColors.AccentGreen,
                            fontSize = 12.sp,
                        )
                    }

                    is IncomingFilePreview.Backup -> {
                        val bk = preview.backup
                        Text(
                            text = preview.fileName,
                            color = AtaMedColors.ChromePrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = stringResource(
                                R.string.import_backup_line,
                                bk.selectedClass.ifBlank { "-" },
                                bk.selectedGroup.ifBlank { "-" },
                                bk.alarms.size,
                                bk.overrides.size,
                                bk.absenceLogs.size,
                            ),
                            color = AtaMedColors.TextPrimary,
                            fontSize = 13.sp,
                        )
                        Text(
                            text = stringResource(R.string.import_backup_note),
                            color = AtaMedColors.TextSecondary,
                            fontSize = 12.sp,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.action_confirm), color = AtaMedColors.ChromePrimary)
            }
        },
        dismissButton = {
            TextButton(onClick = onCancel) {
                Text(stringResource(R.string.action_cancel), color = AtaMedColors.TextSecondary)
            }
        },
    )
}
