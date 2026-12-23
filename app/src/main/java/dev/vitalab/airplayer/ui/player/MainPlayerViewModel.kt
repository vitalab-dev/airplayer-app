package dev.vitalab.airplayer.ui.player

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import dev.vitalab.airplayer.data.db.FolderNodeEntity
import dev.vitalab.airplayer.data.db.PlaylistWithCount
import dev.vitalab.airplayer.data.db.TrackEntity
import dev.vitalab.airplayer.data.prefs.UserPreferences
import dev.vitalab.airplayer.player.PlaybackUiState
import dev.vitalab.airplayer.player.PlayerController
import dev.vitalab.airplayer.player.RepeatShuffleMode
import dev.vitalab.airplayer.player.SleepTimerOption
import dev.vitalab.airplayer.player.SleepTimerState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface LibraryToastEvent {
  data class ScanCompleted(val count: Int) : LibraryToastEvent
  data class SafFolderAdded(val count: Int) : LibraryToastEvent
  data object SafFolderEmpty : LibraryToastEvent
  data object SafFolderError : LibraryToastEvent
  data object PlaylistCreated : LibraryToastEvent
  data class AddedToPlaylist(val added: Boolean) : LibraryToastEvent
  data object PlaylistEmpty : LibraryToastEvent
  data object FolderEmpty : LibraryToastEvent
  data object TrackDeleted : LibraryToastEvent
  data object TrackDeleteFailed : LibraryToastEvent
}

class MainPlayerViewModel(
  private val playerController: PlayerController,
) : ViewModel() {

  val playbackState: StateFlow<PlaybackUiState> = playerController.playbackState
  val effectsState: StateFlow<dev.vitalab.airplayer.player.AudioEffectsState> =
    playerController.effectsState
  val sleepTimerState: StateFlow<SleepTimerState> = playerController.sleepTimerState

  val tracks: StateFlow<List<TrackEntity>> =
    playerController.allTracks.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = emptyList(),
    )

  val favoriteTracks: StateFlow<List<TrackEntity>> =
    playerController.favoriteTracks.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = emptyList(),
    )

  val playlistsWithCount: StateFlow<List<PlaylistWithCount>> =
    playerController.playlistsWithCount.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = emptyList(),
    )

  val folders: StateFlow<List<FolderNodeEntity>> =
    playerController.allFolders.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = emptyList(),
    )

  val trackCount: StateFlow<Int> =
    playerController.trackCount.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = 0,
    )

  val preferences: StateFlow<UserPreferences> =
    playerController.preferences.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = UserPreferences(),
    )

  private val _toastEvents = MutableSharedFlow<LibraryToastEvent>()
  val toastEvents: SharedFlow<LibraryToastEvent> = _toastEvents.asSharedFlow()

  fun observePlaylistTracks(playlistId: Long): Flow<List<TrackEntity>> =
    playerController.observePlaylistTracks(playlistId)

  fun observeFolderTracks(folderId: Long): Flow<List<TrackEntity>> =
    playerController.observeFolderTracks(folderId)

  fun scanDeviceAudio() {
    viewModelScope.launch {
      try {
        val count = playerController.scanMediaStore()
        _toastEvents.emit(LibraryToastEvent.ScanCompleted(count))
      } catch (_: Exception) {
        _toastEvents.emit(LibraryToastEvent.ScanCompleted(0))
      }
    }
  }

  fun scanSafFolder(treeUri: Uri) {
    viewModelScope.launch {
      try {
        val count = playerController.scanSafFolder(treeUri)
        if (count > 0) {
          _toastEvents.emit(LibraryToastEvent.SafFolderAdded(count))
        } else {
          _toastEvents.emit(LibraryToastEvent.SafFolderEmpty)
        }
      } catch (_: Exception) {
        _toastEvents.emit(LibraryToastEvent.SafFolderError)
      }
    }
  }

  fun togglePlayPause() {
    playerController.togglePlayPause()
  }

  fun playOrToggleTrack(track: TrackEntity, contextQueue: List<TrackEntity>) {
    playerController.playOrToggleTrack(track, contextQueue)
  }

  fun seekTo(positionMs: Long) {
    playerController.seekTo(positionMs)
  }

  fun skipNext() {
    playerController.skipNext()
  }

  fun skipPrevious() {
    playerController.skipPrevious()
  }

  fun cycleRepeatShuffleMode(): RepeatShuffleMode {
    return playerController.cycleRepeatShuffleMode()
  }

  fun setSleepTimer(option: SleepTimerOption) {
    playerController.setSleepTimer(option)
  }

  fun setBassEnabled(enabled: Boolean) {
    playerController.setBassEnabled(enabled)
  }

  fun setBassPlusEnabled(enabled: Boolean) {
    playerController.setBassPlusEnabled(enabled)
  }

  fun setEqPresetAndBands(presetName: String, bands: List<Int>) {
    playerController.setEqPresetAndBands(presetName, bands)
  }

  fun updateEqBand(bandIndex: Int, levelMb: Int) {
    playerController.updateEqBand(bandIndex, levelMb, EqPresets.CUSTOM_PRESET_NAME)
  }

  fun playFirstAvailable() {
    val list = tracks.value
    if (list.isNotEmpty()) {
      playerController.playQueue(list, 0)
    }
  }

  fun toggleFavorite(track: TrackEntity) {
    viewModelScope.launch {
      playerController.toggleFavorite(track)
    }
  }

  fun createPlaylist(name: String, alsoAddTrackId: Long? = null) {
    viewModelScope.launch {
      val id = playerController.createPlaylist(name)
      if (id > 0L) {
        if (alsoAddTrackId != null) {
          val added = playerController.addTrackToPlaylist(id, alsoAddTrackId)
          _toastEvents.emit(LibraryToastEvent.AddedToPlaylist(added))
        } else {
          _toastEvents.emit(LibraryToastEvent.PlaylistCreated)
        }
      }
    }
  }

  fun renamePlaylist(playlistId: Long, newName: String) {
    viewModelScope.launch {
      playerController.renamePlaylist(playlistId, newName)
    }
  }

  fun deletePlaylist(playlistId: Long) {
    viewModelScope.launch {
      playerController.deletePlaylist(playlistId)
    }
  }

  fun playPlaylist(playlistId: Long) {
    viewModelScope.launch {
      val count = playerController.playPlaylist(playlistId)
      if (count == 0) {
        _toastEvents.emit(LibraryToastEvent.PlaylistEmpty)
      }
    }
  }

  fun addTrackToPlaylist(playlistId: Long, trackId: Long) {
    viewModelScope.launch {
      val added = playerController.addTrackToPlaylist(playlistId, trackId)
      _toastEvents.emit(LibraryToastEvent.AddedToPlaylist(added))
    }
  }

  fun removeTrackFromPlaylist(playlistId: Long, trackId: Long) {
    viewModelScope.launch {
      playerController.removeTrackFromPlaylist(playlistId, trackId)
    }
  }

  fun playFolder(folderId: Long, includeSubfolders: Boolean) {
    viewModelScope.launch {
      val count = playerController.playFolder(folderId, includeSubfolders)
      if (count == 0) {
        _toastEvents.emit(LibraryToastEvent.FolderEmpty)
      }
    }
  }

  fun deleteFolder(folderId: Long) {
    viewModelScope.launch {
      playerController.deleteFolderFromLibrary(folderId)
    }
  }

  fun deleteSafTrack(track: TrackEntity) {
    viewModelScope.launch {
      val deleted = playerController.deleteSafTrack(track)
      _toastEvents.emit(
        if (deleted) LibraryToastEvent.TrackDeleted else LibraryToastEvent.TrackDeleteFailed
      )
    }
  }

  fun deleteMediaStoreLegacyTrack(track: TrackEntity) {
    viewModelScope.launch {
      val deleted = playerController.deleteMediaStoreLegacyTrack(track)
      _toastEvents.emit(
        if (deleted) LibraryToastEvent.TrackDeleted else LibraryToastEvent.TrackDeleteFailed
      )
    }
  }

  fun onExternalDeleteConfirmed(track: TrackEntity) {
    viewModelScope.launch {
      playerController.removeTrackAfterExternalDelete(track)
      _toastEvents.emit(LibraryToastEvent.TrackDeleted)
    }
  }

  class Factory(
    private val playerController: PlayerController,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      return MainPlayerViewModel(playerController) as T
    }
  }
}
