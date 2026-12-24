package com.talha.atamed.ui.screens

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.talha.atamed.BuildConfig
import com.talha.atamed.R
import com.talha.atamed.data.prefs.ThemeMode
import com.talha.atamed.domain.AutoArmPreset
import com.talha.atamed.ui.MainUiState
import com.talha.atamed.ui.theme.AtaMedColors
import com.talha.atamed.ui.theme.AtaMedDimens
import com.talha.atamed.ui.theme.AtaMedFontFamily
import com.talha.atamed.ui.theme.tabularStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: MainUiState,
    onBack: () -> Unit,
    onChangeClassGroup: () -> Unit,
    onImportXlsx: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onLeadMinutesChange: (Int) -> Unit,
    onSnoozeMinutesChange: (Int) -> Unit,
    onPresetChange: (AutoArmPreset) -> Unit,
    onDeviceTimezoneChange: (Boolean) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onLanguageChange: (String) -> Unit,
    onCopyDebugInfo: () -> Unit,
    onRefreshPermissions: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var exactOk by remember { mutableStateOf(checkExactAlarm(context)) }
    var fullScreenOk by remember { mutableStateOf(checkFullScreenIntent(context)) }
    var techExpanded by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                exactOk = checkExactAlarm(context)
                fullScreenOk = checkFullScreenIntent(context)
                onRefreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(
        containerColor = AtaMedColors.Background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.settings_title),
                        fontFamily = AtaMedFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.size(48.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = stringResource(R.string.cd_back),
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = AtaMedColors.Background,
                    scrolledContainerColor = AtaMedColors.SurfaceContainer,
                    titleContentColor = AtaMedColors.TextPrimary,
                    navigationIconContentColor = AtaMedColors.TextPrimary,
                ),
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 4.dp, bottom = 28.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 1. Görünüm
            SettingsSectionCard(title = stringResource(R.string.settings_section_appearance)) {
                Text(
                    text = stringResource(R.string.settings_theme_label),
                    color = AtaMedColors.TextSecondary,
                    fontFamily = AtaMedFontFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
                val modes = listOf(
                    ThemeMode.SYSTEM to R.string.theme_system,
                    ThemeMode.DARK to R.string.theme_dark,
                    ThemeMode.LIGHT to R.string.theme_light,
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    modes.forEachIndexed { index, (mode, labelRes) ->
                        SegmentedButton(
                            selected = state.settings.themeMode == mode,
                            onClick = { onThemeModeChange(mode) },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size),
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = AtaMedColors.ChromePrimaryContainer,
                                activeContentColor = AtaMedColors.ChromeOnPrimaryContainer,
                                inactiveContainerColor = AtaMedColors.SurfaceContainerHigh,
                                inactiveContentColor = AtaMedColors.TextSecondary,
                                activeBorderColor = AtaMedColors.ChromePrimary.copy(alpha = 0.35f),
                                inactiveBorderColor = AtaMedColors.Border,
                            ),
                            label = {
                                Text(
                                    text = stringResource(labelRes),
                                    fontFamily = AtaMedFontFamily,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                )
                            },
                        )
                    }
                }

                HorizontalDivider(color = AtaMedColors.Border)

                val dynamicSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = stringResource(R.string.settings_dynamic_color),
                            color = if (dynamicSupported) AtaMedColors.TextPrimary else AtaMedColors.TextSecondary,
                            fontFamily = AtaMedFontFamily,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = stringResource(
                                if (dynamicSupported) R.string.settings_dynamic_color_desc
                                else R.string.settings_dynamic_color_unavailable,
                            ),
                            color = AtaMedColors.TextSecondary,
                            fontFamily = AtaMedFontFamily,
                            fontSize = 11.5.sp,
                            lineHeight = 15.sp,
                        )
                    }
                    Switch(
                        checked = dynamicSupported && state.settings.useDynamicColor,
                        enabled = dynamicSupported,
                        onCheckedChange = onDynamicColorChange,
                    )
                }
            }

            // 2. Program ve Dosya
            SettingsSectionCard(title = stringResource(R.string.settings_section_schedule)) {
                Surface(
                    color = AtaMedColors.SurfaceContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onChangeClassGroup),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.settings_class_group_row),
                            color = AtaMedColors.TextPrimary,
                            fontFamily = AtaMedFontFamily,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "${state.settings.selectedClass} · ${state.settings.selectedGroup}",
                                color = AtaMedColors.ChromePrimary,
                                style = tabularStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                            )
                            Icon(
                                painter = painterResource(R.drawable.ic_chevron_right),
                                contentDescription = null,
                                tint = AtaMedColors.TextSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                // Visually subordinate FilledTonalButton matching low-frequency usage
                FilledTonalButton(
                    onClick = onImportXlsx,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_upload),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.settings_import_xlsx),
                        fontFamily = AtaMedFontFamily,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                state.meta?.let { meta ->
                    Text(
                        text = stringResource(R.string.settings_active_schedule_fmt, meta.academicYear),
                        color = AtaMedColors.TextSecondary,
                        fontFamily = AtaMedFontFamily,
                        fontSize = 11.5.sp,
                    )
                }
            }

            // 3. Alarm Varsayılanları
            SettingsSectionCard(title = stringResource(R.string.settings_section_alarms)) {
                Text(
                    text = stringResource(R.string.settings_default_lead),
                    color = AtaMedColors.TextSecondary,
                    fontFamily = AtaMedFontFamily,
                    fontSize = 12.sp,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(15, 30, 45, 60, 90).forEach { m ->
                        ChoicePill(
                            label = stringResource(R.string.edit_alarm_lead_chip, m),
                            selected = state.settings.leadMinutes == m,
                            onClick = { onLeadMinutesChange(m) },
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.settings_default_snooze),
                    color = AtaMedColors.TextSecondary,
                    fontFamily = AtaMedFontFamily,
                    fontSize = 12.sp,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(5, 10, 15, 20).forEach { m ->
                        ChoicePill(
                            label = stringResource(R.string.edit_alarm_lead_chip, m),
                            selected = state.settings.snoozeMinutes == m,
                            onClick = { onSnoozeMinutesChange(m) },
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.settings_auto_arm),
                    color = AtaMedColors.TextSecondary,
                    fontFamily = AtaMedFontFamily,
                    fontSize = 12.sp,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChoicePill(
                        label = stringResource(R.string.preset_manual),
                        selected = state.settings.autoArmPreset == AutoArmPreset.MANUAL_ONLY,
                        onClick = { onPresetChange(AutoArmPreset.MANUAL_ONLY) },
                    )
                    ChoicePill(
                        label = stringResource(R.string.preset_practicals),
                        selected = state.settings.autoArmPreset == AutoArmPreset.PRACTICALS_AND_EXAMS,
                        onClick = { onPresetChange(AutoArmPreset.PRACTICALS_AND_EXAMS) },
                    )
                    ChoicePill(
                        label = stringResource(R.string.preset_first_class),
                        selected = state.settings.autoArmPreset == AutoArmPreset.FIRST_LECTURE_OF_DAY,
                        onClick = { onPresetChange(AutoArmPreset.FIRST_LECTURE_OF_DAY) },
                    )
                }

                HorizontalDivider(color = AtaMedColors.Border)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = stringResource(R.string.settings_use_device_tz),
                            color = AtaMedColors.TextPrimary,
                            fontFamily = AtaMedFontFamily,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.settings_use_device_tz_desc),
                            color = AtaMedColors.TextSecondary,
                            fontFamily = AtaMedFontFamily,
                            fontSize = 11.5.sp,
                            lineHeight = 15.sp,
                        )
                    }
                    Switch(
                        checked = state.settings.useDeviceTimezone,
                        onCheckedChange = onDeviceTimezoneChange,
                    )
                }
            }

            // 4. 3-Adım Güvenilir Alarm Kontrol Listesi
            SettingsSectionCard(title = stringResource(R.string.settings_section_oem)) {
                OemStepRow(
                    title = stringResource(R.string.oem_step1_title),
                    ok = exactOk,
                    onAction = { openExactAlarmSettings(context) },
                )
                OemStepRow(
                    title = stringResource(R.string.oem_step2_title),
                    ok = fullScreenOk,
                    onAction = { openFullScreenSettings(context) },
                )
                Surface(
                    color = AtaMedColors.SurfaceContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = stringResource(R.string.oem_step3_title),
                            color = AtaMedColors.TextPrimary,
                            fontFamily = AtaMedFontFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = vendorTipText(),
                            color = AtaMedColors.TextSecondary,
                            fontFamily = AtaMedFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                        )
                        Spacer(Modifier.height(4.dp))
                        TextButton(onClick = { openAppDetailsSettings(context) }) {
                            Text(stringResource(R.string.oem_open_settings), color = AtaMedColors.ChromePrimary)
                        }
                    }
                }
            }

            // 5. Yedekleme ve Geri Yükleme
            SettingsSectionCard(title = stringResource(R.string.settings_section_backup)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onExportBackup,
                        border = BorderStroke(1.dp, AtaMedColors.Border),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_share),
                            contentDescription = null,
                            tint = AtaMedColors.AccentGreen,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.settings_export_backup),
                            color = AtaMedColors.TextPrimary,
                            fontFamily = AtaMedFontFamily,
                            fontSize = 12.sp,
                            maxLines = 1,
                        )
                    }
                    OutlinedButton(
                        onClick = onImportBackup,
                        border = BorderStroke(1.dp, AtaMedColors.Border),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.settings_import_backup),
                            color = AtaMedColors.TextPrimary,
                            fontFamily = AtaMedFontFamily,
                            fontSize = 12.sp,
                            maxLines = 1,
                        )
                    }
                }
            }

            // 6. Dil
            SettingsSectionCard(title = stringResource(R.string.settings_section_language)) {
                Text(
                    text = stringResource(R.string.lang_auto_hint),
                    color = AtaMedColors.TextMuted,
                    fontFamily = AtaMedFontFamily,
                    fontSize = 11.5.sp,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChoicePill(
                        label = stringResource(R.string.lang_system),
                        selected = state.settings.languageTag.isBlank(),
                        onClick = { onLanguageChange("") },
                    )
                    ChoicePill(
                        label = stringResource(R.string.lang_tr),
                        selected = state.settings.languageTag == "tr",
                        onClick = { onLanguageChange("tr") },
                    )
                    ChoicePill(
                        label = stringResource(R.string.lang_en),
                        selected = state.settings.languageTag == "en",
                        onClick = { onLanguageChange("en") },
                    )
                }
            }

            // 7. Destek, Sürüm & Collapsible Technical Diagnostics (SHA moved here)
            SettingsSectionCard(title = stringResource(R.string.settings_section_support)) {
                val rotation by animateFloatAsState(
                    targetValue = if (techExpanded) 180f else 0f,
                    animationSpec = tween(durationMillis = 180),
                    label = "techArrowRotation",
                )
                Surface(
                    color = AtaMedColors.SurfaceContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { techExpanded = !techExpanded },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.settings_section_tech_info),
                                color = AtaMedColors.TextPrimary,
                                fontFamily = AtaMedFontFamily,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = stringResource(R.string.settings_version_fmt, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE),
                                color = AtaMedColors.TextSecondary,
                                style = tabularStyle(fontSize = 11.5.sp, fontWeight = FontWeight.Normal),
                            )
                        }
                        Icon(
                            painter = painterResource(R.drawable.ic_chevron_down),
                            contentDescription = null,
                            tint = AtaMedColors.TextSecondary,
                            modifier = Modifier
                                .size(20.dp)
                                .graphicsLayer { rotationZ = rotation },
                        )
                    }
                }

                AnimatedVisibility(
                    visible = techExpanded,
                    enter = expandVertically(tween(180)) + fadeIn(tween(150)),
                    exit = shrinkVertically(tween(160)) + fadeOut(tween(120)),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        state.meta?.let { meta ->
                            Text(
                                text = stringResource(R.string.settings_tech_file_fmt, meta.sourceFileName),
                                color = AtaMedColors.TextSecondary,
                                fontFamily = AtaMedFontFamily,
                                fontSize = 11.5.sp,
                            )
                            Text(
                                text = stringResource(R.string.settings_tech_hash_fmt, meta.sourceSha256.take(16)),
                                color = AtaMedColors.TextMuted,
                                style = tabularStyle(fontSize = 11.sp, fontWeight = FontWeight.Normal),
                            )
                            Text(
                                text = stringResource(R.string.settings_tech_schema_fmt, meta.schemaVersion),
                                color = AtaMedColors.TextMuted,
                                style = tabularStyle(fontSize = 11.sp, fontWeight = FontWeight.Normal),
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        OutlinedButton(
                            onClick = onCopyDebugInfo,
                            border = BorderStroke(1.dp, AtaMedColors.Border),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.settings_copy_debug),
                                color = AtaMedColors.TextPrimary,
                                fontFamily = AtaMedFontFamily,
                            )
                        }
                    }
                }

                val repoDisplay = stringResource(R.string.settings_github_display)
                val repoUrl = stringResource(R.string.settings_github_url)
                val linkCopiedMsg = stringResource(R.string.settings_link_copied)
                Surface(
                    color = AtaMedColors.SurfaceContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(repoUrl)))
                            }.onFailure {
                                val cm = context.getSystemService(ClipboardManager::class.java)
                                cm?.setPrimaryClip(ClipData.newPlainText("AtaMed GitHub", repoUrl))
                                Toast.makeText(context, linkCopiedMsg, Toast.LENGTH_SHORT).show()
                            }
                        },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.settings_github_label),
                                color = AtaMedColors.TextPrimary,
                                fontFamily = AtaMedFontFamily,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = repoDisplay,
                                color = AtaMedColors.ChromePrimary,
                                fontFamily = AtaMedFontFamily,
                                fontSize = 11.5.sp,
                            )
                        }
                        Icon(
                            painter = painterResource(R.drawable.ic_chevron_right),
                            contentDescription = null,
                            tint = AtaMedColors.TextSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.unofficial_disclaimer),
                    color = AtaMedColors.TextMuted,
                    fontFamily = AtaMedFontFamily,
                    fontSize = 11.5.sp,
                    lineHeight = 15.sp,
                )

                Text(
                    text = stringResource(R.string.settings_developer_credit),
                    color = AtaMedColors.TextMuted,
                    fontFamily = AtaMedFontFamily,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                )
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    val sectionBorder = if (!AtaMedColors.IsDark && !AtaMedColors.IsDynamicActive) {
        BorderStroke(1.dp, AtaMedColors.Border)
    } else {
        null
    }
    Surface(
        color = AtaMedColors.SurfaceContainerLow,
        shape = RoundedCornerShape(AtaMedDimens.SectionCardRadius),
        border = sectionBorder,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = title,
                color = MaterialTheme.colorScheme.primary,
                fontFamily = AtaMedFontFamily,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.2.sp,
            )
            content()
        }
    }
}

@Composable
private fun ChoicePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        color = if (selected) AtaMedColors.ChromePrimaryContainer else AtaMedColors.SurfaceContainerHigh,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .heightIn(min = 40.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            color = if (selected) AtaMedColors.ChromeOnPrimaryContainer else AtaMedColors.TextPrimary,
            fontFamily = AtaMedFontFamily,
            fontSize = 12.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        )
    }
}

@Composable
private fun OemStepRow(
    title: String,
    ok: Boolean,
    onAction: () -> Unit,
) {
    val accent = if (ok) AtaMedColors.AccentGreen else AtaMedColors.WarningAmber
    Surface(
        color = AtaMedColors.SurfaceContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = !ok, onClick = onAction),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = AtaMedColors.TextPrimary,
                    fontFamily = AtaMedFontFamily,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = if (ok) stringResource(R.string.oem_status_ok) else stringResource(R.string.oem_status_missing),
                    color = accent,
                    fontFamily = AtaMedFontFamily,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            if (!ok) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.oem_open_settings),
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

@Composable
private fun vendorTipText(): String {
    val maker = Build.MANUFACTURER.lowercase(Locale.ROOT)
    return when {
        maker.contains("xiaomi") || maker.contains("redmi") || maker.contains("poco") ->
            stringResource(R.string.oem_tip_xiaomi)
        maker.contains("samsung") ->
            stringResource(R.string.oem_tip_samsung)
        maker.contains("huawei") || maker.contains("honor") || maker.contains("oppo") ||
            maker.contains("realme") || maker.contains("oneplus") ->
            stringResource(R.string.oem_tip_huawei)
        else ->
            stringResource(R.string.oem_tip_generic)
    }
}

private fun checkExactAlarm(context: Context): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        context.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() == true
    } else {
        true
    }

private fun checkFullScreenIntent(context: Context): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        context.getSystemService(NotificationManager::class.java)?.canUseFullScreenIntent() == true
    } else {
        true
    }

private fun openExactAlarmSettings(context: Context) {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
            data = Uri.parse("package:${context.packageName}")
        }
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
        }
    }
    launchSafe(context, intent)
}

private fun openFullScreenSettings(context: Context) {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
            data = Uri.parse("package:${context.packageName}")
        }
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
        }
    }
    launchSafe(context, intent)
}

private fun openAppDetailsSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.parse("package:${context.packageName}")
    }
    launchSafe(context, intent)
}

private fun launchSafe(context: Context, intent: Intent) {
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.parse("package:${context.packageName}")
                },
            )
        }
    }
}
