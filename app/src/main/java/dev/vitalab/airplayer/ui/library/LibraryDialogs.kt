package dev.vitalab.airplayer.ui.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.vitalab.airplayer.R
import dev.vitalab.airplayer.data.db.PlaylistWithCount
import dev.vitalab.airplayer.ui.theme.AirTheme
import dev.vitalab.airplayer.ui.theme.neumorphicButton

@Composable
fun AddToPlaylistDialog(
  trackTitle: String,
  playlists: List<PlaylistWithCount>,
  onSelectPlaylist: (Long) -> Unit,
  onCreateNewPlaylistClick: () -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = AirTheme.colors

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = colors.dialogSurface,
    titleContentColor = colors.textPrimary,
    textContentColor = colors.textSecondary,
    icon = {
      Icon(
        imageVector = ImageVector.vectorResource(R.drawable.ic_mat_queue_music),
        contentDescription = null,
        tint = colors.accent,
      )
    },
    title = {
      Text(
        text = stringResource(R.string.dialog_add_to_playlist_title),
        style = MaterialTheme.typography.titleLarge,
      )
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = trackTitle,
          style = MaterialTheme.typography.bodyMedium,
          color = colors.textSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )

        Box(
          modifier =
            Modifier
              .fillMaxWidth()
              .minimumInteractiveComponentSize()
              .height(48.dp)
              .neumorphicButton(
                isPressed = false,
                shape = RoundedCornerShape(16.dp),
                elevation = 2.5.dp,
                blurRadius = 5.5.dp,
                containerColor = colors.dialogSurface,
              )
              .clickable(onClick = onCreateNewPlaylistClick)
              .padding(horizontal = 12.dp)
              .testTag("dialog_create_new_playlist_button"),
          contentAlignment = Alignment.Center,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Add,
              contentDescription = null,
              tint = colors.accent,
              modifier = Modifier.size(18.dp),
            )
            Text(
              text = stringResource(R.string.playlist_create_inline_button),
              style = MaterialTheme.typography.labelLarge,
              color = colors.accent,
            )
          }
        }

        if (playlists.isEmpty()) {
          Text(
            text = stringResource(R.string.playlists_empty_hint),
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
            modifier = Modifier.padding(vertical = 8.dp),
          )
        } else {
          LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 240.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            items(playlists, key = { it.id }) { playlist ->
              Row(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .neumorphicButton(
                      isPressed = false,
                      shape = RoundedCornerShape(14.dp),
                      elevation = 2.dp,
                      blurRadius = 4.5.dp,
                      containerColor = colors.dialogSurface,
                    )
                    .clickable { onSelectPlaylist(playlist.id) }
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .testTag("dialog_playlist_option_${playlist.id}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text = playlist.name,
                  style = MaterialTheme.typography.titleSmall,
                  color = colors.textPrimary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = stringResource(R.string.library_peek_count, playlist.trackCount),
                  style = MaterialTheme.typography.labelSmall,
                  color = colors.textSecondary,
                )
              }
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) {
        Text(
          text = stringResource(R.string.dialog_cancel),
          color = colors.accent,
        )
      }
    },
  )
}

@Composable
fun PlaylistNameDialog(
  title: String,
  initialName: String,
  confirmLabel: String,
  onConfirm: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = AirTheme.colors
  var text by rememberSaveable(initialName) { mutableStateOf(initialName) }

  AlertDialog(
    onDismissRequest = onDismiss,
    modifier = Modifier.imePadding(),
    containerColor = colors.dialogSurface,
    titleContentColor = colors.textPrimary,
    textContentColor = colors.textSecondary,
    title = {
      Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
      )
    },
    text = {
      OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        singleLine = true,
        label = { Text(stringResource(R.string.playlist_name_hint)) },
        colors =
          OutlinedTextFieldDefaults.colors(
            focusedBorderColor = colors.accent,
            unfocusedBorderColor = colors.textSecondary.copy(alpha = 0.45f),
            focusedLabelColor = colors.accent,
            unfocusedLabelColor = colors.textSecondary,
            focusedTextColor = colors.textPrimary,
            unfocusedTextColor = colors.textPrimary,
            cursorColor = colors.accent,
          ),
        modifier = Modifier.fillMaxWidth().testTag("playlist_name_input"),
      )
    },
    confirmButton = {
      TextButton(
        onClick = {
          if (text.trim().isNotEmpty()) {
            onConfirm(text.trim())
          }
        },
        enabled = text.trim().isNotEmpty(),
        modifier = Modifier.testTag("playlist_name_confirm_button"),
      ) {
        Text(
          text = confirmLabel,
          color = if (text.trim().isNotEmpty()) colors.accent else colors.textSecondary,
          fontWeight = FontWeight.SemiBold,
        )
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(
          text = stringResource(R.string.dialog_cancel),
          color = colors.textSecondary,
        )
      }
    },
  )
}

@Composable
fun ConfirmDeleteDialog(
  title: String,
  message: String,
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = AirTheme.colors

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = colors.dialogSurface,
    titleContentColor = colors.textPrimary,
    textContentColor = colors.textSecondary,
    icon = {
      Icon(
        imageVector = ImageVector.vectorResource(R.drawable.ic_mat_delete_outline),
        contentDescription = null,
        tint = colors.pinkAccent,
      )
    },
    title = {
      Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
      )
    },
    text = {
      Text(
        text = message,
        style = MaterialTheme.typography.bodyMedium,
      )
    },
    confirmButton = {
      TextButton(
        onClick = onConfirm,
        modifier = Modifier.testTag("confirm_delete_button"),
      ) {
        Text(
          text = stringResource(R.string.action_delete),
          color = colors.pinkAccent,
          fontWeight = FontWeight.SemiBold,
        )
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.testTag("cancel_delete_button"),
      ) {
        Text(
          text = stringResource(R.string.dialog_cancel),
          color = colors.textSecondary,
        )
      }
    },
  )
}
