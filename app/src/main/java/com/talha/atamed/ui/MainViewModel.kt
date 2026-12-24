package com.talha.atamed.ui

import android.app.Application
import android.app.NotificationManager
import android.net.Uri
import android.os.Build
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.talha.atamed.AtaMedApp
import com.talha.atamed.BuildConfig
import com.talha.atamed.R
import com.talha.atamed.alarm.AlarmTriggerSelector
import com.talha.atamed.alarm.ScheduleResult
import com.talha.atamed.data.IncomingFilePreview
import com.talha.atamed.data.db.AbsenceLimitEntity
import com.talha.atamed.data.db.AbsenceLogEntity
import com.talha.atamed.data.db.BlockOverrideEntity
import com.talha.atamed.data.db.DateBounds
import com.talha.atamed.data.db.DepartmentPrefEntity
import com.talha.atamed.data.db.OfficialCommitteeEntity
import com.talha.atamed.data.db.OfficialExamEntity
import com.talha.atamed.data.db.OfficialSlotEntity
import com.talha.atamed.data.db.ScheduleConflictEntity
import com.talha.atamed.data.db.ScheduleMetaEntity
import com.talha.atamed.data.db.UserAlarmEntity
import com.talha.atamed.data.model.ClassInfoDto
import com.talha.atamed.data.prefs.ThemeMode
import com.talha.atamed.data.prefs.UserSettings
import com.talha.atamed.domain.AutoArmPreset
import com.talha.atamed.domain.DaySchedule
import com.talha.atamed.domain.DayTimelineItem
import com.talha.atamed.domain.GroupMatcher
import com.talha.atamed.domain.NonLectureRules
import com.talha.atamed.domain.ScheduleMergeEngine
import com.talha.atamed.domain.ScheduleSlot
import com.talha.atamed.domain.SlotKeyFactory
import com.talha.atamed.domain.SlotType
import com.talha.atamed.domain.SmartDefaultDay
import com.talha.atamed.domain.SubjectColorPalette
import com.talha.atamed.domain.SubjectTone
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale

enum class MainTab { DAILY, WEEKLY, EXAMS }

enum class CardAlarmStatus {
    BLOCKED,
    OFF,
    MANUAL_ON,
    AUTO_ON,
    MANUAL_OFF_OVERRIDE,
}

@Immutable
data class EffectiveLessonCard(
    val card: DayTimelineItem.LessonCard,
    val subjectTone: SubjectTone,
    val alarmStatus: CardAlarmStatus,
    val alarmTimeLabel: String?,
    val existingAlarm: UserAlarmEntity?,
    val existingOverride: BlockOverrideEntity?,
    val originalRoom: String,
    val originalStartMinutes: Int,
    val originalEndMinutes: Int,
    val note: String,
    val hasAbsenceLogged: Boolean,
)

@Immutable
data class DayOverviewItem(
    val date: LocalDate,
    val totalSlotCount: Int,
    val firstStartMinutes: Int?,
    val lastEndMinutes: Int?,
    val departments: List<Pair<String, SubjectTone>>,
    val hasExam: Boolean,
    val hasHoliday: Boolean,
    val hasConflict: Boolean,
    val hasArmedAlarm: Boolean,
)

@Immutable
data class DayUiState(
    val date: LocalDate,
    val schedule: DaySchedule,
    val cardsByKey: Map<String, EffectiveLessonCard>,
    val activeCommittee: OfficialCommitteeEntity?,
    val overview: DayOverviewItem,
)

@Immutable
data class BlockEditDraftCommit(
    val alarmChanged: Boolean,
    val resetAlarm: Boolean,
    val alarmEnabled: Boolean,
    val leadMinutes: Int,
    val exactOverrideMinutes: Int?,
    val customLabel: String,
    val overrideChanged: Boolean,
    val resetOverride: Boolean,
    val isCanceled: Boolean,
    val roomOverride: String?,
    val startOverride: Int?,
    val endOverride: Int?,
    val note: String,
    val absenceChanged: Boolean,
    val logAbsence: Boolean,
    val colorChanged: Boolean,
    val departmentColorArgb: Long?,
)

@Immutable
data class HeaderExamCountdown(
    val exam: OfficialExamEntity,
    val daysRemaining: Long,
    val conflicts: List<ScheduleConflictEntity>,
)

@Immutable
data class MainUiState(
    val isBootstrapping: Boolean = true,
    val isRangeLoaded: Boolean = false,
    val meta: ScheduleMetaEntity? = null,
    val classes: List<ClassInfoDto> = emptyList(),
    val minBoundDate: LocalDate? = null,
    val maxBoundDate: LocalDate? = null,
    val settings: UserSettings = UserSettings(),
    val activeZone: ZoneId = AlarmTriggerSelector.ISTANBUL_ZONE,
    val todayDate: LocalDate = LocalDate.now(AlarmTriggerSelector.ISTANBUL_ZONE),
    val selectedDate: LocalDate = SmartDefaultDay.chooseDefaultDate(LocalDateTime.now(AlarmTriggerSelector.ISTANBUL_ZONE)),
    val weekStart: LocalDate = SmartDefaultDay.chooseDefaultDate(LocalDateTime.now(AlarmTriggerSelector.ISTANBUL_ZONE))
        .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)),
    val weekNumber: Int? = null,
    val activeCommittee: OfficialCommitteeEntity? = null,
    val activeCommitteeAbsenceUsed: Double = 0.0,
    val activeCommitteeAbsenceLimit: Double? = null,
    val totalAbsenceHours: Double = 0.0,
    val nextExam: HeaderExamCountdown? = null,
    val selectedDaySchedule: DaySchedule = DaySchedule("", emptyList(), 0, null, null),
    val selectedDayCardsByKey: Map<String, EffectiveLessonCard> = emptyMap(),
    val dayCache: Map<LocalDate, DayUiState> = emptyMap(),
    val weekOverviews: List<DayOverviewItem> = emptyList(),
    val exams: List<OfficialExamEntity> = emptyList(),
    val committees: List<OfficialCommitteeEntity> = emptyList(),
    val conflictsById: Map<String, ScheduleConflictEntity> = emptyMap(),
    val absenceLogs: List<AbsenceLogEntity> = emptyList(),
    val absenceLimits: List<AbsenceLimitEntity> = emptyList(),
    val nextAlarmResult: ScheduleResult? = null,
    val pendingImport: IncomingFilePreview? = null,
    val orphanAlarms: List<UserAlarmEntity> = emptyList(),
    val toastMessage: String? = null,
) {
    val needsOnboarding: Boolean
        get() = !isBootstrapping && (settings.selectedClass.isBlank() || settings.selectedGroup.isBlank())
}

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as AtaMedApp
    private val officialDao = app.container.database.officialScheduleDao()
    private val userDao = app.container.database.userStateDao()
    private val userPrefs = app.container.userPrefs
    private val repository = app.container.repository
    private val alarmScheduler = app.container.alarmScheduler

    private val isBootstrapping = MutableStateFlow(true)
    private val selectedDate = MutableStateFlow(
        SmartDefaultDay.chooseDefaultDate(LocalDateTime.now(AlarmTriggerSelector.ISTANBUL_ZONE)),
    )
    private var hasUserPickedDate = false

    private val nextAlarmResult = MutableStateFlow<ScheduleResult?>(null)
    private val pendingImport = MutableStateFlow<IncomingFilePreview?>(null)
    private val orphanAlarms = MutableStateFlow<List<UserAlarmEntity>>(emptyList())
    private val toastMessage = MutableStateFlow<String?>(null)

    private val metaAndBounds = combine(
        officialDao.observeMeta(),
        officialDao.observeDateBounds(),
    ) { meta, bounds -> meta to bounds }

    private val selectedClassFlow = userPrefs.settings.map { it.selectedClass }.distinctUntilChanged()

    private val cachedRangeFlow = combine(
        selectedClassFlow,
        selectedDate,
    ) { classCode, date ->
        val (rangeStart, rangeEnd) = DayStateCache.rollingWindowBounds(date)
        Triple(classCode, rangeStart, rangeEnd)
    }.distinctUntilChanged()

    private val rangeSlotsFlow = cachedRangeFlow.flatMapLatest { (classCode, start, end) ->
        if (classCode.isBlank()) {
            flowOf(RangeSlotsSnapshot(classCode, start, end, emptyList(), isLoaded = true))
        } else {
            officialDao.observeSlotsInRange(classCode, start.toString(), end.toString())
                .map { slots -> RangeSlotsSnapshot(classCode, start, end, slots, isLoaded = true) }
        }
    }

    private var lastCacheSignature: CacheSignature? = null
    private var sessionDayCache: Map<LocalDate, DayUiState> = emptyMap()

    private val examsFlow = selectedClassFlow.flatMapLatest { classCode ->
        if (classCode.isBlank()) flowOf(emptyList()) else officialDao.observeExamsForClass(classCode)
    }

    private val committeesFlow = selectedClassFlow.flatMapLatest { classCode ->
        if (classCode.isBlank()) flowOf(emptyList()) else officialDao.observeCommitteesForClass(classCode)
    }

    private val conflictsFlow = selectedClassFlow.flatMapLatest { classCode ->
        if (classCode.isBlank()) flowOf(emptyList()) else officialDao.observeConflictsForClass(classCode)
    }

    private val absenceLogsFlow = selectedClassFlow.flatMapLatest { classCode ->
        if (classCode.isBlank()) flowOf(emptyList()) else userDao.observeAbsenceLogs(classCode)
    }

    private val absenceLimitsFlow = selectedClassFlow.flatMapLatest { classCode ->
        if (classCode.isBlank()) flowOf(emptyList()) else userDao.observeAbsenceLimits(classCode)
    }

    private val userMapsFlow = combine(
        userDao.observeAllAlarms(),
        userDao.observeOverrides(),
        userDao.observeDepartmentPrefs(),
    ) { alarms, overrides, deptPrefs ->
        Triple(
            alarms.associateBy { it.slotKey },
            overrides.associateBy { it.slotKey },
            deptPrefs.associateBy { it.deptKey },
        )
    }

    private val classDataFlow = combine(
        examsFlow,
        committeesFlow,
        conflictsFlow,
        absenceLogsFlow,
        absenceLimitsFlow,
    ) { exams, committees, conflicts, logs, limits ->
        ClassDataSnapshot(exams, committees, conflicts, logs, limits)
    }

    private val overlayFlow = combine(
        isBootstrapping,
        nextAlarmResult,
        pendingImport,
        orphanAlarms,
        toastMessage,
    ) { bootstrapping, nextAlarm, incoming, orphans, toast ->
        OverlaySnapshot(bootstrapping, nextAlarm, incoming, orphans, toast)
    }

    val uiState: StateFlow<MainUiState> = combine(
        metaAndBounds,
        userPrefs.settings,
        selectedDate,
        rangeSlotsFlow,
        userMapsFlow,
    ) { (meta, bounds), settings, date, rangeSlots, userMaps ->
        CoreSnapshot(meta, bounds, settings, date, rangeSlots, userMaps.first, userMaps.second, userMaps.third)
    }.combine(classDataFlow) { core, classData ->
        core to classData
    }.combine(overlayFlow) { (core, classData), overlay ->
        buildUiState(core, classData, overlay)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = MainUiState(),
    )

    init {
        viewModelScope.launch {
            runCatching {
                repository.seedFromAssetsIfEmpty(app)
            }.onFailure { err ->
                toastMessage.value = app.getString(R.string.import_error_prefix, err.message.orEmpty())
            }
            val bounds = officialDao.getDateBounds()
            val settings = userPrefs.settings.first()
            LocaleHelper.saveAndApply(app, settings.languageTag, settings.selectedClass)
            if (!hasUserPickedDate) {
                val zone = if (settings.useDeviceTimezone) ZoneId.systemDefault() else AlarmTriggerSelector.ISTANBUL_ZONE
                val smart = SmartDefaultDay.chooseDefaultDate(LocalDateTime.now(zone))
                selectedDate.value = SmartDefaultDay.clampToBounds(
                    smart,
                    bounds?.minDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
                    bounds?.maxDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
                )
            }
            refreshAlarmSchedule()
            isBootstrapping.value = false
        }
    }

    fun selectClassAndGroup(classCode: String, group: String, onNeedsRecreate: () -> Unit = {}) {
        viewModelScope.launch {
            userPrefs.setClassAndGroup(classCode, group)
            val settings = userPrefs.settings.first()
            val needsRecreate = LocaleHelper.saveAndApply(app, settings.languageTag, classCode)
            refreshAlarmSchedule()
            if (needsRecreate) onNeedsRecreate()
        }
    }

    fun selectDate(date: LocalDate) {
        hasUserPickedDate = true
        val state = uiState.value
        selectedDate.value = SmartDefaultDay.clampToBounds(date, state.minBoundDate, state.maxBoundDate)
    }

    fun shiftWeek(deltaWeeks: Long) {
        val state = uiState.value
        val candidate = state.selectedDate.plusWeeks(deltaWeeks)
        hasUserPickedDate = true
        selectedDate.value = SmartDefaultDay.clampToBounds(candidate, state.minBoundDate, state.maxBoundDate)
    }

    fun jumpToToday() {
        val state = uiState.value
        hasUserPickedDate = true
        selectedDate.value = SmartDefaultDay.clampToBounds(state.todayDate, state.minBoundDate, state.maxBoundDate)
    }

    fun toggleCardAlarm(effectiveCard: EffectiveLessonCard) {
        if (effectiveCard.alarmStatus == CardAlarmStatus.BLOCKED) return
        val currentlyOn = effectiveCard.alarmStatus == CardAlarmStatus.MANUAL_ON ||
            effectiveCard.alarmStatus == CardAlarmStatus.AUTO_ON
        viewModelScope.launch {
            val settings = userPrefs.settings.first()
            val existing = effectiveCard.existingAlarm
            userDao.upsertAlarm(
                UserAlarmEntity(
                    slotKey = effectiveCard.card.alarmSlotKey,
                    enabled = !currentlyOn,
                    leadMinutes = existing?.leadMinutes ?: settings.leadMinutes,
                    exactOverrideMinutes = existing?.exactOverrideMinutes,
                    customLabel = existing?.customLabel.orEmpty(),
                    updatedAtEpochMillis = System.currentTimeMillis(),
                ),
            )
            refreshAlarmSchedule()
        }
    }

    fun saveBlockAlarm(
        slotKey: String,
        enabled: Boolean,
        leadMinutes: Int,
        exactOverrideMinutes: Int?,
        customLabel: String,
    ) {
        viewModelScope.launch {
            userDao.upsertAlarm(
                UserAlarmEntity(
                    slotKey = slotKey,
                    enabled = enabled,
                    leadMinutes = leadMinutes.coerceIn(5, 180),
                    exactOverrideMinutes = exactOverrideMinutes,
                    customLabel = customLabel.trim(),
                    updatedAtEpochMillis = System.currentTimeMillis(),
                ),
            )
            refreshAlarmSchedule()
        }
    }

    fun clearBlockAlarmOverride(slotKey: String) {
        viewModelScope.launch {
            userDao.deleteAlarm(slotKey)
            refreshAlarmSchedule()
        }
    }

    fun saveBlockOverride(
        slotKey: String,
        isCanceled: Boolean,
        roomOverride: String?,
        startOverride: Int?,
        endOverride: Int?,
        note: String,
    ) {
        viewModelScope.launch {
            val cleanRoom = roomOverride?.trim()?.takeIf { it.isNotEmpty() }
            val cleanNote = note.trim()
            if (!isCanceled && cleanRoom == null && startOverride == null && endOverride == null && cleanNote.isEmpty()) {
                userDao.deleteOverride(slotKey)
            } else {
                userDao.upsertOverride(
                    BlockOverrideEntity(
                        slotKey = slotKey,
                        isCanceled = isCanceled,
                        roomOverride = cleanRoom,
                        startOverride = startOverride,
                        endOverride = endOverride,
                        note = cleanNote,
                        source = "USER",
                    ),
                )
            }
            refreshAlarmSchedule()
        }
    }

    fun resetBlockOverride(slotKey: String) {
        viewModelScope.launch {
            userDao.deleteOverride(slotKey)
            refreshAlarmSchedule()
        }
    }

    fun toggleAbsenceForCard(effectiveCard: EffectiveLessonCard) {
        viewModelScope.launch {
            val key = effectiveCard.card.alarmSlotKey
            if (effectiveCard.hasAbsenceLogged) {
                userDao.deleteAbsenceBySlotKey(key)
            } else {
                val settings = userPrefs.settings.first()
                val category = when (effectiveCard.card.slotType) {
                    SlotType.PRACTICAL, SlotType.FIELD -> "PRACTICAL"
                    else -> "THEORETIC"
                }
                userDao.insertAbsenceLog(
                    AbsenceLogEntity(
                        classCode = settings.selectedClass,
                        committeeCode = effectiveCard.card.committeeCode,
                        slotKey = key,
                        category = category,
                        hours = effectiveCard.card.slotCount.toDouble(),
                        note = effectiveCard.card.department,
                        loggedAtEpochMillis = System.currentTimeMillis(),
                    ),
                )
            }
        }
    }

    fun removeAbsenceLog(slotKey: String) {
        viewModelScope.launch {
            userDao.deleteAbsenceBySlotKey(slotKey)
        }
    }

    fun restoreAbsenceLog(log: AbsenceLogEntity) {
        viewModelScope.launch {
            userDao.insertAbsenceLog(log.copy(id = 0L))
        }
    }

    fun saveBlockChanges(
        effectiveCard: EffectiveLessonCard,
        commit: BlockEditDraftCommit,
    ) {
        viewModelScope.launch {
            val key = effectiveCard.card.alarmSlotKey
            if (commit.alarmChanged) {
                if (commit.resetAlarm) {
                    userDao.deleteAlarm(key)
                } else {
                    userDao.upsertAlarm(
                        UserAlarmEntity(
                            slotKey = key,
                            enabled = commit.alarmEnabled,
                            leadMinutes = commit.leadMinutes.coerceIn(5, 180),
                            exactOverrideMinutes = commit.exactOverrideMinutes,
                            customLabel = commit.customLabel.trim(),
                            updatedAtEpochMillis = System.currentTimeMillis(),
                        ),
                    )
                }
            }
            if (commit.overrideChanged) {
                if (commit.resetOverride) {
                    userDao.deleteOverride(key)
                } else {
                    val cleanRoom = commit.roomOverride?.trim()?.takeIf { it.isNotEmpty() }
                    val cleanNote = commit.note.trim()
                    if (!commit.isCanceled && cleanRoom == null && commit.startOverride == null && commit.endOverride == null && cleanNote.isEmpty()) {
                        userDao.deleteOverride(key)
                    } else {
                        userDao.upsertOverride(
                            BlockOverrideEntity(
                                slotKey = key,
                                isCanceled = commit.isCanceled,
                                roomOverride = cleanRoom,
                                startOverride = commit.startOverride,
                                endOverride = commit.endOverride,
                                note = cleanNote,
                                source = "USER",
                            ),
                        )
                    }
                }
            }
            if (commit.absenceChanged) {
                if (!commit.logAbsence) {
                    userDao.deleteAbsenceBySlotKey(key)
                } else {
                    val settings = userPrefs.settings.first()
                    val category = when (effectiveCard.card.slotType) {
                        SlotType.PRACTICAL, SlotType.FIELD -> "PRACTICAL"
                        else -> "THEORETIC"
                    }
                    userDao.insertAbsenceLog(
                        AbsenceLogEntity(
                            classCode = settings.selectedClass,
                            committeeCode = effectiveCard.card.committeeCode,
                            slotKey = key,
                            category = category,
                            hours = effectiveCard.card.slotCount.toDouble(),
                            note = effectiveCard.card.department,
                            loggedAtEpochMillis = System.currentTimeMillis(),
                        ),
                    )
                }
            }
            if (commit.colorChanged) {
                userDao.upsertDepartmentPref(
                    DepartmentPrefEntity(
                        deptKey = SlotKeyFactory.keyLower(effectiveCard.card.department),
                        colorArgb = commit.departmentColorArgb,
                    ),
                )
            }
            if (commit.alarmChanged || commit.overrideChanged) {
                refreshAlarmSchedule()
            }
        }
    }

    fun saveDepartmentColor(department: String, colorArgb: Long?) {
        viewModelScope.launch {
            userDao.upsertDepartmentPref(
                DepartmentPrefEntity(
                    deptKey = SlotKeyFactory.keyLower(department),
                    colorArgb = colorArgb,
                ),
            )
        }
    }

    fun updateAbsenceLimit(committeeCode: String, theoreticMax: Double?, practicalMax: Double?) {
        viewModelScope.launch {
            val classCode = userPrefs.settings.first().selectedClass
            if (classCode.isBlank()) return@launch
            if (theoreticMax != null && theoreticMax >= 0.0) {
                userDao.upsertAbsenceLimit(
                    AbsenceLimitEntity(classCode, committeeCode, "THEORETIC", theoreticMax),
                )
            }
            if (practicalMax != null && practicalMax >= 0.0) {
                userDao.upsertAbsenceLimit(
                    AbsenceLimitEntity(classCode, committeeCode, "PRACTICAL", practicalMax),
                )
            }
        }
    }

    fun updateLeadMinutes(minutes: Int) {
        viewModelScope.launch {
            userPrefs.setLeadMinutes(minutes.coerceIn(5, 180))
            refreshAlarmSchedule()
        }
    }

    fun updateSnoozeMinutes(minutes: Int) {
        viewModelScope.launch {
            userPrefs.setSnoozeMinutes(minutes.coerceIn(1, 60))
        }
    }

    fun updateAutoArmPreset(preset: AutoArmPreset) {
        viewModelScope.launch {
            userPrefs.setAutoArmPreset(preset)
            refreshAlarmSchedule()
        }
    }

    fun updateUseDeviceTimezone(useDevice: Boolean) {
        viewModelScope.launch {
            userPrefs.setUseDeviceTimezone(useDevice)
            refreshAlarmSchedule()
        }
    }

    fun updateThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            userPrefs.setThemeMode(mode)
        }
    }

    fun updateUseDynamicColor(enabled: Boolean) {
        viewModelScope.launch {
            userPrefs.setUseDynamicColor(enabled)
        }
    }

    fun updateLanguageTag(tag: String, onApplied: (needsRecreate: Boolean) -> Unit) {
        viewModelScope.launch {
            userPrefs.setLanguageTag(tag)
            val settings = userPrefs.settings.first()
            val needsRecreate = LocaleHelper.saveAndApply(app, tag, settings.selectedClass)
            onApplied(needsRecreate)
        }
    }

    fun handleIncomingUri(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                repository.inspectIncomingUri(app, uri)
            }.onSuccess { preview ->
                pendingImport.value = preview
            }.onFailure { err ->
                toastMessage.value = app.getString(R.string.import_error_prefix, err.message ?: "unknown")
            }
        }
    }

    fun dismissPendingImport() {
        pendingImport.value = null
    }

    fun confirmPendingImport() {
        val preview = pendingImport.value ?: return
        pendingImport.value = null
        viewModelScope.launch {
            when (preview) {
                is IncomingFilePreview.Xlsx -> {
                    runCatching { repository.importBundle(preview.bundle) }
                        .onSuccess { result ->
                            toastMessage.value = app.getString(
                                R.string.import_success_xlsx,
                                result.academicYear,
                                result.slotCount,
                            )
                            val bounds = officialDao.getDateBounds()
                            val minD = bounds?.minDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                            val maxD = bounds?.maxDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                            selectedDate.value = SmartDefaultDay.clampToBounds(selectedDate.value, minD, maxD)
                            if (result.orphanedEnabledAlarms.isNotEmpty()) {
                                orphanAlarms.value = result.orphanedEnabledAlarms
                            }
                            refreshAlarmSchedule()
                        }
                        .onFailure { err ->
                            toastMessage.value = app.getString(R.string.import_error_prefix, err.message ?: "unknown")
                        }
                }

                is IncomingFilePreview.Backup -> {
                    runCatching { repository.restoreUserBackup(preview.backup, userPrefs) }
                        .onSuccess { orphans ->
                            LocaleHelper.saveAndApply(app, preview.backup.languageTag, preview.backup.selectedClass)
                            toastMessage.value = app.getString(R.string.import_success_backup)
                            if (orphans.isNotEmpty()) {
                                orphanAlarms.value = orphans
                            }
                            refreshAlarmSchedule()
                        }
                        .onFailure { err ->
                            toastMessage.value = app.getString(R.string.import_error_prefix, err.message ?: "unknown")
                        }
                }
            }
        }
    }

    fun disableOrphanAlarms() {
        val keys = orphanAlarms.value.map { it.slotKey }
        orphanAlarms.value = emptyList()
        if (keys.isEmpty()) return
        viewModelScope.launch {
            userDao.disableAlarms(keys)
            refreshAlarmSchedule()
        }
    }

    fun keepOrphanAlarms() {
        orphanAlarms.value = emptyList()
    }

    fun exportBackup(onReady: (File) -> Unit) {
        viewModelScope.launch {
            runCatching { repository.exportUserBackup(app, userPrefs) }
                .onSuccess { onReady(it) }
                .onFailure { err ->
                    toastMessage.value = app.getString(R.string.import_error_prefix, err.message ?: "unknown")
                }
        }
    }

    fun consumeToast() {
        toastMessage.value = null
    }

    fun refreshAlarmSchedule() {
        viewModelScope.launch {
            nextAlarmResult.value = alarmScheduler.rescheduleNextAlarm()
        }
    }

    fun buildDebugInfo(): String {
        val state = uiState.value
        val nm = app.getSystemService(NotificationManager::class.java)
        val canFullScreen = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            nm?.canUseFullScreenIntent() == true
        } else {
            true
        }
        val shaShort = state.meta?.sourceSha256?.take(12).orEmpty()
        return buildString {
            appendLine("AtaMed Debug Info (no PII)")
            appendLine("versionName=${BuildConfig.VERSION_NAME}")
            appendLine("versionCode=${BuildConfig.VERSION_CODE}")
            appendLine("schemaVersion=${state.meta?.schemaVersion ?: 0}")
            appendLine("academicYear=${state.meta?.academicYear.orEmpty()}")
            appendLine("sourceFileName=${state.meta?.sourceFileName.orEmpty()}")
            appendLine("sourceSha256=$shaShort")
            appendLine("class=${state.settings.selectedClass}")
            appendLine("group=${state.settings.selectedGroup}")
            appendLine("autoArmPreset=${state.settings.autoArmPreset.name}")
            appendLine("useDeviceTimezone=${state.settings.useDeviceTimezone}")
            appendLine("nextAlarmScheduledExact=${state.nextAlarmResult?.scheduledExact ?: false}")
            appendLine("exactAlarmPerm=${alarmScheduler.canScheduleExactAlarms()}")
            appendLine("fullScreenIntentPerm=$canFullScreen")
            appendLine("manufacturer=${Build.MANUFACTURER}")
            appendLine("model=${Build.MODEL}")
            appendLine("sdkInt=${Build.VERSION.SDK_INT}")
        }.trim()
    }

    private fun buildUiState(
        core: CoreSnapshot,
        classData: ClassDataSnapshot,
        overlay: OverlaySnapshot,
    ): MainUiState {
        val zone = if (core.settings.useDeviceTimezone) {
            ZoneId.systemDefault()
        } else {
            AlarmTriggerSelector.ISTANBUL_ZONE
        }
        val today = LocalDate.now(zone)
        val minBound = core.bounds?.minDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val maxBound = core.bounds?.maxDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val weekStart = core.selectedDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val classes = repository.decodeClasses(core.meta)
        val conflictsById = classData.conflicts.associateBy { it.id }
        val absenceSlotKeys = classData.logs.asSequence().map { it.slotKey }.toHashSet()

        val filteredRangeSlots = if (core.settings.selectedGroup.isBlank()) {
            emptyList()
        } else {
            core.rangeSlots.slots.filter {
                GroupMatcher.matchesGroup(core.settings.selectedGroup, it.rawGroup, it.collapsedGroup)
            }
        }

        val rawSlotsByKey = filteredRangeSlots.associateBy { it.slotKey }
        val effectiveSlotsByDate = mutableMapOf<String, MutableList<ScheduleSlot>>()
        val canceledKeys = mutableSetOf<String>()
        for (entity in filteredRangeSlots) {
            val ov = core.overridesMap[entity.slotKey]
            if (ov?.isCanceled == true) canceledKeys.add(entity.slotKey)
            val domain = ScheduleSlot(
                slotKey = entity.slotKey,
                classCode = entity.classCode,
                committeeCode = entity.committeeCode,
                weekNumber = entity.weekNumber,
                date = entity.date,
                dayLabel = entity.dayLabel,
                startMinutes = ov?.startOverride ?: entity.startMinutes,
                endMinutes = ov?.endOverride ?: entity.endMinutes,
                department = entity.department,
                topic = entity.topic,
                lecturer = entity.lecturer,
                room = ov?.roomOverride?.takeIf { it.isNotBlank() } ?: entity.room,
                rawGroup = entity.rawGroup,
                collapsedGroup = entity.collapsedGroup,
                rawType = entity.rawType,
                slotType = SlotType.fromNameOrOther(entity.slotType),
            )
            effectiveSlotsByDate.getOrPut(entity.date) { mutableListOf() }.add(domain)
        }

        val examsByDate = classData.exams.groupBy { it.date }
        val rangeMatchesSelectedClass = core.rangeSlots.isLoaded &&
            core.rangeSlots.classCode == core.settings.selectedClass

        val cacheSignature = CacheSignature(
            sourceSha = core.meta?.sourceSha256.orEmpty(),
            classCode = core.settings.selectedClass,
            group = core.settings.selectedGroup,
            leadMinutes = core.settings.leadMinutes,
            autoArmPreset = core.settings.autoArmPreset,
            useDeviceTimezone = core.settings.useDeviceTimezone,
            alarms = core.alarmsMap,
            overrides = core.overridesMap,
            deptPrefs = core.deptPrefsMap,
            absenceSlotKeys = absenceSlotKeys,
            exams = classData.exams,
            committees = classData.committees,
        )
        val sameSignature = cacheSignature == lastCacheSignature

        val freshDays = mutableMapOf<LocalDate, DayUiState>()
        if (rangeMatchesSelectedClass) {
            var cursor = core.rangeSlots.startDate
            val end = core.rangeSlots.endDate
            while (!cursor.isAfter(end)) {
                val dKey = cursor.toString()
                val dSlots = effectiveSlotsByDate[dKey].orEmpty()
                val dSchedule = ScheduleMergeEngine.buildDaySchedule(dKey, dSlots, canceledKeys)
                val dCards = dSchedule.items.filterIsInstance<DayTimelineItem.LessonCard>()
                val dMap = computeEffectiveCards(
                    date = dKey,
                    cards = dCards,
                    effectiveSlotsByKey = dSlots.associateBy { it.slotKey },
                    rawSlotsByKey = rawSlotsByKey,
                    settings = core.settings,
                    alarmsMap = core.alarmsMap,
                    overridesMap = core.overridesMap,
                    deptPrefsMap = core.deptPrefsMap,
                    absenceSlotKeys = absenceSlotKeys,
                    zone = zone,
                )
                val dExams = examsByDate[dKey].orEmpty()
                val depts = dCards
                    .filter { it.slotType != SlotType.HOLIDAY && it.slotType != SlotType.INDEPENDENT_STUDY }
                    .distinctBy { SlotKeyFactory.keyLower(it.department) }
                    .take(4)
                    .map {
                        it.department to (dMap[it.alarmSlotKey]?.subjectTone ?: SubjectColorPalette.defaultToneForDepartment(it.department, it.slotType))
                    }
                val overview = DayOverviewItem(
                    date = cursor,
                    totalSlotCount = dSchedule.totalSlotCount,
                    firstStartMinutes = dSchedule.firstStartMinutes,
                    lastEndMinutes = dSchedule.lastEndMinutes,
                    departments = depts,
                    hasExam = dExams.isNotEmpty() || dSlots.any { it.slotType == SlotType.EXAM },
                    hasHoliday = dSlots.isNotEmpty() && dSlots.all { it.slotType == SlotType.HOLIDAY },
                    hasConflict = dExams.any { it.conflictIdsCsv.isNotBlank() },
                    hasArmedAlarm = dMap.values.any {
                        it.alarmStatus == CardAlarmStatus.MANUAL_ON || it.alarmStatus == CardAlarmStatus.AUTO_ON
                    },
                )
                val dayCommittee = DayStateCache.resolveCommitteeForDate(
                    date = cursor,
                    daySlots = dSlots,
                    exams = classData.exams,
                    committees = classData.committees,
                )
                freshDays[cursor] = DayUiState(
                    date = cursor,
                    schedule = dSchedule,
                    cardsByKey = dMap,
                    activeCommittee = dayCommittee,
                    overview = overview,
                )
                cursor = cursor.plusDays(1)
            }
        }

        val mergedCache = DayStateCache.mergeAndPrune(
            existing = sessionDayCache,
            fresh = freshDays,
            sameSignature = sameSignature,
            anchorDate = core.selectedDate,
        )
        lastCacheSignature = cacheSignature
        sessionDayCache = mergedCache

        val weekDays = DayStateCache.buildWeekDays(
            weekStart = weekStart,
            selectedDate = core.selectedDate,
            hasSlotsForDate = { d ->
                (mergedCache[d]?.schedule?.totalSlotCount ?: effectiveSlotsByDate[d.toString()]?.size ?: 0) > 0
            },
        )
        val weekOverviews = weekDays.map { d ->
            mergedCache[d]?.overview ?: DayOverviewItem(
                date = d,
                totalSlotCount = 0,
                firstStartMinutes = null,
                lastEndMinutes = null,
                departments = emptyList(),
                hasExam = examsByDate[d.toString()].orEmpty().isNotEmpty(),
                hasHoliday = false,
                hasConflict = examsByDate[d.toString()].orEmpty().any { it.conflictIdsCsv.isNotBlank() },
                hasArmedAlarm = false,
            )
        }
        val weekNumber = weekDays
            .asSequence()
            .flatMap { effectiveSlotsByDate[it.toString()].orEmpty().asSequence() }
            .mapNotNull { it.weekNumber }
            .firstOrNull()

        val selectedDayUi = mergedCache[core.selectedDate]
        val selectedDaySchedule = selectedDayUi?.schedule
            ?: DaySchedule(core.selectedDate.toString(), emptyList(), 0, null, null)
        val selectedCardsByKey = selectedDayUi?.cardsByKey ?: emptyMap()
        val activeCommittee = selectedDayUi?.activeCommittee
            ?: DayStateCache.resolveCommitteeForDate(
                date = core.selectedDate,
                daySlots = effectiveSlotsByDate[core.selectedDate.toString()].orEmpty(),
                exams = classData.exams,
                committees = classData.committees,
            )

        val totalAbsenceHours = classData.logs.sumOf { it.hours }
        val activeCommitteeAbsenceUsed = activeCommittee?.let { comm ->
            classData.logs
                .filter { it.committeeCode == comm.committeeCode && it.category == "THEORETIC" }
                .sumOf { it.hours }
        } ?: 0.0
        val activeCommitteeAbsenceLimit = activeCommittee?.let { comm ->
            classData.limits
                .firstOrNull { it.committeeCode == comm.committeeCode && it.category == "THEORETIC" }
                ?.maxAbsentHours
                ?: comm.excelReported20Pct
                ?: comm.computedTheoretical20Pct
        }

        val upcomingExam = classData.exams.firstOrNull { it.date >= today.toString() }
        val headerExam = upcomingExam?.let { exam ->
            val days = runCatching {
                ChronoUnit.DAYS.between(today, LocalDate.parse(exam.date))
            }.getOrDefault(0L)
            val cfList = exam.conflictIdsCsv.split(',').filter { it.isNotBlank() }.mapNotNull { conflictsById[it] }
            HeaderExamCountdown(exam, days, cfList)
        }

        return MainUiState(
            isBootstrapping = overlay.isBootstrapping,
            isRangeLoaded = rangeMatchesSelectedClass,
            meta = core.meta,
            classes = classes,
            minBoundDate = minBound,
            maxBoundDate = maxBound,
            settings = core.settings,
            activeZone = zone,
            todayDate = today,
            selectedDate = core.selectedDate,
            weekStart = weekStart,
            weekNumber = weekNumber,
            activeCommittee = activeCommittee,
            activeCommitteeAbsenceUsed = activeCommitteeAbsenceUsed,
            activeCommitteeAbsenceLimit = activeCommitteeAbsenceLimit,
            totalAbsenceHours = totalAbsenceHours,
            nextExam = headerExam,
            selectedDaySchedule = selectedDaySchedule,
            selectedDayCardsByKey = selectedCardsByKey,
            dayCache = mergedCache,
            weekOverviews = weekOverviews,
            exams = classData.exams,
            committees = classData.committees,
            conflictsById = conflictsById,
            absenceLogs = classData.logs,
            absenceLimits = classData.limits,
            nextAlarmResult = overlay.nextAlarm,
            pendingImport = overlay.pendingImport,
            orphanAlarms = overlay.orphanAlarms,
            toastMessage = overlay.toastMessage,
        )
    }

    private fun computeEffectiveCards(
        date: String,
        cards: List<DayTimelineItem.LessonCard>,
        effectiveSlotsByKey: Map<String, ScheduleSlot>,
        rawSlotsByKey: Map<String, OfficialSlotEntity>,
        settings: UserSettings,
        alarmsMap: Map<String, UserAlarmEntity>,
        overridesMap: Map<String, BlockOverrideEntity>,
        deptPrefsMap: Map<String, DepartmentPrefEntity>,
        absenceSlotKeys: Set<String>,
        zone: ZoneId,
    ): Map<String, EffectiveLessonCard> {
        val firstAutoEligibleKey = if (settings.autoArmPreset == AutoArmPreset.FIRST_LECTURE_OF_DAY) {
            cards.firstOrNull { card ->
                val head = effectiveSlotsByKey[card.alarmSlotKey] ?: return@firstOrNull false
                !card.isCanceled && !NonLectureRules.isAutoArmBlocked(head, isCanceled = false, settings.autoArmPreset)
            }?.alarmSlotKey
        } else {
            null
        }

        return cards.associate { card ->
            val head = effectiveSlotsByKey[card.alarmSlotKey]
            val raw = rawSlotsByKey[card.alarmSlotKey]
            val explicit = alarmsMap[card.alarmSlotKey]
            val ov = overridesMap[card.alarmSlotKey]
            val deptKey = SlotKeyFactory.keyLower(card.department)
            val tone = SubjectColorPalette.resolveTone(
                overrideArgb = deptPrefsMap[deptKey]?.colorArgb,
                department = card.department,
                slotType = card.slotType,
            )

            val alarmStatus = when {
                head == null || AlarmTriggerSelector.isAlwaysBlockedForAlarm(head, card.isCanceled) ->
                    CardAlarmStatus.BLOCKED
                explicit != null ->
                    if (explicit.enabled) CardAlarmStatus.MANUAL_ON else CardAlarmStatus.MANUAL_OFF_OVERRIDE
                settings.autoArmPreset == AutoArmPreset.MANUAL_ONLY ->
                    CardAlarmStatus.OFF
                settings.autoArmPreset == AutoArmPreset.PRACTICALS_AND_EXAMS ->
                    if (!NonLectureRules.isAutoArmBlocked(head, isCanceled = false, settings.autoArmPreset)) {
                        CardAlarmStatus.AUTO_ON
                    } else {
                        CardAlarmStatus.OFF
                    }
                settings.autoArmPreset == AutoArmPreset.FIRST_LECTURE_OF_DAY ->
                    if (card.alarmSlotKey == firstAutoEligibleKey) CardAlarmStatus.AUTO_ON else CardAlarmStatus.OFF
                else -> CardAlarmStatus.OFF
            }

            val alarmLabel = if (alarmStatus == CardAlarmStatus.MANUAL_ON || alarmStatus == CardAlarmStatus.AUTO_ON) {
                val lead = explicit?.leadMinutes ?: settings.leadMinutes
                val triggerMs = AlarmTriggerSelector.computeTriggerMillis(
                    date = date,
                    startMinutes = card.startMinutes,
                    leadMinutes = lead,
                    exactOverrideMinutes = explicit?.exactOverrideMinutes,
                    zone = zone,
                )
                Instant.ofEpochMilli(triggerMs).atZone(zone).toLocalTime().format(TIME_FMT)
            } else {
                null
            }

            card.alarmSlotKey to EffectiveLessonCard(
                card = card,
                subjectTone = tone,
                alarmStatus = alarmStatus,
                alarmTimeLabel = alarmLabel,
                existingAlarm = explicit,
                existingOverride = ov,
                originalRoom = raw?.room ?: card.room,
                originalStartMinutes = raw?.startMinutes ?: card.startMinutes,
                originalEndMinutes = raw?.endMinutes ?: card.endMinutes,
                note = ov?.note.orEmpty(),
                hasAbsenceLogged = card.alarmSlotKey in absenceSlotKeys,
            )
        }
    }

    private data class RangeSlotsSnapshot(
        val classCode: String,
        val startDate: LocalDate,
        val endDate: LocalDate,
        val slots: List<OfficialSlotEntity>,
        val isLoaded: Boolean,
    )

    private data class CacheSignature(
        val sourceSha: String,
        val classCode: String,
        val group: String,
        val leadMinutes: Int,
        val autoArmPreset: AutoArmPreset,
        val useDeviceTimezone: Boolean,
        val alarms: Map<String, UserAlarmEntity>,
        val overrides: Map<String, BlockOverrideEntity>,
        val deptPrefs: Map<String, DepartmentPrefEntity>,
        val absenceSlotKeys: Set<String>,
        val exams: List<OfficialExamEntity>,
        val committees: List<OfficialCommitteeEntity>,
    )

    private data class CoreSnapshot(
        val meta: ScheduleMetaEntity?,
        val bounds: DateBounds?,
        val settings: UserSettings,
        val selectedDate: LocalDate,
        val rangeSlots: RangeSlotsSnapshot,
        val alarmsMap: Map<String, UserAlarmEntity>,
        val overridesMap: Map<String, BlockOverrideEntity>,
        val deptPrefsMap: Map<String, DepartmentPrefEntity>,
    )

    private data class ClassDataSnapshot(
        val exams: List<OfficialExamEntity>,
        val committees: List<OfficialCommitteeEntity>,
        val conflicts: List<ScheduleConflictEntity>,
        val logs: List<AbsenceLogEntity>,
        val limits: List<AbsenceLimitEntity>,
    )

    private data class OverlaySnapshot(
        val isBootstrapping: Boolean,
        val nextAlarm: ScheduleResult?,
        val pendingImport: IncomingFilePreview?,
        val orphanAlarms: List<UserAlarmEntity>,
        val toastMessage: String?,
    )

    companion object {
        private val TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)
    }
}
