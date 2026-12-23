package dev.vitalab.airplayer.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import dev.vitalab.airplayer.data.db.AirDatabase
import dev.vitalab.airplayer.data.db.FolderNodeEntity
import dev.vitalab.airplayer.data.db.PlaylistEntity
import dev.vitalab.airplayer.data.db.PlaylistTrackCrossRef
import dev.vitalab.airplayer.data.db.PlaylistWithCount
import dev.vitalab.airplayer.data.db.TrackEntity
import dev.vitalab.airplayer.data.prefs.RepeatModePreference
import dev.vitalab.airplayer.data.prefs.UserPreferences
import dev.vitalab.airplayer.data.prefs.UserPreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PlaybackUiState(
  val isServiceConnected: Boolean = false,
  val isPlaying: Boolean = false,
  val currentTrack: TrackEntity? = null,
  val queue: List<TrackEntity> = emptyList(),
  val positionMs: Long = 0L,
  val durationMs: Long = 0L,
  val repeatMode: Boolean = false,
  val shuffleMode: Boolean = false,
  val repeatShuffleMode: RepeatShuffleMode = RepeatShuffleMode.OFF,
  val isScanning: Boolean = false,
  val isScanningFolders: Boolean = false,
)

class PlayerController(
  private val context: Context,
  private val database: AirDatabase,
  private val preferencesRepository: UserPreferencesRepository,
  val audioEffectsManager: AudioEffectsManager,
) {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  private var controllerFuture: ListenableFuture<MediaController>? = null
  private var mediaController: MediaController? = null
  private var positionTickerJob: Job? = null

  private val _playbackState = MutableStateFlow(PlaybackUiState())
  val playbackState: StateFlow<PlaybackUiState> = _playbackState.asStateFlow()

  val effectsState: StateFlow<AudioEffectsState> = audioEffectsManager.state
  val sleepTimerState: StateFlow<SleepTimerState> = AirPlaybackService.sleepTimerFlow

  val allTracks: Flow<List<TrackEntity>> = database.trackDao().observeAllTracks()
  val trackCount: Flow<Int> = database.trackDao().observeTrackCount()
  val favoriteTracks: Flow<List<TrackEntity>> = database.trackDao().observeFavoriteTracks()
  val allFolders: Flow<List<FolderNodeEntity>> = database.folderDao().observeAllFolders()
  val allPlaylists: Flow<List<PlaylistEntity>> = database.playlistDao().observeAllPlaylists()
  val playlistsWithCount: Flow<List<PlaylistWithCount>> =
    database.playlistDao().observePlaylistsWithCount()
  val preferences: Flow<UserPreferences> = preferencesRepository.preferencesFlow

  private val playerListener =
    object : Player.Listener {
      override fun onIsPlayingChanged(isPlaying: Boolean) {
        syncFromController()
        if (isPlaying) startPositionTicker() else stopPositionTicker()
      }

      override fun onPlaybackStateChanged(playbackState: Int) {
        syncFromController()
      }

      override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        syncFromController()
      }

      override fun onRepeatModeChanged(repeatMode: Int) {
        syncModesFromController()
      }

      override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
        syncModesFromController()
      }
    }

  init {
    scope.launch {
      database.trackDao().observeAllTracks().collect { all ->
        val byId = all.associateBy { it.id }
        val state = _playbackState.value
        val activeId =
          mediaController?.currentMediaItem?.mediaId?.toLongOrNull() ?: state.currentTrack?.id
        val updatedQueue = state.queue.map { byId[it.id] ?: it }
        val updatedCurrent = activeId?.let { byId[it] } ?: state.currentTrack
        _playbackState.value = state.copy(queue = updatedQueue, currentTrack = updatedCurrent)
      }
    }
  }

  fun connect() {
    scope.launch {
      val prefs = preferencesRepository.preferencesFlow.first()
      audioEffectsManager.applyPreferences(
        bassEnabled = prefs.bassEnabled,
        bassPlusEnabled = prefs.bassPlusEnabled,
        eqBands = prefs.eqBands,
      )
      val savedMode =
        RepeatShuffleMode.fromPersisted(
          repeatMode = prefs.repeatMode,
          shuffleEnabled = prefs.shuffleEnabled,
        )
      _playbackState.value =
        _playbackState.value.copy(
          repeatMode = prefs.repeatMode != RepeatModePreference.OFF,
          shuffleMode = prefs.shuffleEnabled,
          repeatShuffleMode = savedMode,
        )
    }
    if (controllerFuture != null) return
    val token = SessionToken(context, ComponentName(context, AirPlaybackService::class.java))
    val future = MediaController.Builder(context, token).buildAsync()
    controllerFuture = future
    future.addListener(
      {
        runCatching { future.get() }
          .onSuccess { controller ->
            mediaController = controller
            controller.addListener(playerListener)
            _playbackState.value = _playbackState.value.copy(isServiceConnected = true)
            if (controller.mediaItemCount > 0 && _playbackState.value.queue.isEmpty()) {
              hydrateQueueFromController(controller)
            }
            syncFromController()
            if (controller.isPlaying) {
              startPositionTicker()
            } else {
              restoreLastTrackIfEmpty(controller)
            }
          }
      },
      ContextCompat.getMainExecutor(context),
    )
  }

  fun disconnect() {
    stopPositionTicker()
    mediaController?.removeListener(playerListener)
    controllerFuture?.let { MediaController.releaseFuture(it) }
    controllerFuture = null
    mediaController = null
    _playbackState.value = _playbackState.value.copy(isServiceConnected = false)
  }

  fun observePlaylistTracks(playlistId: Long): Flow<List<TrackEntity>> =
    database.playlistDao().observePlaylistTracks(playlistId)

  fun observeFolderTracks(folderId: Long): Flow<List<TrackEntity>> =
    database.trackDao().observeTracksByFolder(folderId)

  fun playQueue(tracks: List<TrackEntity>, startIndex: Int = 0) {
    if (tracks.isEmpty()) return
    val controller = mediaController ?: return
    val safeIndex = startIndex.coerceIn(0, tracks.lastIndex)
    _playbackState.value =
      _playbackState.value.copy(
        queue = tracks,
        currentTrack = tracks[safeIndex],
      )
    scope.launch {
      val startArtwork =
        kotlinx.coroutines.withContext(Dispatchers.IO) {
          WidgetArtworkHelper.extractArtworkBytesOrVinyl(context, tracks[safeIndex].uri)
        }
      val mediaItems =
        tracks.mapIndexed { idx, track ->
          track.toMediaItem(if (idx == safeIndex) startArtwork else null)
        }
      controller.setMediaItems(mediaItems, safeIndex, 0L)
      controller.prepare()
      controller.play()
    }
  }

  fun playOrToggleTrack(track: TrackEntity, contextQueue: List<TrackEntity>) {
    val active = _playbackState.value.currentTrack
    if (active?.id == track.id && (mediaController?.mediaItemCount ?: 0) > 0) {
      togglePlayPause()
    } else {
      val queue = contextQueue.ifEmpty { listOf(track) }
      val index = queue.indexOfFirst { it.id == track.id }.takeIf { it >= 0 } ?: 0
      playQueue(queue, index)
    }
  }

  suspend fun playFolder(folderId: Long, includeSubfolders: Boolean): Int {
    val targetIds =
      if (includeSubfolders) {
        collectSubtreeFolderIds(folderId)
      } else {
        listOf(folderId)
      }
    val folderTracks = database.trackDao().getTracksInFolders(targetIds)
    if (folderTracks.isNotEmpty()) {
      playQueue(folderTracks, 0)
    }
    return folderTracks.size
  }

  fun togglePlayPause() {
    val controller = mediaController ?: return
    if (controller.isPlaying) {
      controller.pause()
    } else {
      if (controller.mediaItemCount > 0) {
        controller.play()
      } else {
        scope.launch {
          val tracks = database.trackDao().getAllTracks()
          if (tracks.isNotEmpty()) {
            playQueue(tracks, 0)
          }
        }
      }
    }
  }

  fun seekTo(positionMs: Long) {
    val controller = mediaController ?: return
    val safePos = positionMs.coerceAtLeast(0L)
    controller.seekTo(safePos)
    _playbackState.value = _playbackState.value.copy(positionMs = safePos)
  }

  fun skipNext() {
    val controller = mediaController ?: return
    if (controller.hasNextMediaItem()) {
      controller.seekToNextMediaItem()
    }
  }

  fun skipPrevious() {
    val controller = mediaController ?: return
    if (controller.currentPosition > 3000L) {
      controller.seekTo(0L)
      _playbackState.value = _playbackState.value.copy(positionMs = 0L)
    } else if (controller.hasPreviousMediaItem()) {
      controller.seekToPreviousMediaItem()
    } else {
      controller.seekTo(0L)
      _playbackState.value = _playbackState.value.copy(positionMs = 0L)
    }
  }

  fun cycleRepeatShuffleMode(): RepeatShuffleMode {
    val nextMode = _playbackState.value.repeatShuffleMode.next()
    val controller = mediaController
    when (nextMode) {
      RepeatShuffleMode.OFF -> {
        controller?.repeatMode = Player.REPEAT_MODE_OFF
        controller?.shuffleModeEnabled = false
      }
      RepeatShuffleMode.REPEAT_ALL -> {
        controller?.repeatMode = Player.REPEAT_MODE_ALL
        controller?.shuffleModeEnabled = false
      }
      RepeatShuffleMode.REPEAT_ONE -> {
        controller?.repeatMode = Player.REPEAT_MODE_ONE
        controller?.shuffleModeEnabled = false
      }
      RepeatShuffleMode.SHUFFLE -> {
        controller?.repeatMode = Player.REPEAT_MODE_ALL
        controller?.shuffleModeEnabled = true
      }
    }
    val repeatModePref = nextMode.toRepeatModePreference()
    val shuffleEnabled = nextMode.isShuffleEnabled
    _playbackState.value =
      _playbackState.value.copy(
        repeatMode = repeatModePref != RepeatModePreference.OFF,
        shuffleMode = shuffleEnabled,
        repeatShuffleMode = nextMode,
      )
    scope.launch {
      preferencesRepository.setRepeatAndShuffle(
        mode = repeatModePref,
        shuffleEnabled = shuffleEnabled,
      )
    }
    return nextMode
  }

  fun setSleepTimer(option: SleepTimerOption) {
    val controller = mediaController ?: return
    val args =
      Bundle().apply {
        putString(AirPlaybackService.EXTRA_SLEEP_TIMER_OPTION, option.name)
      }
    controller.sendCustomCommand(
      SessionCommand(AirPlaybackService.ACTION_SET_SLEEP_TIMER, Bundle.EMPTY),
      args,
    )
  }

  fun setBassEnabled(enabled: Boolean) {
    audioEffectsManager.setBassEnabled(enabled)
    scope.launch { preferencesRepository.setBassEnabled(enabled) }
  }

  fun setBassPlusEnabled(enabled: Boolean) {
    audioEffectsManager.setBassPlusEnabled(enabled)
    scope.launch { preferencesRepository.setBassPlusEnabled(enabled) }
  }

  fun setEqPresetAndBands(presetName: String, bands: List<Int>) {
    audioEffectsManager.setEqualizerBands(bands)
    scope.launch { preferencesRepository.setEqPresetAndBands(presetName, bands) }
  }

  fun updateEqBand(bandIndex: Int, levelMb: Int, customPresetName: String) {
    if (bandIndex !in 0..4) return
    val updated = audioEffectsManager.state.value.bandLevelsMb.toMutableList()
    while (updated.size < 5) updated.add(0)
    updated[bandIndex] =
      levelMb.coerceIn(AudioEffectsManager.MIN_LOGICAL_MB, AudioEffectsManager.MAX_LOGICAL_MB)
    audioEffectsManager.setEqualizerBands(updated)
    scope.launch { preferencesRepository.setEqPresetAndBands(customPresetName, updated) }
  }

  suspend fun toggleFavorite(track: TrackEntity) {
    val newFav = !track.isFavorite
    database.trackDao().setFavorite(track.id, newFav)
    val state = _playbackState.value
    val updatedQueue =
      state.queue.map { if (it.id == track.id) it.copy(isFavorite = newFav) else it }
    val updatedCurrent =
      if (state.currentTrack?.id == track.id) {
        state.currentTrack.copy(isFavorite = newFav)
      } else {
        state.currentTrack
      }
    _playbackState.value = state.copy(queue = updatedQueue, currentTrack = updatedCurrent)
  }

  suspend fun createPlaylist(name: String): Long {
    val trimmed = name.trim()
    if (trimmed.isEmpty()) return -1L
    return database.playlistDao().insertPlaylist(PlaylistEntity(name = trimmed))
  }

  suspend fun renamePlaylist(playlistId: Long, newName: String) {
    val trimmed = newName.trim()
    if (trimmed.isNotEmpty()) {
      database.playlistDao().renamePlaylist(playlistId, trimmed)
    }
  }

  suspend fun deletePlaylist(playlistId: Long) {
    database.playlistDao().deletePlaylistById(playlistId)
  }

  suspend fun playPlaylist(playlistId: Long): Int {
    val list = database.playlistDao().getPlaylistTracksOnce(playlistId)
    if (list.isNotEmpty()) {
      playQueue(list, 0)
    }
    return list.size
  }

  suspend fun addTrackToPlaylist(playlistId: Long, trackId: Long): Boolean {
    val dao = database.playlistDao()
    if (dao.isTrackInPlaylist(playlistId, trackId)) {
      return false
    }
    val nextPos = dao.getMaxPosition(playlistId) + 1
    dao.insertCrossRef(
      PlaylistTrackCrossRef(
        playlistId = playlistId,
        trackId = trackId,
        position = nextPos,
      )
    )
    return true
  }

  suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: Long) {
    database.playlistDao().removeTrackFromPlaylist(playlistId, trackId)
  }

  suspend fun deleteFolderFromLibrary(folderId: Long) {
    val ids = collectSubtreeFolderIds(folderId)
    val tracksToRemove = database.trackDao().getTracksInFolders(ids).map { it.id }.toSet()
    database.trackDao().deleteTracksByFolderIds(ids)
    database.folderDao().deleteFoldersByIds(ids)
    if (tracksToRemove.isNotEmpty()) {
      removeTrackIdsFromQueue(tracksToRemove)
    }
  }

  suspend fun deleteSafTrack(track: TrackEntity): Boolean {
    val deleted = MediaLibraryScanner.deleteSafDocument(context, track.uri)
    if (deleted) {
      removeTrackAfterExternalDelete(track)
    }
    return deleted
  }

  suspend fun deleteMediaStoreLegacyTrack(track: TrackEntity): Boolean {
    val deleted = MediaLibraryScanner.deleteMediaStoreLegacy(context, track.uri)
    if (deleted) {
      removeTrackAfterExternalDelete(track)
    }
    return deleted
  }

  suspend fun removeTrackAfterExternalDelete(track: TrackEntity) {
    database.trackDao().deleteTrackById(track.id)
    removeTrackIdsFromQueue(setOf(track.id))
  }

  suspend fun scanMediaStore(): Int {
    _playbackState.value = _playbackState.value.copy(isScanning = true)
    return try {
      MediaLibraryScanner.scanMediaStore(context, database.trackDao())
    } finally {
      _playbackState.value = _playbackState.value.copy(isScanning = false)
    }
  }

  suspend fun scanSafFolder(treeUri: Uri): Int {
    _playbackState.value = _playbackState.value.copy(isScanningFolders = true)
    return try {
      MediaLibraryScanner.scanSafFolder(
        context = context,
        treeUri = treeUri,
        folderDao = database.folderDao(),
        trackDao = database.trackDao(),
      )
    } finally {
      _playbackState.value = _playbackState.value.copy(isScanningFolders = false)
    }
  }

  private suspend fun collectSubtreeFolderIds(rootFolderId: Long): List<Long> {
    val all = database.folderDao().getAllFoldersOnce()
    val childrenByParent = all.groupBy { it.parentId }
    val result = mutableListOf<Long>()
    val stack = ArrayDeque<Long>()
    stack.add(rootFolderId)
    while (stack.isNotEmpty()) {
      val current = stack.removeFirst()
      result.add(current)
      childrenByParent[current]?.forEach { child -> stack.add(child.id) }
    }
    return result
  }

  private fun removeTrackIdsFromQueue(removedIds: Set<Long>) {
    val state = _playbackState.value
    val controller = mediaController
    if (controller != null) {
      for (i in (controller.mediaItemCount - 1) downTo 0) {
        val itemId = controller.getMediaItemAt(i).mediaId.toLongOrNull()
        if (itemId != null && itemId in removedIds) {
          controller.removeMediaItem(i)
        }
      }
    }
    val remainingQueue = state.queue.filterNot { it.id in removedIds }
    val newCurrent =
      if (state.currentTrack?.id in removedIds) {
        val currentId = controller?.currentMediaItem?.mediaId?.toLongOrNull()
        remainingQueue.firstOrNull { it.id == currentId } ?: remainingQueue.firstOrNull()
      } else {
        state.currentTrack
      }
    _playbackState.value =
      state.copy(
        queue = remainingQueue,
        currentTrack = newCurrent,
        isPlaying = controller?.isPlaying ?: false,
      )
  }

  private fun restoreLastTrackIfEmpty(controller: MediaController) {
    if (controller.mediaItemCount > 0) return
    scope.launch {
      val prefs = preferencesRepository.preferencesFlow.first()
      val tracks = database.trackDao().getAllTracks()
      if (tracks.isEmpty()) return@launch
      val targetIndex =
        prefs.lastTrackId?.let { id -> tracks.indexOfFirst { it.id == id } }?.takeIf { it >= 0 }
          ?: 0
      val startPosition = if (prefs.lastTrackId != null) prefs.lastPositionMs else 0L
      val startArtwork =
        kotlinx.coroutines.withContext(Dispatchers.IO) {
          WidgetArtworkHelper.extractArtworkBytesOrVinyl(context, tracks[targetIndex].uri)
        }
      val items =
        tracks.mapIndexed { idx, track ->
          track.toMediaItem(if (idx == targetIndex) startArtwork else null)
        }
      controller.setMediaItems(items, targetIndex, startPosition)
      controller.prepare()
      _playbackState.value =
        _playbackState.value.copy(
          queue = tracks,
          currentTrack = tracks[targetIndex],
          positionMs = startPosition,
          durationMs = tracks[targetIndex].durationMs,
        )
    }
  }

  private fun hydrateQueueFromController(controller: MediaController) {
    scope.launch {
      val allById = database.trackDao().getAllTracks().associateBy { it.id }
      val activeQueue =
        (0 until controller.mediaItemCount).mapNotNull { i ->
          controller.getMediaItemAt(i).mediaId.toLongOrNull()?.let { id -> allById[id] }
        }
      if (activeQueue.isNotEmpty()) {
        val currentId = controller.currentMediaItem?.mediaId?.toLongOrNull()
        val current = activeQueue.firstOrNull { it.id == currentId } ?: activeQueue.firstOrNull()
        _playbackState.value =
          _playbackState.value.copy(
            queue = activeQueue,
            currentTrack = current,
          )
      }
    }
  }

  private fun syncModesFromController() {
    val controller = mediaController ?: return
    val mode =
      when {
        controller.shuffleModeEnabled -> RepeatShuffleMode.SHUFFLE
        controller.repeatMode == Player.REPEAT_MODE_ONE -> RepeatShuffleMode.REPEAT_ONE
        controller.repeatMode == Player.REPEAT_MODE_ALL -> RepeatShuffleMode.REPEAT_ALL
        else -> RepeatShuffleMode.OFF
      }
    _playbackState.value =
      _playbackState.value.copy(
        repeatMode = controller.repeatMode != Player.REPEAT_MODE_OFF,
        shuffleMode = controller.shuffleModeEnabled,
        repeatShuffleMode = mode,
      )
  }

  private fun syncFromController() {
    val controller = mediaController ?: return
    val currentMediaId = controller.currentMediaItem?.mediaId?.toLongOrNull()
    val queue = _playbackState.value.queue
    val matchedTrack = queue.firstOrNull { it.id == currentMediaId }
    val duration =
      controller.duration.takeIf { it > 0L }
        ?: matchedTrack?.durationMs
        ?: 0L

    val mode =
      when {
        controller.shuffleModeEnabled -> RepeatShuffleMode.SHUFFLE
        controller.repeatMode == Player.REPEAT_MODE_ONE -> RepeatShuffleMode.REPEAT_ONE
        controller.repeatMode == Player.REPEAT_MODE_ALL -> RepeatShuffleMode.REPEAT_ALL
        else -> RepeatShuffleMode.OFF
      }

    _playbackState.value =
      _playbackState.value.copy(
        isPlaying = controller.isPlaying,
        currentTrack = matchedTrack ?: _playbackState.value.currentTrack,
        positionMs = controller.currentPosition.coerceAtLeast(0L),
        durationMs = duration,
        repeatMode = controller.repeatMode != Player.REPEAT_MODE_OFF,
        shuffleMode = controller.shuffleModeEnabled,
        repeatShuffleMode = mode,
      )
  }

  private fun startPositionTicker() {
    positionTickerJob?.cancel()
    positionTickerJob =
      scope.launch {
        while (isActive) {
          val controller = mediaController ?: break
          _playbackState.value =
            _playbackState.value.copy(
              positionMs = controller.currentPosition.coerceAtLeast(0L),
              durationMs =
                controller.duration.takeIf { it > 0L } ?: _playbackState.value.durationMs,
            )
          delay(180L)
        }
      }
  }

  private fun stopPositionTicker() {
    positionTickerJob?.cancel()
    positionTickerJob = null
  }

  private fun TrackEntity.toMediaItem(artworkBytes: ByteArray? = null): MediaItem {
    val resolvedArt =
      artworkBytes ?: if (!hasEmbeddedArt) WidgetArtworkHelper.getVinylPlaceholderPngBytes() else null
    val metaBuilder =
      MediaMetadata.Builder()
        .setTitle(title)
        .setArtist(artist)
    if (resolvedArt != null) {
      metaBuilder.setArtworkData(resolvedArt, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
    }
    return MediaItem.Builder()
      .setMediaId(id.toString())
      .setUri(uri)
      .setMediaMetadata(metaBuilder.build())
      .build()
  }
}
