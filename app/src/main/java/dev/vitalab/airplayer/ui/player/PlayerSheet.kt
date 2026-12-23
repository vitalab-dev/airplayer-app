package dev.vitalab.airplayer.ui.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.vitalab.airplayer.R
import dev.vitalab.airplayer.player.PlaybackUiState
import dev.vitalab.airplayer.player.RepeatShuffleMode
import dev.vitalab.airplayer.player.SleepTimerOption
import dev.vitalab.airplayer.player.SleepTimerState
import dev.vitalab.airplayer.ui.theme.AirTheme
import dev.vitalab.airplayer.ui.theme.neumorphicButton
import kotlinx.coroutines.launch

enum class PlayerSheetAnchor {
  EXPANDED,
  COLLAPSED,
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AirPlayerSheetHost(
  playbackState: PlaybackUiState,
  sleepTimerState: SleepTimerState,
  hasSubNavigationOpen: Boolean,
  onHandleSubNavigationBack: () -> Boolean,
  onSearchClick: () -> Unit,
  onEqualizerClick: () -> Unit,
  onSettingsClick: () -> Unit,
  onSeek: (Long) -> Unit,
  onCycleRepeatShuffle: () -> Unit,
  onPrevious: () -> Unit,
  onPlayPause: () -> Unit,
  onNext: () -> Unit,
  onOpenSleepTimer: () -> Unit,
  libraryContent:
    @Composable (
      collapseFraction: Float,
      topPaddingDp: Dp,
      headerDragModifier: Modifier,
      onToggleCollapse: () -> Unit,
    ) -> Unit,
  modifier: Modifier = Modifier,
) {
  val density = LocalDensity.current
  val scope = rememberCoroutineScope()

  val albumArt = rememberEmbeddedAlbumArt(playbackState.currentTrack?.uri)

  val statusBarTopPx = WindowInsets.statusBars.getTop(density).toFloat()
  val navBarBottomPx = WindowInsets.navigationBars.getBottom(density).toFloat()

  val draggableState = remember {
    AnchoredDraggableState(
      initialValue = PlayerSheetAnchor.EXPANDED,
      positionalThreshold = { totalDistance -> totalDistance * 0.35f },
      velocityThreshold = { with(density) { 125.dp.toPx() } },
      snapAnimationSpec = spring(stiffness = Spring.StiffnessMediumLow),
      decayAnimationSpec = exponentialDecay(),
    )
  }

  BackHandler(
    enabled = draggableState.currentValue == PlayerSheetAnchor.COLLAPSED || hasSubNavigationOpen,
  ) {
    if (!onHandleSubNavigationBack()) {
      scope.launch { draggableState.animateTo(PlayerSheetAnchor.EXPANDED) }
    }
  }

  BoxWithConstraints(
    modifier = modifier.fillMaxSize().background(AirTheme.playlistPanelBrush),
  ) {
    val totalHeightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
    val collapsedHeightPx =
      (statusBarTopPx + with(density) { 86.dp.toPx() }).coerceIn(120f, totalHeightPx * 0.45f)
    val libraryPeekHeightPx = navBarBottomPx + with(density) { 78.dp.toPx() }
    val expandedHeightPx =
      (totalHeightPx - libraryPeekHeightPx).coerceAtLeast(collapsedHeightPx + 120f)

    SideEffect {
      val anchors = DraggableAnchors {
        PlayerSheetAnchor.EXPANDED at expandedHeightPx
        PlayerSheetAnchor.COLLAPSED at collapsedHeightPx
      }
      if (draggableState.anchors != anchors) {
        draggableState.updateAnchors(anchors)
      }
    }

    val currentOffsetPx =
      if (draggableState.offset.isNaN()) expandedHeightPx
      else draggableState.offset.coerceIn(collapsedHeightPx, expandedHeightPx)

    val dragRangePx = (expandedHeightPx - collapsedHeightPx).coerceAtLeast(1f)
    val collapseFraction =
      ((expandedHeightPx - currentOffsetPx) / dragRangePx).coerceIn(0f, 1f)
    val currentSheetHeightDp = with(density) { currentOffsetPx.toDp() }

    val expandedAlpha = (1f - collapseFraction * 1.9f).coerceIn(0f, 1f)
    val miniAlpha = ((collapseFraction - 0.45f) / 0.55f).coerceIn(0f, 1f)

    // Layer 1 (Bottom / Underneath): Purple Library Panel & Peek Bar
    Box(modifier = Modifier.fillMaxSize()) {
      libraryContent(
        collapseFraction,
        (currentSheetHeightDp - 20.dp).coerceAtLeast(0.dp),
        Modifier.anchoredDraggable(draggableState, orientation = Orientation.Vertical),
        {
          scope.launch {
            val target =
              if (collapseFraction < 0.5f) PlayerSheetAnchor.COLLAPSED
              else PlayerSheetAnchor.EXPANDED
            draggableState.animateTo(target)
          }
        },
      )
    }

    // Layer 2 (Top / Foreground): Neomorphic PlayerSheet / MiniPlayer
    val sheetShape = RoundedCornerShape(bottomStart = 30.dp, bottomEnd = 30.dp)
    Box(
      modifier =
        Modifier
          .fillMaxWidth()
          .height(currentSheetHeightDp)
          .shadow(elevation = 10.dp, shape = sheetShape, clip = false)
          .clip(sheetShape)
          .background(AirTheme.backgroundBrush)
          .anchoredDraggable(draggableState, orientation = Orientation.Vertical),
    ) {
      // Full Expanded Player
      if (expandedAlpha > 0.01f) {
        FullPlayerContent(
          playbackState = playbackState,
          albumArt = albumArt,
          sleepTimerState = sleepTimerState,
          collapseFraction = collapseFraction,
          expandedAlpha = expandedAlpha,
          onSearchClick = {
            onSearchClick()
            scope.launch { draggableState.animateTo(PlayerSheetAnchor.COLLAPSED) }
          },
          onEqualizerClick = onEqualizerClick,
          onSettingsClick = onSettingsClick,
          onSeek = onSeek,
          onCycleRepeatShuffle = onCycleRepeatShuffle,
          onPrevious = onPrevious,
          onPlayPause = onPlayPause,
          onNext = onNext,
          onOpenSleepTimer = onOpenSleepTimer,
          onCollapseClick = {
            scope.launch { draggableState.animateTo(PlayerSheetAnchor.COLLAPSED) }
          },
          modifier =
            Modifier
              .fillMaxSize()
              .windowInsetsPadding(WindowInsets.statusBars),
        )
      }

      // Collapsed MiniPlayer at top
      if (miniAlpha > 0.01f) {
        MiniPlayerBar(
          playbackState = playbackState,
          albumArt = albumArt,
          alpha = miniAlpha,
          onExpandClick = {
            scope.launch { draggableState.animateTo(PlayerSheetAnchor.EXPANDED) }
          },
          onPlayPause = onPlayPause,
          onNext = onNext,
          modifier =
            Modifier
              .fillMaxWidth()
              .windowInsetsPadding(WindowInsets.statusBars)
              .align(Alignment.Center),
        )
      }
    }
  }
}

@Composable
private fun FullPlayerContent(
  playbackState: PlaybackUiState,
  albumArt: ImageBitmap?,
  sleepTimerState: SleepTimerState,
  collapseFraction: Float,
  expandedAlpha: Float,
  onSearchClick: () -> Unit,
  onEqualizerClick: () -> Unit,
  onSettingsClick: () -> Unit,
  onSeek: (Long) -> Unit,
  onCycleRepeatShuffle: () -> Unit,
  onPrevious: () -> Unit,
  onPlayPause: () -> Unit,
  onNext: () -> Unit,
  onOpenSleepTimer: () -> Unit,
  onCollapseClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = AirTheme.colors

  Box(
    modifier =
      modifier
        .graphicsLayer {
          alpha = expandedAlpha
          translationY = -collapseFraction * 36f
        },
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .widthIn(max = 600.dp)
          .align(Alignment.TopCenter)
          .padding(horizontal = 20.dp, vertical = 10.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      // Top Row: Search (left), Equalizer (center/right-left), Settings (right)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        CircleNeumorphicIconButton(
          icon = Icons.Rounded.Search,
          contentDescription = stringResource(R.string.cd_search_button),
          isPressed = false,
          testTag = "search_button",
          onClick = onSearchClick,
        )

        Row(
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          CircleNeumorphicIconButton(
            icon = ImageVector.vectorResource(R.drawable.ic_mat_tune),
            contentDescription = stringResource(R.string.cd_equalizer_button),
            isPressed = false,
            testTag = "equalizer_button",
            onClick = onEqualizerClick,
          )
          CircleNeumorphicIconButton(
            icon = Icons.Rounded.Settings,
            contentDescription = stringResource(R.string.cd_settings_button),
            isPressed = false,
            testTag = "settings_button",
            onClick = onSettingsClick,
          )
        }
      }

      // Track Title & Artist
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Text(
          text =
            playbackState.currentTrack?.title ?: stringResource(R.string.player_no_track_selected),
          style = MaterialTheme.typography.headlineSmall,
          color = colors.textPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          textAlign = TextAlign.Center,
          modifier = Modifier.basicMarquee().testTag("player_track_title"),
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text =
            playbackState.currentTrack?.artist
              ?: stringResource(R.string.player_subtitle_ready),
          style = MaterialTheme.typography.bodyMedium,
          color = colors.textSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          textAlign = TextAlign.Center,
          modifier = Modifier.testTag("player_track_artist"),
        )
      }

      // Levitating Vinyl / Cover Art Disc
      Box(
        modifier =
          Modifier
            .fillMaxWidth()
            .weight(1f, fill = true)
            .graphicsLayer {
              val s = (1f - collapseFraction * 0.14f).coerceIn(0.82f, 1f)
              scaleX = s
              scaleY = s
            },
        contentAlignment = Alignment.Center,
      ) {
        LevitatingVinylDisc(
          albumArt = albumArt,
          isPlaying = playbackState.isPlaying,
          maxDiscSize = 280.dp,
        )
      }

      // Interactive Waveform Scrubber
      WaveformScrubber(
        trackKey = playbackState.currentTrack?.id,
        positionMs = playbackState.positionMs,
        durationMs = playbackState.durationMs,
        enabled = playbackState.currentTrack != null && playbackState.durationMs > 0L,
        onSeek = onSeek,
        modifier = Modifier.fillMaxWidth(),
      )

      Spacer(modifier = Modifier.height(14.dp))

      // Playback Control Row with 3D Voluminous Neomorphic Buttons
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        // Left: Repeat / Shuffle mode toggle
        val repeatIcon =
          when (playbackState.repeatShuffleMode) {
            RepeatShuffleMode.REPEAT_ONE -> ImageVector.vectorResource(R.drawable.ic_mat_repeat_one)
            RepeatShuffleMode.SHUFFLE -> ImageVector.vectorResource(R.drawable.ic_mat_shuffle)
            else -> ImageVector.vectorResource(R.drawable.ic_mat_repeat)
          }
        val repeatActive = playbackState.repeatShuffleMode != RepeatShuffleMode.OFF
        CircleNeumorphicIconButton(
          icon = repeatIcon,
          contentDescription = stringResource(R.string.cd_repeat_mode),
          isPressed = repeatActive,
          tint = if (repeatActive) colors.accent else colors.textSecondary,
          size = 48.dp,
          iconSize = 21.dp,
          testTag = "repeat_shuffle_button",
          onClick = onCycleRepeatShuffle,
        )

        // Previous track
        CircleNeumorphicIconButton(
          icon = ImageVector.vectorResource(R.drawable.ic_mat_skip_previous),
          contentDescription = stringResource(R.string.cd_previous_track),
          isPressed = false,
          tint = colors.textPrimary,
          size = 54.dp,
          iconSize = 28.dp,
          testTag = "previous_button",
          onClick = onPrevious,
        )

        // Large Center Play/Pause (deeply recessed/inset when playing, raised when paused)
        Box(
          modifier =
            Modifier
              .minimumInteractiveComponentSize()
              .size(72.dp)
              .neumorphicButton(
                isPressed = playbackState.isPlaying,
                shape = CircleShape,
                elevation = 3.5.dp,
                blurRadius = 7.dp,
                containerColor = colors.surfaceElevated,
                pressedContainerColor = colors.surfaceRecessed,
              )
              .clickable(onClick = onPlayPause)
              .testTag("play_pause_button"),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector =
              if (playbackState.isPlaying) ImageVector.vectorResource(R.drawable.ic_mat_pause) else Icons.Rounded.PlayArrow,
            contentDescription = stringResource(R.string.cd_play_pause),
            tint = colors.accent,
            modifier = Modifier.size(34.dp),
          )
        }

        // Next track
        CircleNeumorphicIconButton(
          icon = ImageVector.vectorResource(R.drawable.ic_mat_skip_next),
          contentDescription = stringResource(R.string.cd_next_track),
          isPressed = false,
          tint = colors.textPrimary,
          size = 54.dp,
          iconSize = 28.dp,
          testTag = "next_button",
          onClick = onNext,
        )

        // Right: Sleep Timer Moon button with remaining badge
        Box(
          modifier =
            Modifier
              .minimumInteractiveComponentSize()
              .size(48.dp),
          contentAlignment = Alignment.Center,
        ) {
          Box(
            modifier =
              Modifier
                .size(48.dp)
                .neumorphicButton(
                  isPressed = sleepTimerState.isActive,
                  shape = CircleShape,
                  elevation = 2.5.dp,
                  blurRadius = 5.5.dp,
                )
                .clickable(onClick = onOpenSleepTimer)
                .testTag("sleep_timer_button"),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = ImageVector.vectorResource(R.drawable.ic_mat_bedtime),
              contentDescription = stringResource(R.string.cd_sleep_timer),
              tint = if (sleepTimerState.isActive) colors.accent else colors.textSecondary,
              modifier = Modifier.size(21.dp),
            )
          }

          if (sleepTimerState.isActive) {
            val badgeText =
              when (sleepTimerState.activeOption) {
                SleepTimerOption.END_OF_TRACK -> "1♪"
                else -> {
                  val mins = ((sleepTimerState.remainingSeconds + 59L) / 60L).coerceAtLeast(1L)
                  "${mins}м"
                }
              }
            Box(
              modifier =
                Modifier
                  .align(Alignment.TopEnd)
                  .clip(RoundedCornerShape(8.dp))
                  .background(colors.accent)
                  .padding(horizontal = 4.dp, vertical = 1.dp),
            ) {
              Text(
                text = badgeText,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                maxLines = 1,
              )
            }
          }
        }
      }

      // Drag Handle Pill to collapse PlayerSheet
      Box(
        modifier =
          Modifier
            .fillMaxWidth()
            .height(34.dp)
            .clickable(onClick = onCollapseClick)
            .testTag("player_drag_handle"),
        contentAlignment = Alignment.Center,
      ) {
        Box(
          modifier =
            Modifier
              .width(44.dp)
              .height(4.5.dp)
              .clip(RoundedCornerShape(50))
              .background(colors.textSecondary.copy(alpha = 0.35f)),
        )
      }
    }
  }
}

@Composable
private fun MiniPlayerBar(
  playbackState: PlaybackUiState,
  albumArt: ImageBitmap?,
  alpha: Float,
  onExpandClick: () -> Unit,
  onPlayPause: () -> Unit,
  onNext: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = AirTheme.colors

  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .graphicsLayer { this.alpha = alpha }
        .clickable(onClick = onExpandClick)
        .padding(horizontal = 16.dp, vertical = 10.dp)
        .testTag("mini_player_bar"),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    MiniDiscThumbnail(
      albumArt = albumArt,
      isPlaying = playbackState.isPlaying,
      modifier = Modifier.size(46.dp),
    )

    Spacer(modifier = Modifier.width(12.dp))

    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.Center,
    ) {
      Text(
        text =
          playbackState.currentTrack?.title ?: stringResource(R.string.player_no_track_selected),
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = colors.textPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text =
          playbackState.currentTrack?.artist ?: stringResource(R.string.player_subtitle_ready),
        style = MaterialTheme.typography.bodySmall,
        color = colors.textSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    Spacer(modifier = Modifier.width(8.dp))

    Row(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      CircleNeumorphicIconButton(
        icon = if (playbackState.isPlaying) ImageVector.vectorResource(R.drawable.ic_mat_pause) else Icons.Rounded.PlayArrow,
        contentDescription = stringResource(R.string.cd_play_pause),
        isPressed = playbackState.isPlaying,
        tint = colors.accent,
        size = 44.dp,
        iconSize = 22.dp,
        testTag = "mini_play_pause_button",
        onClick = onPlayPause,
      )
      CircleNeumorphicIconButton(
        icon = ImageVector.vectorResource(R.drawable.ic_mat_skip_next),
        contentDescription = stringResource(R.string.cd_next_track),
        isPressed = false,
        tint = colors.textPrimary,
        size = 44.dp,
        iconSize = 22.dp,
        testTag = "mini_next_button",
        onClick = onNext,
      )
    }
  }
}

@Composable
private fun CircleNeumorphicIconButton(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  contentDescription: String,
  isPressed: Boolean,
  testTag: String,
  onClick: () -> Unit,
  tint: Color = AirTheme.colors.textPrimary,
  size: androidx.compose.ui.unit.Dp = 48.dp,
  iconSize: androidx.compose.ui.unit.Dp = 22.dp,
) {
  Box(
    modifier =
      Modifier
        .minimumInteractiveComponentSize()
        .size(size)
        .neumorphicButton(
          isPressed = isPressed,
          shape = CircleShape,
          elevation = 2.5.dp,
          blurRadius = 5.5.dp,
        )
        .clickable(onClick = onClick)
        .testTag(testTag),
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = contentDescription,
      tint = tint,
      modifier = Modifier.size(iconSize),
    )
  }
}
