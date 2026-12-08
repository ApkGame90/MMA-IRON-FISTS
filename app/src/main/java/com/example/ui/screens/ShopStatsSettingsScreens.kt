package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.RosterCatalog
import com.example.data.local.AchievementEntity
import com.example.data.local.ProfileEntity
import com.example.data.local.SettingsEntity
import com.example.i18n.LocalizedStrings
import com.example.model.*
import com.example.ui.theme.*
import kotlinx.coroutines.launch

@Composable
fun FighterShopScreen(
  strings: LocalizedStrings,
  isPersian: Boolean,
  profile: ProfileEntity,
  fighters: List<FighterProfile>,
  isFighterUnlocked: (String) -> Boolean,
  isArenaUnlocked: (ArenaId) -> Boolean,
  onUnlockFighter: (FighterProfile) -> Unit,
  onUnlockArena: (ArenaId) -> Unit,
  onBuyOrEquipGear: (ShopEquipment) -> Unit,
  onBack: () -> Unit,
) {
  BackHandler(onBack = onBack)

  var tab by remember { mutableIntStateOf(0) } // 0=Fighters, 1=Arenas, 2=Gear
  val ownedGear = remember(profile.unlockedEquipCsv) { profile.unlockedEquipCsv.split(",").toSet() }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(IronBlack)
      .windowInsetsPadding(WindowInsets.safeDrawing),
  ) {
    ScreenTopBar(title = strings.menuShop, coins = profile.coins, strings = strings, onBack = onBack)

    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      FilterChip(selected = tab == 0, onClick = { tab = 0 }, label = { Text(strings.menuFighterSelect) })
      FilterChip(selected = tab == 1, onClick = { tab = 1 }, label = { Text(strings.selectArena) })
      FilterChip(selected = tab == 2, onClick = { tab = 2 }, label = { Text("Gear & Boosts") })
    }

    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      when (tab) {
        0 -> {
          val shopFighters = fighters.filter { !it.isStarterUnlocked }
          items(shopFighters, key = { it.id }) { f ->
            val unlocked = isFighterUnlocked(f.id)
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(ObsidianSurface)
                .border(1.dp, MetallicBorder, RoundedCornerShape(12.dp))
                .padding(12.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column {
                Text("${f.nationalityFlag} ${f.name} (${strings.overallLabel} ${f.stats.overall})", color = Color.White, fontWeight = FontWeight.Bold)
                Text("${if (isPersian) f.style.titleFa else f.style.titleEn} • ${if (isPersian) f.specialAbilityFa else f.specialAbility}", color = SteelSilver, fontSize = 11.sp)
              }
              Button(
                onClick = { onUnlockFighter(f) },
                enabled = !unlocked,
                colors = ButtonDefaults.buttonColors(containerColor = if (unlocked) GunmetalCard else ChampionshipGold),
              ) {
                Text(if (unlocked) strings.unlocked else "🪙 ${f.unlockCost}", color = if (unlocked) HealthGreen else IronBlack, fontWeight = FontWeight.Black)
              }
            }
          }
        }
        1 -> {
          items(ArenaId.entries) { arena ->
            val unlocked = isArenaUnlocked(arena)
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(ObsidianSurface)
                .border(1.dp, MetallicBorder, RoundedCornerShape(12.dp))
                .padding(12.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column {
                Text(if (isPersian) arena.titleFa else arena.titleEn, color = Color.White, fontWeight = FontWeight.Bold)
                Text(if (isPersian) arena.subtitleFa else arena.subtitleEn, color = SteelSilver, fontSize = 11.sp)
              }
              Button(
                onClick = { onUnlockArena(arena) },
                enabled = !unlocked,
                colors = ButtonDefaults.buttonColors(containerColor = if (unlocked) GunmetalCard else ChampionshipGold),
              ) {
                Text(if (unlocked) strings.unlocked else "🪙 ${arena.unlockCost}", color = if (unlocked) HealthGreen else IronBlack, fontWeight = FontWeight.Black)
              }
            }
          }
        }
        else -> {
          items(RosterCatalog.shopEquipment) { eq ->
            val owned = ownedGear.contains(eq.id)
            val equipped = profile.equippedEquipId == eq.id
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(ObsidianSurface)
                .border(1.dp, if (equipped) ChampionshipGold else MetallicBorder, RoundedCornerShape(12.dp))
                .padding(12.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column {
                Text(if (isPersian) eq.nameFa else eq.nameEn, color = Color.White, fontWeight = FontWeight.Bold)
                Text(if (isPersian) eq.bonusTextFa else eq.bonusTextEn, color = HealthGreen, fontSize = 11.sp)
              }
              Button(
                onClick = { onBuyOrEquipGear(eq) },
                colors = ButtonDefaults.buttonColors(
                  containerColor = when {
                    equipped -> GunmetalCard
                    owned -> CrimsonPrimary
                    else -> ChampionshipGold
                  }
                ),
              ) {
                Text(
                  when {
                    equipped -> strings.equipped
                    owned -> strings.equip
                    else -> "🪙 ${eq.costCoins}"
                  },
                  color = if (owned) Color.White else IronBlack,
                  fontWeight = FontWeight.Black,
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun AchievementsScreen(
  strings: LocalizedStrings,
  isPersian: Boolean,
  profile: ProfileEntity,
  achievements: List<AchievementEntity>,
  onClaimAchievement: (String) -> Unit,
  onClaimDaily: () -> Unit,
  onBack: () -> Unit,
) {
  BackHandler(onBack = onBack)

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(IronBlack)
      .windowInsetsPadding(WindowInsets.safeDrawing),
  ) {
    ScreenTopBar(title = strings.menuAchievements, coins = profile.coins, strings = strings, onBack = onBack)

    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      item {
        val dailyReady = !profile.dailyClaimed && (profile.dailyWinsProgress >= 2 || profile.dailyKosProgress >= 1)
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(CrimsonDark.copy(alpha = 0.4f))
            .border(1.dp, ChampionshipGold, RoundedCornerShape(12.dp))
            .padding(14.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column {
            Text(strings.dailyMissions, color = GoldBright, fontWeight = FontWeight.Black, fontSize = 14.sp)
            Text("Wins: ${profile.dailyWinsProgress}/2 • KOs: ${profile.dailyKosProgress}/1 (+350 🪙)", color = Color.White, fontSize = 12.sp)
          }
          Button(
            onClick = onClaimDaily,
            enabled = dailyReady,
            colors = ButtonDefaults.buttonColors(containerColor = ChampionshipGold),
          ) {
            Text(if (profile.dailyClaimed) strings.claimed else strings.claimReward, color = IronBlack, fontWeight = FontWeight.Black)
          }
        }
      }

      items(achievements, key = { it.id }) { a ->
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianSurface)
            .border(1.dp, if (a.unlocked) ChampionshipGold else MetallicBorder, RoundedCornerShape(12.dp))
            .padding(12.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(if (isPersian) a.titleFa else a.titleEn, color = Color.White, fontWeight = FontWeight.Bold)
            Text(if (isPersian) a.descFa else a.descEn, color = SteelSilver, fontSize = 11.sp)
            Spacer(Modifier.height(4.dp))
            LinearProgressIndicator(
              progress = { (a.progress.toFloat() / a.target.coerceAtLeast(1)).coerceIn(0f, 1f) },
              modifier = Modifier.fillMaxWidth(0.75f).height(6.dp).clip(RoundedCornerShape(3.dp)),
              color = CrimsonPrimary,
              trackColor = GunmetalCard,
            )
            Text("${a.progress}/${a.target} • 🪙 ${a.rewardCoins}", color = ChampionshipGold, fontSize = 10.sp)
          }
          Button(
            onClick = { onClaimAchievement(a.id) },
            enabled = a.unlocked && !a.claimed,
            colors = ButtonDefaults.buttonColors(containerColor = ChampionshipGold),
          ) {
            Text(if (a.claimed) strings.claimed else strings.claimReward, color = IronBlack, fontWeight = FontWeight.Black, fontSize = 11.sp)
          }
        }
      }
    }
  }
}

@Composable
fun StatisticsScreen(
  strings: LocalizedStrings,
  profile: ProfileEntity,
  onBack: () -> Unit,
) {
  BackHandler(onBack = onBack)

  val statItems = listOf(
    "Record (W-L)" to "${profile.totalWins} - ${profile.totalLosses}",
    "Knockouts (KO)" to "${profile.totalKos}",
    "Technical KO (TKO)" to "${profile.totalTkos}",
    "Submissions" to "${profile.totalSubs}",
    "Decisions" to "${profile.totalDecisions}",
    "Strikes Landed" to "${profile.strikesLanded}",
    "Takedowns Landed" to "${profile.takedownsLanded}",
    "Current / Best Streak" to "${profile.winStreak} / ${profile.bestStreak}",
    "Championship Belts" to "${profile.championshipBeltsCsv.split(",").count { it.isNotBlank() }} / 8",
    "${strings.levelLabel} (${strings.xpLabel})" to "${profile.level} (${profile.xp} XP)",
  )

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(IronBlack)
      .windowInsetsPadding(WindowInsets.safeDrawing),
  ) {
    ScreenTopBar(title = strings.menuStatistics, coins = profile.coins, strings = strings, onBack = onBack)

    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      items(statItems) { (label, value) ->
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(ObsidianSurface)
            .border(1.dp, MetallicBorder, RoundedCornerShape(10.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(label, color = SteelSilver, fontWeight = FontWeight.Medium)
          Text(value, color = ChampionshipGold, fontWeight = FontWeight.Black, fontSize = 15.sp)
        }
      }
    }
  }
}

@Composable
fun SettingsScreen(
  strings: LocalizedStrings,
  isPersian: Boolean,
  profile: ProfileEntity,
  settings: SettingsEntity,
  onUpdateSettings: (SettingsEntity) -> Unit,
  onExportBackup: suspend () -> String,
  onImportBackup: (String) -> Unit,
  onShowToast: (String) -> Unit,
  onBack: () -> Unit,
) {
  BackHandler(onBack = onBack)

  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var showImportDialog by remember { mutableStateOf(false) }
  var importJsonText by remember { mutableStateOf("") }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(IronBlack)
      .windowInsetsPadding(WindowInsets.safeDrawing),
  ) {
    ScreenTopBar(title = strings.menuSettings, coins = profile.coins, strings = strings, onBack = onBack)

    Column(
      modifier = Modifier
        .fillMaxSize()
        .verticalScroll(rememberScrollState())
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Language
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .background(ObsidianSurface, RoundedCornerShape(12.dp))
          .border(1.dp, MetallicBorder, RoundedCornerShape(12.dp))
          .padding(12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(strings.languageLabel, color = Color.White, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          FilterChip(
            selected = settings.languageCode == AppLanguage.EN.code,
            onClick = { onUpdateSettings(settings.copy(languageCode = AppLanguage.EN.code)) },
            label = { Text("English") },
          )
          FilterChip(
            selected = settings.languageCode == AppLanguage.FA.code,
            onClick = { onUpdateSettings(settings.copy(languageCode = AppLanguage.FA.code)) },
            label = { Text("فارسی") },
          )
        }
      }

      // Audio Volumes
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .background(ObsidianSurface, RoundedCornerShape(12.dp))
          .border(1.dp, MetallicBorder, RoundedCornerShape(12.dp))
          .padding(12.dp),
      ) {
        Text("${strings.sfxVolume}: ${(settings.sfxVolume * 100).toInt()}%", color = Color.White, fontSize = 13.sp)
        Slider(
          value = settings.sfxVolume,
          onValueChange = { onUpdateSettings(settings.copy(sfxVolume = it)) },
        )
        Text("${strings.musicVolume}: ${(settings.musicVolume * 100).toInt()}%", color = Color.White, fontSize = 13.sp)
        Slider(
          value = settings.musicVolume,
          onValueChange = { onUpdateSettings(settings.copy(musicVolume = it)) },
        )
      }

      // Graphics Quality
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .background(ObsidianSurface, RoundedCornerShape(12.dp))
          .border(1.dp, MetallicBorder, RoundedCornerShape(12.dp))
          .padding(12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(strings.graphicsQuality, color = Color.White, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          GraphicsQuality.entries.forEach { q ->
            FilterChip(
              selected = settings.graphicsQuality == q.name,
              onClick = { onUpdateSettings(settings.copy(graphicsQuality = q.name)) },
              label = { Text(q.name, fontSize = 10.sp) },
            )
          }
        }
      }

      // Touch Controls Customization
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .background(ObsidianSurface, RoundedCornerShape(12.dp))
          .border(1.dp, MetallicBorder, RoundedCornerShape(12.dp))
          .padding(12.dp),
      ) {
        Text("${strings.controlScale}: ${(settings.controlScale * 100).toInt()}%", color = Color.White, fontSize = 13.sp)
        Slider(
          value = settings.controlScale,
          onValueChange = { onUpdateSettings(settings.copy(controlScale = it)) },
          valueRange = 0.75f..1.35f,
        )
        Text("${strings.joystickSensitivity}: ${String.format("%.2f", settings.controlSensitivity)}x", color = Color.White, fontSize = 13.sp)
        Slider(
          value = settings.controlSensitivity,
          onValueChange = { onUpdateSettings(settings.copy(controlSensitivity = it)) },
          valueRange = 0.6f..1.6f,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(strings.swapControls, color = Color.White, fontSize = 13.sp)
          Switch(
            checked = settings.swapHands,
            onCheckedChange = { onUpdateSettings(settings.copy(swapHands = it)) },
          )
        }
      }

      // Backup Export & Import
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(
          onClick = {
            scope.launch {
              val json = onExportBackup()
              val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
              cm.setPrimaryClip(ClipData.newPlainText("MMA Iron Fists Backup", json))
              onShowToast(strings.backupCopied)
            }
          },
          colors = ButtonDefaults.buttonColors(containerColor = SteelSurface),
          modifier = Modifier.weight(1f).testTag("export_backup_btn"),
        ) {
          Text(strings.exportBackup, color = ChampionshipGold, fontWeight = FontWeight.Bold, fontSize = 11.sp)
        }
        Button(
          onClick = { showImportDialog = true },
          colors = ButtonDefaults.buttonColors(containerColor = SteelSurface),
          modifier = Modifier.weight(1f).testTag("import_backup_btn"),
        ) {
          Text(strings.importBackup, color = StaminaCyan, fontWeight = FontWeight.Bold, fontSize = 11.sp)
        }
      }
    }
  }

  if (showImportDialog) {
    AlertDialog(
      onDismissRequest = { showImportDialog = false },
      containerColor = ObsidianSurface,
      title = { Text(strings.importBackup, color = Color.White) },
      text = {
        OutlinedTextField(
          value = importJsonText,
          onValueChange = { importJsonText = it },
          label = { Text("Paste Backup JSON") },
          maxLines = 5,
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onImportBackup(importJsonText)
            showImportDialog = false
          },
          colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
        ) {
          Text(strings.importBackup)
        }
      },
      dismissButton = {
        TextButton(onClick = { showImportDialog = false }) { Text(strings.back) }
      },
    )
  }
}
