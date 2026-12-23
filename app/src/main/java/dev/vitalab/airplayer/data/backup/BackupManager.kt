package dev.vitalab.airplayer.data.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import dev.vitalab.airplayer.data.db.AirDatabase
import dev.vitalab.airplayer.data.db.FolderNodeEntity
import dev.vitalab.airplayer.data.db.PlaylistEntity
import dev.vitalab.airplayer.data.db.PlaylistTrackCrossRef
import dev.vitalab.airplayer.data.prefs.RepeatModePreference
import dev.vitalab.airplayer.data.prefs.UserPreferences
import dev.vitalab.airplayer.data.prefs.UserPreferencesRepository
import dev.vitalab.airplayer.player.AudioEffectsManager
import dev.vitalab.airplayer.ui.theme.ThemeMode
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class AirBackupPayload(
  val version: Int = 1,
  val exportedAt: Long = System.currentTimeMillis(),
  val preferences: BackupPreferencesDto,
  val favoriteTrackUris: List<String> = emptyList(),
  val playlists: List<BackupPlaylistDto> = emptyList(),
  val folders: List<BackupFolderDto> = emptyList(),
)

@Serializable
data class BackupPreferencesDto(
  val themeMode: String = ThemeMode.SYSTEM.storageKey,
  val repeatMode: Boolean = false,
  val repeatModeState: String? = null,
  val shuffleEnabled: Boolean = false,
  val bassEnabled: Boolean = false,
  val bassPlusEnabled: Boolean = false,
  val eqPreset: String = UserPreferences.DEFAULT_EQ_PRESET,
  val eqBands: List<Int> = UserPreferences.DEFAULT_EQ_BANDS,
)

@Serializable
data class BackupPlaylistDto(
  val name: String,
  val createdAt: Long = System.currentTimeMillis(),
  val tracks: List<BackupPlaylistTrackRefDto> = emptyList(),
)

@Serializable
data class BackupPlaylistTrackRefDto(
  val uri: String,
  val title: String = "",
  val artist: String = "",
  val durationMs: Long = 0L,
  val position: Int = 0,
)

@Serializable
data class BackupFolderDto(
  val treeUri: String,
  val name: String,
  val parentTreeUri: String? = null,
)

class BackupManager(
  private val context: Context,
  private val database: AirDatabase,
  private val preferencesRepository: UserPreferencesRepository,
  private val audioEffectsManager: AudioEffectsManager,
) {
  private val json = Json {
    prettyPrint = true
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

  suspend fun exportToUri(uri: Uri): Result<Unit> = runCatching {
    val payload = buildBackupPayload()
    val encoded = json.encodeToString(payload)
    withContext(Dispatchers.IO) {
      val stream =
        context.contentResolver.openOutputStream(uri, "wt")
          ?: context.contentResolver.openOutputStream(uri)
          ?: throw IOException("Unable to open output stream for backup")
      stream.bufferedWriter(Charsets.UTF_8).use { writer ->
        writer.write(encoded)
        writer.flush()
      }
    }
  }

  suspend fun importFromUri(uri: Uri): Result<Unit> = runCatching {
    val rawText =
      withContext(Dispatchers.IO) {
        val stream =
          context.contentResolver.openInputStream(uri)
            ?: throw IOException("Unable to open input stream for backup")
        stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
      }
    if (rawText.isBlank()) {
      throw IllegalArgumentException("Empty backup file")
    }
    val payload = json.decodeFromString<AirBackupPayload>(rawText)
    applyBackupPayload(payload)
  }

  internal suspend fun buildBackupPayload(): AirBackupPayload {
    val prefs = preferencesRepository.preferencesFlow.first()
    val tracks = database.trackDao().getAllTracks()
    val trackById = tracks.associateBy { it.id }

    val favoriteUris = tracks.filter { it.isFavorite }.map { it.uri }

    val playlists = database.playlistDao().getAllPlaylistsOnce()
    val crossRefsByPlaylist = database.playlistDao().getAllCrossRefsOnce().groupBy { it.playlistId }
    val playlistDtos =
      playlists.map { playlist ->
        val refs =
          crossRefsByPlaylist[playlist.id]
            .orEmpty()
            .sortedBy { it.position }
            .mapNotNull { ref ->
              val track = trackById[ref.trackId] ?: return@mapNotNull null
              BackupPlaylistTrackRefDto(
                uri = track.uri,
                title = track.title,
                artist = track.artist,
                durationMs = track.durationMs,
                position = ref.position,
              )
            }
        BackupPlaylistDto(
          name = playlist.name,
          createdAt = playlist.createdAt,
          tracks = refs,
        )
      }

    val folders = database.folderDao().getAllFoldersOnce()
    val folderById = folders.associateBy { it.id }
    val folderDtos =
      folders.map { folder ->
        BackupFolderDto(
          treeUri = folder.treeUri,
          name = folder.name,
          parentTreeUri = folder.parentId?.let { folderById[it]?.treeUri },
        )
      }

    return AirBackupPayload(
      version = 1,
      exportedAt = System.currentTimeMillis(),
      preferences =
        BackupPreferencesDto(
          themeMode = prefs.themeMode.storageKey,
          repeatMode = prefs.repeatMode != RepeatModePreference.OFF,
          repeatModeState = prefs.repeatMode.storageKey,
          shuffleEnabled = prefs.shuffleEnabled,
          bassEnabled = prefs.bassEnabled,
          bassPlusEnabled = prefs.bassPlusEnabled,
          eqPreset = prefs.eqPreset,
          eqBands = prefs.eqBands,
        ),
      favoriteTrackUris = favoriteUris,
      playlists = playlistDtos,
      folders = folderDtos,
    )
  }

  internal suspend fun applyBackupPayload(payload: AirBackupPayload) {
    require(payload.version >= 1) { "Unsupported backup version: ${payload.version}" }

    val normalizedBands =
      List(5) { idx ->
        payload.preferences.eqBands
          .getOrElse(idx) { 0 }
          .coerceIn(AudioEffectsManager.MIN_LOGICAL_MB, AudioEffectsManager.MAX_LOGICAL_MB)
      }
    val restoredTheme = ThemeMode.fromKey(payload.preferences.themeMode)

    val restoredRepeatMode =
      if (payload.preferences.repeatModeState != null) {
        RepeatModePreference.fromKey(payload.preferences.repeatModeState)
      } else if (payload.preferences.repeatMode) {
        RepeatModePreference.ALL
      } else {
        RepeatModePreference.OFF
      }

    preferencesRepository.restoreFromBackup(
      themeMode = restoredTheme,
      repeatMode = restoredRepeatMode,
      shuffleEnabled = payload.preferences.shuffleEnabled,
      bassEnabled = payload.preferences.bassEnabled,
      bassPlusEnabled = payload.preferences.bassPlusEnabled,
      eqPreset = payload.preferences.eqPreset,
      eqBands = normalizedBands,
    )
    audioEffectsManager.applyPreferences(
      bassEnabled = payload.preferences.bassEnabled,
      bassPlusEnabled = payload.preferences.bassPlusEnabled,
      eqBands = normalizedBands,
    )

    database.withTransaction {
      val trackDao = database.trackDao()
      val folderDao = database.folderDao()
      val playlistDao = database.playlistDao()

      val allTracks = trackDao.getAllTracks()
      val trackByUri = allTracks.associateBy { it.uri }
      val trackBySignature =
        allTracks.associateBy {
          Triple(it.title.lowercase(), it.artist.lowercase(), it.durationMs)
        }

      // Restore favorite flags on matching tracks without duplicating rows
      val favoriteSet = payload.favoriteTrackUris.toSet()
      if (favoriteSet.isNotEmpty()) {
        for (track in allTracks) {
          if (track.uri in favoriteSet && !track.isFavorite) {
            trackDao.setFavorite(track.id, true)
          }
        }
      }

      // Restore SAF folder nodes (parents before children) without duplicates
      val pendingFolders = payload.folders.toMutableList()
      val restoredFoldersByTreeUri = folderDao.getAllFoldersOnce().associateBy { it.treeUri }.toMutableMap()
      var progressMade = true
      while (pendingFolders.isNotEmpty() && progressMade) {
        progressMade = false
        val iterator = pendingFolders.iterator()
        while (iterator.hasNext()) {
          val dto = iterator.next()
          if (dto.treeUri.isBlank()) {
            iterator.remove()
            continue
          }
          val parentUri = dto.parentTreeUri
          if (parentUri == null || restoredFoldersByTreeUri.containsKey(parentUri)) {
            val parentId = parentUri?.let { restoredFoldersByTreeUri[it]?.id }
            val saved =
              folderDao.upsertFolder(
                FolderNodeEntity(
                  treeUri = dto.treeUri,
                  name = dto.name.ifBlank { "Папка" },
                  parentId = parentId,
                )
              )
            restoredFoldersByTreeUri[saved.treeUri] = saved
            iterator.remove()
            progressMade = true
          }
        }
      }
      // Any remaining orphan nodes whose parent wasn't present in the backup
      for (dto in pendingFolders) {
        if (dto.treeUri.isNotBlank()) {
          val saved =
            folderDao.upsertFolder(
              FolderNodeEntity(
                treeUri = dto.treeUri,
                name = dto.name.ifBlank { "Папка" },
                parentId = null,
              )
            )
          restoredFoldersByTreeUri[saved.treeUri] = saved
        }
      }

      // Restore playlists and cross-refs matching existing tracks cleanly
      val existingPlaylistsByName =
        playlistDao.getAllPlaylistsOnce().associateBy { it.name.trim().lowercase() }.toMutableMap()
      for (plDto in payload.playlists) {
        val cleanName = plDto.name.trim()
        if (cleanName.isEmpty()) continue
        val key = cleanName.lowercase()
        val playlistId =
          existingPlaylistsByName[key]?.id
            ?: playlistDao
              .insertPlaylist(PlaylistEntity(name = cleanName, createdAt = plDto.createdAt))
              .also { newId ->
                existingPlaylistsByName[key] =
                  PlaylistEntity(id = newId, name = cleanName, createdAt = plDto.createdAt)
              }

        var nextPos = playlistDao.getMaxPosition(playlistId) + 1
        for (trackRef in plDto.tracks.sortedBy { it.position }) {
          val matched =
            trackByUri[trackRef.uri]
              ?: trackBySignature[
                Triple(
                  trackRef.title.lowercase(),
                  trackRef.artist.lowercase(),
                  trackRef.durationMs,
                )
              ]
          if (matched != null && !playlistDao.isTrackInPlaylist(playlistId, matched.id)) {
            playlistDao.insertCrossRef(
              PlaylistTrackCrossRef(
                playlistId = playlistId,
                trackId = matched.id,
                position = nextPos++,
              )
            )
          }
        }
      }
    }
  }
}
