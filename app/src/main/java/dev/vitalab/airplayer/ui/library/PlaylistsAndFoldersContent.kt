package dev.vitalab.airplayer.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.vitalab.airplayer.R
import dev.vitalab.airplayer.data.db.FolderNodeEntity
import dev.vitalab.airplayer.data.db.PlaylistWithCount
import dev.vitalab.airplayer.data.db.TrackEntity
import dev.vitalab.airplayer.ui.theme.AirTheme
import dev.vitalab.airplayer.ui.theme.neumorphicButton

@Composable
fun PurpleActionPillButton(
  label: String,
  icon: ImageVector,
  testTag: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  isLoading: Boolean = false,
) {
  val libColors = rememberLibraryPanelColors()

  Box(
    modifier =
      modifier
        .minimumInteractiveComponentSize()
        .height(48.dp)
        .neumorphicButton(
          isPressed = isLoading,
          shape = RoundedCornerShape(50),
          elevation = 3.dp,
          blurRadius = 6.dp,
          containerColor = libColors.raisedSolid,
          pressedContainerColor = libColors.recessedSolid,
          accentGradient = if (!isLoading) libColors.raisedBrush else null,
          lightShadowColor = libColors.lightShadow,
          darkShadowColor = libColors.darkShadow,
          borderColor = if (isLoading) libColors.borderRecessed else libColors.borderRaised,
        )
        .clickable(enabled = !isLoading, onClick = onClick)
        .padding(horizontal = 16.dp)
        .testTag(testTag),
    contentAlignment = Alignment.Center,
  ) {
    if (isLoading) {
      CircularProgressIndicator(
        modifier = Modifier.size(20.dp),
        strokeWidth = 2.dp,
        color = libColors.textPrimary,
      )
    } else {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = libColors.textPrimary,
          modifier = Modifier.size(18.dp),
        )
        Text(
          text = label,
          style = MaterialTheme.typography.labelLarge,
          color = libColors.textPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
fun PlaylistsTabContent(
  playlists: List<PlaylistWithCount>,
  selectedPlaylist: PlaylistWithCount?,
  selectedPlaylistTracks: List<TrackEntity>,
  currentTrackId: Long?,
  isPlaying: Boolean,
  progressFraction: Float,
  searchQuery: String,
  onCreatePlaylistClick: () -> Unit,
  onOpenPlaylist: (PlaylistWithCount) -> Unit,
  onBackFromPlaylist: () -> Unit,
  onPlayPlaylist: (Long) -> Unit,
  onRenamePlaylist: (PlaylistWithCount) -> Unit,
  onDeletePlaylist: (PlaylistWithCount) -> Unit,
  onPlayOrToggleTrack: (TrackEntity, List<TrackEntity>) -> Unit,
  onToggleFavorite: (TrackEntity) -> Unit,
  onAddToPlaylist: (TrackEntity) -> Unit,
  onRemoveFromPlaylist: (Long, TrackEntity) -> Unit,
  onDeleteTrack: (TrackEntity) -> Unit,
  modifier: Modifier = Modifier,
) {
  if (selectedPlaylist != null) {
    val filteredTracks =
      remember(selectedPlaylistTracks, searchQuery) {
        selectedPlaylistTracks.filter { matchesSearchQuery(searchQuery, it.title, it.artist) }
      }
    Column(modifier = modifier.fillMaxSize()) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          modifier = Modifier.weight(1f),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          val libColors = rememberLibraryPanelColors()
          Box(
            modifier =
              Modifier
                .minimumInteractiveComponentSize()
                .size(44.dp)
                .neumorphicButton(
                  isPressed = false,
                  shape = CircleShape,
                  elevation = 3.dp,
                  blurRadius = 6.dp,
                  containerColor = libColors.raisedSolid,
                  accentGradient = libColors.raisedBrush,
                  lightShadowColor = libColors.lightShadow,
                  darkShadowColor = libColors.darkShadow,
                  borderColor = libColors.borderRaised,
                )
                .clickable(onClick = onBackFromPlaylist)
                .testTag("playlist_detail_back_button"),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.cd_back_button),
              tint = libColors.textPrimary,
              modifier = Modifier.size(20.dp),
            )
          }
          Spacer(modifier = Modifier.width(10.dp))
          Column {
            Text(
              text = selectedPlaylist.name,
              style = MaterialTheme.typography.titleMedium,
              color = libColors.textPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = stringResource(R.string.library_peek_count, selectedPlaylistTracks.size),
              style = MaterialTheme.typography.bodySmall,
              color = libColors.textSecondary,
            )
          }
        }

        if (selectedPlaylistTracks.isNotEmpty()) {
          Spacer(modifier = Modifier.width(8.dp))
          PurpleActionPillButton(
            label = stringResource(R.string.action_play_all),
            icon = Icons.Rounded.PlayArrow,
            testTag = "playlist_play_all_button",
            onClick = { onPlayPlaylist(selectedPlaylist.id) },
          )
        }
      }

      if (filteredTracks.isEmpty()) {
        LibraryEmptyState(
          icon = ImageVector.vectorResource(R.drawable.ic_mat_queue_music),
          title =
            if (searchQuery.isNotBlank()) stringResource(R.string.library_search_empty)
            else stringResource(R.string.playlist_tracks_empty),
          subtitle = stringResource(R.string.playlist_tracks_empty_hint),
        )
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          contentPadding = PaddingValues(bottom = 24.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          items(filteredTracks, key = { "pl_${selectedPlaylist.id}_track_${it.id}" }) { track ->
            val isCurrent = track.id == currentTrackId
            TrackRowCard(
              track = track,
              isCurrentTrack = isCurrent,
              isPlaying = isPlaying,
              progressFraction = if (isCurrent) progressFraction else 0f,
              onPlayPauseClick = { onPlayOrToggleTrack(track, filteredTracks) },
              onFavoriteClick = { onToggleFavorite(track) },
              onAddToPlaylistClick = { onAddToPlaylist(track) },
              onRemoveFromPlaylistClick = { onRemoveFromPlaylist(selectedPlaylist.id, track) },
              onDeleteClick = { onDeleteTrack(track) },
            )
          }
        }
      }
    }
    return
  }

  val filteredPlaylists =
    remember(playlists, searchQuery) {
      playlists.filter { matchesSearchQuery(searchQuery, it.name) }
    }

  Column(modifier = modifier.fillMaxSize()) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
      horizontalArrangement = Arrangement.Start,
    ) {
      PurpleActionPillButton(
        label = stringResource(R.string.playlist_add_button),
        icon = Icons.Rounded.Add,
        testTag = "add_playlist_button",
        onClick = onCreatePlaylistClick,
      )
    }

    if (filteredPlaylists.isEmpty()) {
      LibraryEmptyState(
        icon = ImageVector.vectorResource(R.drawable.ic_mat_queue_music),
        title =
          if (searchQuery.isNotBlank()) stringResource(R.string.library_search_empty)
          else stringResource(R.string.playlists_empty_title),
        subtitle = stringResource(R.string.playlists_empty_hint),
      )
    } else {
      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        items(filteredPlaylists, key = { "playlist_${it.id}" }) { playlist ->
          PlaylistRowCard(
            playlist = playlist,
            onClick = { onOpenPlaylist(playlist) },
            onPlayClick = { onPlayPlaylist(playlist.id) },
            onRenameClick = { onRenamePlaylist(playlist) },
            onDeleteClick = { onDeletePlaylist(playlist) },
          )
        }
      }
    }
  }
}

@Composable
private fun PlaylistRowCard(
  playlist: PlaylistWithCount,
  onClick: () -> Unit,
  onPlayClick: () -> Unit,
  onRenameClick: () -> Unit,
  onDeleteClick: () -> Unit,
) {
  val colors = AirTheme.colors
  val libColors = rememberLibraryPanelColors()
  var menuExpanded by remember { mutableStateOf(false) }

  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .neumorphicButton(
          isPressed = false,
          shape = RoundedCornerShape(20.dp),
          elevation = 3.dp,
          blurRadius = 6.dp,
          containerColor = libColors.raisedSolid,
          accentGradient = libColors.raisedBrush,
          lightShadowColor = libColors.lightShadow,
          darkShadowColor = libColors.darkShadow,
          borderColor = libColors.borderRaised,
        )
        .clickable(onClick = onClick)
        .padding(horizontal = 12.dp, vertical = 10.dp)
        .testTag("playlist_card_${playlist.id}"),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(
      modifier =
        Modifier
          .size(44.dp)
          .clip(CircleShape)
          .background(libColors.badgeSurface),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = ImageVector.vectorResource(R.drawable.ic_mat_queue_music),
        contentDescription = null,
        tint = libColors.textPrimary,
        modifier = Modifier.size(22.dp),
      )
    }

    Spacer(modifier = Modifier.width(12.dp))

    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = playlist.name,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = libColors.textPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = stringResource(R.string.library_peek_count, playlist.trackCount),
        style = MaterialTheme.typography.bodySmall,
        color = libColors.textSecondary,
      )
    }

    Box(
      modifier =
        Modifier
          .minimumInteractiveComponentSize()
          .size(40.dp)
          .neumorphicButton(
            isPressed = false,
            shape = CircleShape,
            elevation = 2.dp,
            blurRadius = 4.dp,
            containerColor = libColors.raisedSolid,
            accentGradient = libColors.raisedBrush,
            lightShadowColor = libColors.lightShadow,
            darkShadowColor = libColors.darkShadow,
            borderColor = libColors.borderRaised,
          )
          .clickable(onClick = onPlayClick)
          .testTag("playlist_play_button_${playlist.id}"),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = Icons.Rounded.PlayArrow,
        contentDescription = stringResource(R.string.action_play_all),
        tint = libColors.textPrimary,
        modifier = Modifier.size(20.dp),
      )
    }

    Spacer(modifier = Modifier.width(4.dp))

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
            .testTag("playlist_more_button_${playlist.id}"),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Rounded.MoreVert,
          contentDescription = stringResource(R.string.cd_playlist_menu),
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
              text = stringResource(R.string.menu_rename),
              color = colors.textPrimary,
            )
          },
          leadingIcon = {
            Icon(
              imageVector = Icons.Rounded.Edit,
              contentDescription = null,
              tint = colors.accent,
            )
          },
          onClick = {
            menuExpanded = false
            onRenameClick()
          },
        )
        DropdownMenuItem(
          text = {
            Text(
              text = stringResource(R.string.menu_delete),
              color = colors.pinkAccent,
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
        )
      }
    }
  }
}

@Composable
fun FoldersTabContent(
  folders: List<FolderNodeEntity>,
  allTracks: List<TrackEntity>,
  selectedFolder: FolderNodeEntity?,
  selectedFolderTracks: List<TrackEntity>,
  expandedFolderIds: Set<Long>,
  currentTrackId: Long?,
  isPlaying: Boolean,
  progressFraction: Float,
  isScanning: Boolean,
  searchQuery: String,
  onAddFolderClick: () -> Unit,
  onToggleFolderExpand: (Long) -> Unit,
  onOpenFolder: (FolderNodeEntity) -> Unit,
  onBackFromFolder: () -> Unit,
  onPlayFolder: (Long, Boolean) -> Unit,
  onDeleteFolder: (FolderNodeEntity) -> Unit,
  onPlayOrToggleTrack: (TrackEntity, List<TrackEntity>) -> Unit,
  onToggleFavorite: (TrackEntity) -> Unit,
  onAddToPlaylist: (TrackEntity) -> Unit,
  onDeleteTrack: (TrackEntity) -> Unit,
  modifier: Modifier = Modifier,
) {
  if (selectedFolder != null) {
    val filteredTracks =
      remember(selectedFolderTracks, searchQuery) {
        selectedFolderTracks.filter { matchesSearchQuery(searchQuery, it.title, it.artist) }
      }
    Column(modifier = modifier.fillMaxSize()) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        val libColors = rememberLibraryPanelColors()
        Box(
          modifier =
            Modifier
              .minimumInteractiveComponentSize()
              .size(44.dp)
              .neumorphicButton(
                isPressed = false,
                shape = CircleShape,
                elevation = 3.dp,
                blurRadius = 6.dp,
                containerColor = libColors.raisedSolid,
                accentGradient = libColors.raisedBrush,
                lightShadowColor = libColors.lightShadow,
                darkShadowColor = libColors.darkShadow,
                borderColor = libColors.borderRaised,
              )
              .clickable(onClick = onBackFromFolder)
              .testTag("folder_detail_back_button"),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = stringResource(R.string.cd_back_button),
            tint = libColors.textPrimary,
            modifier = Modifier.size(20.dp),
          )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = selectedFolder.name,
            style = MaterialTheme.typography.titleMedium,
            color = libColors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = stringResource(R.string.library_peek_count, selectedFolderTracks.size),
            style = MaterialTheme.typography.bodySmall,
            color = libColors.textSecondary,
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        PurpleActionPillButton(
          label = stringResource(R.string.folder_play_single),
          icon = Icons.Rounded.PlayArrow,
          testTag = "folder_play_single_button",
          onClick = { onPlayFolder(selectedFolder.id, false) },
          modifier = Modifier.weight(1f),
        )
        PurpleActionPillButton(
          label = stringResource(R.string.folder_play_recursive_short),
          icon = ImageVector.vectorResource(R.drawable.ic_mat_account_tree),
          testTag = "folder_play_recursive_button",
          onClick = { onPlayFolder(selectedFolder.id, true) },
          modifier = Modifier.weight(1f),
        )
      }

      if (filteredTracks.isEmpty()) {
        LibraryEmptyState(
          icon = ImageVector.vectorResource(R.drawable.ic_mat_folder_open),
          title =
            if (searchQuery.isNotBlank()) stringResource(R.string.library_search_empty)
            else stringResource(R.string.folder_tracks_empty),
          subtitle = stringResource(R.string.folder_tracks_empty_hint),
        )
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          contentPadding = PaddingValues(bottom = 24.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          items(filteredTracks, key = { "folder_${selectedFolder.id}_track_${it.id}" }) { track ->
            val isCurrent = track.id == currentTrackId
            TrackRowCard(
              track = track,
              isCurrentTrack = isCurrent,
              isPlaying = isPlaying,
              progressFraction = if (isCurrent) progressFraction else 0f,
              onPlayPauseClick = { onPlayOrToggleTrack(track, filteredTracks) },
              onFavoriteClick = { onToggleFavorite(track) },
              onAddToPlaylistClick = { onAddToPlaylist(track) },
              onDeleteClick = { onDeleteTrack(track) },
            )
          }
        }
      }
    }
    return
  }

  val treeRows =
    remember(folders, allTracks, expandedFolderIds, searchQuery) {
      buildFolderTreeRows(
        folders = folders,
        tracks = allTracks,
        expandedFolderIds = expandedFolderIds,
        searchQuery = searchQuery,
      )
    }

  Column(modifier = modifier.fillMaxSize()) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
      horizontalArrangement = Arrangement.Start,
    ) {
      PurpleActionPillButton(
        label = stringResource(R.string.folder_add_button),
        icon = ImageVector.vectorResource(R.drawable.ic_mat_create_new_folder),
        testTag = "add_folder_button",
        isLoading = isScanning,
        onClick = onAddFolderClick,
      )
    }

    if (treeRows.isEmpty()) {
      LibraryEmptyState(
        icon = ImageVector.vectorResource(R.drawable.ic_mat_folder_open),
        title =
          if (searchQuery.isNotBlank()) stringResource(R.string.library_search_empty)
          else stringResource(R.string.folders_empty_title),
        subtitle = stringResource(R.string.folders_empty_hint),
      )
    } else {
      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        items(treeRows, key = { "folder_${it.folder.id}" }) { row ->
          FolderTreeRowCard(
            row = row,
            onToggleExpand = { onToggleFolderExpand(row.folder.id) },
            onOpenFolder = { onOpenFolder(row.folder) },
            onPlayDirect = { onPlayFolder(row.folder.id, false) },
            onPlayRecursive = { onPlayFolder(row.folder.id, true) },
            onDeleteFolder = { onDeleteFolder(row.folder) },
          )
        }
      }
    }
  }
}

@Composable
private fun FolderTreeRowCard(
  row: FolderTreeRow,
  onToggleExpand: () -> Unit,
  onOpenFolder: () -> Unit,
  onPlayDirect: () -> Unit,
  onPlayRecursive: () -> Unit,
  onDeleteFolder: () -> Unit,
) {
  val colors = AirTheme.colors
  val libColors = rememberLibraryPanelColors()
  var menuExpanded by remember { mutableStateOf(false) }
  val indentDp = (row.depth.coerceAtMost(4) * 16).dp

  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .padding(start = indentDp)
        .neumorphicButton(
          isPressed = false,
          shape = RoundedCornerShape(18.dp),
          elevation = 3.dp,
          blurRadius = 6.dp,
          containerColor = libColors.raisedSolid,
          accentGradient = libColors.raisedBrush,
          lightShadowColor = libColors.lightShadow,
          darkShadowColor = libColors.darkShadow,
          borderColor = libColors.borderRaised,
        )
        .clickable(onClick = onOpenFolder)
        .padding(horizontal = 8.dp, vertical = 8.dp)
        .testTag("folder_row_${row.folder.id}"),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (row.hasChildren) {
      Box(
        modifier =
          Modifier
            .minimumInteractiveComponentSize()
            .size(36.dp)
            .clip(CircleShape)
            .clickable(onClick = onToggleExpand)
            .testTag("folder_expand_${row.folder.id}"),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector =
            if (row.isExpanded) ImageVector.vectorResource(R.drawable.ic_mat_expand_more) else Icons.Rounded.KeyboardArrowRight,
          contentDescription = stringResource(R.string.cd_folder_expand),
          tint = libColors.textPrimary,
          modifier = Modifier.size(20.dp),
        )
      }
    } else {
      Spacer(modifier = Modifier.width(8.dp))
    }

    Box(
      modifier =
        Modifier
          .size(40.dp)
          .clip(RoundedCornerShape(12.dp))
          .background(libColors.badgeSurface),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector =
          if (row.isExpanded) ImageVector.vectorResource(R.drawable.ic_mat_folder_open) else ImageVector.vectorResource(R.drawable.ic_mat_folder),
        contentDescription = null,
        tint = libColors.textPrimary,
        modifier = Modifier.size(22.dp),
      )
    }

    Spacer(modifier = Modifier.width(10.dp))

    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = row.folder.name,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = libColors.textPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      val countLabel =
        if (row.hasChildren && row.recursiveTrackCount > row.directTrackCount) {
          stringResource(
            R.string.folder_count_with_subfolders,
            row.directTrackCount,
            row.recursiveTrackCount,
          )
        } else {
          stringResource(R.string.library_peek_count, row.directTrackCount)
        }
      Text(
        text = countLabel,
        style = MaterialTheme.typography.bodySmall,
        color = libColors.textSecondary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    Box(
      modifier =
        Modifier
          .minimumInteractiveComponentSize()
          .size(40.dp)
          .neumorphicButton(
            isPressed = false,
            shape = CircleShape,
            elevation = 2.dp,
            blurRadius = 4.dp,
            containerColor = libColors.raisedSolid,
            accentGradient = libColors.raisedBrush,
            lightShadowColor = libColors.lightShadow,
            darkShadowColor = libColors.darkShadow,
            borderColor = libColors.borderRaised,
          )
          .clickable(onClick = if (row.directTrackCount > 0) onPlayDirect else onPlayRecursive)
          .testTag("folder_play_button_${row.folder.id}"),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = Icons.Rounded.PlayArrow,
        contentDescription = stringResource(R.string.folder_play_single),
        tint = libColors.textPrimary,
        modifier = Modifier.size(20.dp),
      )
    }

    Spacer(modifier = Modifier.width(4.dp))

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
            .testTag("folder_more_button_${row.folder.id}"),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Rounded.MoreVert,
          contentDescription = stringResource(R.string.cd_folder_menu),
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
              text = stringResource(R.string.folder_play_single),
              color = colors.textPrimary,
            )
          },
          leadingIcon = {
            Icon(
              imageVector = Icons.Rounded.PlayArrow,
              contentDescription = null,
              tint = colors.accent,
            )
          },
          onClick = {
            menuExpanded = false
            onPlayDirect()
          },
        )
        DropdownMenuItem(
          text = {
            Text(
              text = stringResource(R.string.folder_play_recursive),
              color = colors.textPrimary,
            )
          },
          leadingIcon = {
            Icon(
              imageVector = ImageVector.vectorResource(R.drawable.ic_mat_account_tree),
              contentDescription = null,
              tint = colors.accent,
            )
          },
          onClick = {
            menuExpanded = false
            onPlayRecursive()
          },
        )
        DropdownMenuItem(
          text = {
            Text(
              text = stringResource(R.string.folder_delete_menu),
              color = colors.pinkAccent,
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
            onDeleteFolder()
          },
        )
      }
    }
  }
}

@Composable
fun LibraryEmptyState(
  icon: ImageVector,
  title: String,
  subtitle: String,
  modifier: Modifier = Modifier,
) {
  val libColors = rememberLibraryPanelColors()
  Column(
    modifier = modifier.fillMaxSize().padding(horizontal = 24.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Box(
      modifier =
        Modifier
          .size(64.dp)
          .neumorphicButton(
            isPressed = false,
            shape = CircleShape,
            elevation = 3.dp,
            blurRadius = 6.dp,
            containerColor = libColors.raisedSolid,
            accentGradient = libColors.raisedBrush,
            lightShadowColor = libColors.lightShadow,
            darkShadowColor = libColors.darkShadow,
            borderColor = libColors.borderRaised,
          ),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = libColors.textPrimary,
        modifier = Modifier.size(32.dp),
      )
    }
    Spacer(modifier = Modifier.height(14.dp))
    Text(
      text = title,
      style = MaterialTheme.typography.titleMedium,
      color = libColors.textPrimary,
      textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(6.dp))
    Text(
      text = subtitle,
      style = MaterialTheme.typography.bodyMedium,
      color = libColors.textSecondary,
      textAlign = TextAlign.Center,
    )
  }
}

private fun buildFolderTreeRows(
  folders: List<FolderNodeEntity>,
  tracks: List<TrackEntity>,
  expandedFolderIds: Set<Long>,
  searchQuery: String,
): List<FolderTreeRow> {
  if (folders.isEmpty()) return emptyList()
  val folderById = folders.associateBy { it.id }
  val childrenMap = folders.groupBy { it.parentId }
  val directCounts = tracks.groupingBy { it.folderId }.eachCount()

  val recursiveCounts = HashMap<Long, Int>()
  fun countRecursive(folderId: Long): Int {
    recursiveCounts[folderId]?.let { return it }
    var sum = directCounts[folderId] ?: 0
    childrenMap[folderId]?.forEach { child -> sum += countRecursive(child.id) }
    recursiveCounts[folderId] = sum
    return sum
  }
  folders.forEach { countRecursive(it.id) }

  if (searchQuery.isNotBlank()) {
    return folders
      .filter { matchesSearchQuery(searchQuery, it.name) }
      .map { folder ->
        val hasChildren = !childrenMap[folder.id].isNullOrEmpty()
        FolderTreeRow(
          folder = folder,
          depth = 0,
          hasChildren = hasChildren,
          isExpanded = false,
          directTrackCount = directCounts[folder.id] ?: 0,
          recursiveTrackCount = countRecursive(folder.id),
        )
      }
  }

  val roots =
    folders.filter { it.parentId == null || !folderById.containsKey(it.parentId) }
  val rows = mutableListOf<FolderTreeRow>()

  fun appendNode(folder: FolderNodeEntity, depth: Int) {
    val children = childrenMap[folder.id].orEmpty()
    val isExpanded = folder.id in expandedFolderIds
    rows +=
      FolderTreeRow(
        folder = folder,
        depth = depth,
        hasChildren = children.isNotEmpty(),
        isExpanded = isExpanded,
        directTrackCount = directCounts[folder.id] ?: 0,
        recursiveTrackCount = countRecursive(folder.id),
      )
    if (isExpanded) {
      children.forEach { child -> appendNode(child, depth + 1) }
    }
  }

  roots.forEach { root -> appendNode(root, 0) }
  return rows
}
