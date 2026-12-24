package com.talha.atamed

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.talha.atamed.data.db.OfficialExamEntity
import com.talha.atamed.data.db.ScheduleConflictEntity
import com.talha.atamed.ui.CardAlarmStatus
import com.talha.atamed.ui.EffectiveLessonCard
import com.talha.atamed.ui.LocaleHelper
import com.talha.atamed.ui.MainTab
import com.talha.atamed.ui.MainViewModel
import com.talha.atamed.ui.components.BlockEditSheet
import com.talha.atamed.ui.components.ConflictDialog
import com.talha.atamed.ui.components.ImportPreviewSheet
import com.talha.atamed.ui.components.OrphanAlarmSheet
import com.talha.atamed.ui.components.TopStatusHeader
import com.talha.atamed.ui.screens.ClassGroupPickerSheet
import com.talha.atamed.ui.screens.DailyScreen
import com.talha.atamed.ui.screens.ExamsAndAbsenceScreen
import com.talha.atamed.ui.screens.OnboardingSheet
import com.talha.atamed.ui.screens.SettingsScreen
import com.talha.atamed.ui.screens.WeeklyScreen
import com.talha.atamed.ui.theme.AtaMedColors
import com.talha.atamed.ui.theme.AtaMedFontFamily
import com.talha.atamed.ui.theme.AtaMedTheme
import com.talha.atamed.ui.theme.resolveIsDark
import kotlinx.coroutines.launch
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleHelper.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (savedInstanceState == null) {
            handleViewIntent(intent)
        }

        setContent {
            val state by viewModel.uiState.collectAsState()
            val isDark = resolveIsDark(state.settings.themeMode)

            // Dynamically synchronize status bar and navigation bar icon polarity with active theme.
            DisposableEffect(isDark) {
                val style = if (isDark) {
                    SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                } else {
                    SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose {}
            }

            AtaMedTheme(
                themeMode = state.settings.themeMode,
                useDynamicColor = state.settings.useDynamicColor,
            ) {
                val snackbarHostState = remember { SnackbarHostState() }
                val coroutineScope = rememberCoroutineScope()

                var activeTab by remember { mutableStateOf(MainTab.DAILY) }
                var examsSubTab by remember { mutableIntStateOf(0) }
                var dailyPreviewDate by remember { mutableStateOf<LocalDate?>(null) }
                var showClassPicker by remember { mutableStateOf(false) }
                var showSettings by remember { mutableStateOf(false) }
                var editingTarget by remember { mutableStateOf<Pair<LocalDate, String>?>(null) }
                var conflictModal by remember { mutableStateOf<Pair<OfficialExamEntity, List<ScheduleConflictEntity>>?>(null) }

                LaunchedEffect(activeTab) {
                    if (activeTab != MainTab.DAILY) {
                        dailyPreviewDate = null
                    }
                }

                val xlsxPicker = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocument(),
                ) { uri ->
                    if (uri != null) viewModel.handleIncomingUri(uri)
                }

                val backupPicker = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocument(),
                ) { uri ->
                    if (uri != null) viewModel.handleIncomingUri(uri)
                }

                val notifPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission(),
                ) { /* Bell toggling works either way; OS handles notification prompt gracefully. */ }

                fun maybeAskPostNotifications() {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        val granted = ContextCompat.checkSelfPermission(
                            this@MainActivity,
                            Manifest.permission.POST_NOTIFICATIONS,
                        ) == PackageManager.PERMISSION_GRANTED
                        if (!granted) {
                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                }

                LaunchedEffect(state.toastMessage) {
                    val msg = state.toastMessage ?: return@LaunchedEffect
                    snackbarHostState.showSnackbar(msg)
                    viewModel.consumeToast()
                }

                when {
                    state.isBootstrapping -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(AtaMedColors.Background),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = AtaMedColors.ChromePrimary)
                        }
                    }

                    state.needsOnboarding -> {
                        OnboardingSheet(
                            classes = state.classes,
                            initialClass = state.settings.selectedClass,
                            initialGroup = state.settings.selectedGroup,
                            onConfirm = { cls, grp ->
                                viewModel.selectClassAndGroup(cls, grp) {
                                    recreate()
                                }
                            },
                        )
                    }

                    else -> {
                        AnimatedContent(
                            targetState = showSettings,
                            transitionSpec = {
                                if (targetState) {
                                    (slideInHorizontally(tween(200, easing = FastOutSlowInEasing)) { it / 5 } +
                                        fadeIn(tween(180))) togetherWith
                                        (slideOutHorizontally(tween(200, easing = FastOutSlowInEasing)) { -it / 10 } +
                                            fadeOut(tween(150)))
                                } else {
                                    (slideInHorizontally(tween(200, easing = FastOutSlowInEasing)) { -it / 10 } +
                                        fadeIn(tween(180))) togetherWith
                                        (slideOutHorizontally(tween(200, easing = FastOutSlowInEasing)) { it / 5 } +
                                            fadeOut(tween(150)))
                                }
                            },
                            label = "settingsRouteTransition",
                        ) { isSettingsOpen ->
                            if (isSettingsOpen) {
                                SettingsScreen(
                                    state = state,
                                    onBack = { showSettings = false },
                                    onChangeClassGroup = { showClassPicker = true },
                                    onImportXlsx = {
                                        xlsxPicker.launch(
                                            arrayOf(
                                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                                "application/octet-stream",
                                                "*/*",
                                            ),
                                        )
                                    },
                                    onExportBackup = {
                                        viewModel.exportBackup { file ->
                                            val uri = FileProvider.getUriForFile(
                                                this@MainActivity,
                                                "$packageName.fileprovider",
                                                file,
                                            )
                                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "application/json"
                                                putExtra(Intent.EXTRA_STREAM, uri)
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            startActivity(
                                                Intent.createChooser(
                                                    sendIntent,
                                                    getString(R.string.settings_export_backup),
                                                ),
                                            )
                                        }
                                    },
                                    onImportBackup = {
                                        backupPicker.launch(arrayOf("application/json", "application/octet-stream", "*/*"))
                                    },
                                    onLeadMinutesChange = { viewModel.updateLeadMinutes(it) },
                                    onSnoozeMinutesChange = { viewModel.updateSnoozeMinutes(it) },
                                    onPresetChange = { viewModel.updateAutoArmPreset(it) },
                                    onDeviceTimezoneChange = { viewModel.updateUseDeviceTimezone(it) },
                                    onThemeModeChange = { viewModel.updateThemeMode(it) },
                                    onDynamicColorChange = { viewModel.updateUseDynamicColor(it) },
                                    onLanguageChange = { tag ->
                                        viewModel.updateLanguageTag(tag) { needsRecreate ->
                                            if (needsRecreate) {
                                                recreate()
                                            }
                                        }
                                    },
                                    onCopyDebugInfo = {
                                        val clip = viewModel.buildDebugInfo()
                                        val cm = getSystemService(ClipboardManager::class.java)
                                        cm?.setPrimaryClip(ClipData.newPlainText("AtaMed Debug", clip))
                                        android.widget.Toast.makeText(
                                            this@MainActivity,
                                            getString(R.string.settings_debug_copied),
                                            android.widget.Toast.LENGTH_SHORT,
                                        ).show()
                                    },
                                    onRefreshPermissions = { viewModel.refreshAlarmSchedule() },
                                )
                            } else {
                                Scaffold(
                                    containerColor = AtaMedColors.Background,
                                    snackbarHost = { SnackbarHost(snackbarHostState) },
                                    bottomBar = {
                                        AtaMedBottomBar(
                                            activeTab = activeTab,
                                            onSelectTab = { activeTab = it },
                                        )
                                    },
                                ) { innerPadding ->
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(innerPadding),
                                    ) {
                                        val headerDate = if (activeTab == MainTab.DAILY) {
                                            dailyPreviewDate ?: state.selectedDate
                                        } else {
                                            state.selectedDate
                                        }
                                        val headerCommittee = if (activeTab == MainTab.DAILY) {
                                            state.dayCache[headerDate]?.activeCommittee ?: state.activeCommittee
                                        } else {
                                            state.activeCommittee
                                        }

                                        TopStatusHeader(
                                            activeTab = activeTab,
                                            selectedClass = state.settings.selectedClass,
                                            selectedGroup = state.settings.selectedGroup,
                                            displayedDate = headerDate,
                                            todayDate = state.todayDate,
                                            weekStart = state.weekStart,
                                            weekNumber = state.weekNumber,
                                            activeCommittee = headerCommittee,
                                            activeCommitteeAbsenceUsed = state.activeCommitteeAbsenceUsed,
                                            activeCommitteeAbsenceLimit = state.activeCommitteeAbsenceLimit,
                                            totalAbsenceHours = state.totalAbsenceHours,
                                            nextExam = state.nextExam,
                                            nextAlarmResult = state.nextAlarmResult,
                                            onClassGroupClick = { showClassPicker = true },
                                            onTodayClick = { viewModel.jumpToToday() },
                                            onExamBannerClick = {
                                                activeTab = MainTab.EXAMS
                                                examsSubTab = 0
                                            },
                                            onAbsenceSummaryClick = {
                                                activeTab = MainTab.EXAMS
                                                examsSubTab = 1
                                            },
                                            onSettingsClick = { showSettings = true },
                                        )

                                        Crossfade(
                                            targetState = activeTab,
                                            animationSpec = tween(durationMillis = 150),
                                            label = "mainTabCrossfade",
                                            modifier = Modifier.weight(1f),
                                        ) { tab ->
                                            when (tab) {
                                                MainTab.DAILY -> DailyScreen(
                                                    state = state,
                                                    onPreviewDateChanged = { dailyPreviewDate = it },
                                                    onSelectDate = { viewModel.selectDate(it) },
                                                    onPrevWeek = { viewModel.shiftWeek(-1) },
                                                    onNextWeek = { viewModel.shiftWeek(1) },
                                                    onToggleAlarm = { card: EffectiveLessonCard ->
                                                        val turningOn = card.alarmStatus == CardAlarmStatus.OFF ||
                                                            card.alarmStatus == CardAlarmStatus.MANUAL_OFF_OVERRIDE
                                                        if (turningOn) maybeAskPostNotifications()
                                                        viewModel.toggleCardAlarm(card)
                                                    },
                                                    onEditCard = { date, card ->
                                                        editingTarget = date to card.card.alarmSlotKey
                                                    },
                                                )

                                                MainTab.WEEKLY -> WeeklyScreen(
                                                    state = state,
                                                    onSelectDate = { viewModel.selectDate(it) },
                                                    onSelectDateAndOpenDaily = { date ->
                                                        viewModel.selectDate(date)
                                                        activeTab = MainTab.DAILY
                                                    },
                                                    onPrevWeek = { viewModel.shiftWeek(-1) },
                                                    onNextWeek = { viewModel.shiftWeek(1) },
                                                )

                                                MainTab.EXAMS -> ExamsAndAbsenceScreen(
                                                    state = state,
                                                    selectedSubTab = examsSubTab,
                                                    onSelectSubTab = { examsSubTab = it },
                                                    onOpenConflicts = { exam, conflicts ->
                                                        conflictModal = exam to conflicts
                                                    },
                                                    onUpdateLimits = { code, theo, prac ->
                                                        viewModel.updateAbsenceLimit(code, theo, prac)
                                                    },
                                                    onRemoveAbsenceLog = { log ->
                                                        viewModel.removeAbsenceLog(log.slotKey)
                                                        val deletedMsg = getString(R.string.absence_deleted_snackbar)
                                                        val undoLabel = getString(R.string.action_undo)
                                                        coroutineScope.launch {
                                                            snackbarHostState.currentSnackbarData?.dismiss()
                                                            val res = snackbarHostState.showSnackbar(
                                                                message = deletedMsg,
                                                                actionLabel = undoLabel,
                                                                duration = SnackbarDuration.Short,
                                                            )
                                                            if (res == SnackbarResult.ActionPerformed) {
                                                                viewModel.restoreAbsenceLog(log)
                                                            }
                                                        }
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Compact Class / Group switcher ModalBottomSheet (swapped from full-screen)
                if (showClassPicker && !state.needsOnboarding) {
                    ClassGroupPickerSheet(
                        classes = state.classes,
                        initialClass = state.settings.selectedClass,
                        initialGroup = state.settings.selectedGroup,
                        onConfirm = { cls, grp ->
                            viewModel.selectClassAndGroup(cls, grp) {
                                recreate()
                            }
                            showClassPicker = false
                        },
                        onDismiss = { showClassPicker = false },
                    )
                }

                // Active block editor sheet
                editingTarget?.let { (targetDate, key) ->
                    val effective = state.dayCache[targetDate]?.cardsByKey?.get(key)
                        ?: state.selectedDayCardsByKey[key]
                    if (effective != null) {
                        BlockEditSheet(
                            item = effective,
                            defaultLeadMinutes = state.settings.leadMinutes,
                            onDismiss = { editingTarget = null },
                            onCommitChanges = { commit ->
                                if (commit.alarmChanged && !commit.resetAlarm && commit.alarmEnabled) {
                                    maybeAskPostNotifications()
                                }
                                viewModel.saveBlockChanges(effective, commit)
                                editingTarget = null
                            },
                        )
                    } else {
                        editingTarget = null
                    }
                }

                // Conflict details dialog
                conflictModal?.let { (exam, conflicts) ->
                    ConflictDialog(
                        exam = exam,
                        conflicts = conflicts,
                        onDismiss = { conflictModal = null },
                    )
                }

                // Incoming .xlsx / backup .json preview modal
                state.pendingImport?.let { preview ->
                    ImportPreviewSheet(
                        preview = preview,
                        onConfirm = { viewModel.confirmPendingImport() },
                        onCancel = { viewModel.dismissPendingImport() },
                    )
                }

                // Orphaned active alarms modal
                if (state.orphanAlarms.isNotEmpty()) {
                    OrphanAlarmSheet(
                        orphans = state.orphanAlarms,
                        onDisableAll = { viewModel.disableOrphanAlarms() },
                        onKeep = { viewModel.keepOrphanAlarms() },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleViewIntent(intent)
    }

    private fun handleViewIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_VIEW) return
        val uri = intent.data ?: return
        viewModel.handleIncomingUri(uri)
        // Clear so config changes or resuming do not re-prompt the same file.
        intent.action = null
        intent.data = null
    }
}

@Composable
private fun AtaMedBottomBar(
    activeTab: MainTab,
    onSelectTab: (MainTab) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    Column {
        HorizontalDivider(color = AtaMedColors.NavDivider, thickness = 1.dp)
        NavigationBar(
            containerColor = AtaMedColors.SurfaceContainer,
            tonalElevation = 0.dp,
        ) {
            listOf(
                Triple(MainTab.DAILY, R.drawable.ic_tab_daily, R.string.tab_daily),
                Triple(MainTab.WEEKLY, R.drawable.ic_tab_weekly, R.string.tab_weekly),
                Triple(MainTab.EXAMS, R.drawable.ic_tab_exams, R.string.tab_exams),
            ).forEach { (tab, iconRes, labelRes) ->
                val selected = activeTab == tab
                NavigationBarItem(
                    selected = selected,
                    onClick = {
                        if (!selected) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectTab(tab)
                    },
                    icon = {
                        Icon(
                            painter = painterResource(iconRes),
                            contentDescription = stringResource(labelRes),
                            modifier = Modifier.size(20.dp),
                        )
                    },
                    label = {
                        Text(
                            text = stringResource(labelRes),
                            fontFamily = AtaMedFontFamily,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = AtaMedColors.ChromeOnPrimaryContainer,
                        selectedTextColor = AtaMedColors.ChromePrimary,
                        indicatorColor = AtaMedColors.ChromePrimaryContainer,
                        unselectedIconColor = AtaMedColors.TextSecondary,
                        unselectedTextColor = AtaMedColors.TextSecondary,
                    ),
                )
            }
        }
    }
}
