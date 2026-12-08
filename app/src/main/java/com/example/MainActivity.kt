package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.AppLanguage
import com.example.model.ControlConfig
import com.example.model.GraphicsQuality
import com.example.ui.AppScreen
import com.example.ui.MainViewModel
import com.example.ui.fight.FightArenaScreen
import com.example.ui.menu.MainMenuScreen
import com.example.ui.screens.*
import com.example.ui.theme.MmaIronFistsTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    WindowCompat.setDecorFitsSystemWindows(window, false)
    window.decorView.post {
      val controller = WindowInsetsControllerCompat(window, window.decorView)
      controller.hide(WindowInsetsCompat.Type.systemBars())
      controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }

    setContent {
      MmaIronFistsApp()
    }
  }
}

@Composable
fun MmaIronFistsApp(vm: MainViewModel = viewModel()) {
  val currentScreen by vm.currentScreen.collectAsStateWithLifecycle()
  val profile by vm.profile.collectAsStateWithLifecycle()
  val career by vm.career.collectAsStateWithLifecycle()
  val settings by vm.settings.collectAsStateWithLifecycle()
  val achievements by vm.achievements.collectAsStateWithLifecycle()
  val tournament by vm.tournament.collectAsStateWithLifecycle()
  val allFighters by vm.allFighters.collectAsStateWithLifecycle()
  val language by vm.language.collectAsStateWithLifecycle()
  val strings by vm.strings.collectAsStateWithLifecycle()
  val selectedP1Id by vm.selectedP1Id.collectAsStateWithLifecycle()
  val selectedP2Id by vm.selectedP2Id.collectAsStateWithLifecycle()
  val selectedArena by vm.selectedArena.collectAsStateWithLifecycle()
  val activeMatch by vm.activeMatch.collectAsStateWithLifecycle()
  val toastMessage by vm.toastMessage.collectAsStateWithLifecycle()

  val isPersian = language == AppLanguage.FA
  val graphicsQuality = remember(settings.graphicsQuality) {
    runCatching { GraphicsQuality.valueOf(settings.graphicsQuality) }.getOrDefault(GraphicsQuality.MEDIUM)
  }
  val controlConfig = remember(settings) {
    ControlConfig(
      scale = settings.controlScale,
      sensitivity = settings.controlSensitivity,
      swapHands = settings.swapHands,
      showHints = settings.showHints,
    )
  }

  val snackbarHostState = remember { SnackbarHostState() }
  LaunchedEffect(toastMessage) {
    val msg = toastMessage ?: return@LaunchedEffect
    snackbarHostState.showSnackbar(msg)
    vm.clearToast()
  }

  MmaIronFistsTheme(isPersian = isPersian) {
    Scaffold(
      snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
      modifier = Modifier.fillMaxSize(),
    ) { _ ->
      Box(modifier = Modifier.fillMaxSize()) {
        Crossfade(targetState = currentScreen, label = "screen_transition") { screen ->
          when (screen) {
            AppScreen.MAIN_MENU -> MainMenuScreen(
              strings = strings,
              language = language,
              profile = profile,
              graphicsQuality = graphicsQuality,
              onNavigate = { vm.navigateTo(it) },
              onToggleLanguage = { vm.setLanguage(it) },
            )
            AppScreen.QUICK_FIGHT -> QuickFightSetupScreen(
              strings = strings,
              isPersian = isPersian,
              profile = profile,
              fighters = allFighters,
              selectedP1Id = selectedP1Id,
              selectedP2Id = selectedP2Id,
              selectedArena = selectedArena,
              graphicsQuality = graphicsQuality,
              isFighterUnlocked = vm::isFighterUnlocked,
              isArenaUnlocked = vm::isArenaUnlocked,
              onSelectP1 = vm::selectP1,
              onSelectP2 = vm::selectP2,
              onSelectArena = vm::selectArena,
              onStartFight = vm::startQuickFight,
              onBack = vm::popBack,
            )
            AppScreen.FIGHTER_SELECT -> FighterSelectScreen(
              strings = strings,
              isPersian = isPersian,
              profile = profile,
              fighters = allFighters,
              selectedP1Id = selectedP1Id,
              graphicsQuality = graphicsQuality,
              isFighterUnlocked = vm::isFighterUnlocked,
              onSelectFighter = vm::selectP1,
              onUnlockFighter = vm::unlockFighter,
              onBack = vm::popBack,
            )
            AppScreen.CREATE_FIGHTER -> CreateFighterScreen(
              strings = strings,
              isPersian = isPersian,
              profile = profile,
              graphicsQuality = graphicsQuality,
              onSaveFighter = vm::saveCustomFighter,
              onBack = vm::popBack,
            )
            AppScreen.CAREER -> CareerModeScreen(
              strings = strings,
              isPersian = isPersian,
              profile = profile,
              career = career,
              customFighters = allFighters,
              onStartCareer = vm::startCareer,
              onLaunchFight = vm::launchCareerFight,
              onOpenTraining = { vm.navigateTo(AppScreen.TRAINING_CAMP) },
              onRest = vm::restCareerAndGym,
              onRetire = vm::retireCareer,
              onResetCareer = vm::resetCareer,
              onBack = vm::popBack,
            )
            AppScreen.TRAINING_CAMP -> TrainingCampScreen(
              strings = strings,
              isPersian = isPersian,
              profile = profile,
              career = career,
              onPerformDrill = vm::performTrainingDrill,
              onUpgradeGym = vm::upgradeGym,
              onRest = vm::restCareerAndGym,
              onEnterSparringRing = vm::startTrainingSparring,
              onBack = vm::popBack,
            )
            AppScreen.TOURNAMENT -> TournamentScreen(
              strings = strings,
              isPersian = isPersian,
              profile = profile,
              tournament = tournament,
              fighters = allFighters,
              selectedP1Id = selectedP1Id,
              onStartNewTournament = vm::startNewTournament,
              onLaunchNextBout = vm::launchNextTournamentFight,
              onBack = vm::popBack,
            )
            AppScreen.CHAMPIONSHIP -> ChampionshipScreen(
              strings = strings,
              isPersian = isPersian,
              profile = profile,
              fighters = allFighters,
              selectedP1Id = selectedP1Id,
              onLaunchTitleBout = vm::launchChampionshipBout,
              onBack = vm::popBack,
            )
            AppScreen.WIFI_MULTIPLAYER -> WifiMultiplayerScreen(
              strings = strings,
              isPersian = isPersian,
              profile = profile,
              fighters = allFighters,
              selectedP1Id = selectedP1Id,
              wifiManager = vm.wifiManager,
              onLaunchWifiMatch = vm::launchWifiMatch,
              onBack = vm::popBack,
            )
            AppScreen.SHOP -> FighterShopScreen(
              strings = strings,
              isPersian = isPersian,
              profile = profile,
              fighters = allFighters,
              isFighterUnlocked = vm::isFighterUnlocked,
              isArenaUnlocked = vm::isArenaUnlocked,
              onUnlockFighter = vm::unlockFighter,
              onUnlockArena = vm::unlockArena,
              onBuyOrEquipGear = vm::buyOrEquipEquipment,
              onBack = vm::popBack,
            )
            AppScreen.ACHIEVEMENTS -> AchievementsScreen(
              strings = strings,
              isPersian = isPersian,
              profile = profile,
              achievements = achievements,
              onClaimAchievement = vm::claimAchievement,
              onClaimDaily = vm::claimDailyMissions,
              onBack = vm::popBack,
            )
            AppScreen.STATISTICS -> StatisticsScreen(
              strings = strings,
              profile = profile,
              onBack = vm::popBack,
            )
            AppScreen.SETTINGS -> SettingsScreen(
              strings = strings,
              isPersian = isPersian,
              profile = profile,
              settings = settings,
              onUpdateSettings = vm::updateSettings,
              onExportBackup = vm::exportBackup,
              onImportBackup = vm::importBackup,
              onShowToast = vm::showToast,
              onBack = vm::popBack,
            )
            AppScreen.FIGHT_ARENA -> {
              val matchCfg = activeMatch
              if (matchCfg != null) {
                FightArenaScreen(
                  config = matchCfg,
                  strings = strings,
                  isPersian = isPersian,
                  graphicsQuality = graphicsQuality,
                  controlConfig = controlConfig,
                  soundEngine = vm.soundEngine,
                  wifiManager = vm.wifiManager,
                  onMatchFinished = vm::onMatchFinished,
                  onExitToMenu = {
                    if (matchCfg.isWifiHost || matchCfg.isWifiGuest) {
                      vm.wifiManager.disconnect()
                    }
                    vm.popBack()
                  },
                )
              }
            }
          }
        }
      }
    }
  }
}
