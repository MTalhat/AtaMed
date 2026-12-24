package com.talha.atamed.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.talha.atamed.MainActivity
import com.talha.atamed.data.db.OfficialScheduleDao
import com.talha.atamed.data.db.OfficialSlotEntity
import com.talha.atamed.data.db.UserStateDao
import com.talha.atamed.data.prefs.SnoozeState
import com.talha.atamed.data.prefs.UserPrefs
import com.talha.atamed.domain.AutoArmPreset
import com.talha.atamed.domain.DayTimelineItem
import com.talha.atamed.domain.GroupMatcher
import com.talha.atamed.domain.NonLectureRules
import com.talha.atamed.domain.ScheduleMergeEngine
import com.talha.atamed.domain.ScheduleSlot
import com.talha.atamed.domain.SlotType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

data class SnoozeInput(
    val triggerMillis: Long,
    val slotKey: String,
    val title: String,
    val room: String,
    val typeHint: String,
)

data class SlotOverrideInput(
    val isCanceled: Boolean = false,
    val roomOverride: String? = null,
    val startOverride: Int? = null,
    val endOverride: Int? = null,
    val note: String = "",
)

data class AlarmPreferenceInput(
    val enabled: Boolean,
    val leadMinutes: Int,
    val exactOverrideMinutes: Int? = null,
    val customLabel: String = "",
)

data class ScheduledAlarmTrigger(
    val triggerMillis: Long,
    val isSnooze: Boolean,
    val slotKey: String,
    val title: String,
    val room: String,
    val typeHint: String,
)

data class RingPayload(
    val slotKey: String,
    val title: String,
    val room: String,
    val typeHint: String,
    val triggerMillis: Long,
    val isSnooze: Boolean,
    val snoozeMinutes: Int,
    val generation: Long,
)

data class ScheduleResult(
    val nextTrigger: ScheduledAlarmTrigger?,
    val scheduledExact: Boolean,
    val exactAlarmPermissionMissing: Boolean,
)

/**
 * Pure JVM next-alarm selector (zero Android / Room / DataStore dependencies).
 * Always picks min(activeSnoozeTriggerMillis, earliestFutureArmedClassTriggerMillis),
 * skipping past timestamps, canceled blocks, holidays, and BC independent study slots.
 */
object AlarmTriggerSelector {
    val ISTANBUL_ZONE: ZoneId = ZoneId.of("Europe/Istanbul")

    fun computeTriggerMillis(
        date: String,
        startMinutes: Int,
        leadMinutes: Int,
        exactOverrideMinutes: Int?,
        zone: ZoneId,
    ): Long {
        val localDate = LocalDate.parse(date)
        return if (exactOverrideMinutes != null) {
            if (exactOverrideMinutes in 0..1439) {
                ZonedDateTime.of(
                    localDate,
                    LocalTime.of(exactOverrideMinutes / 60, exactOverrideMinutes % 60),
                    zone,
                ).toInstant().toEpochMilli()
            } else {
                localDate.atStartOfDay(zone)
                    .plusMinutes(exactOverrideMinutes.toLong())
                    .toInstant()
                    .toEpochMilli()
            }
        } else {
            val classStart = if (startMinutes in 0..1439) {
                ZonedDateTime.of(
                    localDate,
                    LocalTime.of(startMinutes / 60, startMinutes % 60),
                    zone,
                )
            } else {
                localDate.atStartOfDay(zone).plusMinutes(startMinutes.toLong())
            }
            classStart.minusMinutes(leadMinutes.toLong()).toInstant().toEpochMilli()
        }
    }

    fun isAlwaysBlockedForAlarm(slot: ScheduleSlot, isCanceled: Boolean): Boolean {
        if (isCanceled) return true
        if (slot.committeeCode.equals("T", ignoreCase = true)) return true
        val rawUpper = slot.rawType.uppercase(Locale.ROOT)
        if (rawUpper == "RT" || rawUpper == "BC" || rawUpper.isEmpty()) return true
        if (slot.slotType == SlotType.HOLIDAY || slot.slotType == SlotType.INDEPENDENT_STUDY) return true
        return false
    }

    fun selectNextTrigger(
        nowEpochMillis: Long,
        selectedClass: String,
        selectedGroup: String,
        defaultLeadMinutes: Int,
        preset: AutoArmPreset,
        useDeviceTimezone: Boolean,
        deviceZoneId: ZoneId,
        snooze: SnoozeInput?,
        slots: List<ScheduleSlot>,
        overridesBySlotKey: Map<String, SlotOverrideInput>,
        alarmsBySlotKey: Map<String, AlarmPreferenceInput>,
    ): ScheduledAlarmTrigger? {
        val snoozeCandidate = snooze?.takeIf { it.triggerMillis > nowEpochMillis }?.let {
            ScheduledAlarmTrigger(
                triggerMillis = it.triggerMillis,
                isSnooze = true,
                slotKey = it.slotKey,
                title = it.title,
                room = it.room,
                typeHint = it.typeHint,
            )
        }

        val zone = if (useDeviceTimezone) deviceZoneId else ISTANBUL_ZONE
        val classCandidate = if (selectedClass.isBlank() || selectedGroup.isBlank()) {
            null
        } else {
            selectEarliestClassTrigger(
                nowEpochMillis = nowEpochMillis,
                selectedClass = selectedClass,
                selectedGroup = selectedGroup,
                defaultLeadMinutes = defaultLeadMinutes,
                preset = preset,
                zone = zone,
                slots = slots,
                overridesBySlotKey = overridesBySlotKey,
                alarmsBySlotKey = alarmsBySlotKey,
            )
        }

        return when {
            snoozeCandidate == null -> classCandidate
            classCandidate == null -> snoozeCandidate
            snoozeCandidate.triggerMillis <= classCandidate.triggerMillis -> snoozeCandidate
            else -> classCandidate
        }
    }

    private fun selectEarliestClassTrigger(
        nowEpochMillis: Long,
        selectedClass: String,
        selectedGroup: String,
        defaultLeadMinutes: Int,
        preset: AutoArmPreset,
        zone: ZoneId,
        slots: List<ScheduleSlot>,
        overridesBySlotKey: Map<String, SlotOverrideInput>,
        alarmsBySlotKey: Map<String, AlarmPreferenceInput>,
    ): ScheduledAlarmTrigger? {
        val eligibleSlots = slots.mapNotNull { slot ->
            if (slot.classCode != selectedClass) return@mapNotNull null
            if (!GroupMatcher.matchesGroup(selectedGroup, slot.rawGroup, slot.collapsedGroup)) {
                return@mapNotNull null
            }
            val override = overridesBySlotKey[slot.slotKey]
            val isCanceled = override?.isCanceled == true
            if (isAlwaysBlockedForAlarm(slot, isCanceled)) return@mapNotNull null

            slot.copy(
                startMinutes = override?.startOverride ?: slot.startMinutes,
                endMinutes = override?.endOverride ?: slot.endMinutes,
                room = override?.roomOverride?.takeIf { it.isNotBlank() } ?: slot.room,
            )
        }

        if (eligibleSlots.isEmpty()) return null
        val eligibleByKey = eligibleSlots.associateBy { it.slotKey }
        val armedSlotKeys = LinkedHashSet<String>()

        // 1. Honor all explicit manual ON toggles (excluding always-blocked slots filtered above).
        for (slot in eligibleSlots) {
            if (alarmsBySlotKey[slot.slotKey]?.enabled == true) {
                armedSlotKeys.add(slot.slotKey)
            }
        }

        // 2. Add auto-arm candidates for days without overwriting explicit manual user choices.
        if (preset != AutoArmPreset.MANUAL_ONLY) {
            val byDate = eligibleSlots.groupBy { it.date }
            for ((date, daySlots) in byDate) {
                val timeline = ScheduleMergeEngine.buildDaySchedule(date, daySlots)
                val cards = timeline.items.filterIsInstance<DayTimelineItem.LessonCard>()

                when (preset) {
                    AutoArmPreset.MANUAL_ONLY -> Unit
                    AutoArmPreset.PRACTICALS_AND_EXAMS -> {
                        for (card in cards) {
                            val headSlot = eligibleByKey[card.alarmSlotKey] ?: continue
                            if (NonLectureRules.isAutoArmBlocked(headSlot, isCanceled = false, preset)) {
                                continue
                            }
                            if (card.alarmSlotKey !in alarmsBySlotKey) {
                                armedSlotKeys.add(card.alarmSlotKey)
                            }
                        }
                    }

                    AutoArmPreset.FIRST_LECTURE_OF_DAY -> {
                        val firstEligibleCard = cards.firstOrNull { card ->
                            val headSlot = eligibleByKey[card.alarmSlotKey] ?: return@firstOrNull false
                            !NonLectureRules.isAutoArmBlocked(headSlot, isCanceled = false, preset)
                        }
                        if (firstEligibleCard != null && firstEligibleCard.alarmSlotKey !in alarmsBySlotKey) {
                            armedSlotKeys.add(firstEligibleCard.alarmSlotKey)
                        }
                    }
                }
            }
        }

        var earliest: ScheduledAlarmTrigger? = null
        for (slotKey in armedSlotKeys) {
            val slot = eligibleByKey[slotKey] ?: continue
            val pref = alarmsBySlotKey[slotKey]
            val leadMinutes = pref?.leadMinutes ?: defaultLeadMinutes
            val triggerMillis = computeTriggerMillis(
                date = slot.date,
                startMinutes = slot.startMinutes,
                leadMinutes = leadMinutes,
                exactOverrideMinutes = pref?.exactOverrideMinutes,
                zone = zone,
            )
            if (triggerMillis <= nowEpochMillis) continue

            val title = pref?.customLabel?.takeIf { it.isNotBlank() }
                ?: if (slot.topic.isNotBlank()) {
                    "${slot.department} — ${slot.topic}"
                } else {
                    slot.department
                }

            val candidate = ScheduledAlarmTrigger(
                triggerMillis = triggerMillis,
                isSnooze = false,
                slotKey = slot.slotKey,
                title = title,
                room = slot.room,
                typeHint = slot.slotType.name,
            )
            if (earliest == null || candidate.triggerMillis < earliest.triggerMillis) {
                earliest = candidate
            }
        }

        return earliest
    }
}

class BlockAlarmScheduler(
    private val context: Context,
    private val officialDao: OfficialScheduleDao,
    private val userDao: UserStateDao,
    private val userPrefs: UserPrefs,
    private val activeRing: MutableStateFlow<RingPayload?>,
) {
    private val alarmManager: AlarmManager =
        context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    private val scheduleMutex = Mutex()

    fun canScheduleExactAlarms(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }

    suspend fun computeNextAlarm(nowEpochMillis: Long = System.currentTimeMillis()): ScheduledAlarmTrigger? {
        val settings = userPrefs.settings.first()
        val zone = if (settings.useDeviceTimezone) {
            ZoneId.systemDefault()
        } else {
            AlarmTriggerSelector.ISTANBUL_ZONE
        }
        val snoozeInput = settings.snooze?.let {
            SnoozeInput(
                triggerMillis = it.triggerMillis,
                slotKey = it.slotKey,
                title = it.title,
                room = it.room,
                typeHint = it.typeHint,
            )
        }

        val slots = if (settings.selectedClass.isNotBlank()) {
            // Pull from yesterday onwards so midnight-wrapping lead times or TZ shifts are covered.
            val fromDate = Instant.ofEpochMilli(nowEpochMillis).atZone(zone).toLocalDate().minusDays(1).toString()
            officialDao.getSlotsFromDate(settings.selectedClass, fromDate).map { it.toDomain() }
        } else {
            emptyList()
        }

        val overrides = userDao.getAllOverrides().associate {
            it.slotKey to SlotOverrideInput(
                isCanceled = it.isCanceled,
                roomOverride = it.roomOverride,
                startOverride = it.startOverride,
                endOverride = it.endOverride,
                note = it.note,
            )
        }

        val alarms = userDao.getAllAlarms().associate {
            it.slotKey to AlarmPreferenceInput(
                enabled = it.enabled,
                leadMinutes = it.leadMinutes,
                exactOverrideMinutes = it.exactOverrideMinutes,
                customLabel = it.customLabel,
            )
        }

        return AlarmTriggerSelector.selectNextTrigger(
            nowEpochMillis = nowEpochMillis,
            selectedClass = settings.selectedClass,
            selectedGroup = settings.selectedGroup,
            defaultLeadMinutes = settings.leadMinutes,
            preset = settings.autoArmPreset,
            useDeviceTimezone = settings.useDeviceTimezone,
            deviceZoneId = ZoneId.systemDefault(),
            snooze = snoozeInput,
            slots = slots,
            overridesBySlotKey = overrides,
            alarmsBySlotKey = alarms,
        )
    }

    suspend fun rescheduleNextAlarm(nowEpochMillis: Long = System.currentTimeMillis()): ScheduleResult =
        scheduleMutex.withLock {
            val next = computeNextAlarm(nowEpochMillis)
            if (next == null) {
                cancelPendingAlarm()
                return@withLock ScheduleResult(
                    nextTrigger = null,
                    scheduledExact = false,
                    exactAlarmPermissionMissing = false,
                )
            }

            if (!canScheduleExactAlarms()) {
                cancelPendingAlarm()
                return@withLock ScheduleResult(
                    nextTrigger = next,
                    scheduledExact = false,
                    exactAlarmPermissionMissing = true,
                )
            }

            val triggerPi = buildTriggerPendingIntent(next)
            val showAppIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val showAppPi = PendingIntent.getActivity(
                context,
                REQUEST_CODE_SHOW_APP,
                showAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

            try {
                alarmManager.setAlarmClock(
                    AlarmManager.AlarmClockInfo(next.triggerMillis, showAppPi),
                    triggerPi,
                )
                ScheduleResult(
                    nextTrigger = next,
                    scheduledExact = true,
                    exactAlarmPermissionMissing = false,
                )
            } catch (_: SecurityException) {
                ScheduleResult(
                    nextTrigger = next,
                    scheduledExact = false,
                    exactAlarmPermissionMissing = true,
                )
            }
        }

    suspend fun dismissAlarm(nowEpochMillis: Long = System.currentTimeMillis()): ScheduleResult {
        userPrefs.clearSnooze()
        activeRing.value = null
        context.stopService(Intent(context, AlarmRingService::class.java))
        return rescheduleNextAlarm(nowEpochMillis)
    }

    suspend fun snoozeAlarm(
        slotKey: String,
        title: String,
        room: String,
        typeHint: String,
        nowEpochMillis: Long = System.currentTimeMillis(),
    ): ScheduleResult {
        val settings = userPrefs.settings.first()
        val snoozeMillis = nowEpochMillis + settings.snoozeMinutes.coerceAtLeast(1) * 60_000L
        userPrefs.saveSnooze(
            SnoozeState(
                triggerMillis = snoozeMillis,
                slotKey = slotKey,
                title = title,
                room = room,
                typeHint = typeHint,
            )
        )
        activeRing.value = null
        context.stopService(Intent(context, AlarmRingService::class.java))
        return rescheduleNextAlarm(nowEpochMillis)
    }

    private fun cancelPendingAlarm() {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_ALARM_TRIGGER
        }
        val existing = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_ALARM_TRIGGER,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        if (existing != null) {
            alarmManager.cancel(existing)
            existing.cancel()
        }
    }

    private fun buildTriggerPendingIntent(trigger: ScheduledAlarmTrigger): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_ALARM_TRIGGER
            putExtra(AlarmRingService.EXTRA_SLOT_KEY, trigger.slotKey)
            putExtra(AlarmRingService.EXTRA_TITLE, trigger.title)
            putExtra(AlarmRingService.EXTRA_ROOM, trigger.room)
            putExtra(AlarmRingService.EXTRA_TYPE_HINT, trigger.typeHint)
            putExtra(AlarmRingService.EXTRA_TRIGGER_MILLIS, trigger.triggerMillis)
            putExtra(AlarmRingService.EXTRA_IS_SNOOZE, trigger.isSnooze)
        }
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_ALARM_TRIGGER,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun OfficialSlotEntity.toDomain(): ScheduleSlot = ScheduleSlot(
        slotKey = slotKey,
        classCode = classCode,
        committeeCode = committeeCode,
        weekNumber = weekNumber,
        date = date,
        dayLabel = dayLabel,
        startMinutes = startMinutes,
        endMinutes = endMinutes,
        department = department,
        topic = topic,
        lecturer = lecturer,
        room = room,
        rawGroup = rawGroup,
        collapsedGroup = collapsedGroup,
        rawType = rawType,
        slotType = SlotType.fromNameOrOther(slotType),
    )

    companion object {
        private const val REQUEST_CODE_ALARM_TRIGGER = 4100
        private const val REQUEST_CODE_SHOW_APP = 4101
    }
}
