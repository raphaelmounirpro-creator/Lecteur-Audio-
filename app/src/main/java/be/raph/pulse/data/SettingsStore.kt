package be.raph.pulse.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.map

private val Context.settings by preferencesDataStore("settings")
class SettingsStore(private val context: Context) {
    private val resumeKey = booleanPreferencesKey("restore_queue")
    val restoreQueue = context.settings.data.map { it[resumeKey] ?: true }
    suspend fun setRestoreQueue(enabled: Boolean) { context.settings.edit { it[resumeKey] = enabled } }
}
