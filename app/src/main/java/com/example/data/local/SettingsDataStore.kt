package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.BackupSchedule
import com.example.domain.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "fleetpulse_settings")

data class AppSettingsState(
    val signedInUserId: Long? = null,
    val themePreference: ThemePreference = ThemePreference.LIGHT,
    val backupSchedule: BackupSchedule = BackupSchedule.MANUAL,
    val lastBackupAtMillis: Long = 0L,
    val lastBackupLabel: String = "Never",
    val gmailConnectedAddress: String = "",
    val gmailLastSyncAtMillis: Long = 0L,
    val driveConnectedAccount: String = ""
)

class SettingsDataStore(private val context: Context) {
    private object Keys {
        val SIGNED_IN_USER_ID = longPreferencesKey("signed_in_user_id")
        val THEME_PREFERENCE = stringPreferencesKey("theme_preference")
        val BACKUP_SCHEDULE = stringPreferencesKey("backup_schedule")
        val LAST_BACKUP_AT = longPreferencesKey("last_backup_at")
        val LAST_BACKUP_LABEL = stringPreferencesKey("last_backup_label")
        val GMAIL_ADDRESS = stringPreferencesKey("gmail_connected_address")
        val GMAIL_LAST_SYNC = longPreferencesKey("gmail_last_sync")
        val DRIVE_ACCOUNT = stringPreferencesKey("drive_connected_account")
    }

    val settingsFlow: Flow<AppSettingsState> = context.dataStore.data.map { prefs ->
        AppSettingsState(
            signedInUserId = prefs[Keys.SIGNED_IN_USER_ID]?.takeIf { it > 0L },
            themePreference = ThemePreference.entries.firstOrNull {
                it.name == prefs[Keys.THEME_PREFERENCE]
            } ?: ThemePreference.LIGHT,
            backupSchedule = BackupSchedule.entries.firstOrNull {
                it.name == prefs[Keys.BACKUP_SCHEDULE]
            } ?: BackupSchedule.MANUAL,
            lastBackupAtMillis = prefs[Keys.LAST_BACKUP_AT] ?: 0L,
            lastBackupLabel = prefs[Keys.LAST_BACKUP_LABEL] ?: "Never",
            gmailConnectedAddress = prefs[Keys.GMAIL_ADDRESS] ?: "",
            gmailLastSyncAtMillis = prefs[Keys.GMAIL_LAST_SYNC] ?: 0L,
            driveConnectedAccount = prefs[Keys.DRIVE_ACCOUNT] ?: ""
        )
    }

    suspend fun setSignedInUserId(userId: Long?) {
        context.dataStore.edit { prefs ->
            if (userId == null) prefs.remove(Keys.SIGNED_IN_USER_ID)
            else prefs[Keys.SIGNED_IN_USER_ID] = userId
        }
    }

    suspend fun setThemePreference(theme: ThemePreference) {
        context.dataStore.edit { prefs ->
            prefs[Keys.THEME_PREFERENCE] = theme.name
        }
    }

    suspend fun setBackupSchedule(schedule: BackupSchedule) {
        context.dataStore.edit { prefs ->
            prefs[Keys.BACKUP_SCHEDULE] = schedule.name
        }
    }

    suspend fun recordBackupTimestamp(timestampMillis: Long, label: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_BACKUP_AT] = timestampMillis
            prefs[Keys.LAST_BACKUP_LABEL] = label
        }
    }

    suspend fun setGmailMetadata(address: String, syncMillis: Long) {
        context.dataStore.edit { prefs ->
            prefs[Keys.GMAIL_ADDRESS] = address
            prefs[Keys.GMAIL_LAST_SYNC] = syncMillis
        }
    }

    suspend fun setDriveAccount(account: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DRIVE_ACCOUNT] = account
        }
    }
}
