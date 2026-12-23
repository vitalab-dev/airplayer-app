package dev.vitalab.airplayer.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

data class PlaylistWithCount(
  val id: Long,
  val name: String,
  val createdAt: Long,
  val trackCount: Int,
)

@Dao
interface TrackDao {
  @Query("SELECT * FROM tracks ORDER BY dateAdded DESC, title ASC")
  fun observeAllTracks(): Flow<List<TrackEntity>>

  @Query("SELECT * FROM tracks ORDER BY dateAdded DESC, title ASC")
  suspend fun getAllTracks(): List<TrackEntity>

  @Query("SELECT * FROM tracks WHERE isFavorite = 1 ORDER BY title ASC")
  fun observeFavoriteTracks(): Flow<List<TrackEntity>>

  @Query("SELECT * FROM tracks WHERE folderId = :folderId ORDER BY title ASC")
  fun observeTracksByFolder(folderId: Long): Flow<List<TrackEntity>>

  @Query("SELECT * FROM tracks WHERE folderId IN (:folderIds) ORDER BY title ASC")
  suspend fun getTracksInFolders(folderIds: List<Long>): List<TrackEntity>

  @Query("SELECT * FROM tracks WHERE id = :id LIMIT 1")
  suspend fun getTrackById(id: Long): TrackEntity?

  @Query("SELECT * FROM tracks WHERE uri = :uri LIMIT 1")
  suspend fun getTrackByUri(uri: String): TrackEntity?

  @Query("SELECT COUNT(*) FROM tracks")
  fun observeTrackCount(): Flow<Int>

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertTrack(track: TrackEntity): Long

  @Update
  suspend fun updateTrack(track: TrackEntity)

  @Query("UPDATE tracks SET isFavorite = :isFavorite WHERE id = :trackId")
  suspend fun setFavorite(trackId: Long, isFavorite: Boolean)

  @Query("DELETE FROM tracks WHERE id = :trackId")
  suspend fun deleteTrackById(trackId: Long)

  @Query("DELETE FROM tracks WHERE folderId IN (:folderIds)")
  suspend fun deleteTracksByFolderIds(folderIds: List<Long>)

  @Transaction
  suspend fun upsertPreservingUserFlags(incoming: List<TrackEntity>): Int {
    var insertedOrUpdated = 0
    for (item in incoming) {
      val existing = getTrackByUri(item.uri)
      if (existing == null) {
        val rowId = insertTrack(item)
        if (rowId > 0L) insertedOrUpdated++
      } else {
        val updated =
          existing.copy(
            title = item.title,
            artist = item.artist,
            durationMs = item.durationMs,
            folderId = item.folderId ?: existing.folderId,
            hasEmbeddedArt = item.hasEmbeddedArt,
          )
        if (updated != existing) {
          updateTrack(updated)
        }
        insertedOrUpdated++
      }
    }
    return insertedOrUpdated
  }
}

@Dao
interface FolderDao {
  @Query("SELECT * FROM folders ORDER BY name ASC")
  fun observeAllFolders(): Flow<List<FolderNodeEntity>>

  @Query("SELECT * FROM folders ORDER BY name ASC")
  suspend fun getAllFoldersOnce(): List<FolderNodeEntity>

  @Query("SELECT * FROM folders WHERE parentId IS NULL ORDER BY name ASC")
  fun observeRootFolders(): Flow<List<FolderNodeEntity>>

  @Query("SELECT * FROM folders WHERE parentId = :parentId ORDER BY name ASC")
  fun observeChildFolders(parentId: Long): Flow<List<FolderNodeEntity>>

  @Query("SELECT * FROM folders WHERE treeUri = :treeUri LIMIT 1")
  suspend fun getFolderByTreeUri(treeUri: String): FolderNodeEntity?

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertFolder(folder: FolderNodeEntity): Long

  @Update
  suspend fun updateFolder(folder: FolderNodeEntity)

  @Query("DELETE FROM folders WHERE id = :folderId")
  suspend fun deleteFolderById(folderId: Long)

  @Query("DELETE FROM folders WHERE id IN (:folderIds)")
  suspend fun deleteFoldersByIds(folderIds: List<Long>)

  @Transaction
  suspend fun upsertFolder(folder: FolderNodeEntity): FolderNodeEntity {
    val existing = getFolderByTreeUri(folder.treeUri)
    if (existing != null) {
      val updated = existing.copy(name = folder.name, parentId = folder.parentId ?: existing.parentId)
      if (updated != existing) {
        updateFolder(updated)
      }
      return updated
    }
    val id = insertFolder(folder)
    return if (id > 0L) folder.copy(id = id) else getFolderByTreeUri(folder.treeUri) ?: folder
  }
}

@Dao
interface PlaylistDao {
  @Query("SELECT * FROM playlists ORDER BY createdAt DESC")
  fun observeAllPlaylists(): Flow<List<PlaylistEntity>>

  @Query("SELECT * FROM playlists ORDER BY createdAt DESC")
  suspend fun getAllPlaylistsOnce(): List<PlaylistEntity>

  @Query("SELECT * FROM playlist_track_cross_ref ORDER BY playlistId ASC, position ASC")
  suspend fun getAllCrossRefsOnce(): List<PlaylistTrackCrossRef>

  @Query(
    """
    SELECT p.id, p.name, p.createdAt, COUNT(ref.trackId) AS trackCount
    FROM playlists p
    LEFT JOIN playlist_track_cross_ref ref ON p.id = ref.playlistId
    GROUP BY p.id
    ORDER BY p.createdAt DESC
    """
  )
  fun observePlaylistsWithCount(): Flow<List<PlaylistWithCount>>

  @Query(
    """
    SELECT t.* FROM tracks t
    INNER JOIN playlist_track_cross_ref ref ON t.id = ref.trackId
    WHERE ref.playlistId = :playlistId
    ORDER BY ref.position ASC
    """
  )
  fun observePlaylistTracks(playlistId: Long): Flow<List<TrackEntity>>

  @Query(
    """
    SELECT t.* FROM tracks t
    INNER JOIN playlist_track_cross_ref ref ON t.id = ref.trackId
    WHERE ref.playlistId = :playlistId
    ORDER BY ref.position ASC
    """
  )
  suspend fun getPlaylistTracksOnce(playlistId: Long): List<TrackEntity>

  @Query("SELECT COALESCE(MAX(position), -1) FROM playlist_track_cross_ref WHERE playlistId = :playlistId")
  suspend fun getMaxPosition(playlistId: Long): Int

  @Query("SELECT EXISTS(SELECT 1 FROM playlist_track_cross_ref WHERE playlistId = :playlistId AND trackId = :trackId)")
  suspend fun isTrackInPlaylist(playlistId: Long, trackId: Long): Boolean

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertPlaylist(playlist: PlaylistEntity): Long

  @Update
  suspend fun updatePlaylist(playlist: PlaylistEntity)

  @Query("UPDATE playlists SET name = :name WHERE id = :playlistId")
  suspend fun renamePlaylist(playlistId: Long, name: String)

  @Query("DELETE FROM playlists WHERE id = :playlistId")
  suspend fun deletePlaylistById(playlistId: Long)

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertCrossRef(crossRef: PlaylistTrackCrossRef)

  @Query("DELETE FROM playlist_track_cross_ref WHERE playlistId = :playlistId AND trackId = :trackId")
  suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: Long)
}
