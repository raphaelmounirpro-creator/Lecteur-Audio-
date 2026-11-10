package be.raph.pulse

import android.app.Application
import android.os.SystemClock
import androidx.room.Room
import be.raph.pulse.data.SettingsStore
import be.raph.pulse.data.backup.BackupManager
import be.raph.pulse.data.database.ALL_MIGRATIONS
import be.raph.pulse.data.database.MusicDatabase
import be.raph.pulse.data.diagnostics.DiagnosticLog
import be.raph.pulse.data.repository.MusicRepository
import be.raph.pulse.data.source.LocalMusicSource
import be.raph.pulse.playback.AudioEffectsManager
import be.raph.pulse.playback.SleepTimer
import java.io.File

class PulseApplication : Application() {
    val database by lazy { Room.databaseBuilder(this, MusicDatabase::class.java, "pulse.db").addMigrations(*ALL_MIGRATIONS).build() }
    val repository by lazy { MusicRepository(database, LocalMusicSource(this)) }
    val settings by lazy { SettingsStore(this) }
    val backup by lazy { BackupManager(database, settings) }
    val diagnostics by lazy { DiagnosticLog(File(filesDir, "diagnostics/diagnostics.log")) }
    val audioEffects = AudioEffectsManager { failure -> diagnostics.record("Égaliseur", failure) }
    val sleepTimer = SleepTimer(SystemClock::elapsedRealtime)
}
