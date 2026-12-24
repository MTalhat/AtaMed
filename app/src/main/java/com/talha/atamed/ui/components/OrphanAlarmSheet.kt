package com.talha.atamed.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.talha.atamed.R
import com.talha.atamed.data.db.UserAlarmEntity
import com.talha.atamed.ui.theme.AtaMedColors

@Composable
fun OrphanAlarmSheet(
    orphans: List<UserAlarmEntity>,
    onDisableAll: () -> Unit,
    onKeep: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onKeep,
        containerColor = AtaMedColors.SurfaceContainerHigh,
        title = {
            Text(
                text = stringResource(R.string.orphan_title),
                color = AtaMedColors.TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = stringResource(R.string.orphan_body, orphans.size),
                    color = AtaMedColors.TextSecondary,
                    fontSize = 13.sp,
                )
                orphans.take(10).forEach { alarm ->
                    val label = alarm.customLabel.ifBlank { alarm.slotKey }
                    Text(
                        text = "• $label",
                        color = AtaMedColors.TextPrimary,
                        fontSize = 12.sp,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDisableAll) {
                Text(stringResource(R.string.orphan_disable_all), color = AtaMedColors.ErrorRed)
            }
        },
        dismissButton = {
            TextButton(onClick = onKeep) {
                Text(stringResource(R.string.orphan_keep), color = AtaMedColors.TextSecondary)
            }
        },
    )
}
