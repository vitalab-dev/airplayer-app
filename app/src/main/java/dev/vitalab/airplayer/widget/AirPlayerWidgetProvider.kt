package dev.vitalab.airplayer.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.os.Bundle
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import dev.vitalab.airplayer.AirPlayerApp
import dev.vitalab.airplayer.MainActivity
import dev.vitalab.airplayer.R
import dev.vitalab.airplayer.player.AirPlaybackService
import dev.vitalab.airplayer.player.RepeatShuffleMode
import dev.vitalab.airplayer.player.WidgetArtworkHelper
import dev.vitalab.airplayer.player.WidgetPlaybackSnapshot
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

enum class WidgetSizeTier {
  COMPACT_4X1,
  MEDIUM_4X2,
  LARGE_4X3,
}

class AirPlayerWidgetProvider : AppWidgetProvider() {

  override fun onUpdate(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetIds: IntArray,
  ) {
    val current = latestSnapshot
    if (current != null) {
      updateWidgetIds(context, appWidgetManager, appWidgetIds, current)
    } else {
      val pendingResult = goAsync()
      widgetScope.launch {
        try {
          val snapshot = loadInitialSnapshot(context)
          latestSnapshot = snapshot
          updateWidgetIds(context, appWidgetManager, appWidgetIds, snapshot)
        } finally {
          pendingResult.finish()
        }
      }
    }
  }

  override fun onAppWidgetOptionsChanged(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetId: Int,
    newOptions: Bundle,
  ) {
    super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
    val current = latestSnapshot
    if (current != null) {
      updateSingleWidget(context, appWidgetManager, appWidgetId, newOptions, current)
    } else {
      val pendingResult = goAsync()
      widgetScope.launch {
        try {
          val snapshot = loadInitialSnapshot(context)
          latestSnapshot = snapshot
          updateSingleWidget(context, appWidgetManager, appWidgetId, newOptions, snapshot)
        } finally {
          pendingResult.finish()
        }
      }
    }
  }

  override fun onReceive(context: Context, intent: Intent) {
    super.onReceive(context, intent)
    val action = intent.action ?: return
    if (action !in widgetControlActions) return

    if (AirPlaybackService.isServiceActive) {
      val serviceIntent = Intent(context, AirPlaybackService::class.java).setAction(action)
      runCatching { context.startService(serviceIntent) }
      return
    }

    when (action) {
      ACTION_PLAY_PAUSE,
      ACTION_NEXT,
      ACTION_PREV -> {
        val serviceIntent = Intent(context, AirPlaybackService::class.java).setAction(action)
        runCatching { ContextCompat.startForegroundService(context, serviceIntent) }
      }
      ACTION_TOGGLE_FAVORITE,
      ACTION_TOGGLE_REPEAT -> {
        val pendingResult = goAsync()
        widgetScope.launch {
          try {
            handleColdControlAction(context, action)
          } finally {
            pendingResult.finish()
          }
        }
      }
    }
  }

  private suspend fun handleColdControlAction(context: Context, action: String) {
    val appContainer = (context.applicationContext as? AirPlayerApp)?.container ?: return
    val base = latestSnapshot ?: loadInitialSnapshot(context)

    if (action == ACTION_TOGGLE_FAVORITE) {
      val targetId = base.trackId ?: return
      val newFav = !base.isFavorite
      appContainer.database.trackDao().setFavorite(targetId, newFav)
      updateAllWidgets(context, base.copy(isFavorite = newFav))
    } else if (action == ACTION_TOGGLE_REPEAT) {
      val nextMode = base.repeatShuffleMode.next()
      appContainer.preferencesRepository.setRepeatAndShuffle(
        mode = nextMode.toRepeatModePreference(),
        shuffleEnabled = nextMode.isShuffleEnabled,
      )
      updateAllWidgets(context, base.copy(repeatShuffleMode = nextMode))
    }
  }

  private suspend fun loadInitialSnapshot(context: Context): WidgetPlaybackSnapshot {
    val appContainer = (context.applicationContext as? AirPlayerApp)?.container
    if (appContainer == null) {
      return WidgetPlaybackSnapshot(
        title = WidgetArtworkHelper.defaultTrackTitle(context),
        artist = WidgetArtworkHelper.defaultTrackArtist(context),
      )
    }

    val prefs = appContainer.preferencesRepository.preferencesFlow.first()
    val tracks = appContainer.database.trackDao().getAllTracks()
    val track =
      prefs.lastTrackId?.let { id -> tracks.firstOrNull { it.id == id } } ?: tracks.firstOrNull()
    val cachedArt =
      if (track != null && track.hasEmbeddedArt) {
        WidgetArtworkHelper.loadRoundedWidgetBitmap(context, track.uri, 192, 28f)
      } else {
        null
      }
    if (cachedArt != null && track != null) {
      artworkBitmapCache[track.uri] = cachedArt
    }

    return WidgetPlaybackSnapshot(
      trackId = track?.id,
      trackUri = track?.uri,
      title = track?.title ?: WidgetArtworkHelper.defaultTrackTitle(context),
      artist = track?.artist ?: WidgetArtworkHelper.defaultTrackArtist(context),
      isPlaying = false,
      isFavorite = track?.isFavorite ?: false,
      repeatShuffleMode =
        RepeatShuffleMode.fromPersisted(
          repeatMode = prefs.repeatMode,
          shuffleEnabled = prefs.shuffleEnabled,
        ),
      positionMs = if (track != null && prefs.lastTrackId == track.id) prefs.lastPositionMs else 0L,
      durationMs = track?.durationMs ?: 0L,
    )
  }

  companion object {
    const val ACTION_PLAY_PAUSE = "dev.vitalab.airplayer.ACTION_PLAY_PAUSE"
    const val ACTION_NEXT = "dev.vitalab.airplayer.ACTION_NEXT"
    const val ACTION_PREV = "dev.vitalab.airplayer.ACTION_PREV"
    const val ACTION_TOGGLE_FAVORITE = "dev.vitalab.airplayer.ACTION_TOGGLE_FAVORITE"
    const val ACTION_TOGGLE_REPEAT = "dev.vitalab.airplayer.ACTION_TOGGLE_REPEAT"

    private val widgetControlActions =
      setOf(
        ACTION_PLAY_PAUSE,
        ACTION_NEXT,
        ACTION_PREV,
        ACTION_TOGGLE_FAVORITE,
        ACTION_TOGGLE_REPEAT,
      )

    private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val artworkBitmapCache = java.util.concurrent.ConcurrentHashMap<String, Bitmap>()

    @Volatile
    private var latestSnapshot: WidgetPlaybackSnapshot? = null

    fun resolveWidgetTier(heightDp: Int): WidgetSizeTier =
      when {
        heightDp < 100 -> WidgetSizeTier.COMPACT_4X1
        heightDp < 170 -> WidgetSizeTier.MEDIUM_4X2
        else -> WidgetSizeTier.LARGE_4X3
      }

    fun cacheArtworkBitmap(trackUri: String, bitmap: Bitmap) {
      if (artworkBitmapCache.size > 6) {
        artworkBitmapCache.clear()
      }
      artworkBitmapCache[trackUri] = bitmap
    }

    fun getCachedArtworkBitmap(trackUri: String?): Bitmap? {
      if (trackUri.isNullOrBlank()) return null
      return artworkBitmapCache[trackUri]?.takeIf { !it.isRecycled }
    }

    fun updateAllWidgets(context: Context, snapshot: WidgetPlaybackSnapshot) {
      latestSnapshot = snapshot
      val appWidgetManager = AppWidgetManager.getInstance(context)
      val component = ComponentName(context, AirPlayerWidgetProvider::class.java)
      val ids = runCatching { appWidgetManager.getAppWidgetIds(component) }.getOrNull() ?: return
      if (ids.isEmpty()) return
      updateWidgetIds(context, appWidgetManager, ids, snapshot)
    }

    private fun updateWidgetIds(
      context: Context,
      appWidgetManager: AppWidgetManager,
      appWidgetIds: IntArray,
      snapshot: WidgetPlaybackSnapshot,
    ) {
      for (id in appWidgetIds) {
        val options = appWidgetManager.getAppWidgetOptions(id)
        updateSingleWidget(context, appWidgetManager, id, options, snapshot)
      }
    }

    private fun updateSingleWidget(
      context: Context,
      appWidgetManager: AppWidgetManager,
      appWidgetId: Int,
      options: Bundle,
      snapshot: WidgetPlaybackSnapshot,
    ) {
      val isLandscape =
        context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
      val rawHeight =
        options.getInt(
          if (isLandscape) AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT
          else AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,
          64,
        )
      val heightDp = if (rawHeight > 0) rawHeight else 64
      val tier = resolveWidgetTier(heightDp)

      val layoutRes =
        when (tier) {
          WidgetSizeTier.COMPACT_4X1 -> R.layout.widget_airplayer_4x1
          WidgetSizeTier.MEDIUM_4X2 -> R.layout.widget_airplayer_4x2
          WidgetSizeTier.LARGE_4X3 -> R.layout.widget_airplayer_4x3
        }

      val views = RemoteViews(context.packageName, layoutRes)
      bindCommonViews(context, views, tier, snapshot)
      appWidgetManager.updateAppWidget(appWidgetId, views)
    }

    private fun bindCommonViews(
      context: Context,
      views: RemoteViews,
      tier: WidgetSizeTier,
      snapshot: WidgetPlaybackSnapshot,
    ) {
      val title = snapshot.title.ifBlank { WidgetArtworkHelper.defaultTrackTitle(context) }
      val artist = snapshot.artist.ifBlank { WidgetArtworkHelper.defaultTrackArtist(context) }
      views.setTextViewText(R.id.widget_title, title)
      views.setTextViewText(R.id.widget_artist, artist)

      val coverBitmap = getCachedArtworkBitmap(snapshot.trackUri)
      if (coverBitmap != null) {
        views.setImageViewBitmap(R.id.widget_artwork, coverBitmap)
      } else {
        views.setImageViewResource(R.id.widget_artwork, R.drawable.widget_vinyl_placeholder)
      }

      val openAppIntent = createOpenAppPendingIntent(context)
      views.setOnClickPendingIntent(R.id.widget_artwork, openAppIntent)
      views.setOnClickPendingIntent(R.id.widget_text_container, openAppIntent)

      val textPrimary = ContextCompat.getColor(context, R.color.widget_text_primary)
      val textSecondary = ContextCompat.getColor(context, R.color.widget_text_secondary)
      val accentColor = ContextCompat.getColor(context, R.color.widget_accent)
      val pinkColor = ContextCompat.getColor(context, R.color.widget_pink)

      views.setImageViewResource(
        R.id.widget_play_pause,
        if (snapshot.isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play,
      )
      views.setInt(R.id.widget_play_pause, "setColorFilter", 0xFFFFFFFF.toInt())
      views.setInt(R.id.widget_prev, "setColorFilter", textPrimary)
      views.setInt(R.id.widget_next, "setColorFilter", textPrimary)

      views.setOnClickPendingIntent(
        R.id.widget_prev,
        createControlPendingIntent(context, ACTION_PREV, 101),
      )
      views.setOnClickPendingIntent(
        R.id.widget_play_pause,
        createControlPendingIntent(context, ACTION_PLAY_PAUSE, 102),
      )
      views.setOnClickPendingIntent(
        R.id.widget_next,
        createControlPendingIntent(context, ACTION_NEXT, 103),
      )

      val progressPermille =
        if (snapshot.durationMs > 0L) {
          ((snapshot.positionMs.toFloat() / snapshot.durationMs.toFloat()) * 1000f)
            .toInt()
            .coerceIn(0, 1000)
        } else {
          0
        }
      views.setProgressBar(R.id.widget_progress, 1000, progressPermille, false)

      if (tier == WidgetSizeTier.MEDIUM_4X2 || tier == WidgetSizeTier.LARGE_4X3) {
        views.setImageViewResource(
          R.id.widget_favorite,
          if (snapshot.isFavorite) R.drawable.ic_widget_favorite_filled
          else R.drawable.ic_widget_favorite_border,
        )
        views.setInt(
          R.id.widget_favorite,
          "setColorFilter",
          if (snapshot.isFavorite) pinkColor else textSecondary,
        )
        views.setOnClickPendingIntent(
          R.id.widget_favorite,
          createControlPendingIntent(context, ACTION_TOGGLE_FAVORITE, 104),
        )

        val repeatIcon =
          when (snapshot.repeatShuffleMode) {
            RepeatShuffleMode.REPEAT_ONE -> R.drawable.ic_widget_repeat_one
            RepeatShuffleMode.SHUFFLE -> R.drawable.ic_widget_shuffle
            else -> R.drawable.ic_widget_repeat
          }
        val repeatActive = snapshot.repeatShuffleMode != RepeatShuffleMode.OFF
        views.setImageViewResource(R.id.widget_repeat, repeatIcon)
        views.setInt(
          R.id.widget_repeat,
          "setColorFilter",
          if (repeatActive) accentColor else textSecondary,
        )
        views.setOnClickPendingIntent(
          R.id.widget_repeat,
          createControlPendingIntent(context, ACTION_TOGGLE_REPEAT, 105),
        )
      }

      if (tier == WidgetSizeTier.LARGE_4X3) {
        views.setOnClickPendingIntent(R.id.widget_header_container, openAppIntent)
        views.setTextViewText(R.id.widget_time_elapsed, formatWidgetTime(snapshot.positionMs))
        views.setTextViewText(R.id.widget_time_total, formatWidgetTime(snapshot.durationMs))
      }
    }

    private fun createOpenAppPendingIntent(context: Context): PendingIntent {
      val intent =
        Intent(context, MainActivity::class.java).apply {
          flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
      return PendingIntent.getActivity(
        context,
        100,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
    }

    private fun createControlPendingIntent(
      context: Context,
      action: String,
      requestCode: Int,
    ): PendingIntent {
      val intent =
        Intent(context, AirPlayerWidgetProvider::class.java).apply {
          this.action = action
        }
      return PendingIntent.getBroadcast(
        context,
        requestCode,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
    }

    private fun formatWidgetTime(ms: Long): String {
      val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
      val hours = totalSeconds / 3600L
      val minutes = (totalSeconds % 3600L) / 60L
      val seconds = totalSeconds % 60L
      return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
      } else {
        String.format(Locale.US, "%d:%02d", minutes, seconds)
      }
    }
  }
}
