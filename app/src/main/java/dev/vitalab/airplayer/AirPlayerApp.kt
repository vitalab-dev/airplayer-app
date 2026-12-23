package dev.vitalab.airplayer

import android.app.Application
import dev.vitalab.airplayer.data.backup.BackupManager
import dev.vitalab.airplayer.data.db.AirDatabase
import dev.vitalab.airplayer.data.prefs.UserPreferencesRepository
import dev.vitalab.airplayer.player.AudioEffectsManager
import dev.vitalab.airplayer.player.PlayerController

class AppContainer(application: Application) {
  val database: AirDatabase by lazy { AirDatabase.getInstance(application) }
  val preferencesRepository: UserPreferencesRepository by lazy {
    UserPreferencesRepository(application)
  }
  val audioEffectsManager: AudioEffectsManager by lazy { AudioEffectsManager() }
  val backupManager: BackupManager by lazy {
    BackupManager(
      context = application,
      database = database,
      preferencesRepository = preferencesRepository,
      audioEffectsManager = audioEffectsManager,
    )
  }
  val playerController: PlayerController by lazy {
    PlayerController(
      context = application,
      database = database,
      preferencesRepository = preferencesRepository,
      audioEffectsManager = audioEffectsManager,
    )
  }
}

class AirPlayerApp : Application() {
  lateinit var container: AppContainer
    private set

  override fun onCreate() {
    super.onCreate()
    container = AppContainer(this)
  }
}
