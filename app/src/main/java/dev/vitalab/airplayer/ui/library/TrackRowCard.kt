package dev.vitalab.airplayer.ui.library

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.vitalab.airplayer.R
import dev.vitalab.airplayer.data.db.TrackEntity
import dev.vitalab.airplayer.ui.player.formatTimeMs
import dev.vitalab.airplayer.ui.theme.AirTheme
import dev.vitalab.airplayer.ui.theme.neumorphicButton

@Composable
fun TrackRowCard(
  track: TrackEntity,
  isCurrentTrack: Boolean,
  isPlaying: Boolean,
  progressFraction: Float,
  onPlayPauseClick: () -> Unit,
  onFavoriteClick: () -> Unit,
  onAddToPlaylistClick: () -> Unit,
  onDeleteClick: () -> Unit,
  modifier: Modifier = Modifier,
  onRemoveFromPlaylistClick: (() -> Unit)? = null,
) {
  val colors = AirTheme.colors
  val libColors = rememberLibraryPanelColors()
  var menuExpanded by remember { mutableStateOf(false) }

  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .neumorphicButton(
          isPressed = isCurrentTrack,
          shape = RoundedCornerShape(20.dp),
          elevation = 3.dp,
          blurRadius = 6.dp,
          containerColor = libColors.raisedSolid,
          pressedContainerColor = libColors.recessedSolid,
          accentGradient = if (!isCurrentTrack) libColors.raisedBrush else null,
          lightShadowColor = libColors.lightShadow,
          darkShadowColor = libColors.darkShadow,
          borderColor = if (isCurrentTrack) libColors.borderRecessed else libColors.borderRaised,
          borderWidth = 1.dp,
        )
        .clickable(onClick = onPlayPauseClick)
        .padding(horizontal = 10.dp, vertical = 8.dp)
        .testTag("track_card_${track.id}"),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    // Left circular Play/Pause icon button with live outer progress ring when active
    Box(
      modifier =
        Modifier
          .minimumInteractiveComponentSize()
          .size(46.dp)
          .clip(CircleShape)
          .clickable(onClick = onPlayPauseClick)
          .testTag("track_play_button_${track.id}"),
      contentAlignment = Alignment.Center,
    ) {
      if (isCurrentTrack) {
        val clampedProgress = progressFraction.coerceIn(0f, 1f)
        val trackRingBg = libColors.borderRaised
        val ringActiveColor = Color.White
        Canvas(modifier = Modifier.fillMaxSize().padding(2.dp)) {
          val strokePx = 2.6.dp.toPx()
          val inset = strokePx * 0.5f
          val arcSize = Size(size.width - strokePx, size.height - strokePx)
          val topLeft = Offset(inset, inset)
          drawArc(
            color = trackRingBg,
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokePx),
          )
          if (clampedProgress > 0.005f) {
            drawArc(
              color = ringActiveColor,
              startAngle = -90f,
              sweepAngle = 360f * clampedProgress,
              useCenter = false,
              topLeft = topLeft,
              size = arcSize,
              style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
          }
        }
      }

      Box(
        modifier =
          Modifier
            .size(36.dp)
            .neumorphicButton(
              isPressed = isCurrentTrack,
              shape = CircleShape,
              elevation = 2.dp,
              blurRadius = 4.dp,
              containerColor = libColors.raisedSolid,
              pressedContainerColor = libColors.recessedSolid,
              accentGradient = if (!isCurrentTrack) libColors.raisedBrush else null,
              lightShadowColor = libColors.lightShadow,
              darkShadowColor = libColors.darkShadow,
              borderColor = if (isCurrentTrack) libColors.borderRecessed else libColors.borderRaised,
            ),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector =
            if (isCurrentTrack && isPlaying) ImageVector.vectorResource(R.drawable.ic_mat_pause) else Icons.Rounded.PlayArrow,
          contentDescription = stringResource(R.string.cd_play_pause),
          tint = libColors.textPrimary,
          modifier = Modifier.size(20.dp),
        )
      }
    }

    Spacer(modifier = Modifier.width(10.dp))

    // Track title, artist, and duration
    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.Center,
    ) {
      Text(
        text = track.title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = if (isCurrentTrack) FontWeight.Bold else FontWeight.SemiBold,
        color = libColors.textPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Text(
          text = track.artist,
          style = MaterialTheme.typography.bodySmall,
          color = libColors.textSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f, fill = false),
        )
        Text(
          text = "• ${formatTimeMs(track.durationMs)}",
          style = MaterialTheme.typography.labelSmall,
          color = libColors.textSecondary,
          maxLines = 1,
        )
      }
    }

    Spacer(modifier = Modifier.width(4.dp))

    // Favorite heart toggle button (active/recessed when isFavorite == true)
    Box(
      modifier =
        Modifier
          .minimumInteractiveComponentSize()
          .size(40.dp)
          .neumorphicButton(
            isPressed = track.isFavorite,
            shape = CircleShape,
            elevation = 2.dp,
            blurRadius = 4.dp,
            containerColor = libColors.raisedSolid,
            pressedContainerColor = libColors.recessedSolid,
            accentGradient = if (!track.isFavorite) libColors.raisedBrush else null,
            lightShadowColor = libColors.lightShadow,
            darkShadowColor = libColors.darkShadow,
            borderColor =
              if (track.isFavorite) libColors.pinkHeart.copy(alpha = 0.75f)
              else libColors.borderRaised,
          )
          .clickable(onClick = onFavoriteClick)
          .testTag("track_favorite_button_${track.id}"),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector =
          if (track.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
        contentDescription = stringResource(R.string.cd_favorite_toggle),
        tint = if (track.isFavorite) libColors.pinkHeart else libColors.iconTint,
        modifier = Modifier.size(18.dp),
      )
    }

    Spacer(modifier = Modifier.width(4.dp))

    // Vertical 3-dot menu button
    Box(modifier = Modifier.minimumInteractiveComponentSize()) {
      Box(
        modifier =
          Modifier
            .size(40.dp)
            .neumorphicButton(
              isPressed = menuExpanded,
              shape = CircleShape,
              elevation = 2.dp,
              blurRadius = 4.dp,
              containerColor = libColors.raisedSolid,
              pressedContainerColor = libColors.recessedSolid,
              accentGradient = if (!menuExpanded) libColors.raisedBrush else null,
              lightShadowColor = libColors.lightShadow,
              darkShadowColor = libColors.darkShadow,
              borderColor = if (menuExpanded) libColors.borderRecessed else libColors.borderRaised,
            )
            .clickable { menuExpanded = true }
            .testTag("track_more_button_${track.id}"),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Rounded.MoreVert,
          contentDescription = stringResource(R.string.cd_track_menu),
          tint = libColors.iconTint,
          modifier = Modifier.size(20.dp),
        )
      }

      DropdownMenu(
        expanded = menuExpanded,
        onDismissRequest = { menuExpanded = false },
        containerColor = colors.dialogSurface,
      ) {
        DropdownMenuItem(
          text = {
            Text(
              text = stringResource(R.string.menu_add_to_playlist),
              color = colors.textPrimary,
              style = MaterialTheme.typography.bodyMedium,
            )
          },
          leadingIcon = {
            Icon(
              imageVector = ImageVector.vectorResource(R.drawable.ic_mat_playlist_add),
              contentDescription = null,
              tint = colors.accent,
            )
          },
          onClick = {
            menuExpanded = false
            onAddToPlaylistClick()
          },
          modifier = Modifier.testTag("menu_add_to_playlist_${track.id}"),
        )

        if (onRemoveFromPlaylistClick != null) {
          DropdownMenuItem(
            text = {
              Text(
                text = stringResource(R.string.menu_remove_from_playlist),
                color = colors.textPrimary,
                style = MaterialTheme.typography.bodyMedium,
              )
            },
            leadingIcon = {
              Icon(
                imageVector = ImageVector.vectorResource(R.drawable.ic_mat_playlist_remove),
                contentDescription = null,
                tint = colors.textSecondary,
              )
            },
            onClick = {
              menuExpanded = false
              onRemoveFromPlaylistClick()
            },
            modifier = Modifier.testTag("menu_remove_from_playlist_${track.id}"),
          )
        }

        DropdownMenuItem(
          text = {
            Text(
              text = stringResource(R.string.menu_delete),
              color = colors.pinkAccent,
              style = MaterialTheme.typography.bodyMedium,
              fontWeight = FontWeight.SemiBold,
            )
          },
          leadingIcon = {
            Icon(
              imageVector = ImageVector.vectorResource(R.drawable.ic_mat_delete_outline),
              contentDescription = null,
              tint = colors.pinkAccent,
            )
          },
          onClick = {
            menuExpanded = false
            onDeleteClick()
          },
          modifier = Modifier.testTag("menu_delete_track_${track.id}"),
        )
      }
    }
  }
}
