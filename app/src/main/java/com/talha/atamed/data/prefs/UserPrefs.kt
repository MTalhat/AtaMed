package com.talha.atamed.data.prefs

import android.content.Context
import android.os.Build
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.talha.atamed.domain.AutoArmPreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.ataMedDataStore: DataStore<Preferences> by preferencesDataStore(name = "atamed_prefs")

enum class ThemeMode {
    SYSTEM,
    DARK,
    LIGHT,
}

data class SnoozeState(
    val triggerMillis: Long,
    val slotKey: String,
    val title: String,
    val room: String,
    val typeHint: String,
)

data class UserSettings(
    val selectedClass: String = "",
    val selectedGroup: String = "",
    val leadMinutes: Int = UserPrefs.DEFAULT_LEAD_MINUTES,
    val snoozeMinutes: Int = UserPrefs.DEFAULT_SNOOZE_MINUTES,
    val autoArmPreset: AutoArmPreset = AutoArmPreset.MANUAL_ONLY,
    val useDeviceTimezone: Boolean = false,
    val languageTag: String = "", // "" = auto (TR/EN by class), "tr", "en"
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val useDynamicColor: Boolean = UserPrefs.defaultDynamicColor(),
    val snooze: SnoozeState? = null,
)

class UserPrefs(private val context: Context) {
    companion object {
        const val DEFAULT_LEAD_MINUTES = 45
        const val DEFAULT_SNOOZE_MINUTES = 10

        fun defaultDynamicColor(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

        private val KEY_CLASS = stringPreferencesKey("selected_class")
        private val KEY_GROUP = stringPreferencesKey("selected_group")
        private val KEY_LEAD_MIN = intPreferencesKey("lead_minutes")
        private val KEY_SNOOZE_MIN = intPreferencesKey("snooze_minutes")
        private val KEY_AUTO_ARM = stringPreferencesKey("auto_arm_preset")
        private val KEY_USE_DEVICE_TZ = booleanPreferencesKey("use_device_timezone")
        private val KEY_LANGUAGE = stringPreferencesKey("language_tag")
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")

        // Isolated snooze persistence (never overwritten by AlarmRingService stop / reboot)
        private val KEY_SNOOZE_TRIGGER = longPreferencesKey("snooze_trigger_millis")
        private val KEY_SNOOZE_SLOT_KEY = stringPreferencesKey("snooze_slot_key")
        private val KEY_SNOOZE_TITLE = stringPreferencesKey("snooze_title")
        private val KEY_SNOOZE_ROOM = stringPreferencesKey("snooze_room")
        private val KEY_SNOOZE_TYPE_HINT = stringPreferencesKey("snooze_type_hint")
    }

    val settings: Flow<UserSettings> = context.ataMedDataStore.data.map { prefs ->
        val presetName = prefs[KEY_AUTO_ARM] ?: AutoArmPreset.MANUAL_ONLY.name
        val preset = AutoArmPreset.entries.firstOrNull { it.name == presetName }
            ?: AutoArmPreset.MANUAL_ONLY
        val themeName = prefs[KEY_THEME_MODE] ?: ThemeMode.SYSTEM.name
        val themeMode = ThemeMode.entries.firstOrNull { it.name == themeName }
            ?: ThemeMode.SYSTEM
        val dynamicColor = prefs[KEY_DYNAMIC_COLOR] ?: defaultDynamicColor()
        val snoozeTrigger = prefs[KEY_SNOOZE_TRIGGER] ?: 0L
        val snooze = if (snoozeTrigger > 0L) {
            SnoozeState(
                triggerMillis = snoozeTrigger,
                slotKey = prefs[KEY_SNOOZE_SLOT_KEY].orEmpty(),
                title = prefs[KEY_SNOOZE_TITLE].orEmpty(),
                room = prefs[KEY_SNOOZE_ROOM].orEmpty(),
                typeHint = prefs[KEY_SNOOZE_TYPE_HINT].orEmpty(),
            )
        } else {
            null
        }
        UserSettings(
            selectedClass = prefs[KEY_CLASS].orEmpty(),
            selectedGroup = prefs[KEY_GROUP].orEmpty(),
            leadMinutes = prefs[KEY_LEAD_MIN] ?: DEFAULT_LEAD_MINUTES,
            snoozeMinutes = prefs[KEY_SNOOZE_MIN] ?: DEFAULT_SNOOZE_MINUTES,
            autoArmPreset = preset,
            useDeviceTimezone = prefs[KEY_USE_DEVICE_TZ] ?: false,
            languageTag = prefs[KEY_LANGUAGE].orEmpty(),
            themeMode = themeMode,
            useDynamicColor = dynamicColor,
            snooze = snooze,
        )
    }

    suspend fun setClassAndGroup(classCode: String, group: String) {
        context.ataMedDataStore.edit {
            it[KEY_CLASS] = classCode
            it[KEY_GROUP] = group
        }
    }

    suspend fun setLeadMinutes(minutes: Int) {
        context.ataMedDataStore.edit { it[KEY_LEAD_MIN] = minutes }
    }

    suspend fun setSnoozeMinutes(minutes: Int) {
        context.ataMedDataStore.edit { it[KEY_SNOOZE_MIN] = minutes }
    }

    suspend fun setAutoArmPreset(preset: AutoArmPreset) {
        context.ataMedDataStore.edit { it[KEY_AUTO_ARM] = preset.name }
    }

    suspend fun setUseDeviceTimezone(useDevice: Boolean) {
        context.ataMedDataStore.edit { it[KEY_USE_DEVICE_TZ] = useDevice }
    }

    suspend fun setLanguageTag(tag: String) {
        context.ataMedDataStore.edit { it[KEY_LANGUAGE] = tag }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.ataMedDataStore.edit { it[KEY_THEME_MODE] = mode.name }
    }

    suspend fun setUseDynamicColor(enabled: Boolean) {
        context.ataMedDataStore.edit { it[KEY_DYNAMIC_COLOR] = enabled }
    }

    suspend fun saveSnooze(snooze: SnoozeState) {
        context.ataMedDataStore.edit {
            it[KEY_SNOOZE_TRIGGER] = snooze.triggerMillis
            it[KEY_SNOOZE_SLOT_KEY] = snooze.slotKey
            it[KEY_SNOOZE_TITLE] = snooze.title
            it[KEY_SNOOZE_ROOM] = snooze.room
            it[KEY_SNOOZE_TYPE_HINT] = snooze.typeHint
        }
    }

    suspend fun clearSnooze() {
        context.ataMedDataStore.edit {
            it.remove(KEY_SNOOZE_TRIGGER)
            it.remove(KEY_SNOOZE_SLOT_KEY)
            it.remove(KEY_SNOOZE_TITLE)
            it.remove(KEY_SNOOZE_ROOM)
            it.remove(KEY_SNOOZE_TYPE_HINT)
        }
    }
}
