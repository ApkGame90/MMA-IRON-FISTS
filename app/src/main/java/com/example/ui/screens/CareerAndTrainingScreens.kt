package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.SportsMma
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CareerBoutRecord
import com.example.data.RosterCatalog
import com.example.data.local.CareerEntity
import com.example.data.local.ProfileEntity
import com.example.i18n.LocalizedStrings
import com.example.model.*
import com.example.ui.theme.*

@Composable
fun CareerModeScreen(
  strings: LocalizedStrings,
  isPersian: Boolean,
  profile: ProfileEntity,
  career: CareerEntity,
  customFighters: List<FighterProfile>,
  onStartCareer: (String, String, String, FightingStyle, WeightDivision) -> Unit,
  onLaunchFight: () -> Unit,
  onOpenTraining: () -> Unit,
  onRest: () -> Unit,
  onRetire: () -> Unit,
  onResetCareer: () -> Unit,
  onBack: () -> Unit,
) {
  BackHandler(onBack = onBack)

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(IronBlack)
      .windowInsetsPadding(WindowInsets.safeDrawing),
  ) {
    ScreenTopBar(title = strings.careerTitle, coins = profile.coins, strings = strings, onBack = onBack)

    if (!career.active) {
      // New Career Prospect Setup
      var name by remember { mutableStateOf("Aria Iron") }
      var nickname by remember { mutableStateOf("The Prospect") }
      var flag by remember { mutableStateOf("🇮🇷") }
      var style by remember { mutableStateOf(FightingStyle.MMA) }
      var division by remember { mutableStateOf(WeightDivision.WELTERWEIGHT) }

      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(20.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          "${strings.stageLabel} 1: ${if (isPersian) CareerStage.AMATEUR.titleFa else CareerStage.AMATEUR.titleEn}",
          color = ChampionshipGold,
          fontWeight = FontWeight.Black,
          fontSize = 18.sp,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(value = name, onValueChange = { name = it.take(22) }, label = { Text(strings.fighterName) }, modifier = Modifier.weight(1f))
          OutlinedTextField(value = nickname, onValueChange = { nickname = it.take(22) }, label = { Text(strings.nickname) }, modifier = Modifier.weight(1f))
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          items(listOf("🇮🇷", "🇺🇸", "🇧🇷", "🇯🇵", "🇬🇧", "🇹🇭")) { f ->
            FilterChip(selected = flag == f, onClick = { flag = f }, label = { Text(f, fontSize = 16.sp) })
          }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          items(FightingStyle.entries) { st ->
            FilterChip(selected = style == st, onClick = { style = st }, label = { Text(if (isPersian) st.titleFa else st.titleEn) })
          }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          items(WeightDivision.entries) { div ->
            FilterChip(selected = division == div, onClick = { division = div }, label = { Text(if (isPersian) div.titleFa else div.titleEn) })
          }
        }
        Button(
          onClick = { onStartCareer(name, nickname, flag, style, division) },
          colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("start_career_button"),
        ) {
          Text(strings.menuCareer, fontWeight = FontWeight.Black)
        }
      }
      return@Column
    }

    // Active Career Dashboard
    val stage = CareerStage.entries.getOrElse(career.stageIndex) { CareerStage.AMATEUR }
    val nextOpp = RosterCatalog.findById(career.nextOpponentId, customFighters)
    val rival = RosterCatalog.findById(career.rivalId, customFighters)
    val history = remember(career.historyJson) { CareerBoutRecord.parseList(career.historyJson).reversed() }

    Row(
      modifier = Modifier.fillMaxSize().padding(14.dp),
      horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Left Column: Fighter Card, Stage Ladder, Attributes
      Column(
        modifier = Modifier
          .weight(1f)
          .fillMaxHeight()
          .background(ObsidianSurface, RoundedCornerShape(14.dp))
          .border(1.dp, MetallicBorder, RoundedCornerShape(14.dp))
          .padding(14.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text("${career.nationalityFlag} ${career.fighterName} — \"${career.nickname}\"", color = Color.White, fontWeight = FontWeight.Black, fontSize = 16.sp)
        Text(
          "${if (isPersian) stage.titleFa else stage.titleEn} • Rank #${career.ranking} • Week ${career.week}",
          color = ChampionshipGold,
          fontWeight = FontWeight.Bold,
          fontSize = 12.sp,
        )
        Text(
          "Record: ${career.wins}W - ${career.losses}L (${career.knockouts} KO, ${career.submissions} SUB) • Belts Defended: ${career.beltDefenses}",
          color = SteelSilver,
          fontSize = 11.sp,
        )
        Text("${strings.energyLabel}: ${profile.energy}% • ${strings.rivalryTag}: ${rival.name}", color = StaminaCyan, fontSize = 11.sp)

        HorizontalDivider(color = MetallicBorder)
        FighterStatsPanel(
          FighterStats(career.strength, career.speed, career.stamina, career.defense, career.wrestling, career.ground),
          strings,
        )

        if (!career.retired) {
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onOpenTraining, modifier = Modifier.weight(1f).testTag("career_train_btn")) {
              Icon(Icons.Default.FitnessCenter, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text(strings.trainAtGym, fontSize = 11.sp)
            }
            OutlinedButton(onClick = onRest, modifier = Modifier.weight(1f).testTag("career_rest_btn")) {
              Text(strings.restRecover, fontSize = 11.sp)
            }
          }
          TextButton(onClick = onRetire, modifier = Modifier.align(Alignment.End)) {
            Text(strings.retireCareer, color = MutedSteel, fontSize = 11.sp)
          }
        } else {
          Text("HALL OF FAME RETIRED", color = ChampionshipGold, fontWeight = FontWeight.Black)
          Button(onClick = onResetCareer, colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary), modifier = Modifier.fillMaxWidth()) {
            Text("START NEW CAREER")
          }
        }
      }

      // Right Column: Next Fight Offer + History
      Column(
        modifier = Modifier.weight(1.1f).fillMaxHeight(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (!career.retired) {
          Card(
            colors = CardDefaults.cardColors(containerColor = SteelSurface),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().border(1.5.dp, CrimsonPrimary, RoundedCornerShape(14.dp)),
          ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Text(strings.nextFightOffer, color = CrimsonBright, fontWeight = FontWeight.Black, fontSize = 12.sp)
              Text("${nextOpp.nationalityFlag} ${nextOpp.name} (${strings.overallLabel} ${nextOpp.stats.overall})", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
              Text(
                "${if (isPersian) nextOpp.style.titleFa else nextOpp.style.titleEn} • Purse: 🪙 ${stage.purseCoins}",
                color = ChampionshipGold,
                fontSize = 12.sp,
              )
              Button(
                onClick = onLaunchFight,
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                modifier = Modifier.fillMaxWidth().testTag("career_accept_fight_btn"),
              ) {
                Icon(Icons.Default.SportsMma, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(strings.acceptFight, fontWeight = FontWeight.Black)
              }
            }
          }
        }

        Text(strings.careerHistory, color = ChampionshipGold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        LazyColumn(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          if (history.isEmpty()) {
            item {
              Text("No fights recorded yet. Accept your first contract!", color = MutedSteel, fontSize = 12.sp)
            }
          } else {
            items(history) { b ->
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(8.dp))
                  .background(ObsidianSurface)
                  .border(1.dp, MetallicBorder, RoundedCornerShape(8.dp))
                  .padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text("W${b.week}: vs ${b.opponentName} (${b.stageTitle})", color = Color.White, fontSize = 12.sp)
                Text(
                  if (b.won) "WIN (${b.method})" else "LOSS (${b.method})",
                  color = if (b.won) HealthGreen else DangerRed,
                  fontWeight = FontWeight.Bold,
                  fontSize = 12.sp,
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
fun TrainingCampScreen(
  strings: LocalizedStrings,
  isPersian: Boolean,
  profile: ProfileEntity,
  career: CareerEntity,
  onPerformDrill: (TrainingDrill) -> Unit,
  onUpgradeGym: () -> Unit,
  onRest: () -> Unit,
  onEnterSparringRing: () -> Unit,
  onBack: () -> Unit,
) {
  BackHandler(onBack = onBack)

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(IronBlack)
      .windowInsetsPadding(WindowInsets.safeDrawing),
  ) {
    ScreenTopBar(
      title = strings.menuTrainingCamp,
      coins = profile.coins,
      strings = strings,
      onBack = onBack,
      trailingContent = {
        Button(
          onClick = onEnterSparringRing,
          colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
          modifier = Modifier.testTag("enter_sparring_ring_btn"),
        ) {
          Icon(Icons.Default.SportsMma, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(6.dp))
          Text(strings.fightNow, fontSize = 12.sp)
        }
      },
    )

    Row(
      modifier = Modifier.fillMaxSize().padding(14.dp),
      horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Left: Gym Status & Career Attributes
      Column(
        modifier = Modifier
          .weight(0.85f)
          .fillMaxHeight()
          .background(ObsidianSurface, RoundedCornerShape(14.dp))
          .border(1.dp, MetallicBorder, RoundedCornerShape(14.dp))
          .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text("${strings.gymLevel}: ${profile.gymLevel} / 5", color = ChampionshipGold, fontWeight = FontWeight.Black, fontSize = 16.sp)
        Text("${strings.energyLabel}: ${profile.energy}%", color = StaminaCyan, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        LinearProgressIndicator(
          progress = { (profile.energy / 100f).coerceIn(0f, 1f) },
          modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
          color = HealthGreen,
          trackColor = GunmetalCard,
        )
        FighterStatsPanel(
          FighterStats(career.strength, career.speed, career.stamina, career.defense, career.wrestling, career.ground),
          strings,
        )
        Spacer(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(onClick = onRest, modifier = Modifier.weight(1f)) {
            Text(strings.restRecover, fontSize = 11.sp)
          }
          Button(
            onClick = onUpgradeGym,
            enabled = profile.gymLevel < 5,
            colors = ButtonDefaults.buttonColors(containerColor = ChampionshipGold),
            modifier = Modifier.weight(1f),
          ) {
            Text("${strings.upgradeGym} (🪙${profile.gymLevel * 600})", color = IronBlack, fontSize = 10.sp, fontWeight = FontWeight.Black)
          }
        }
      }

      // Right: 8 Training Drills
      LazyColumn(
        modifier = Modifier.weight(1.25f).fillMaxHeight(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        items(TrainingDrill.entries) { drill ->
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(12.dp))
              .background(SteelSurface)
              .border(1.dp, MetallicBorder, RoundedCornerShape(12.dp))
              .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column {
              Text(if (isPersian) drill.titleFa else drill.titleEn, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
              Text(
                "${if (isPersian) drill.targetStatFa else drill.targetStatEn} • ⚡ -${drill.staminaCost}%",
                color = HealthGreen,
                fontSize = 11.sp,
              )
            }
            Button(
              onClick = { onPerformDrill(drill) },
              colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
              modifier = Modifier.testTag("drill_${drill.name}"),
            ) {
              Text("🪙 ${drill.costCoins}", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
          }
        }
      }
    }
  }
}
