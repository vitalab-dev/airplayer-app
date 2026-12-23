package dev.vitalab.airplayer.player

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import dev.vitalab.airplayer.AirPlayerApp
import dev.vitalab.airplayer.MainActivity
import dev.vitalab.airplayer.R
import dev.vitalab.airplayer.data.db.TrackEntity
import dev.vitalab.airplayer.data.prefs.RepeatModePreference
import dev.vitalab.airplayer.widget.AirPlayerWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(UnstableApi::class)
class AirPlaybackService : MediaSessionService() {

  private var mediaSession: MediaSession? = null
  private var exoPlayer: ExoPlayer? = null
  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private var sleepTimerJob: Job? = null
  private var widgetTickerJob: Job? = null

  @Volatile
  private var tracksById: Map<Long, TrackEntity> = emptyMap()

  override fun onCreate() {
    super.onCreate()
    isServiceActive = true
    createPlaybackNotificationChannel()

    val appContainer = (application as AirPlayerApp).container
    val effectsManager = appContainer.audioEffectsManager
    val prefsRepo = appContainer.preferencesRepository

    val audioAttributes =
      AudioAttributes.Builder()
        .setUsage(C.USAGE_MEDIA)
        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
        .build()

    val player =
      ExoPlayer.Builder(this)
        .setAudioAttributes(audioAttributes, true)
        .setHandleAudioBecomingNoisy(true)
        .build()

    player.addListener(
      object : Player.Listener {
        override fun onAudioSessionIdChanged(audioSessionId: Int) {
          effectsManager.bindToSession(audioSessionId)
          serviceScope.launch {
            val prefs = prefsRepo.preferencesFlow.first()
            effectsManager.applyPreferences(
              bassEnabled = prefs.bassEnabled,
              bassPlusEnabled = prefs.bassPlusEnabled,
              eqBands = prefs.eqBands,
            )
          }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
          if (isPlaying) {
            startWidgetProgressTicker(player)
          } else {
            stopWidgetProgressTicker()
            persistCurrentPosition(player)
            if (sleepTimerFlow.value.activeOption == SleepTimerOption.END_OF_TRACK &&
              player.playbackState == Player.STATE_ENDED
            ) {
              clearSleepTimerInternal(player)
            }
          }
          pushWidgetUpdate(player)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
          if (playbackState == Player.STATE_ENDED &&
            sleepTimerFlow.value.activeOption == SleepTimerOption.END_OF_TRACK
          ) {
            clearSleepTimerInternal(player)
          }
          pushWidgetUpdate(player)
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
          persistCurrentPosition(player)
          if (sleepTimerFlow.value.activeOption == SleepTimerOption.END_OF_TRACK &&
            reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO
          ) {
            player.pause()
            clearSleepTimerInternal(player)
          }
          prewarmArtworkAndEnrichNext(player)
          refreshSessionCustomLayout(player)
          pushWidgetUpdate(player)
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
          refreshSessionCustomLayout(player)
          pushWidgetUpdate(player)
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
          refreshSessionCustomLayout(player)
          pushWidgetUpdate(player)
        }

        override fun onPositionDiscontinuity(
          oldPosition: Player.PositionInfo,
          newPosition: Player.PositionInfo,
          reason: Int,
        ) {
          if (reason == Player.DISCONTINUITY_REASON_SEEK) {
            pushWidgetUpdate(player)
          }
        }
      }
    )

    serviceScope.launch {
      appContainer.database.trackDao().observeAllTracks().collect { list ->
        tracksById = list.associateBy { it.id }
        exoPlayer?.let { activePlayer ->
          refreshSessionCustomLayout(activePlayer)
          pushWidgetUpdate(activePlayer)
        }
      }
    }

    serviceScope.launch {
      val prefs = prefsRepo.preferencesFlow.first()
      player.repeatMode =
        when (prefs.repeatMode) {
          RepeatModePreference.OFF -> Player.REPEAT_MODE_OFF
          RepeatModePreference.ALL -> Player.REPEAT_MODE_ALL
          RepeatModePreference.ONE -> Player.REPEAT_MODE_ONE
        }
      player.shuffleModeEnabled = prefs.shuffleEnabled
      if (player.audioSessionId != C.AUDIO_SESSION_ID_UNSET && player.audioSessionId > 0) {
        effectsManager.bindToSession(player.audioSessionId)
        effectsManager.applyPreferences(
          bassEnabled = prefs.bassEnabled,
          bassPlusEnabled = prefs.bassPlusEnabled,
          eqBands = prefs.eqBands,
        )
      }
      refreshSessionCustomLayout(player)
      pushWidgetUpdate(player)
    }

    val sessionActivityIntent =
      PendingIntent.getActivity(
        this,
        0,
        Intent(this, MainActivity::class.java).apply {
          flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    setMediaNotificationProvider(
      DefaultMediaNotificationProvider.Builder(this)
        .setChannelId(NOTIFICATION_CHANNEL_ID)
        .setChannelName(R.string.notification_channel_name)
        .build()
        .apply { setSmallIcon(R.drawable.ic_stat_airplayer) }
    )

    val sessionCallback =
      object : MediaSession.Callback {
        override fun onConnect(
          session: MediaSession,
          controller: MediaSession.ControllerInfo,
        ): MediaSession.ConnectionResult {
          val sessionCommands =
            MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS
              .buildUpon()
              .add(SessionCommand(ACTION_SET_SLEEP_TIMER, Bundle.EMPTY))
              .add(SessionCommand(ACTION_TOGGLE_FAVORITE, Bundle.EMPTY))
              .add(SessionCommand(ACTION_TOGGLE_REPEAT, Bundle.EMPTY))
              .build()
          return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
            .setAvailableSessionCommands(sessionCommands)
            .setCustomLayout(buildCustomButtons(player))
            .build()
        }

        override fun onCustomCommand(
          session: MediaSession,
          controller: MediaSession.ControllerInfo,
          customCommand: SessionCommand,
          args: Bundle,
        ): ListenableFuture<SessionResult> {
          when (customCommand.customAction) {
            ACTION_SET_SLEEP_TIMER -> {
              val option = SleepTimerOption.fromName(args.getString(EXTRA_SLEEP_TIMER_OPTION))
              applySleepTimer(option)
              return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
            }
            ACTION_TOGGLE_FAVORITE -> {
              toggleCurrentTrackFavorite(player)
              return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
            }
            ACTION_TOGGLE_REPEAT -> {
              cycleRepeatShuffleMode(player)
              return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
            }
          }
          return super.onCustomCommand(session, controller, customCommand, args)
        }
      }

    exoPlayer = player
    mediaSession =
      MediaSession.Builder(this, player)
        .setSessionActivity(sessionActivityIntent)
        .setCallback(sessionCallback)
        .setCustomLayout(buildCustomButtons(player))
        .build()
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    val action = intent?.action
    if (action != null && action in widgetActions) {
      handleWidgetCommand(action)
    }
    return super.onStartCommand(intent, flags, startId)
  }

  override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
    return mediaSession
  }

  override fun onTaskRemoved(rootIntent: Intent?) {
    val player = exoPlayer
    if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
      stopSelf()
    }
    super.onTaskRemoved(rootIntent)
  }

  override fun onDestroy() {
    isServiceActive = false
    stopWidgetProgressTicker()
    sleepTimerJob?.cancel()
    sleepTimerJob = null
    _sleepTimerFlow.value = SleepTimerState()
    val appContainer = (application as AirPlayerApp).container
    exoPlayer?.let {
      persistCurrentPosition(it)
      AirPlayerWidgetProvider.updateAllWidgets(
        this,
        buildWidgetSnapshot(it).copy(isPlaying = false),
      )
    }
    appContainer.audioEffectsManager.release()
    mediaSession?.run {
      player.release()
      release()
    }
    mediaSession = null
    exoPlayer = null
    serviceScope.cancel()
    super.onDestroy()
  }

  private fun handleWidgetCommand(action: String) {
    val player = exoPlayer ?: return
    when (action) {
      AirPlayerWidgetProvider.ACTION_PLAY_PAUSE -> {
        if (player.mediaItemCount == 0) {
          restoreQueueAndRun(startPlayback = true, action = action)
        } else if (player.isPlaying) {
          player.pause()
        } else {
          player.play()
        }
      }
      AirPlayerWidgetProvider.ACTION_NEXT -> {
        if (player.mediaItemCount == 0) {
          restoreQueueAndRun(startPlayback = true, action = action)
        } else if (player.hasNextMediaItem()) {
          player.seekToNextMediaItem()
          player.play()
        } else if (player.mediaItemCount > 0) {
          player.seekTo(0, 0L)
          player.play()
        }
      }
      AirPlayerWidgetProvider.ACTION_PREV -> {
        if (player.mediaItemCount == 0) {
          restoreQueueAndRun(startPlayback = true, action = action)
        } else if (player.currentPosition > 3000L) {
          player.seekTo(0L)
        } else if (player.hasPreviousMediaItem()) {
          player.seekToPreviousMediaItem()
          player.play()
        } else {
          player.seekTo(0L)
        }
      }
      AirPlayerWidgetProvider.ACTION_TOGGLE_FAVORITE -> toggleCurrentTrackFavorite(player)
      AirPlayerWidgetProvider.ACTION_TOGGLE_REPEAT -> cycleRepeatShuffleMode(player)
    }
  }

  private fun restoreQueueAndRun(startPlayback: Boolean, action: String) {
    val player = exoPlayer ?: return
    val appContainer = (application as AirPlayerApp).container
    serviceScope.launch {
      val (tracks, prefs) =
        withContext(Dispatchers.IO) {
          val list = appContainer.database.trackDao().getAllTracks()
          val userPrefs = appContainer.preferencesRepository.preferencesFlow.first()
          list to userPrefs
        }
      if (tracks.isEmpty()) {
        // Ensure foreground contract is never violated on cold widget start with empty library
        val tempNotif =
          NotificationCompat.Builder(this@AirPlaybackService, NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_airplayer)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(getString(R.string.player_no_track_selected))
            .build()
        runCatching { startForeground(EMPTY_FALLBACK_NOTIF_ID, tempNotif) }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        return@launch
      }

      tracksById = tracks.associateBy { it.id }
      var targetIdx =
        prefs.lastTrackId?.let { id -> tracks.indexOfFirst { it.id == id } }?.takeIf { it >= 0 }
          ?: 0
      if (action == AirPlayerWidgetProvider.ACTION_NEXT && tracks.size > 1) {
        targetIdx = (targetIdx + 1) % tracks.size
      } else if (action == AirPlayerWidgetProvider.ACTION_PREV && tracks.size > 1) {
        targetIdx = if (targetIdx > 0) targetIdx - 1 else tracks.lastIndex
      }
      val startPos =
        if (action == AirPlayerWidgetProvider.ACTION_PLAY_PAUSE && prefs.lastTrackId != null) {
          prefs.lastPositionMs
        } else {
          0L
        }

      val targetArtwork =
        withContext(Dispatchers.IO) {
          WidgetArtworkHelper.extractArtworkBytesOrVinyl(
            this@AirPlaybackService,
            tracks[targetIdx].uri,
          )
        }
      val items =
        tracks.mapIndexed { idx, track ->
          track.toServiceMediaItem(if (idx == targetIdx) targetArtwork else null)
        }
      player.setMediaItems(items, targetIdx, startPos)
      player.prepare()
      if (startPlayback) {
        player.play()
      }
      prewarmArtworkAndEnrichNext(player)
      refreshSessionCustomLayout(player)
      pushWidgetUpdate(player)
    }
  }

  private fun toggleCurrentTrackFavorite(player: Player) {
    val currentId = player.currentMediaItem?.mediaId?.toLongOrNull() ?: return
    val track = tracksById[currentId] ?: return
    val newFav = !track.isFavorite
    val updatedMap = tracksById.toMutableMap()
    updatedMap[currentId] = track.copy(isFavorite = newFav)
    tracksById = updatedMap

    refreshSessionCustomLayout(player)
    pushWidgetUpdate(player)

    val appContainer = (application as AirPlayerApp).container
    serviceScope.launch(Dispatchers.IO) {
      appContainer.database.trackDao().setFavorite(currentId, newFav)
    }
  }

  private fun cycleRepeatShuffleMode(player: Player) {
    val nextMode = currentRepeatShuffleMode(player).next()
    when (nextMode) {
      RepeatShuffleMode.OFF -> {
        player.repeatMode = Player.REPEAT_MODE_OFF
        player.shuffleModeEnabled = false
      }
      RepeatShuffleMode.REPEAT_ALL -> {
        player.repeatMode = Player.REPEAT_MODE_ALL
        player.shuffleModeEnabled = false
      }
      RepeatShuffleMode.REPEAT_ONE -> {
        player.repeatMode = Player.REPEAT_MODE_ONE
        player.shuffleModeEnabled = false
      }
      RepeatShuffleMode.SHUFFLE -> {
        player.repeatMode = Player.REPEAT_MODE_ALL
        player.shuffleModeEnabled = true
      }
    }
    val appContainer = (application as AirPlayerApp).container
    serviceScope.launch(Dispatchers.IO) {
      appContainer.preferencesRepository.setRepeatAndShuffle(
        mode = nextMode.toRepeatModePreference(),
        shuffleEnabled = nextMode.isShuffleEnabled,
      )
    }
    refreshSessionCustomLayout(player)
    pushWidgetUpdate(player)
  }

  private fun buildCustomButtons(player: Player): List<CommandButton> {
    val currentId = player.currentMediaItem?.mediaId?.toLongOrNull()
    val isFav = currentId != null && tracksById[currentId]?.isFavorite == true
    val favIcon =
      if (isFav) CommandButton.ICON_HEART_FILLED else CommandButton.ICON_HEART_UNFILLED
    val favRes =
      if (isFav) R.drawable.ic_widget_favorite_filled else R.drawable.ic_widget_favorite_border
    val favLabel =
      getString(
        if (isFav) R.string.notification_action_favorite_remove
        else R.string.notification_action_favorite_add
      )

    val favButton =
      CommandButton.Builder(favIcon)
        .setCustomIconResId(favRes)
        .setDisplayName(favLabel)
        .setSessionCommand(SessionCommand(ACTION_TOGGLE_FAVORITE, Bundle.EMPTY))
        .build()

    val mode = currentRepeatShuffleMode(player)
    val (repeatIcon, repeatRes, repeatLabel) =
      when (mode) {
        RepeatShuffleMode.OFF ->
          Triple(
            CommandButton.ICON_REPEAT_OFF,
            R.drawable.ic_widget_repeat,
            getString(R.string.mode_repeat_off),
          )
        RepeatShuffleMode.REPEAT_ALL ->
          Triple(
            CommandButton.ICON_REPEAT_ALL,
            R.drawable.ic_widget_repeat,
            getString(R.string.mode_repeat_all),
          )
        RepeatShuffleMode.REPEAT_ONE ->
          Triple(
            CommandButton.ICON_REPEAT_ONE,
            R.drawable.ic_widget_repeat_one,
            getString(R.string.mode_repeat_one),
          )
        RepeatShuffleMode.SHUFFLE ->
          Triple(
            CommandButton.ICON_SHUFFLE_ON,
            R.drawable.ic_widget_shuffle,
            getString(R.string.mode_shuffle),
          )
      }

    val repeatButton =
      CommandButton.Builder(repeatIcon)
        .setCustomIconResId(repeatRes)
        .setDisplayName(repeatLabel)
        .setSessionCommand(SessionCommand(ACTION_TOGGLE_REPEAT, Bundle.EMPTY))
        .build()

    return listOf(favButton, repeatButton)
  }

  private fun refreshSessionCustomLayout(player: Player) {
    mediaSession?.setCustomLayout(buildCustomButtons(player))
  }

  private fun prewarmArtworkAndEnrichNext(player: Player) {
    val currentUri = player.currentMediaItem?.localConfiguration?.uri?.toString()
    val nextIdx = player.nextMediaItemIndex
    val nextItem =
      if (nextIdx != C.INDEX_UNSET && nextIdx in 0 until player.mediaItemCount) {
        player.getMediaItemAt(nextIdx)
      } else {
        null
      }
    val nextUri = nextItem?.localConfiguration?.uri?.toString()

    serviceScope.launch(Dispatchers.IO) {
      if (currentUri != null && AirPlayerWidgetProvider.getCachedArtworkBitmap(currentUri) == null) {
        val rounded = WidgetArtworkHelper.loadRoundedWidgetBitmap(this@AirPlaybackService, currentUri)
        if (rounded != null) {
          AirPlayerWidgetProvider.cacheArtworkBitmap(currentUri, rounded)
          withContext(Dispatchers.Main.immediate) {
            exoPlayer?.let { pushWidgetUpdate(it) }
          }
        }
      }
      if (nextItem != null && nextUri != null && nextItem.mediaMetadata.artworkData == null) {
        val artBytes = WidgetArtworkHelper.extractArtworkBytesOrVinyl(this@AirPlaybackService, nextUri)
        val updatedMeta =
          nextItem.mediaMetadata
            .buildUpon()
            .setArtworkData(artBytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
            .build()
        val updatedItem = nextItem.buildUpon().setMediaMetadata(updatedMeta).build()
        withContext(Dispatchers.Main.immediate) {
          val p = exoPlayer ?: return@withContext
          if (nextIdx in 0 until p.mediaItemCount &&
            p.getMediaItemAt(nextIdx).mediaId == nextItem.mediaId &&
            p.currentMediaItemIndex != nextIdx
          ) {
            p.replaceMediaItem(nextIdx, updatedItem)
          }
        }
      }
    }
  }

  private fun startWidgetProgressTicker(player: Player) {
    widgetTickerJob?.cancel()
    widgetTickerJob =
      serviceScope.launch {
        while (isActive && player.isPlaying) {
          delay(1000L)
          pushWidgetUpdate(player)
        }
      }
  }

  private fun stopWidgetProgressTicker() {
    widgetTickerJob?.cancel()
    widgetTickerJob = null
  }

  private fun pushWidgetUpdate(player: Player) {
    AirPlayerWidgetProvider.updateAllWidgets(this, buildWidgetSnapshot(player))
  }

  private fun buildWidgetSnapshot(player: Player): WidgetPlaybackSnapshot {
    val item = player.currentMediaItem
    val currentId = item?.mediaId?.toLongOrNull()
    val roomTrack = currentId?.let { tracksById[it] }
    val title =
      roomTrack?.title
        ?: item?.mediaMetadata?.title?.toString()
        ?: getString(R.string.player_no_track_selected)
    val artist =
      roomTrack?.artist
        ?: item?.mediaMetadata?.artist?.toString()
        ?: getString(R.string.player_subtitle_ready)
    val duration =
      player.duration.takeIf { it > 0L } ?: roomTrack?.durationMs ?: 0L
    return WidgetPlaybackSnapshot(
      trackId = currentId,
      trackUri = roomTrack?.uri ?: item?.localConfiguration?.uri?.toString(),
      title = title,
      artist = artist,
      isPlaying = player.isPlaying,
      isFavorite = roomTrack?.isFavorite ?: false,
      repeatShuffleMode = currentRepeatShuffleMode(player),
      positionMs = player.currentPosition.coerceAtLeast(0L),
      durationMs = duration,
    )
  }

  private fun currentRepeatShuffleMode(player: Player): RepeatShuffleMode =
    when {
      player.shuffleModeEnabled -> RepeatShuffleMode.SHUFFLE
      player.repeatMode == Player.REPEAT_MODE_ONE -> RepeatShuffleMode.REPEAT_ONE
      player.repeatMode == Player.REPEAT_MODE_ALL -> RepeatShuffleMode.REPEAT_ALL
      else -> RepeatShuffleMode.OFF
    }

  private fun TrackEntity.toServiceMediaItem(artworkBytes: ByteArray?): MediaItem {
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

  private fun applySleepTimer(option: SleepTimerOption) {
    sleepTimerJob?.cancel()
    sleepTimerJob = null
    val player = exoPlayer

    when (option) {
      SleepTimerOption.OFF -> {
        clearSleepTimerInternal(player)
      }
      SleepTimerOption.END_OF_TRACK -> {
        player?.pauseAtEndOfMediaItems = true
        _sleepTimerFlow.value =
          SleepTimerState(
            activeOption = SleepTimerOption.END_OF_TRACK,
            remainingSeconds = 0L,
          )
      }
      SleepTimerOption.MIN_15,
      SleepTimerOption.MIN_30,
      SleepTimerOption.MIN_45,
      SleepTimerOption.MIN_60 -> {
        player?.pauseAtEndOfMediaItems = false
        val totalSeconds = (option.durationMinutes ?: 15) * 60L
        _sleepTimerFlow.value =
          SleepTimerState(
            activeOption = option,
            remainingSeconds = totalSeconds,
          )
        sleepTimerJob =
          serviceScope.launch {
            var left = totalSeconds
            while (isActive && left > 0L) {
              delay(1000L)
              left -= 1L
              _sleepTimerFlow.value =
                SleepTimerState(
                  activeOption = option,
                  remainingSeconds = left,
                )
            }
            if (isActive) {
              fadeOutAndPause(player)
              _sleepTimerFlow.value = SleepTimerState()
            }
          }
      }
    }
  }

  private suspend fun fadeOutAndPause(player: ExoPlayer?) {
    if (player == null) return
    val initialVolume = player.volume
    if (player.isPlaying) {
      val steps = 8
      for (i in 1..steps) {
        val factor = 1f - (i.toFloat() / steps)
        player.volume = (initialVolume * factor).coerceIn(0f, 1f)
        delay(50L)
      }
      player.pause()
    }
    player.volume = initialVolume
  }

  private fun clearSleepTimerInternal(player: ExoPlayer?) {
    sleepTimerJob?.cancel()
    sleepTimerJob = null
    player?.pauseAtEndOfMediaItems = false
    _sleepTimerFlow.value = SleepTimerState()
  }

  private fun persistCurrentPosition(player: Player) {
    val appContainer = (application as AirPlayerApp).container
    val currentId = player.currentMediaItem?.mediaId?.toLongOrNull()
    val positionMs = player.currentPosition.coerceAtLeast(0L)
    serviceScope.launch {
      appContainer.preferencesRepository.setPlaybackPosition(currentId, positionMs)
    }
  }

  private fun createPlaybackNotificationChannel() {
    val manager = getSystemService(NotificationManager::class.java) ?: return
    val existing = manager.getNotificationChannel(NOTIFICATION_CHANNEL_ID)
    if (existing == null) {
      val channel =
        NotificationChannel(
            NOTIFICATION_CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW,
          )
          .apply {
            description = getString(R.string.notification_channel_description)
            setShowBadge(false)
          }
      manager.createNotificationChannel(channel)
    }
  }

  companion object {
    const val NOTIFICATION_CHANNEL_ID = "airplayer_playback_channel"
    const val ACTION_SET_SLEEP_TIMER = "dev.vitalab.airplayer.ACTION_SET_SLEEP_TIMER"
    const val ACTION_TOGGLE_FAVORITE = "dev.vitalab.airplayer.ACTION_SESSION_TOGGLE_FAVORITE"
    const val ACTION_TOGGLE_REPEAT = "dev.vitalab.airplayer.ACTION_SESSION_TOGGLE_REPEAT"
    const val EXTRA_SLEEP_TIMER_OPTION = "extra_sleep_timer_option"
    private const val EMPTY_FALLBACK_NOTIF_ID = 4099

    private val widgetActions =
      setOf(
        AirPlayerWidgetProvider.ACTION_PLAY_PAUSE,
        AirPlayerWidgetProvider.ACTION_NEXT,
        AirPlayerWidgetProvider.ACTION_PREV,
        AirPlayerWidgetProvider.ACTION_TOGGLE_FAVORITE,
        AirPlayerWidgetProvider.ACTION_TOGGLE_REPEAT,
      )

    @Volatile
    var isServiceActive: Boolean = false
      private set

    private val _sleepTimerFlow = MutableStateFlow(SleepTimerState())
    val sleepTimerFlow: StateFlow<SleepTimerState> = _sleepTimerFlow.asStateFlow()
  }
}
