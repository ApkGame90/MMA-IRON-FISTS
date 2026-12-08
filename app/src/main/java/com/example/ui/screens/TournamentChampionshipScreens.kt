package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.MilitaryTech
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
import com.example.data.RosterCatalog
import com.example.data.local.ProfileEntity
import com.example.data.local.TournamentEntity
import com.example.i18n.LocalizedStrings
import com.example.model.FighterProfile
import com.example.model.WeightDivision
import com.example.ui.theme.*

@Composable
fun TournamentScreen(
  strings: LocalizedStrings,
  isPersian: Boolean,
  profile: ProfileEntity,
  tournament: TournamentEntity,
  fighters: List<FighterProfile>,
  selectedP1Id: String,
  onStartNewTournament: (WeightDivision, String) -> Unit,
  onLaunchNextBout: () -> Unit,
  onBack: () -> Unit,
) {
  BackHandler(onBack = onBack)

  var division by remember { mutableStateOf(WeightDivision.WELTERWEIGHT) }
  val bracketIds = remember(tournament.bracketCsv) { tournament.bracketCsv.split(",").filter { it.isNotBlank() } }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(IronBlack)
      .windowInsetsPadding(WindowInsets.safeDrawing),
  ) {
    ScreenTopBar(title = strings.menuTournament, coins = profile.coins, strings = strings, onBack = onBack)

    Column(
      modifier = Modifier.fillMaxSize().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        LazyRow(
          modifier = Modifier.weight(1f),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          items(WeightDivision.entries) { div ->
            FilterChip(
              selected = division == div,
              onClick = { division = div },
              label = { Text(if (isPersian) div.titleFa else div.titleEn, fontSize = 11.sp) },
            )
          }
        }
        Spacer(Modifier.width(10.dp))
        Button(
          onClick = { onStartNewTournament(division, selectedP1Id) },
          colors = ButtonDefaults.buttonColors(containerColor = ChampionshipGold),
          modifier = Modifier.testTag("new_tournament_button"),
        ) {
          Text(strings.newTournament, color = IronBlack, fontWeight = FontWeight.Black, fontSize = 12.sp)
        }
      }

      if (!tournament.active && tournament.championId.isEmpty()) {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(ObsidianSurface, RoundedCornerShape(14.dp))
            .border(1.dp, MetallicBorder, RoundedCornerShape(14.dp)),
          contentAlignment = Alignment.Center,
        ) {
          Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = ChampionshipGold, modifier = Modifier.size(48.dp))
            Text(strings.tournamentBracket, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Button(
              onClick = { onStartNewTournament(division, selectedP1Id) },
              colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
            ) {
              Text(strings.newTournament, fontWeight = FontWeight.Black)
            }
          }
        }
      } else {
        val stageTitle = when (tournament.roundIndex) {
          0 -> strings.quarterFinals
          1 -> strings.semiFinals
          2 -> strings.finals
          else -> strings.winner
        }
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .background(ObsidianSurface, RoundedCornerShape(12.dp))
            .border(1.dp, CrimsonPrimary, RoundedCornerShape(12.dp))
            .padding(12.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column {
            Text(stageTitle, color = ChampionshipGold, fontWeight = FontWeight.Black, fontSize = 16.sp)
            if (tournament.championId.isNotEmpty()) {
              val champ = RosterCatalog.findById(tournament.championId, fighters)
              Text("${strings.winner}: ${champ.nationalityFlag} ${champ.name}", color = HealthGreen, fontWeight = FontWeight.Bold)
            } else {
              Text("${bracketIds.size} Fighters Remaining", color = SteelSilver, fontSize = 12.sp)
            }
          }
          if (tournament.active && tournament.roundIndex < 3) {
            Button(
              onClick = onLaunchNextBout,
              colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
              modifier = Modifier.testTag("tournament_fight_next_btn"),
            ) {
              Text(strings.fightNow, fontWeight = FontWeight.Black)
            }
          }
        }

        LazyColumn(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          items(bracketIds.chunked(2)) { pair ->
            val fA = RosterCatalog.findById(pair[0], fighters)
            val fB = pair.getOrNull(1)?.let { RosterCatalog.findById(it, fighters) }
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(SteelSurface)
                .border(1.dp, MetallicBorder, RoundedCornerShape(10.dp))
                .padding(12.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text("${fA.nationalityFlag} ${fA.name} (${fA.stats.overall})", color = if (fA.id == tournament.playerFighterId) ChampionshipGold else Color.White, fontWeight = FontWeight.Bold)
              Text("VS", color = CrimsonBright, fontWeight = FontWeight.Black)
              Text(if (fB != null) "${fB.nationalityFlag} ${fB.name} (${fB.stats.overall})" else "BYE", color = Color.White, fontWeight = FontWeight.Bold)
            }
          }
        }
      }
    }
  }
}

@Composable
fun ChampionshipScreen(
  strings: LocalizedStrings,
  isPersian: Boolean,
  profile: ProfileEntity,
  fighters: List<FighterProfile>,
  selectedP1Id: String,
  onLaunchTitleBout: (WeightDivision, FighterProfile, FighterProfile) -> Unit,
  onBack: () -> Unit,
) {
  BackHandler(onBack = onBack)

  val ownedBelts = remember(profile.championshipBeltsCsv) {
    profile.championshipBeltsCsv.split(",").filter { it.isNotBlank() }.toSet()
  }
  val challenger = RosterCatalog.findById(selectedP1Id, fighters)

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(IronBlack)
      .windowInsetsPadding(WindowInsets.safeDrawing),
  ) {
    ScreenTopBar(title = strings.menuChampionship, coins = profile.coins, strings = strings, onBack = onBack)

    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      item {
        Text(strings.divisionRankings, color = ChampionshipGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
      }
      items(WeightDivision.entries) { div ->
        val divChampion = RosterCatalog.thirtyFighters.filter { it.division == div }.maxByOrNull { it.stats.overall }
          ?: RosterCatalog.thirtyFighters.first()
        val playerHoldsBelt = ownedBelts.contains(div.name)
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianSurface)
            .border(1.dp, if (playerHoldsBelt) ChampionshipGold else MetallicBorder, RoundedCornerShape(12.dp))
            .padding(14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(
              Icons.Default.MilitaryTech,
              contentDescription = null,
              tint = if (playerHoldsBelt) GoldBright else MutedSteel,
              modifier = Modifier.size(32.dp),
            )
            Column {
              Text(
                "${if (isPersian) div.titleFa else div.titleEn} (${div.limitKg} kg / ${div.limitLbs} lbs)",
                color = Color.White,
                fontWeight = FontWeight.Black,
                fontSize = 14.sp,
              )
              Text(
                if (playerHoldsBelt) "🏆 YOU ARE CHAMPION (${challenger.name})"
                else "Champion: ${divChampion.nationalityFlag} ${divChampion.name} (${strings.overallLabel} ${divChampion.stats.overall})",
                color = if (playerHoldsBelt) GoldBright else SteelSilver,
                fontSize = 12.sp,
              )
            }
          }

          Button(
            onClick = { onLaunchTitleBout(div, challenger, divChampion) },
            colors = ButtonDefaults.buttonColors(containerColor = if (playerHoldsBelt) ChampionshipGold else CrimsonPrimary),
            modifier = Modifier.testTag("champ_bout_${div.name}"),
          ) {
            Text(
              if (playerHoldsBelt) strings.defendBelt else strings.challengeBelt,
              color = if (playerHoldsBelt) IronBlack else Color.White,
              fontWeight = FontWeight.Black,
              fontSize = 11.sp,
            )
          }
        }
      }
    }
  }
}
