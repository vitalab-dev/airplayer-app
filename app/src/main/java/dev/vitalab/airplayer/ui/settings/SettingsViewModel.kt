package dev.vitalab.airplayer.ui.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import dev.vitalab.airplayer.data.backup.BackupManager
import dev.vitalab.airplayer.data.prefs.UserPreferences
import dev.vitalab.airplayer.data.prefs.UserPreferencesRepository
import dev.vitalab.airplayer.ui.theme.ThemeMode
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface BackupUiEvent {
  data object ExportSuccess : BackupUiEvent
  data object ExportError : BackupUiEvent
  data object ImportSuccess : BackupUiEvent
  data object ImportError : BackupUiEvent
}

class SettingsViewModel(
  private val preferencesRepository: UserPreferencesRepository,
  private val backupManager: BackupManager,
) : ViewModel() {

  val preferences: StateFlow<UserPreferences> =
    preferencesRepository.preferencesFlow.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = UserPreferences(),
    )

  private val _isBackupBusy = MutableStateFlow(false)
  val isBackupBusy: StateFlow<Boolean> = _isBackupBusy.asStateFlow()

  private val _backupEvents = MutableSharedFlow<BackupUiEvent>()
  val backupEvents: SharedFlow<BackupUiEvent> = _backupEvents.asSharedFlow()

  fun setThemeMode(mode: ThemeMode) {
    viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
  }

  fun exportBackup(uri: Uri) {
    if (_isBackupBusy.value) return
    viewModelScope.launch {
      _isBackupBusy.value = true
      val result = backupManager.exportToUri(uri)
      _isBackupBusy.value = false
      _backupEvents.emit(
        if (result.isSuccess) BackupUiEvent.ExportSuccess else BackupUiEvent.ExportError
      )
    }
  }

  fun importBackup(uri: Uri) {
    if (_isBackupBusy.value) return
    viewModelScope.launch {
      _isBackupBusy.value = true
      val result = backupManager.importFromUri(uri)
      _isBackupBusy.value = false
      _backupEvents.emit(
        if (result.isSuccess) BackupUiEvent.ImportSuccess else BackupUiEvent.ImportError
      )
    }
  }

  class Factory(
    private val preferencesRepository: UserPreferencesRepository,
    private val backupManager: BackupManager,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      return SettingsViewModel(preferencesRepository, backupManager) as T
    }
  }
}
