package dev.vitalab.airplayer.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
  entities = [
    TrackEntity::class,
    FolderNodeEntity::class,
    PlaylistEntity::class,
    PlaylistTrackCrossRef::class,
  ],
  version = 1,
  exportSchema = false,
)
abstract class AirDatabase : RoomDatabase() {
  abstract fun trackDao(): TrackDao

  abstract fun folderDao(): FolderDao

  abstract fun playlistDao(): PlaylistDao

  companion object {
    @Volatile private var instance: AirDatabase? = null

    fun getInstance(context: Context): AirDatabase {
      return instance
        ?: synchronized(this) {
          instance
            ?: Room.databaseBuilder(
                context.applicationContext,
                AirDatabase::class.java,
                "airplayer_database.db",
              )
              .build()
              .also { instance = it }
        }
    }
  }
}
