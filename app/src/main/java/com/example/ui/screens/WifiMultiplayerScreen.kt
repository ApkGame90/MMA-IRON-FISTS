package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Wifi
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
import com.example.i18n.LocalizedStrings
import com.example.model.ArenaId
import com.example.model.FighterProfile
import com.example.multiplayer.LocalWifiMultiplayerManager
import com.example.multiplayer.WifiConnStatus
import com.example.ui.theme.*

@Composable
fun WifiMultiplayerScreen(
  strings: LocalizedStrings,
  isPersian: Boolean,
  profile: ProfileEntity,
  fighters: List<FighterProfile>,
  selectedP1Id: String,
  wifiManager: LocalWifiMultiplayerManager,
  onLaunchWifiMatch: (isHost: Boolean) -> Unit,
  onBack: () -> Unit,
) {
  BackHandler {
    wifiManager.stopDiscovery()
    wifiManager.disconnect()
    onBack()
  }

  val lobby by wifiManager.lobby.collectAsState()
  var joinCodeInput by remember { mutableStateOf("") }
  var hostArena by remember { mutableStateOf(ArenaId.IRON_DOME) }
  var hostRounds by remember { mutableIntStateOf(3) }
  var myFighterId by remember { mutableStateOf(selectedP1Id) }

  LaunchedEffect(Unit) {
    wifiManager.startDiscovery()
  }

  DisposableEffect(Unit) {
    onDispose {
      wifiManager.stopDiscovery()
    }
  }

  // Auto-launch Guest when Host sends START_MATCH
  LaunchedEffect(lobby.status) {
    if (lobby.status == WifiConnStatus.IN_MATCH && !lobby.isHost) {
      onLaunchWifiMatch(false)
    }
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(IronBlack)
      .windowInsetsPadding(WindowInsets.safeDrawing),
  ) {
    ScreenTopBar(
      title = strings.menuWifiMultiplayer,
      coins = profile.coins,
      strings = strings,
      onBack = {
        wifiManager.stopDiscovery()
        wifiManager.disconnect()
        onBack()
      },
    )

    Row(
      modifier = Modifier.fillMaxSize().padding(14.dp),
      horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Left: Host & Join Controls
      Column(
        modifier = Modifier
          .weight(1.1f)
          .fillMaxHeight()
          .background(ObsidianSurface, RoundedCornerShape(14.dp))
          .border(1.dp, MetallicBorder, RoundedCornerShape(14.dp))
          .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(Icons.Default.Wifi, contentDescription = null, tint = StaminaCyan)
          Text(
            "Same Wi-Fi / Android Hotspot (No Internet Required)",
            color = SteelSilver,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
          )
        }

        if (lobby.status == WifiConnStatus.IDLE || lobby.status == WifiConnStatus.ERROR_INVALID_CODE || lobby.status == WifiConnStatus.DISCONNECTED) {
          // Host setup
          Text(strings.selectArena, color = ChampionshipGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
          LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(ArenaId.entries) { ar ->
              FilterChip(
                selected = hostArena == ar,
                onClick = { hostArena = ar },
                label = { Text(if (isPersian) ar.titleFa else ar.titleEn, fontSize = 10.sp) },
              )
            }
          }

          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { hostRounds = if (hostRounds == 3) 5 else 3 }) {
              Text("${strings.selectRounds}: $hostRounds", fontSize = 11.sp)
            }
            Button(
              onClick = { wifiManager.hostRoom(hostArena, hostRounds, myFighterId) },
              colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
              modifier = Modifier.weight(1f).testTag("wifi_create_room_btn"),
            ) {
              Text(strings.createRoom, fontWeight = FontWeight.Black, fontSize = 12.sp)
            }
          }

          HorizontalDivider(color = MetallicBorder)

          // Join setup
          OutlinedTextField(
            value = joinCodeInput,
            onValueChange = { joinCodeInput = it },
            label = { Text(strings.enterRoomCode) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("wifi_room_code_input"),
          )
          Button(
            onClick = { wifiManager.joinRoom(joinCodeInput, myFighterId) },
            colors = ButtonDefaults.buttonColors(containerColor = StaminaCyan),
            modifier = Modifier.fillMaxWidth().testTag("wifi_join_room_btn"),
          ) {
            Text(strings.joinRoom, color = IronBlack, fontWeight = FontWeight.Black, fontSize = 12.sp)
          }

          if (lobby.status == WifiConnStatus.ERROR_INVALID_CODE) {
            Text(strings.invalidCode, color = DangerRed, fontSize = 12.sp, fontWeight = FontWeight.Bold)
          } else if (lobby.status == WifiConnStatus.DISCONNECTED) {
            Text(strings.connectionLost, color = DangerRed, fontSize = 12.sp, fontWeight = FontWeight.Bold)
          }

          if (lobby.discoveredRooms.isNotEmpty()) {
            Text("Nearby Rooms:", color = ChampionshipGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            lobby.discoveredRooms.forEach { room ->
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(8.dp))
                  .background(SteelSurface)
                  .clickable {
                    joinCodeInput = room.roomCode
                    wifiManager.joinRoom(room.roomCode, myFighterId)
                  }
                  .padding(8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(room.serviceName, color = Color.White, fontSize = 12.sp)
                Text(room.roomCode, color = StaminaCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
              }
            }
          }
        } else {
          // Active Room Lobby
          Surface(
            color = SteelSurface,
            shape = RoundedCornerShape(12.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, StaminaCyan),
          ) {
            Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Text("${strings.roomCode}: ${lobby.roomCode}", color = GoldBright, fontWeight = FontWeight.Black, fontSize = 18.sp)
              Text("LAN IP: ${lobby.localIp}:${lobby.port}", color = SteelSilver, fontSize = 11.sp)
              Text(
                when (lobby.status) {
                  WifiConnStatus.HOSTING_WAITING -> strings.hostWaiting
                  WifiConnStatus.CONNECTING -> "Connecting..."
                  WifiConnStatus.CONNECTED_LOBBY -> "${strings.guestConnected} (${strings.pingLabel}: ${lobby.pingMs}ms)"
                  else -> lobby.status.name
                },
                color = if (lobby.status == WifiConnStatus.CONNECTED_LOBBY) HealthGreen else WarningAmber,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
              )
              val hostF = RosterCatalog.findById(lobby.hostFighterId, fighters)
              val guestF = RosterCatalog.findById(lobby.guestFighterId, fighters)
              Text("Host: ${hostF.name}  VS  Guest: ${guestF.name}", color = Color.White, fontWeight = FontWeight.Bold)
              Text("${strings.selectArena}: ${lobby.arenaId.titleEn} • ${lobby.rounds} ${strings.round}", color = MutedSteel, fontSize = 11.sp)
            }
          }

          Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = { wifiManager.disconnect() }, modifier = Modifier.weight(1f)) {
              Text(strings.back)
            }
            if (lobby.isHost && lobby.status == WifiConnStatus.CONNECTED_LOBBY) {
              Button(
                onClick = {
                  wifiManager.startHostMatch()
                  onLaunchWifiMatch(true)
                },
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                modifier = Modifier.weight(1f).testTag("wifi_start_match_btn"),
              ) {
                Text(strings.startFight, fontWeight = FontWeight.Black)
              }
            }
          }
        }
      }

      // Right: Pick Fighter for Wi-Fi Match
      Column(
        modifier = Modifier.weight(1f).fillMaxHeight(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(strings.menuFighterSelect, color = ChampionshipGold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
          items(fighters, key = { it.id }) { f ->
            val picked = myFighterId == f.id
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(if (picked) CrimsonDark.copy(alpha = 0.6f) else SteelSurface)
                .border(1.dp, if (picked) CrimsonBright else MetallicBorder, RoundedCornerShape(10.dp))
                .clickable {
                  myFighterId = f.id
                  if (lobby.status == WifiConnStatus.CONNECTED_LOBBY || lobby.status == WifiConnStatus.HOSTING_WAITING) {
                    wifiManager.updateLobbySelection(hostArena, hostRounds, f.id)
                  }
                }
                .padding(10.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text("${f.nationalityFlag} ${f.name}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
              Text("${strings.overallLabel} ${f.stats.overall}", color = ChampionshipGold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
          }
        }
      }
    }
  }
}
