package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.i18n.LocalizedStrings
import com.example.model.FighterStats
import com.example.ui.theme.*

@Composable
fun ScreenTopBar(
  title: String,
  coins: Int,
  strings: LocalizedStrings,
  onBack: () -> Unit,
  trailingContent: @Composable RowScope.() -> Unit = {},
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .background(ObsidianSurface.copy(alpha = 0.94f))
      .border(1.dp, MetallicBorder)
      .padding(horizontal = 14.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      IconButton(
        onClick = onBack,
        modifier = Modifier
          .size(48.dp)
          .background(SteelSurface, RoundedCornerShape(10.dp))
          .border(1.dp, MetallicBorder, RoundedCornerShape(10.dp))
          .testTag("screen_back_button"),
      ) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.back, tint = Color.White)
      }
      Text(title, style = MaterialTheme.typography.headlineMedium, color = Color.White)
    }

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      trailingContent()
      Surface(
        color = SteelSurface,
        shape = RoundedCornerShape(8.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, ChampionshipGold),
      ) {
        Text(
          "🪙 $coins",
          color = GoldBright,
          fontWeight = FontWeight.Bold,
          fontSize = 13.sp,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        )
      }
    }
  }
}

@Composable
fun StatBarRow(
  label: String,
  value: Int,
  color: Color = CrimsonPrimary,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Text(label, color = SteelSilver, fontSize = 11.sp, modifier = Modifier.width(84.dp), maxLines = 1)
    LinearProgressIndicator(
      progress = { (value / 100f).coerceIn(0f, 1f) },
      modifier = Modifier.weight(1f).height(7.dp).clip(RoundedCornerShape(4.dp)),
      color = color,
      trackColor = GunmetalCard,
    )
    Text("$value", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(24.dp))
  }
}

@Composable
fun FighterStatsPanel(
  stats: FighterStats,
  strings: LocalizedStrings,
) {
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    StatBarRow(strings.strength, stats.strength, CrimsonPrimary)
    StatBarRow(strings.speed, stats.speed, StaminaCyan)
    StatBarRow(strings.stamina, stats.stamina, HealthGreen)
    StatBarRow(strings.defense, stats.defense, ChampionshipGold)
    StatBarRow(strings.wrestling, stats.wrestling, Color(0xFFA855F7))
    StatBarRow(strings.ground, stats.ground, Color(0xFFFB923C))
  }
}
