package dev.vitalab.airplayer.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
  tableName = "folders",
  indices = [
    Index(value = ["treeUri"], unique = true),
    Index(value = ["parentId"]),
  ],
)
data class FolderNodeEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val treeUri: String,
  val name: String,
  val parentId: Long? = null,
)
