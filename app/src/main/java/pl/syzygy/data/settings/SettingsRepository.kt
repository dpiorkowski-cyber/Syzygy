package pl.syzygy.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import pl.syzygy.domain.model.TimelineWindow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SettingsRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    val settings: Flow<Settings> = dataStore.data.map { prefs ->
        Settings(
            timelineWindow = prefs[Keys.TIMELINE_WINDOW]
                ?.let { name -> TimelineWindow.entries.firstOrNull { it.name == name } }
                ?: TimelineWindow.WEEK,
            calendarHorizonWeeks = prefs[Keys.CALENDAR_HORIZON_WEEKS]
                ?: Settings.DEFAULT_CALENDAR_HORIZON_WEEKS,
            calendarId = prefs[Keys.CALENDAR_ID],
            notificationPermissionAsked = prefs[Keys.NOTIFICATION_PERMISSION_ASKED] ?: false,
            exactAlarmPermissionAsked = prefs[Keys.EXACT_ALARM_PERMISSION_ASKED] ?: false,
            summaryEnabled = prefs[Keys.SUMMARY_ENABLED] ?: false,
            summaryTimeMinutes = prefs[Keys.SUMMARY_TIME_MINUTES]
                ?.takeIf { it in 0 until MINUTES_PER_DAY }
                ?: Settings.DEFAULT_SUMMARY_TIME_MINUTES,
        )
    }

    suspend fun markNotificationPermissionAsked() {
        dataStore.edit { it[Keys.NOTIFICATION_PERMISSION_ASKED] = true }
    }

    suspend fun markExactAlarmPermissionAsked() {
        dataStore.edit { it[Keys.EXACT_ALARM_PERMISSION_ASKED] = true }
    }

    suspend fun setTimelineWindow(window: TimelineWindow) {
        dataStore.edit { it[Keys.TIMELINE_WINDOW] = window.name }
    }

    suspend fun setCalendarHorizonWeeks(weeks: Int) {
        dataStore.edit { it[Keys.CALENDAR_HORIZON_WEEKS] = weeks }
    }

    suspend fun setCalendarId(id: Long?) {
        dataStore.edit { prefs ->
            if (id == null) prefs.remove(Keys.CALENDAR_ID) else prefs[Keys.CALENDAR_ID] = id
        }
    }

    suspend fun setSummaryEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.SUMMARY_ENABLED] = enabled }
    }

    suspend fun setSummaryTimeMinutes(minutes: Int) {
        dataStore.edit { it[Keys.SUMMARY_TIME_MINUTES] = minutes.coerceIn(0, MINUTES_PER_DAY - 1) }
    }

    private object Keys {
        val TIMELINE_WINDOW = stringPreferencesKey("timeline_window")
        val CALENDAR_HORIZON_WEEKS = intPreferencesKey("calendar_horizon_weeks")
        val CALENDAR_ID = longPreferencesKey("calendar_id")
        val NOTIFICATION_PERMISSION_ASKED = booleanPreferencesKey("notification_permission_asked")
        val EXACT_ALARM_PERMISSION_ASKED = booleanPreferencesKey("exact_alarm_permission_asked")
        val SUMMARY_ENABLED = booleanPreferencesKey("summary_enabled")
        val SUMMARY_TIME_MINUTES = intPreferencesKey("summary_time_minutes")
    }

    companion object {
        const val FILE_NAME = "settings"
        private const val MINUTES_PER_DAY = 24 * 60
    }
}
