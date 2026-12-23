package dev.vitalab.airplayer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import dev.vitalab.airplayer.data.prefs.UserPreferences
import dev.vitalab.airplayer.ui.navigation.MainPlayerRoute
import dev.vitalab.airplayer.ui.navigation.SettingsRoute
import dev.vitalab.airplayer.ui.player.MainPlayerScreen
import dev.vitalab.airplayer.ui.player.MainPlayerViewModel
import dev.vitalab.airplayer.ui.settings.SettingsScreen
import dev.vitalab.airplayer.ui.settings.SettingsViewModel
import dev.vitalab.airplayer.ui.theme.AirPlayerTheme

class MainActivity : ComponentActivity() {

  private val appContainer: AppContainer
    get() = (application as AirPlayerApp).container

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    setContent {
      val userPrefs by
        appContainer.preferencesRepository.preferencesFlow.collectAsStateWithLifecycle(
          initialValue = UserPreferences(),
        )

      AirPlayerTheme(themeMode = userPrefs.themeMode) {
        val navController = rememberNavController()

        NavHost(
          navController = navController,
          startDestination = MainPlayerRoute,
          enterTransition = {
            slideIntoContainer(
              towards = AnimatedContentTransitionScope.SlideDirection.Start,
              animationSpec = tween(240),
            ) + fadeIn(tween(200))
          },
          exitTransition = {
            slideOutOfContainer(
              towards = AnimatedContentTransitionScope.SlideDirection.Start,
              animationSpec = tween(240),
            ) + fadeOut(tween(180))
          },
          popEnterTransition = {
            slideIntoContainer(
              towards = AnimatedContentTransitionScope.SlideDirection.End,
              animationSpec = tween(240),
            ) + fadeIn(tween(200))
          },
          popExitTransition = {
            slideOutOfContainer(
              towards = AnimatedContentTransitionScope.SlideDirection.End,
              animationSpec = tween(240),
            ) + fadeOut(tween(180))
          },
        ) {
          composable<MainPlayerRoute> {
            val vm: MainPlayerViewModel =
              viewModel(factory = MainPlayerViewModel.Factory(appContainer.playerController))
            MainPlayerScreen(
              viewModel = vm,
              onOpenSettings = { navController.navigate(SettingsRoute) },
            )
          }

          composable<SettingsRoute> {
            val vm: SettingsViewModel =
              viewModel(
                factory =
                  SettingsViewModel.Factory(
                    appContainer.preferencesRepository,
                    appContainer.backupManager,
                  )
              )
            SettingsScreen(
              viewModel = vm,
              onNavigateBack = { navController.popBackStack() },
            )
          }
        }
      }
    }
  }

  override fun onStart() {
    super.onStart()
    appContainer.playerController.connect()
  }

  override fun onStop() {
    appContainer.playerController.disconnect()
    super.onStop()
  }
}
