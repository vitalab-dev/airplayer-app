package dev.vitalab.airplayer.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.vitalab.airplayer.BuildConfig
import dev.vitalab.airplayer.R
import dev.vitalab.airplayer.ui.theme.AirTheme
import dev.vitalab.airplayer.ui.theme.ThemeMode
import dev.vitalab.airplayer.ui.theme.neumorphicButton
import dev.vitalab.airplayer.ui.theme.neumorphicSurface

@Immutable
private data class ChangelogEntry(
  val title: String,
  val description: String,
)

@Composable
fun SettingsScreen(
  viewModel: SettingsViewModel,
  onNavigateBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val prefs by viewModel.preferences.collectAsStateWithLifecycle()
  val isBackupBusy by viewModel.isBackupBusy.collectAsStateWithLifecycle()
  val colors = AirTheme.colors
  val snackbarHostState = remember { SnackbarHostState() }

  var changelogExpanded by rememberSaveable { mutableStateOf(false) }
  var showPrivacyDialog by rememberSaveable { mutableStateOf(false) }

  val exportLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) {
      uri ->
      if (uri != null) {
        viewModel.exportBackup(uri)
      }
    }

  val importLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        viewModel.importBackup(uri)
      }
    }

  LaunchedEffect(Unit) {
    viewModel.backupEvents.collect { event ->
      val msgRes =
        when (event) {
          BackupUiEvent.ExportSuccess -> R.string.settings_backup_export_success
          BackupUiEvent.ExportError -> R.string.settings_backup_export_error
          BackupUiEvent.ImportSuccess -> R.string.settings_backup_import_success
          BackupUiEvent.ImportError -> R.string.settings_backup_import_error
        }
      snackbarHostState.showSnackbar(context.getString(msgRes))
    }
  }

  val chevronRotation by
    animateFloatAsState(
      targetValue = if (changelogExpanded) 180f else 0f,
      label = "changelog_chevron_rotation",
    )

  val changelogEntries =
    listOf(
      ChangelogEntry(
        title = stringResource(R.string.changelog_v1_0_0_title),
        description = stringResource(R.string.changelog_v1_0_0_body),
      ),
    )

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(AirTheme.backgroundBrush)
        .windowInsetsPadding(WindowInsets.safeDrawing),
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .widthIn(max = 600.dp)
          .align(Alignment.TopCenter),
    ) {
      // Top Header
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          modifier =
            Modifier
              .minimumInteractiveComponentSize()
              .size(48.dp)
              .neumorphicButton(
                isPressed = false,
                shape = CircleShape,
                elevation = 2.5.dp,
                blurRadius = 5.5.dp,
              )
              .clickable(onClick = onNavigateBack)
              .testTag("back_button"),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = stringResource(R.string.cd_back_button),
            tint = colors.textPrimary,
            modifier = Modifier.size(22.dp),
          )
        }

        Spacer(modifier = Modifier.width(16.dp))

        Text(
          text = stringResource(R.string.settings_title),
          style = MaterialTheme.typography.headlineMedium,
          color = colors.textPrimary,
        )
      }

      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
      ) {
        // 1. Theme Selector Section
        item(key = "theme_section") {
          Column(
            modifier =
              Modifier
                .fillMaxWidth()
                .neumorphicSurface(
                  shape = RoundedCornerShape(24.dp),
                  elevation = 3.dp,
                  blurRadius = 6.5.dp,
                )
                .padding(18.dp),
          ) {
            SectionHeader(
              icon = ImageVector.vectorResource(R.drawable.ic_mat_palette),
              title = stringResource(R.string.settings_theme_section),
            )
            Spacer(modifier = Modifier.height(16.dp))
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              ThemePillButton(
                label = stringResource(R.string.settings_theme_light),
                icon = ImageVector.vectorResource(R.drawable.ic_mat_light_mode),
                selected = prefs.themeMode == ThemeMode.LIGHT,
                testTag = "theme_light_button",
                onClick = { viewModel.setThemeMode(ThemeMode.LIGHT) },
                modifier = Modifier.weight(1f),
              )
              ThemePillButton(
                label = stringResource(R.string.settings_theme_dark),
                icon = ImageVector.vectorResource(R.drawable.ic_mat_dark_mode),
                selected = prefs.themeMode == ThemeMode.DARK,
                testTag = "theme_dark_button",
                onClick = { viewModel.setThemeMode(ThemeMode.DARK) },
                modifier = Modifier.weight(1f),
              )
              ThemePillButton(
                label = stringResource(R.string.settings_theme_system),
                icon = ImageVector.vectorResource(R.drawable.ic_mat_contrast),
                selected = prefs.themeMode == ThemeMode.SYSTEM,
                testTag = "theme_system_button",
                onClick = { viewModel.setThemeMode(ThemeMode.SYSTEM) },
                modifier = Modifier.weight(1f),
              )
            }
          }
        }

        // 2. SAF Backup Section
        item(key = "backup_section") {
          Column(
            modifier =
              Modifier
                .fillMaxWidth()
                .neumorphicSurface(
                  shape = RoundedCornerShape(24.dp),
                  elevation = 3.dp,
                  blurRadius = 6.5.dp,
                )
                .padding(18.dp),
          ) {
            SectionHeader(
              icon = ImageVector.vectorResource(R.drawable.ic_mat_storage),
              title = stringResource(R.string.settings_backup_section),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
              text = stringResource(R.string.settings_backup_description),
              style = MaterialTheme.typography.bodyMedium,
              color = colors.textSecondary,
            )
            Spacer(modifier = Modifier.height(16.dp))
            Column(
              modifier = Modifier.fillMaxWidth(),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              ActionPillButton(
                label = stringResource(R.string.settings_export_json),
                icon = ImageVector.vectorResource(R.drawable.ic_mat_upload_file),
                testTag = "export_json_button",
                enabled = !isBackupBusy,
                isLoading = isBackupBusy,
                onClick = { exportLauncher.launch("airplayer_backup.json") },
                modifier = Modifier.fillMaxWidth(),
              )
              ActionPillButton(
                label = stringResource(R.string.settings_import_json),
                icon = ImageVector.vectorResource(R.drawable.ic_mat_download),
                testTag = "import_json_button",
                enabled = !isBackupBusy,
                isLoading = false,
                onClick = { importLauncher.launch(arrayOf("application/json")) },
                modifier = Modifier.fillMaxWidth(),
              )
            }
          }
        }

        // 3. Collapsible Changelog Section (Collapsed by default, newest to oldest)
        item(key = "changelog_section") {
          Column(
            modifier =
              Modifier
                .fillMaxWidth()
                .neumorphicSurface(
                  shape = RoundedCornerShape(24.dp),
                  elevation = 3.dp,
                  blurRadius = 6.5.dp,
                )
                .padding(18.dp),
          ) {
            Row(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .minimumInteractiveComponentSize()
                  .clickable { changelogExpanded = !changelogExpanded }
                  .testTag("changelog_toggle"),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              SectionHeader(
                icon = ImageVector.vectorResource(R.drawable.ic_mat_history),
                title = stringResource(R.string.settings_changelog_section),
              )
              Icon(
                imageVector = ImageVector.vectorResource(R.drawable.ic_mat_expand_more),
                contentDescription =
                  if (changelogExpanded) {
                    stringResource(R.string.settings_changelog_toggle_collapse)
                  } else {
                    stringResource(R.string.settings_changelog_toggle_expand)
                  },
                tint = colors.textSecondary,
                modifier =
                  Modifier
                    .size(24.dp)
                    .graphicsLayer { rotationZ = chevronRotation },
              )
            }

            AnimatedVisibility(
              visible = changelogExpanded,
              enter = expandVertically() + fadeIn(),
              exit = shrinkVertically() + fadeOut(),
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                changelogEntries.forEachIndexed { index, entry ->
                  if (index > 0) {
                    HorizontalDivider(
                      color = colors.textSecondary.copy(alpha = 0.16f),
                      thickness = 1.dp,
                    )
                  }
                  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                      text = entry.title,
                      style = MaterialTheme.typography.titleSmall,
                      fontWeight = FontWeight.SemiBold,
                      color = colors.accent,
                    )
                    Text(
                      text = entry.description,
                      style = MaterialTheme.typography.bodyMedium,
                      color = colors.textSecondary,
                    )
                  }
                }
              }
            }
          }
        }

        // 4. About Card • vitalab-dev
        item(key = "about_section") {
          Column(
            modifier =
              Modifier
                .fillMaxWidth()
                .neumorphicSurface(
                  shape = RoundedCornerShape(24.dp),
                  elevation = 3.dp,
                  blurRadius = 6.5.dp,
                )
                .padding(18.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Box(
                modifier =
                  Modifier
                    .size(44.dp)
                    .neumorphicSurface(
                      shape = RoundedCornerShape(14.dp),
                      elevation = 2.5.dp,
                      blurRadius = 5.dp,
                      containerColor = colors.surfaceElevated,
                    ),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = ImageVector.vectorResource(R.drawable.ic_mat_graphic_eq),
                  contentDescription = null,
                  tint = colors.accent,
                  modifier = Modifier.size(24.dp),
                )
              }
              Column {
                Text(
                  text = stringResource(R.string.settings_about_section),
                  style = MaterialTheme.typography.titleMedium,
                  color = colors.textPrimary,
                )
                Text(
                  text = "${stringResource(R.string.settings_about_version_label)} ${BuildConfig.VERSION_NAME}",
                  style = MaterialTheme.typography.labelSmall,
                  color = colors.textSecondary,
                )
              }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = stringResource(R.string.settings_about_guide_title),
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary,
              )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
              text = stringResource(R.string.settings_about_guide_body),
              style = MaterialTheme.typography.bodyMedium,
              color = colors.textSecondary,
            )

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(
              color = colors.textSecondary.copy(alpha = 0.16f),
              thickness = 1.dp,
            )
            Spacer(modifier = Modifier.height(12.dp))

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = stringResource(R.string.settings_about_developer_label),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
              )
              Text(
                text = stringResource(R.string.settings_about_developer_value),
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary,
              )
            }

            Spacer(modifier = Modifier.height(16.dp))

            ActionPillButton(
              label = stringResource(R.string.settings_privacy_policy_button),
              icon = ImageVector.vectorResource(R.drawable.ic_mat_privacy_tip),
              testTag = "privacy_policy_button",
              onClick = { showPrivacyDialog = true },
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }
      }
    }

    SnackbarHost(
      hostState = snackbarHostState,
      modifier =
        Modifier
          .align(Alignment.BottomCenter)
          .widthIn(max = 600.dp)
          .padding(horizontal = 20.dp, vertical = 16.dp),
    ) { data ->
      Snackbar(
        snackbarData = data,
        containerColor = colors.dialogSurface,
        contentColor = colors.textPrimary,
        shape = RoundedCornerShape(16.dp),
      )
    }
  }

  if (showPrivacyDialog) {
    AlertDialog(
      onDismissRequest = { showPrivacyDialog = false },
      containerColor = colors.dialogSurface,
      titleContentColor = colors.textPrimary,
      textContentColor = colors.textSecondary,
      icon = {
        Icon(
          imageVector = ImageVector.vectorResource(R.drawable.ic_mat_privacy_tip),
          contentDescription = null,
          tint = colors.accent,
        )
      },
      title = {
        Text(
          text = stringResource(R.string.privacy_policy_title),
          style = MaterialTheme.typography.titleLarge,
        )
      },
      text = {
        Text(
          text = stringResource(R.string.privacy_policy_body),
          style = MaterialTheme.typography.bodyMedium,
        )
      },
      confirmButton = {
        TextButton(
          onClick = { showPrivacyDialog = false },
          modifier = Modifier.testTag("privacy_dialog_close_button"),
        ) {
          Text(
            text = stringResource(R.string.dialog_close),
            color = colors.accent,
            style = MaterialTheme.typography.labelLarge,
          )
        }
      },
    )
  }
}

@Composable
private fun SectionHeader(
  icon: ImageVector,
  title: String,
) {
  val colors = AirTheme.colors
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = colors.accent,
      modifier = Modifier.size(20.dp),
    )
    Text(
      text = title,
      style = MaterialTheme.typography.titleMedium,
      color = colors.textPrimary,
    )
  }
}

@Composable
private fun ThemePillButton(
  label: String,
  icon: ImageVector,
  selected: Boolean,
  testTag: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = AirTheme.colors
  val tint = if (selected) colors.accent else colors.textSecondary
  Box(
    modifier =
      modifier
        .minimumInteractiveComponentSize()
        .height(52.dp)
        .neumorphicButton(
          isPressed = selected,
          shape = RoundedCornerShape(50),
          elevation = 2.5.dp,
          blurRadius = 5.5.dp,
        )
        .clickable(onClick = onClick)
        .padding(horizontal = 8.dp)
        .testTag(testTag),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = tint,
        modifier = Modifier.size(16.dp),
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        color = if (selected) colors.accent else colors.textPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun ActionPillButton(
  label: String,
  icon: ImageVector,
  testTag: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  isLoading: Boolean = false,
) {
  val colors = AirTheme.colors
  Box(
    modifier =
      modifier
        .minimumInteractiveComponentSize()
        .height(48.dp)
        .neumorphicButton(
          isPressed = false,
          shape = RoundedCornerShape(50),
          elevation = 2.5.dp,
          blurRadius = 5.5.dp,
        )
        .clickable(enabled = enabled, onClick = onClick)
        .padding(horizontal = 12.dp)
        .testTag(testTag),
    contentAlignment = Alignment.Center,
  ) {
    if (isLoading) {
      CircularProgressIndicator(
        modifier = Modifier.size(20.dp),
        strokeWidth = 2.dp,
        color = colors.accent,
      )
    } else {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = colors.accent,
          modifier = Modifier.size(18.dp),
        )
        Text(
          text = label,
          style = MaterialTheme.typography.labelLarge,
          color = colors.textPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}
