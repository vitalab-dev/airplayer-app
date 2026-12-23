package dev.vitalab.airplayer.ui.player

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.vitalab.airplayer.R
import dev.vitalab.airplayer.data.db.FolderNodeEntity
import dev.vitalab.airplayer.data.db.PlaylistWithCount
import dev.vitalab.airplayer.data.db.TrackEntity
import dev.vitalab.airplayer.player.RepeatShuffleMode
import dev.vitalab.airplayer.player.SleepTimerOption
import dev.vitalab.airplayer.ui.library.AddToPlaylistDialog
import dev.vitalab.airplayer.ui.library.ConfirmDeleteDialog
import dev.vitalab.airplayer.ui.library.LibraryPanel
import dev.vitalab.airplayer.ui.library.LibraryTab
import dev.vitalab.airplayer.ui.library.PlaylistNameDialog
import kotlinx.coroutines.flow.flowOf

@Composable
fun MainPlayerScreen(
  viewModel: MainPlayerViewModel,
  onOpenSettings: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current

  val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
  val effectsState by viewModel.effectsState.collectAsStateWithLifecycle()
  val allTracks by viewModel.tracks.collectAsStateWithLifecycle()
  val favoriteTracks by viewModel.favoriteTracks.collectAsStateWithLifecycle()
  val playlists by viewModel.playlistsWithCount.collectAsStateWithLifecycle()
  val folders by viewModel.folders.collectAsStateWithLifecycle()
  val prefs by viewModel.preferences.collectAsStateWithLifecycle()
  val sleepTimerState by viewModel.sleepTimerState.collectAsStateWithLifecycle()

  var showSleepTimerDialog by rememberSaveable { mutableStateOf(false) }
  var showEqualizerSheet by rememberSaveable { mutableStateOf(false) }

  // Library navigation, search, and tree state
  var activeTab by rememberSaveable { mutableStateOf(LibraryTab.ALL) }
  var searchVisible by rememberSaveable { mutableStateOf(false) }
  var searchQuery by rememberSaveable { mutableStateOf("") }
  var selectedPlaylistId by rememberSaveable { mutableStateOf<Long?>(null) }
  var selectedFolderId by rememberSaveable { mutableStateOf<Long?>(null) }
  var expandedFolderIds by remember { mutableStateOf(emptySet<Long>()) }

  // Dialog & action states
  var trackForPlaylistDialog by remember { mutableStateOf<TrackEntity?>(null) }
  var showCreatePlaylistDialog by rememberSaveable { mutableStateOf(false) }
  var pendingTrackIdForNewPlaylist by rememberSaveable { mutableStateOf<Long?>(null) }
  var playlistToRename by remember { mutableStateOf<PlaylistWithCount?>(null) }
  var trackPendingDelete by remember { mutableStateOf<TrackEntity?>(null) }
  var playlistPendingDelete by remember { mutableStateOf<PlaylistWithCount?>(null) }
  var folderPendingDelete by remember { mutableStateOf<FolderNodeEntity?>(null) }
  var pendingMediaDeleteTrack by remember { mutableStateOf<TrackEntity?>(null) }

  val audioPermission =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      Manifest.permission.READ_MEDIA_AUDIO
    } else {
      Manifest.permission.READ_EXTERNAL_STORAGE
    }

  var hasAudioPermission by remember {
    mutableStateOf(
      ContextCompat.checkSelfPermission(context, audioPermission) ==
        PackageManager.PERMISSION_GRANTED
    )
  }

  var hasAutoScanned by rememberSaveable { mutableStateOf(false) }

  LaunchedEffect(hasAudioPermission) {
    if (hasAudioPermission && !hasAutoScanned && allTracks.isEmpty() && !playbackState.isScanning) {
      hasAutoScanned = true
      viewModel.scanDeviceAudio()
    }
  }

  DisposableEffect(lifecycleOwner, audioPermission) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        hasAudioPermission =
          ContextCompat.checkSelfPermission(context, audioPermission) ==
            PackageManager.PERMISSION_GRANTED
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val notificationLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { _ -> }

  val ensureNotificationPermission = {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val notifGranted =
        ContextCompat.checkSelfPermission(
          context,
          Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
      if (!notifGranted) {
        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
      }
    }
  }

  val audioPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      hasAudioPermission = granted
      if (granted) {
        viewModel.scanDeviceAudio()
      } else {
        Toast.makeText(
            context,
            context.getString(R.string.player_permission_denied),
            Toast.LENGTH_LONG,
          )
          .show()
      }
    }

  val triggerAudioScan = {
    val granted =
      ContextCompat.checkSelfPermission(context, audioPermission) ==
        PackageManager.PERMISSION_GRANTED
    hasAudioPermission = granted
    if (granted) {
      viewModel.scanDeviceAudio()
    } else {
      audioPermissionLauncher.launch(audioPermission)
    }
  }

  val safFolderLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { treeUri ->
      if (treeUri != null) {
        dev.vitalab.airplayer.player.MediaLibraryScanner.takeSafPersistablePermission(
          context,
          treeUri,
        )
        viewModel.scanSafFolder(treeUri)
      }
    }

  val mediaDeleteLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
      val target = pendingMediaDeleteTrack
      pendingMediaDeleteTrack = null
      if (result.resultCode == Activity.RESULT_OK && target != null) {
        viewModel.onExternalDeleteConfirmed(target)
      }
    }

  val requestTrackDeletion: (TrackEntity) -> Unit = { track ->
    if (!track.uri.startsWith("content://media/")) {
      viewModel.deleteSafTrack(track)
    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      try {
        val pendingIntent =
          MediaStore.createDeleteRequest(
            context.contentResolver,
            listOf(Uri.parse(track.uri)),
          )
        pendingMediaDeleteTrack = track
        mediaDeleteLauncher.launch(
          IntentSenderRequest.Builder(pendingIntent.intentSender).build()
        )
      } catch (_: Exception) {
        viewModel.deleteMediaStoreLegacyTrack(track)
      }
    } else {
      viewModel.deleteMediaStoreLegacyTrack(track)
    }
  }

  LaunchedEffect(Unit) {
    viewModel.toastEvents.collect { event ->
      val text =
        when (event) {
          is LibraryToastEvent.ScanCompleted ->
            context.getString(R.string.player_scan_completed, event.count)
          is LibraryToastEvent.SafFolderAdded ->
            context.getString(R.string.toast_saf_folder_added_ok)
          LibraryToastEvent.SafFolderEmpty ->
            context.getString(R.string.toast_saf_folder_empty)
          LibraryToastEvent.SafFolderError ->
            context.getString(R.string.toast_saf_folder_error)
          LibraryToastEvent.PlaylistCreated ->
            context.getString(R.string.toast_playlist_created)
          is LibraryToastEvent.AddedToPlaylist ->
            context.getString(
              if (event.added) R.string.toast_added_to_playlist
              else R.string.toast_already_in_playlist
            )
          LibraryToastEvent.PlaylistEmpty ->
            context.getString(R.string.toast_playlist_empty)
          LibraryToastEvent.FolderEmpty ->
            context.getString(R.string.toast_folder_empty)
          LibraryToastEvent.TrackDeleted ->
            context.getString(R.string.toast_track_deleted)
          LibraryToastEvent.TrackDeleteFailed ->
            context.getString(R.string.toast_track_delete_failed)
        }
      Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
    }
  }

  val selectedPlaylist =
    remember(playlists, selectedPlaylistId) {
      playlists.firstOrNull { it.id == selectedPlaylistId }
    }
  val selectedPlaylistTracks by
    remember(selectedPlaylistId) {
        val id = selectedPlaylistId
        if (id != null) viewModel.observePlaylistTracks(id) else flowOf(emptyList())
      }
      .collectAsStateWithLifecycle(initialValue = emptyList())

  val selectedFolder =
    remember(folders, selectedFolderId) {
      folders.firstOrNull { it.id == selectedFolderId }
    }
  val selectedFolderTracks by
    remember(selectedFolderId) {
        val id = selectedFolderId
        if (id != null) viewModel.observeFolderTracks(id) else flowOf(emptyList())
      }
      .collectAsStateWithLifecycle(initialValue = emptyList())

  val progressFraction =
    if (playbackState.durationMs > 0L) {
      (playbackState.positionMs.toFloat() / playbackState.durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
      0f
    }

  val hasSubNavigationOpen =
    selectedPlaylist != null || selectedFolder != null || searchVisible

  AirPlayerSheetHost(
    playbackState = playbackState,
    sleepTimerState = sleepTimerState,
    hasSubNavigationOpen = hasSubNavigationOpen,
    onHandleSubNavigationBack = {
      when {
        activeTab == LibraryTab.PLAYLISTS && selectedPlaylist != null -> {
          selectedPlaylistId = null
          true
        }
        activeTab == LibraryTab.FOLDERS && selectedFolder != null -> {
          selectedFolderId = null
          true
        }
        searchVisible -> {
          searchQuery = ""
          searchVisible = false
          true
        }
        else -> false
      }
    },
    onSearchClick = { searchVisible = true },
    onEqualizerClick = { showEqualizerSheet = true },
    onSettingsClick = onOpenSettings,
    onSeek = viewModel::seekTo,
    onCycleRepeatShuffle = {
      val mode = viewModel.cycleRepeatShuffleMode()
      val msgRes =
        when (mode) {
          RepeatShuffleMode.OFF -> R.string.mode_repeat_off
          RepeatShuffleMode.REPEAT_ALL -> R.string.mode_repeat_all
          RepeatShuffleMode.REPEAT_ONE -> R.string.mode_repeat_one
          RepeatShuffleMode.SHUFFLE -> R.string.mode_shuffle
        }
      Toast.makeText(context, context.getString(msgRes), Toast.LENGTH_SHORT).show()
    },
    onPrevious = viewModel::skipPrevious,
    onPlayPause = {
      ensureNotificationPermission()
      if (playbackState.currentTrack == null) {
        if (allTracks.isNotEmpty()) {
          viewModel.playFirstAvailable()
        } else {
          triggerAudioScan()
        }
      } else {
        viewModel.togglePlayPause()
      }
    },
    onNext = viewModel::skipNext,
    onOpenSleepTimer = { showSleepTimerDialog = true },
    libraryContent = { collapseFraction, topPaddingDp, headerDragModifier, onToggleCollapse ->
      LibraryPanel(
        collapseFraction = collapseFraction,
        topPaddingDp = topPaddingDp,
        activeTab = activeTab,
        searchVisible = searchVisible,
        searchQuery = searchQuery,
        hasAudioPermission = hasAudioPermission,
        isScanning = playbackState.isScanning,
        isScanningFolders = playbackState.isScanningFolders,
        allTracks = allTracks,
        favoriteTracks = favoriteTracks,
        playlists = playlists,
        selectedPlaylist = selectedPlaylist,
        selectedPlaylistTracks = selectedPlaylistTracks,
        folders = folders,
        selectedFolder = selectedFolder,
        selectedFolderTracks = selectedFolderTracks,
        expandedFolderIds = expandedFolderIds,
        currentTrackId = playbackState.currentTrack?.id,
        isPlaying = playbackState.isPlaying,
        progressFraction = progressFraction,
        onToggleCollapse = onToggleCollapse,
        onSelectTab = { tab ->
          activeTab = tab
          if (tab != LibraryTab.PLAYLISTS) selectedPlaylistId = null
          if (tab != LibraryTab.FOLDERS) selectedFolderId = null
        },
        onSearchQueryChange = { searchQuery = it },
        onToggleSearchVisible = { visible -> searchVisible = visible },
        onRequestAudioPermissionAndScan = triggerAudioScan,
        onPlayOrToggleTrack = { track, queue ->
          ensureNotificationPermission()
          viewModel.playOrToggleTrack(track, queue)
        },
        onToggleFavorite = viewModel::toggleFavorite,
        onAddToPlaylist = { track -> trackForPlaylistDialog = track },
        onDeleteTrack = { track -> trackPendingDelete = track },
        onCreatePlaylistClick = {
          pendingTrackIdForNewPlaylist = null
          showCreatePlaylistDialog = true
        },
        onOpenPlaylist = { playlist -> selectedPlaylistId = playlist.id },
        onBackFromPlaylist = { selectedPlaylistId = null },
        onPlayPlaylist = { playlistId ->
          ensureNotificationPermission()
          viewModel.playPlaylist(playlistId)
        },
        onRenamePlaylist = { playlist -> playlistToRename = playlist },
        onDeletePlaylist = { playlist -> playlistPendingDelete = playlist },
        onRemoveFromPlaylist = { playlistId, track ->
          viewModel.removeTrackFromPlaylist(playlistId, track.id)
        },
        onAddFolderClick = { safFolderLauncher.launch(null) },
        onToggleFolderExpand = { folderId ->
          expandedFolderIds =
            if (folderId in expandedFolderIds) expandedFolderIds - folderId
            else expandedFolderIds + folderId
        },
        onOpenFolder = { folder -> selectedFolderId = folder.id },
        onBackFromFolder = { selectedFolderId = null },
        onPlayFolder = { folderId, includeSubfolders ->
          ensureNotificationPermission()
          viewModel.playFolder(folderId, includeSubfolders)
        },
        onDeleteFolder = { folder -> folderPendingDelete = folder },
        modifier = Modifier.fillMaxSize(),
        headerDragModifier = headerDragModifier,
      )
    },
    modifier = modifier,
  )

  if (showEqualizerSheet) {
    EqualizerSheet(
      bassEnabled = effectsState.bassEnabled,
      bassPlusEnabled = effectsState.bassPlusEnabled,
      activePreset = prefs.eqPreset,
      bandLevelsMb = effectsState.bandLevelsMb,
      freqLabels = effectsState.centerFreqLabels,
      onToggleBass = { viewModel.setBassEnabled(!effectsState.bassEnabled) },
      onToggleBassPlus = { viewModel.setBassPlusEnabled(!effectsState.bassPlusEnabled) },
      onSelectPreset = { preset ->
        viewModel.setEqPresetAndBands(preset.presetName, preset.bandsMb)
      },
      onBandLevelChange = { bandIndex, newLevelMb ->
        viewModel.updateEqBand(bandIndex, newLevelMb)
      },
      onDismiss = { showEqualizerSheet = false },
    )
  }

  if (showSleepTimerDialog) {
    SleepTimerDialog(
      sleepTimerState = sleepTimerState,
      onSelectOption = { option ->
        viewModel.setSleepTimer(option)
        val msg =
          when (option) {
            SleepTimerOption.OFF -> context.getString(R.string.sleep_timer_toast_off)
            SleepTimerOption.END_OF_TRACK ->
              context.getString(R.string.sleep_timer_toast_end_of_track)
            else ->
              context.getString(
                R.string.sleep_timer_toast_minutes,
                option.durationMinutes ?: 15,
              )
          }
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
      },
      onDismiss = { showSleepTimerDialog = false },
    )
  }

  trackForPlaylistDialog?.let { track ->
    AddToPlaylistDialog(
      trackTitle = track.title,
      playlists = playlists,
      onSelectPlaylist = { playlistId ->
        viewModel.addTrackToPlaylist(playlistId, track.id)
        trackForPlaylistDialog = null
      },
      onCreateNewPlaylistClick = {
        pendingTrackIdForNewPlaylist = track.id
        trackForPlaylistDialog = null
        showCreatePlaylistDialog = true
      },
      onDismiss = { trackForPlaylistDialog = null },
    )
  }

  if (showCreatePlaylistDialog) {
    PlaylistNameDialog(
      title = stringResource(R.string.playlist_create_title),
      initialName = "",
      confirmLabel = stringResource(R.string.action_create),
      onConfirm = { name ->
        viewModel.createPlaylist(name, alsoAddTrackId = pendingTrackIdForNewPlaylist)
        pendingTrackIdForNewPlaylist = null
        showCreatePlaylistDialog = false
      },
      onDismiss = {
        pendingTrackIdForNewPlaylist = null
        showCreatePlaylistDialog = false
      },
    )
  }

  playlistToRename?.let { playlist ->
    PlaylistNameDialog(
      title = stringResource(R.string.playlist_rename_title),
      initialName = playlist.name,
      confirmLabel = stringResource(R.string.action_save),
      onConfirm = { newName ->
        viewModel.renamePlaylist(playlist.id, newName)
        playlistToRename = null
      },
      onDismiss = { playlistToRename = null },
    )
  }

  trackPendingDelete?.let { track ->
    ConfirmDeleteDialog(
      title = stringResource(R.string.dialog_delete_track_title),
      message = stringResource(R.string.dialog_delete_track_message, track.title),
      onConfirm = {
        trackPendingDelete = null
        requestTrackDeletion(track)
      },
      onDismiss = { trackPendingDelete = null },
    )
  }

  playlistPendingDelete?.let { playlist ->
    ConfirmDeleteDialog(
      title = stringResource(R.string.dialog_delete_playlist_title),
      message = stringResource(R.string.dialog_delete_playlist_message, playlist.name),
      onConfirm = {
        if (selectedPlaylistId == playlist.id) {
          selectedPlaylistId = null
        }
        viewModel.deletePlaylist(playlist.id)
        playlistPendingDelete = null
      },
      onDismiss = { playlistPendingDelete = null },
    )
  }

  folderPendingDelete?.let { folder ->
    ConfirmDeleteDialog(
      title = stringResource(R.string.dialog_delete_folder_title),
      message = stringResource(R.string.dialog_delete_folder_message, folder.name),
      onConfirm = {
        if (selectedFolderId == folder.id) {
          selectedFolderId = null
        }
        viewModel.deleteFolder(folder.id)
        folderPendingDelete = null
      },
      onDismiss = { folderPendingDelete = null },
    )
  }
}
