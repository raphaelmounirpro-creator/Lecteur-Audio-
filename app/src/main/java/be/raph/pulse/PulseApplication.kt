package be.raph.pulse

import android.app.Application
import androidx.room.Room
import be.raph.pulse.data.SettingsStore
import be.raph.pulse.data.database.MusicDatabase
import be.raph.pulse.data.database.MIGRATION_1_2
import be.raph.pulse.data.repository.MusicRepository
import be.raph.pulse.data.source.LocalMusicSource
import be.raph.pulse.data.backup.BackupManager
import be.raph.pulse.playback.AudioEffectsManager

class PulseApplication : Application() {
    val database by lazy { Room.databaseBuilder(this, MusicDatabase::class.java, "pulse.db").addMigrations(MIGRATION_1_2).build() }
    val repository by lazy { MusicRepository(database, LocalMusicSource(this)) }
    val settings by lazy { SettingsStore(this) }
    val backup by lazy { BackupManager(database, settings) }
    val audioEffects = AudioEffectsManager()
}
