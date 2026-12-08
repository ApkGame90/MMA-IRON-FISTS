package com.example.ui.fight

import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.FightSoundEngine
import com.example.combat.*
import com.example.engine3d.*
import com.example.i18n.LocalizedStrings
import com.example.model.*
import com.example.multiplayer.LocalWifiMultiplayerManager
import com.example.multiplayer.WifiConnStatus
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

data class MatchConfig(
  val mode: GameModeType,
  val fighter1: FighterProfile,
  val fighter2: FighterProfile,
  val arenaId: ArenaId,
  val totalRounds: Int = 3,
  val difficulty: AiDifficulty = AiDifficulty.NORMAL,
  val isSameDevice2P: Boolean = false,
  val isWifiHost: Boolean = false,
  val isWifiGuest: Boolean = false,
  val p1IsChampion: Boolean = false,
  val p2IsChampion: Boolean = false,
  val championshipDivision: WeightDivision? = null,
)

data class MatchResultSummary(
  val playerWon: Boolean,
  val method: MatchMethod,
  val strikesLanded: Int,
  val takedownsLanded: Int,
  val coinsEarned: Int,
  val xpEarned: Int,
  val mode: GameModeType,
  val opponent: FighterProfile,
  val championshipDivision: WeightDivision?,
)

@Composable
fun FightArenaScreen(
  config: MatchConfig,
  strings: LocalizedStrings,
  isPersian: Boolean,
  graphicsQuality: GraphicsQuality,
  controlConfig: ControlConfig,
  soundEngine: FightSoundEngine,
  wifiManager: LocalWifiMultiplayerManager,
  onMatchFinished: (MatchResultSummary) -> Unit,
  onExitToMenu: () -> Unit,
) {
  var paused by remember { mutableStateOf(false) }
  var resultRecorded by remember { mutableStateOf(false) }
  var restartSeed by remember { mutableIntStateOf(0) }

  val p1Buffer = remember { LiveInputBuffer() }
  val p2Buffer = remember(config.isSameDevice2P) { if (config.isSameDevice2P) LiveInputBuffer() else null }

  val sim = remember(config, restartSeed) {
    CombatSimulation(
      p1Profile = config.fighter1,
      p2Profile = config.fighter2,
      totalRounds = config.totalRounds,
      roundDurationSec = 90f,
      isTrainingMode = config.mode == GameModeType.TRAINING,
      soundEngine = soundEngine,
    )
  }
  val ai = remember(config, restartSeed) { FighterAiController(config.difficulty) }

  var snapshot by remember(sim) { mutableStateOf(sim.step(0.016f, CombatInput(), CombatInput())) }
  val lobbyState by wifiManager.lobby.collectAsState()
  val remoteNetState by wifiManager.remoteState.collectAsState()
  val remoteGuestInput by wifiManager.remoteInput.collectAsState()

  BackHandler {
    paused = !paused
  }

  // Main 60Hz Simulation Loop (or Guest network sync)
  LaunchedEffect(sim, paused, config.isWifiGuest) {
    var lastNs = System.nanoTime()
    var netCounter = 0
    while (isActive) {
      val nowNs = System.nanoTime()
      val dt = ((nowNs - lastNs) / 1_000_000_000f).coerceIn(0.004f, 0.045f)
      lastNs = nowNs

      if (!paused) {
        if (config.isWifiGuest) {
          val localIn = p1Buffer.consumeFrame()
          netCounter++
          if (netCounter % 2 == 0) {
            wifiManager.sendGuestInput(localIn)
          }
          remoteNetState?.let { ns ->
            val p1Pose = FighterPoseAnimator.computePose(ns.p1X, 0f, ns.p1Facing, ns.p1Action, ns.p1Progress, config.fighter1.style, nowNs / 1e9f)
            val p2Pose = FighterPoseAnimator.computePose(ns.p2X, 0f, ns.p2Facing, ns.p2Action, ns.p2Progress, config.fighter2.style, nowNs / 1e9f)
            val winBool = when (ns.winnerIsP1) { 1 -> true; 0 -> false; else -> null }
            val method = if (ns.methodOrdinal in MatchMethod.entries.indices) MatchMethod.entries[ns.methodOrdinal] else null
            snapshot = FightSnapshot(
              p1 = snapshot.p1.copy(x = ns.p1X, facing = ns.p1Facing, health = ns.p1Health, headHealth = ns.p1Head, bodyHealth = ns.p1Body, legHealth = ns.p1Leg, stamina = ns.p1Stamina, action = ns.p1Action, groundPos = ns.p1Ground),
              p2 = snapshot.p2.copy(x = ns.p2X, facing = ns.p2Facing, health = ns.p2Health, headHealth = ns.p2Head, bodyHealth = ns.p2Body, legHealth = ns.p2Leg, stamina = ns.p2Stamina, action = ns.p2Action, groundPos = ns.p2Ground),
              pose1 = p1Pose,
              pose2 = p2Pose,
              phase = ns.phase,
              currentRound = ns.round,
              roundTimerSec = ns.timerSec,
              submissionMeter = ns.subMeter,
              winnerIsP1 = winBool,
              finishMethod = method,
            )
          }
        } else {
          val in1 = p1Buffer.consumeFrame()
          val in2 = when {
            config.isWifiHost -> remoteGuestInput
            p2Buffer != null -> p2Buffer.consumeFrame()
            else -> ai.computeInput(dt, snapshot.p2, snapshot.p1)
          }
          snapshot = sim.step(dt, in1, in2)
          if (config.isWifiHost) {
            netCounter++
            if (netCounter % 2 == 0) {
              wifiManager.sendHostFightState(snapshot)
            }
          }
        }

        if (snapshot.phase == FightPhase.MATCH_OVER && !resultRecorded) {
          resultRecorded = true
          val localIsP1 = !config.isWifiGuest
          val won = if (localIsP1) (snapshot.winnerIsP1 == true) else (snapshot.winnerIsP1 == false)
          val method = snapshot.finishMethod ?: MatchMethod.DECISION
          val bonus = if (won) (260 + config.difficulty.ordinal * 85) else 95
          val xp = if (won) 180 else 75
          onMatchFinished(
            MatchResultSummary(
              playerWon = won,
              method = method,
              strikesLanded = snapshot.p1.strikesLanded,
              takedownsLanded = snapshot.p1.takedownsLanded,
              coinsEarned = bonus,
              xpEarned = xp,
              mode = config.mode,
              opponent = config.fighter2,
              championshipDivision = config.championshipDivision,
            )
          )
        }
      }
      delay(16L)
    }
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(IronBlack)
      .onPreviewKeyEvent { keyEv ->
        val down = keyEv.nativeKeyEvent.action == KeyEvent.ACTION_DOWN
        val up = keyEv.nativeKeyEvent.action == KeyEvent.ACTION_UP
        when (keyEv.nativeKeyEvent.keyCode) {
          KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A -> {
            if (down) p1Buffer.moveX = -1f else if (up) p1Buffer.moveX = 0f
            true
          }
          KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D -> {
            if (down) p1Buffer.moveX = 1f else if (up) p1Buffer.moveX = 0f
            true
          }
          KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_J -> { if (down) p1Buffer.queuePunch(); true }
          KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_K -> { if (down) p1Buffer.queueKick(); true }
          KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_L -> { if (down) p1Buffer.queueDodge(); true }
          KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_U -> { if (down) p1Buffer.queueHeavy(); true }
          KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_I -> { if (down) p1Buffer.queueSpecial(); true }
          KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_SPACE -> { p1Buffer.blockHeld = down; true }
          else -> false
        }
      },
  ) {
    // 3D OpenGL ES Arena View
    MmaGlSurfaceView(
      snapshotProvider = {
        RenderSceneSnapshot(
          mode = GlSceneMode.FIGHT_ARENA,
          arenaId = config.arenaId,
          quality = graphicsQuality,
          fighter1 = config.fighter1,
          fighter2 = config.fighter2,
          pose1 = snapshot.pose1,
          pose2 = snapshot.pose2,
          p1Champion = config.p1IsChampion,
          p2Champion = config.p2IsChampion,
          cameraShake = snapshot.cameraShake,
          sparks = snapshot.sparks,
          refereeX = snapshot.refereeX,
          refereeWave = snapshot.refereeWave,
        )
      },
      modifier = Modifier.fillMaxSize(),
    )

    // Broadcast Fight HUD
    FightTopHud(
      snapshot = snapshot,
      strings = strings,
      isPersian = isPersian,
      pingMs = if (config.isWifiHost || config.isWifiGuest) lobbyState.pingMs else null,
      onPauseClick = { paused = true },
    )

    // Active Clinch / Ground / Submission prompt
    if (snapshot.p1.groundPos != GroundPosition.STANDING) {
      Column(
        modifier = Modifier
          .align(Alignment.TopCenter)
          .padding(top = 86.dp)
          .background(Color(0xCC11131C), RoundedCornerShape(10.dp))
          .border(1.dp, ChampionshipGold, RoundedCornerShape(10.dp))
          .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        val label = when (snapshot.p1.groundPos) {
          GroundPosition.CLINCH -> strings.clinchLabel
          GroundPosition.SUBMISSION_LOCK -> strings.submissionAttempt
          else -> strings.groundLabel
        }
        Text(label, color = ChampionshipGold, fontWeight = FontWeight.Black, fontSize = 13.sp)
        if (snapshot.p1.groundPos == GroundPosition.SUBMISSION_LOCK) {
          Spacer(Modifier.height(4.dp))
          LinearProgressIndicator(
            progress = { snapshot.submissionMeter },
            modifier = Modifier.width(190.dp).height(8.dp).clip(RoundedCornerShape(4.dp)),
            color = CrimsonBright,
            trackColor = GunmetalCard,
          )
          Text(strings.tapToBreak, color = Color.White, fontSize = 10.sp)
        }
      }
    }

    // Center Callout Banner (FIGHT! / KNOCKDOWN! / COUNTER!)
    if (snapshot.calloutTimer > 0f && snapshot.phase == FightPhase.FIGHTING) {
      val msg = if (isPersian) snapshot.calloutBannerFa else snapshot.calloutBanner
      Box(
        modifier = Modifier
          .align(Alignment.Center)
          .offset(y = (-68).dp)
          .background(Brush.horizontalGradient(listOf(Color.Transparent, CrimsonDark.copy(alpha = 0.85f), Color.Transparent)))
          .padding(horizontal = 36.dp, vertical = 8.dp),
      ) {
        Text(msg, color = GoldBright, fontSize = 24.sp, fontWeight = FontWeight.Black)
      }
    }

    // Touch Controls (hidden during replay or match over)
    if (snapshot.phase == FightPhase.FIGHTING || snapshot.phase == FightPhase.PRE_FIGHT) {
      TouchControlsOverlay(
        strings = strings,
        config = controlConfig,
        p1Buffer = p1Buffer,
        p2Buffer = p2Buffer,
      )
    }

    // Slow-Mo Replay Overlay
    if (snapshot.phase == FightPhase.REPLAY_SLOWMO) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .padding(20.dp),
      ) {
        Row(
          modifier = Modifier
            .align(Alignment.BottomCenter)
            .background(Color(0xCC0D0E14), RoundedCornerShape(14.dp))
            .border(1.dp, CrimsonPrimary, RoundedCornerShape(14.dp))
            .padding(horizontal = 18.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          Text("● ${strings.slowMoReplay}", color = CrimsonBright, fontWeight = FontWeight.Black, fontSize = 15.sp)
          Button(
            onClick = { sim.skipReplay() },
            colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
            modifier = Modifier.testTag("skip_replay_button"),
          ) {
            Text(strings.skipReplay, fontWeight = FontWeight.Bold)
          }
        }
      }
    }

    // Wi-Fi Disconnect Banner
    if ((config.isWifiHost || config.isWifiGuest) && lobbyState.status == WifiConnStatus.DISCONNECTED) {
      AlertDialog(
        onDismissRequest = onExitToMenu,
        containerColor = ObsidianSurface,
        title = { Text(strings.connectionLost, color = CrimsonBright) },
        confirmButton = {
          Button(onClick = onExitToMenu, colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary)) {
            Text(strings.quitToMenu)
          }
        },
      )
    }

    // Pause Overlay
    if (paused && snapshot.phase != FightPhase.MATCH_OVER) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(Color(0xBB07080B)),
        contentAlignment = Alignment.Center,
      ) {
        Card(
          colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier
            .widthIn(max = 340.dp)
            .border(1.dp, MetallicBorder, RoundedCornerShape(16.dp)),
        ) {
          Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Text(strings.pause, style = MaterialTheme.typography.headlineMedium, color = Color.White)
            Button(
              onClick = { paused = false },
              colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
              modifier = Modifier.fillMaxWidth().testTag("resume_fight_button"),
            ) {
              Icon(Icons.Default.PlayArrow, contentDescription = null)
              Spacer(Modifier.width(8.dp))
              Text(strings.resume)
            }
            if (!config.isWifiHost && !config.isWifiGuest) {
              OutlinedButton(
                onClick = {
                  resultRecorded = false
                  restartSeed++
                  paused = false
                },
                modifier = Modifier.fillMaxWidth().testTag("restart_fight_button"),
              ) {
                Icon(Icons.Default.Refresh, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(strings.restart)
              }
            }
            OutlinedButton(
              onClick = onExitToMenu,
              modifier = Modifier.fillMaxWidth().testTag("quit_fight_button"),
            ) {
              Text(strings.quitToMenu, color = SteelSilver)
            }
          }
        }
      }
    }

    // Match Over Scorecard Overlay
    if (snapshot.phase == FightPhase.MATCH_OVER) {
      val p1Won = snapshot.winnerIsP1 == true
      val winnerProfile = if (p1Won) config.fighter1 else config.fighter2
      val method = snapshot.finishMethod ?: MatchMethod.DECISION
      val banner = when (method) {
        MatchMethod.KO -> strings.koBanner
        MatchMethod.TKO -> strings.tkoBanner
        MatchMethod.SUBMISSION -> strings.submissionBanner
        MatchMethod.DECISION -> strings.decisionBanner
      }
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(Color(0xC807080B)),
        contentAlignment = Alignment.Center,
      ) {
        Card(
          colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
          shape = RoundedCornerShape(18.dp),
          modifier = Modifier
            .widthIn(max = 440.dp)
            .border(1.5.dp, ChampionshipGold, RoundedCornerShape(18.dp)),
        ) {
          Column(
            modifier = Modifier.padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(banner, color = ChampionshipGold, fontWeight = FontWeight.Black, fontSize = 22.sp)
            Text(
              "${strings.winner}: ${winnerProfile.nationalityFlag} ${winnerProfile.name}",
              color = Color.White,
              fontWeight = FontWeight.Bold,
              fontSize = 18.sp,
            )
            if (method == MatchMethod.DECISION) {
              Text(
                "${config.fighter1.name}: ${snapshot.p1JudgeScore}  —  ${snapshot.p2JudgeScore} :${config.fighter2.name}",
                color = SteelSilver,
                fontSize = 13.sp,
              )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
              Text("${strings.punchBtn}/${strings.kickBtn}: ${snapshot.p1.strikesLanded}", color = SteelSilver, fontSize = 12.sp)
              Text("${strings.wrestling}: ${snapshot.p1.takedownsLanded}", color = SteelSilver, fontSize = 12.sp)
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              if (!config.isWifiHost && !config.isWifiGuest && config.mode == GameModeType.QUICK_FIGHT) {
                OutlinedButton(
                  onClick = {
                    resultRecorded = false
                    restartSeed++
                  },
                  modifier = Modifier.weight(1f).testTag("rematch_button"),
                ) {
                  Text(strings.restart)
                }
              }
              Button(
                onClick = onExitToMenu,
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                modifier = Modifier.weight(1f).testTag("finish_to_menu_button"),
              ) {
                Text(strings.skipReplay)
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun FightTopHud(
  snapshot: FightSnapshot,
  strings: LocalizedStrings,
  isPersian: Boolean,
  pingMs: Int?,
  onPauseClick: () -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .windowInsetsPadding(WindowInsets.safeDrawing)
      .padding(horizontal = 16.dp, vertical = 10.dp),
    verticalAlignment = Alignment.Top,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    // Player 1 Bars
    FighterHealthBlock(
      state = snapshot.p1,
      alignEnd = false,
      strings = strings,
      modifier = Modifier.weight(1f),
    )

    // Center Round & Clock + Pause
    Column(
      modifier = Modifier.padding(horizontal = 10.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        IconButton(
          onClick = onPauseClick,
          modifier = Modifier
            .size(48.dp)
            .background(Color(0x88101218), RoundedCornerShape(10.dp))
            .border(1.dp, MetallicBorder, RoundedCornerShape(10.dp))
            .testTag("fight_pause_button"),
        ) {
          Icon(Icons.Default.Pause, contentDescription = strings.pause, tint = Color.White)
        }
        Column(
          modifier = Modifier
            .background(Color(0xCC0E1017), RoundedCornerShape(10.dp))
            .border(1.dp, CrimsonPrimary, RoundedCornerShape(10.dp))
            .padding(horizontal = 14.dp, vertical = 4.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Text(
            if (snapshot.isTrainingMode) strings.menuTrainingCamp
            else "${strings.round} ${snapshot.currentRound}/${snapshot.totalRounds}",
            color = ChampionshipGold,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
          )
          val sec = snapshot.roundTimerSec.toInt().coerceAtLeast(0)
          Text(
            if (snapshot.isTrainingMode) "∞" else String.format("%d:%02d", sec / 60, sec % 60),
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.Black,
          )
        }
      }
      if (pingMs != null) {
        Text("${strings.pingLabel}: ${pingMs}ms", color = StaminaCyan, fontSize = 10.sp)
      }
    }

    // Player 2 Bars
    FighterHealthBlock(
      state = snapshot.p2,
      alignEnd = true,
      strings = strings,
      modifier = Modifier.weight(1f),
    )
  }
}

@Composable
private fun FighterHealthBlock(
  state: FighterRuntimeState,
  alignEnd: Boolean,
  strings: LocalizedStrings,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier,
    horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Text(
        "${state.profile.nationalityFlag} ${state.profile.name}",
        color = Color.White,
        fontWeight = FontWeight.Black,
        fontSize = 13.sp,
        maxLines = 1,
      )
      if (state.knockdowns > 0) {
        Text("KD:${state.knockdowns}", color = CrimsonBright, fontSize = 10.sp, fontWeight = FontWeight.Bold)
      }
    }
    Spacer(Modifier.height(3.dp))
    // Overall Health Bar
    LinearProgressIndicator(
      progress = { (state.health / 100f).coerceIn(0f, 1f) },
      modifier = Modifier.fillMaxWidth().height(11.dp).clip(RoundedCornerShape(4.dp)),
      color = if (state.health > 35f) CrimsonBright else DangerRed,
      trackColor = Color(0xAA1F2430),
    )
    Spacer(Modifier.height(3.dp))
    // Stamina Bar
    LinearProgressIndicator(
      progress = { (state.stamina / 100f).coerceIn(0f, 1f) },
      modifier = Modifier.fillMaxWidth(0.85f).height(6.dp).clip(RoundedCornerShape(3.dp)),
      color = StaminaCyan,
      trackColor = Color(0xAA1F2430),
    )
    Spacer(Modifier.height(2.dp))
    // Head / Body / Leg status chips
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      LimbBadge(strings.headLabel.take(1), state.headHealth)
      LimbBadge(strings.bodyLabel.take(1), state.bodyHealth)
      LimbBadge(strings.legsLabel.take(1), state.legHealth)
    }
  }
}

@Composable
private fun LimbBadge(letter: String, value: Float) {
  val col = when {
    value > 65f -> HealthGreen
    value > 35f -> WarningAmber
    else -> DangerRed
  }
  Text(
    "$letter:${value.toInt()}",
    color = col,
    fontSize = 9.sp,
    fontWeight = FontWeight.Bold,
  )
}
