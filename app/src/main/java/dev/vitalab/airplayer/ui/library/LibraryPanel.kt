package dev.vitalab.airplayer.ui.library

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.vitalab.airplayer.R
import dev.vitalab.airplayer.data.db.FolderNodeEntity
import dev.vitalab.airplayer.data.db.PlaylistWithCount
import dev.vitalab.airplayer.data.db.TrackEntity
import dev.vitalab.airplayer.ui.theme.AirTheme
import dev.vitalab.airplayer.ui.theme.neumorphicButton

@Composable
fun LibraryPanel(
  collapseFraction: Float,
  topPaddingDp: Dp,
  activeTab: LibraryTab,
  searchVisible: Boolean,
  searchQuery: String,
  hasAudioPermission: Boolean,
  isScanning: Boolean,
  isScanningFolders: Boolean,
  allTracks: List<TrackEntity>,
  favoriteTracks: List<TrackEntity>,
  playlists: List<PlaylistWithCount>,
  selectedPlaylist: PlaylistWithCount?,
  selectedPlaylistTracks: List<TrackEntity>,
  folders: List<FolderNodeEntity>,
  selectedFolder: FolderNodeEntity?,
  selectedFolderTracks: List<TrackEntity>,
  expandedFolderIds: Set<Long>,
  currentTrackId: Long?,
  isPlaying: Boolean,
  progressFraction: Float,
  onToggleCollapse: () -> Unit,
  onSelectTab: (LibraryTab) -> Unit,
  onSearchQueryChange: (String) -> Unit,
  onToggleSearchVisible: (Boolean) -> Unit,
  onRequestAudioPermissionAndScan: () -> Unit,
  onPlayOrToggleTrack: (TrackEntity, List<TrackEntity>) -> Unit,
  onToggleFavorite: (TrackEntity) -> Unit,
  onAddToPlaylist: (TrackEntity) -> Unit,
  onDeleteTrack: (TrackEntity) -> Unit,
  onCreatePlaylistClick: () -> Unit,
  onOpenPlaylist: (PlaylistWithCount) -> Unit,
  onBackFromPlaylist: () -> Unit,
  onPlayPlaylist: (Long) -> Unit,
  onRenamePlaylist: (PlaylistWithCount) -> Unit,
  onDeletePlaylist: (PlaylistWithCount) -> Unit,
  onRemoveFromPlaylist: (Long, TrackEntity) -> Unit,
  onAddFolderClick: () -> Unit,
  onToggleFolderExpand: (Long) -> Unit,
  onOpenFolder: (FolderNodeEntity) -> Unit,
  onBackFromFolder: () -> Unit,
  onPlayFolder: (Long, Boolean) -> Unit,
  onDeleteFolder: (FolderNodeEntity) -> Unit,
  modifier: Modifier = Modifier,
  headerDragModifier: Modifier = Modifier,
) {
  val libColors = rememberLibraryPanelColors()
  val bodyAlpha = ((collapseFraction - 0.12f) / 0.65f).coerceIn(0f, 1f)
  val focusRequester = remember { FocusRequester() }

  LaunchedEffect(searchVisible, collapseFraction > 0.7f) {
    if (searchVisible && collapseFraction > 0.7f) {
      runCatching { focusRequester.requestFocus() }
    }
  }

  Column(
    modifier =
      modifier
        .padding(top = topPaddingDp + 24.dp)
        .windowInsetsPadding(WindowInsets.navigationBars)
        .imePadding()
        .padding(horizontal = 16.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    // Purple Library Peek Header Row
    Row(
      modifier =
        headerDragModifier
          .fillMaxWidth()
          .minimumInteractiveComponentSize()
          .clickable(onClick = onToggleCollapse)
          .padding(horizontal = 4.dp, vertical = 6.dp)
          .testTag("library_peek_bar"),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Icon(
          imageVector = ImageVector.vectorResource(R.drawable.ic_mat_library_music),
          contentDescription = null,
          tint = Color.White,
          modifier = Modifier.size(20.dp),
        )
        Text(
          text = stringResource(R.string.library_peek_title),
          style = MaterialTheme.typography.titleMedium,
          color = Color.White,
        )
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (collapseFraction > 0.4f) {
          Box(
            modifier =
              Modifier
                .minimumInteractiveComponentSize()
                .size(38.dp)
                .neumorphicButton(
                  isPressed = searchVisible,
                  shape = CircleShape,
                  elevation = 2.5.dp,
                  blurRadius = 5.dp,
                  containerColor = libColors.raisedSolid,
                  pressedContainerColor = libColors.recessedSolid,
                  accentGradient = if (!searchVisible) libColors.raisedBrush else null,
                  lightShadowColor = libColors.lightShadow,
                  darkShadowColor = libColors.darkShadow,
                  borderColor = if (searchVisible) libColors.borderRecessed else libColors.borderRaised,
                )
                .clickable {
                  if (searchVisible) {
                    onSearchQueryChange("")
                    onToggleSearchVisible(false)
                  } else {
                    onToggleSearchVisible(true)
                  }
                }
                .testTag("library_search_toggle_button"),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = if (searchVisible) Icons.Rounded.Close else Icons.Rounded.Search,
              contentDescription = stringResource(R.string.cd_search_button),
              tint = libColors.textPrimary,
              modifier = Modifier.size(18.dp),
            )
          }
        }

        Box(
          modifier =
            Modifier
              .clip(RoundedCornerShape(50))
              .background(libColors.badgeSurface)
              .padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
          Text(
            text = stringResource(R.string.library_peek_count, allTracks.size),
            style = MaterialTheme.typography.labelMedium,
            color = libColors.textPrimary,
          )
        }

        Icon(
          imageVector =
            if (collapseFraction < 0.5f) Icons.Rounded.KeyboardArrowUp
            else Icons.Rounded.KeyboardArrowDown,
          contentDescription = stringResource(R.string.cd_toggle_library_peek),
          tint = libColors.iconTint,
          modifier = Modifier.size(22.dp),
        )
      }
    }

    if (bodyAlpha > 0.02f) {
      Column(
        modifier =
          Modifier
            .fillMaxWidth()
            .weight(1f)
            .graphicsLayer { alpha = bodyAlpha },
      ) {
        // Collapsible Search Bar
        AnimatedVisibility(
          visible = searchVisible,
          enter = expandVertically() + fadeIn(),
          exit = shrinkVertically() + fadeOut(),
        ) {
          LibrarySearchBar(
            query = searchQuery,
            onQueryChange = onSearchQueryChange,
            onClearOrClose = {
              if (searchQuery.isNotEmpty()) {
                onSearchQueryChange("")
              } else {
                onToggleSearchVisible(false)
              }
            },
            focusRequester = focusRequester,
            modifier = Modifier.padding(top = 4.dp, bottom = 10.dp),
          )
        }

        // 4 Equal-Width Uniform Pill Tabs
        Row(
          modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          LibraryTabPill(
            label = stringResource(R.string.library_tab_all),
            selected = activeTab == LibraryTab.ALL,
            testTag = "tab_all",
            onClick = { onSelectTab(LibraryTab.ALL) },
            modifier = Modifier.weight(1f),
          )
          LibraryTabPill(
            label = stringResource(R.string.library_tab_favorites),
            selected = activeTab == LibraryTab.FAVORITES,
            testTag = "tab_favorites",
            onClick = { onSelectTab(LibraryTab.FAVORITES) },
            modifier = Modifier.weight(1f),
          )
          LibraryTabPill(
            label = stringResource(R.string.library_tab_playlists),
            selected = activeTab == LibraryTab.PLAYLISTS,
            testTag = "tab_playlists",
            onClick = { onSelectTab(LibraryTab.PLAYLISTS) },
            modifier = Modifier.weight(1f),
          )
          LibraryTabPill(
            label = stringResource(R.string.library_tab_folders),
            selected = activeTab == LibraryTab.FOLDERS,
            testTag = "tab_folders",
            onClick = { onSelectTab(LibraryTab.FOLDERS) },
            modifier = Modifier.weight(1f),
          )
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Tab Content
        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
          when (activeTab) {
            LibraryTab.ALL -> {
              AllTracksTabContent(
                tracks = allTracks,
                hasAudioPermission = hasAudioPermission,
                isScanning = isScanning,
                searchQuery = searchQuery,
                currentTrackId = currentTrackId,
                isPlaying = isPlaying,
                progressFraction = progressFraction,
                onRequestPermissionAndScan = onRequestAudioPermissionAndScan,
                onPlayOrToggleTrack = onPlayOrToggleTrack,
                onToggleFavorite = onToggleFavorite,
                onAddToPlaylist = onAddToPlaylist,
                onDeleteTrack = onDeleteTrack,
              )
            }
            LibraryTab.FAVORITES -> {
              FavoritesTabContent(
                tracks = favoriteTracks,
                searchQuery = searchQuery,
                currentTrackId = currentTrackId,
                isPlaying = isPlaying,
                progressFraction = progressFraction,
                onPlayOrToggleTrack = onPlayOrToggleTrack,
                onToggleFavorite = onToggleFavorite,
                onAddToPlaylist = onAddToPlaylist,
                onDeleteTrack = onDeleteTrack,
              )
            }
            LibraryTab.PLAYLISTS -> {
              PlaylistsTabContent(
                playlists = playlists,
                selectedPlaylist = selectedPlaylist,
                selectedPlaylistTracks = selectedPlaylistTracks,
                currentTrackId = currentTrackId,
                isPlaying = isPlaying,
                progressFraction = progressFraction,
                searchQuery = searchQuery,
                onCreatePlaylistClick = onCreatePlaylistClick,
                onOpenPlaylist = onOpenPlaylist,
                onBackFromPlaylist = onBackFromPlaylist,
                onPlayPlaylist = onPlayPlaylist,
                onRenamePlaylist = onRenamePlaylist,
                onDeletePlaylist = onDeletePlaylist,
                onPlayOrToggleTrack = onPlayOrToggleTrack,
                onToggleFavorite = onToggleFavorite,
                onAddToPlaylist = onAddToPlaylist,
                onRemoveFromPlaylist = onRemoveFromPlaylist,
                onDeleteTrack = onDeleteTrack,
              )
            }
            LibraryTab.FOLDERS -> {
              FoldersTabContent(
                folders = folders,
                allTracks = allTracks,
                selectedFolder = selectedFolder,
                selectedFolderTracks = selectedFolderTracks,
                expandedFolderIds = expandedFolderIds,
                currentTrackId = currentTrackId,
                isPlaying = isPlaying,
                progressFraction = progressFraction,
                isScanning = isScanningFolders,
                searchQuery = searchQuery,
                onAddFolderClick = onAddFolderClick,
                onToggleFolderExpand = onToggleFolderExpand,
                onOpenFolder = onOpenFolder,
                onBackFromFolder = onBackFromFolder,
                onPlayFolder = onPlayFolder,
                onDeleteFolder = onDeleteFolder,
                onPlayOrToggleTrack = onPlayOrToggleTrack,
                onToggleFavorite = onToggleFavorite,
                onAddToPlaylist = onAddToPlaylist,
                onDeleteTrack = onDeleteTrack,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun LibrarySearchBar(
  query: String,
  onQueryChange: (String) -> Unit,
  onClearOrClose: () -> Unit,
  focusRequester: FocusRequester,
  modifier: Modifier = Modifier,
) {
  val libColors = rememberLibraryPanelColors()
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .height(48.dp)
        .neumorphicButton(
          isPressed = true,
          shape = RoundedCornerShape(50),
          elevation = 2.5.dp,
          blurRadius = 5.dp,
          containerColor = libColors.raisedSolid,
          pressedContainerColor = libColors.recessedSolid,
          lightShadowColor = libColors.lightShadow,
          darkShadowColor = libColors.darkShadow,
          borderColor = libColors.borderRecessed,
        )
        .padding(horizontal = 14.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(
      imageVector = Icons.Rounded.Search,
      contentDescription = null,
      tint = libColors.textSecondary,
      modifier = Modifier.size(18.dp),
    )
    Spacer(modifier = Modifier.width(8.dp))
    Box(
      modifier = Modifier.weight(1f),
      contentAlignment = Alignment.CenterStart,
    ) {
      if (query.isEmpty()) {
        Text(
          text = stringResource(R.string.library_search_hint),
          style = MaterialTheme.typography.bodyMedium,
          color = libColors.textSecondary.copy(alpha = 0.72f),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = libColors.textPrimary),
        cursorBrush = SolidColor(libColors.textPrimary),
        modifier =
          Modifier
            .fillMaxWidth()
            .focusRequester(focusRequester)
            .testTag("library_search_input"),
      )
    }
    Box(
      modifier =
        Modifier
          .minimumInteractiveComponentSize()
          .size(36.dp)
          .clip(CircleShape)
          .clickable(onClick = onClearOrClose)
          .testTag("library_search_clear_button"),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = Icons.Rounded.Close,
        contentDescription = stringResource(R.string.cd_clear_search),
        tint = libColors.iconTint,
        modifier = Modifier.size(18.dp),
      )
    }
  }
}

@Composable
private fun LibraryTabPill(
  label: String,
  selected: Boolean,
  testTag: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val libColors = rememberLibraryPanelColors()

  Box(
    modifier =
      modifier
        .minimumInteractiveComponentSize()
        .height(44.dp)
        .neumorphicButton(
          isPressed = selected,
          shape = RoundedCornerShape(50),
          elevation = 2.5.dp,
          blurRadius = 5.dp,
          containerColor = libColors.raisedSolid,
          pressedContainerColor = libColors.recessedSolid,
          accentGradient = if (!selected) libColors.raisedBrush else null,
          lightShadowColor = libColors.lightShadow,
          darkShadowColor = libColors.darkShadow,
          borderColor = if (selected) libColors.borderRecessed else libColors.borderRaised,
        )
        .clickable(onClick = onClick)
        .padding(horizontal = 4.dp)
        .testTag(testTag),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
      color = if (selected) libColors.textPrimary else libColors.textSecondary,
      maxLines = 1,
      softWrap = false,
      overflow = TextOverflow.Ellipsis,
      textAlign = TextAlign.Center,
    )
  }
}

@Composable
private fun AllTracksTabContent(
  tracks: List<TrackEntity>,
  hasAudioPermission: Boolean,
  isScanning: Boolean,
  searchQuery: String,
  currentTrackId: Long?,
  isPlaying: Boolean,
  progressFraction: Float,
  onRequestPermissionAndScan: () -> Unit,
  onPlayOrToggleTrack: (TrackEntity, List<TrackEntity>) -> Unit,
  onToggleFavorite: (TrackEntity) -> Unit,
  onAddToPlaylist: (TrackEntity) -> Unit,
  onDeleteTrack: (TrackEntity) -> Unit,
) {
  val libColors = rememberLibraryPanelColors()
  val filtered =
    remember(tracks, searchQuery) {
      tracks.filter { matchesSearchQuery(searchQuery, it.title, it.artist) }
    }

  Column(modifier = Modifier.fillMaxSize()) {
    if (!hasAudioPermission) {
      Column(
        modifier =
          Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
            .neumorphicButton(
              isPressed = false,
              shape = RoundedCornerShape(22.dp),
              elevation = 3.dp,
              blurRadius = 6.dp,
              containerColor = libColors.raisedSolid,
              accentGradient = libColors.raisedBrush,
              lightShadowColor = libColors.lightShadow,
              darkShadowColor = libColors.darkShadow,
              borderColor = libColors.borderRaised,
            )
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Icon(
          imageVector = ImageVector.vectorResource(R.drawable.ic_mat_folder_open),
          contentDescription = null,
          tint = libColors.textPrimary,
          modifier = Modifier.size(28.dp),
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
          text = stringResource(R.string.player_permission_rationale),
          style = MaterialTheme.typography.bodyMedium,
          color = libColors.textPrimary,
          textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(12.dp))
        PurpleActionPillButton(
          label = stringResource(R.string.library_grant_permission_button),
          icon = ImageVector.vectorResource(R.drawable.ic_mat_folder_open),
          testTag = "grant_audio_permission_button",
          isLoading = isScanning,
          onClick = onRequestPermissionAndScan,
        )
      }
    } else if (tracks.isEmpty()) {
      Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
      ) {
        LibraryEmptyState(
          icon = ImageVector.vectorResource(R.drawable.ic_mat_music_note),
          title = stringResource(R.string.library_all_empty_title),
          subtitle = stringResource(R.string.library_all_empty_hint),
          modifier = Modifier.weight(1f),
        )
        PurpleActionPillButton(
          label = stringResource(R.string.player_scan_device_button),
          icon = Icons.Rounded.Refresh,
          testTag = "scan_audio_button",
          isLoading = isScanning,
          onClick = onRequestPermissionAndScan,
        )
        Spacer(modifier = Modifier.height(24.dp))
      }
      return
    }

    if (filtered.isEmpty() && tracks.isNotEmpty()) {
      LibraryEmptyState(
        icon = Icons.Rounded.Search,
        title = stringResource(R.string.library_search_empty),
        subtitle = stringResource(R.string.library_search_empty_hint),
      )
    } else {
      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (hasAudioPermission) {
          item(key = "rescan_header_row") {
            Row(
              modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp),
              horizontalArrangement = Arrangement.End,
            ) {
              PurpleActionPillButton(
                label = stringResource(R.string.library_rescan_button),
                icon = Icons.Rounded.Refresh,
                testTag = "scan_audio_button",
                isLoading = isScanning,
                onClick = onRequestPermissionAndScan,
              )
            }
          }
        }

        items(filtered, key = { it.id }) { track ->
          val isCurrent = track.id == currentTrackId
          TrackRowCard(
            track = track,
            isCurrentTrack = isCurrent,
            isPlaying = isPlaying,
            progressFraction = if (isCurrent) progressFraction else 0f,
            onPlayPauseClick = { onPlayOrToggleTrack(track, filtered) },
            onFavoriteClick = { onToggleFavorite(track) },
            onAddToPlaylistClick = { onAddToPlaylist(track) },
            onDeleteClick = { onDeleteTrack(track) },
          )
        }
      }
    }
  }
}

@Composable
private fun FavoritesTabContent(
  tracks: List<TrackEntity>,
  searchQuery: String,
  currentTrackId: Long?,
  isPlaying: Boolean,
  progressFraction: Float,
  onPlayOrToggleTrack: (TrackEntity, List<TrackEntity>) -> Unit,
  onToggleFavorite: (TrackEntity) -> Unit,
  onAddToPlaylist: (TrackEntity) -> Unit,
  onDeleteTrack: (TrackEntity) -> Unit,
) {
  val filtered =
    remember(tracks, searchQuery) {
      tracks.filter { matchesSearchQuery(searchQuery, it.title, it.artist) }
    }

  if (filtered.isEmpty()) {
    LibraryEmptyState(
      icon = Icons.Rounded.FavoriteBorder,
      title =
        if (searchQuery.isNotBlank()) stringResource(R.string.library_search_empty)
        else stringResource(R.string.library_favorites_empty_title),
      subtitle = stringResource(R.string.library_favorites_empty_hint),
    )
  } else {
    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      items(filtered, key = { "fav_${it.id}" }) { track ->
        val isCurrent = track.id == currentTrackId
        TrackRowCard(
          track = track,
          isCurrentTrack = isCurrent,
          isPlaying = isPlaying,
          progressFraction = if (isCurrent) progressFraction else 0f,
          onPlayPauseClick = { onPlayOrToggleTrack(track, filtered) },
          onFavoriteClick = { onToggleFavorite(track) },
          onAddToPlaylistClick = { onAddToPlaylist(track) },
          onDeleteClick = { onDeleteTrack(track) },
        )
      }
    }
  }
}
