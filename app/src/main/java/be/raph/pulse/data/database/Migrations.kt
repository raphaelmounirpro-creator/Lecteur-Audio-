package be.raph.pulse.data.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import be.raph.pulse.core.model.SearchText

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE Track ADD COLUMN scanStamp TEXT NOT NULL DEFAULT ''")
        db.execSQL("CREATE VIRTUAL TABLE IF NOT EXISTS TrackSearch USING FTS4(trackId TEXT NOT NULL, text TEXT NOT NULL, tokenize=unicode61)")
        db.execSQL("CREATE TABLE IF NOT EXISTS MoodTag (trackId TEXT NOT NULL, mood TEXT NOT NULL, PRIMARY KEY(trackId,mood), FOREIGN KEY(trackId) REFERENCES Track(trackId) ON UPDATE NO ACTION ON DELETE NO ACTION)")
        db.query("SELECT trackId, title, artist, album FROM Track").use { cursor ->
            val insert = db.compileStatement("INSERT INTO TrackSearch(trackId, text) VALUES(?, ?)")
            while (cursor.moveToNext()) {
                insert.bindString(1, cursor.getString(0))
                insert.bindString(2, SearchText.document(cursor.getString(1), cursor.getString(2), cursor.getString(3)))
                insert.executeInsert()
            }
            insert.close()
        }
    }
}
