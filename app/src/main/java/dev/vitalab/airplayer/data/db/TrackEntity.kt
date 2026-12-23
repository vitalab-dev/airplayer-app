package dev.vitalab.airplayer.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
  tableName = "tracks",
  indices = [
    Index(value = ["uri"], unique = true),
    Index(value = ["folderId"]),
  ],
)
data class TrackEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val uri: String,
  val title: String,
  val artist: String,
  val durationMs: Long,
  val folderId: Long? = null,
  val hasEmbeddedArt: Boolean = false,
  val isFavorite: Boolean = false,
  val dateAdded: Long = System.currentTimeMillis(),
)
