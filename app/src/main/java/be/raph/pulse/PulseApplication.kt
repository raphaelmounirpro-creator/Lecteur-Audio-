package be.raph.pulse

import android.app.Application
import androidx.room.Room
import be.raph.pulse.data.SettingsStore
import be.raph.pulse.data.database.MusicDatabase
import be.raph.pulse.data.repository.MusicRepository
import be.raph.pulse.data.source.LocalMusicSource

class PulseApplication : Application() {
    val database by lazy { Room.databaseBuilder(this, MusicDatabase::class.java, "pulse.db").build() }
    val repository by lazy { MusicRepository(database, LocalMusicSource(this)) }
    val settings by lazy { SettingsStore(this) }
}
