package com.example.ui.menu

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.RosterCatalog
import com.example.data.local.ProfileEntity
import com.example.engine3d.GlSceneMode
import com.example.engine3d.MmaGlSurfaceView
import com.example.engine3d.RenderSceneSnapshot
import com.example.i18n.LocalizedStrings
import com.example.model.AppLanguage
import com.example.model.ArenaId
import com.example.model.GraphicsQuality
import com.example.ui.AppScreen
import com.example.ui.theme.*

private data class MenuEntry(
  val title: String,
  val icon: ImageVector,
  val screen: AppScreen,
  val accent: Color,
  val tag: String,
  val featured: Boolean = false,
)

@Composable
fun MainMenuScreen(
  strings: LocalizedStrings,
  language: AppLanguage,
  profile: ProfileEntity,
  graphicsQuality: GraphicsQuality,
  onNavigate: (AppScreen) -> Unit,
  onToggleLanguage: (AppLanguage) -> Unit,
) {
  val menuEntries = listOf(
    MenuEntry(strings.menuCareer, Icons.Default.EmojiEvents, AppScreen.CAREER, ChampionshipGold, "menu_career", featured = true),
    MenuEntry(strings.menuQuickFight, Icons.Default.SportsMma, AppScreen.QUICK_FIGHT, CrimsonPrimary, "menu_quick_fight", featured = true),
    MenuEntry(strings.menuWifiMultiplayer, Icons.Default.Wifi, AppScreen.WIFI_MULTIPLAYER, StaminaCyan, "menu_wifi"),
    MenuEntry(strings.menuTournament, Icons.Default.AccountTree, AppScreen.TOURNAMENT, CrimsonBright, "menu_tournament"),
    MenuEntry(strings.menuChampionship, Icons.Default.MilitaryTech, AppScreen.CHAMPIONSHIP, ChampionshipGold, "menu_championship"),
    MenuEntry(strings.menuTrainingCamp, Icons.Default.FitnessCenter, AppScreen.TRAINING_CAMP, Color(0xFF22C55E), "menu_training"),
    MenuEntry(strings.menuFighterSelect, Icons.Default.Groups, AppScreen.FIGHTER_SELECT, SteelSilver, "menu_fighters"),
    MenuEntry(strings.menuCreateFighter, Icons.Default.PersonAdd, AppScreen.CREATE_FIGHTER, Color(0xFFA855F7), "menu_create"),
    MenuEntry(strings.menuShop, Icons.Default.ShoppingBag, AppScreen.SHOP, ChampionshipGold, "menu_shop"),
    MenuEntry(strings.menuAchievements, Icons.Default.WorkspacePremium, AppScreen.ACHIEVEMENTS, Color(0xFFFB923C), "menu_achievements"),
    MenuEntry(strings.menuStatistics, Icons.Default.BarChart, AppScreen.STATISTICS, StaminaCyan, "menu_statistics"),
    MenuEntry(strings.menuSettings, Icons.Default.Settings, AppScreen.SETTINGS, MutedSteel, "menu_settings"),
  )

  Box(modifier = Modifier.fillMaxSize().background(IronBlack)) {
    // Live Animated 3D Fight Scene in the background
    MmaGlSurfaceView(
      snapshotProvider = {
        RenderSceneSnapshot(
          mode = GlSceneMode.MENU_BACKGROUND,
          arenaId = ArenaId.IRON_DOME,
          quality = graphicsQuality,
          fighter1 = RosterCatalog.thirtyFighters[0],
          fighter2 = RosterCatalog.thirtyFighters[5],
        )
      },
      modifier = Modifier.fillMaxSize(),
    )

    // Atmospheric Dark Gradient Overlay for crisp readability
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(
          Brush.horizontalGradient(
            listOf(Color(0xE807080B), Color(0x9907080B), Color(0xCC07080B))
          )
        )
    )

    Column(
      modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .padding(horizontal = 20.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Top Broadcast Bar
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Image(
            painter = painterResource(id = R.drawable.ic_iron_fists_logo_1796758463650),
            contentDescription = strings.appTitle,
            contentScale = ContentScale.Crop,
            modifier = Modifier
              .size(48.dp)
              .clip(RoundedCornerShape(10.dp))
              .border(1.5.dp, CrimsonPrimary, RoundedCornerShape(10.dp)),
          )
          Column {
            Text(
              strings.appTitle,
              style = MaterialTheme.typography.headlineLarge,
              color = Color.White,
            )
            Text(
              strings.appSubtitle,
              color = CrimsonBright,
              fontSize = 11.sp,
              fontWeight = FontWeight.Bold,
            )
          }
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          // Offline badge
          Surface(
            color = Color(0xFF14532D).copy(alpha = 0.7f),
            shape = RoundedCornerShape(8.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, HealthGreen),
          ) {
            Text(
              strings.offlineReadyBadge,
              color = Color.White,
              fontSize = 10.sp,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            )
          }
          // Coins & Level
          Surface(
            color = ObsidianSurface.copy(alpha = 0.9f),
            shape = RoundedCornerShape(8.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, ChampionshipGold),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text("🪙 ${profile.coins}", color = GoldBright, fontSize = 12.sp, fontWeight = FontWeight.Bold)
              Text("${strings.levelLabel} ${profile.level}", color = SteelSilver, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
          }
          // Language Switcher EN / فارسی
          OutlinedButton(
            onClick = {
              onToggleLanguage(if (language == AppLanguage.EN) AppLanguage.FA else AppLanguage.EN)
            },
            shape = RoundedCornerShape(8.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            modifier = Modifier
              .height(36.dp)
              .testTag("toggle_language_button"),
          ) {
            Icon(Icons.Default.Language, contentDescription = null, tint = ChampionshipGold, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(
              if (language == AppLanguage.EN) "فارسی" else "English",
              color = Color.White,
              fontSize = 12.sp,
              fontWeight = FontWeight.Bold,
            )
          }
        }
      }

      // 12 Interactive Menu Cards Grid
      LazyVerticalGrid(
        columns = GridCells.Fixed(4),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.weight(1f),
      ) {
        items(menuEntries) { item ->
          MenuTileCard(
            entry = item,
            onClick = { onNavigate(item.screen) },
          )
        }
      }
    }
  }
}

@Composable
private fun MenuTileCard(
  entry: MenuEntry,
  onClick: () -> Unit,
) {
  val bg = if (entry.featured) {
    Brush.linearGradient(listOf(entry.accent.copy(alpha = 0.34f), ObsidianSurface.copy(alpha = 0.92f)))
  } else {
    Brush.linearGradient(listOf(SteelSurface.copy(alpha = 0.88f), ObsidianSurface.copy(alpha = 0.92f)))
  }

  Box(
    modifier = Modifier
      .height(82.dp)
      .clip(RoundedCornerShape(14.dp))
      .background(bg)
      .border(
        width = if (entry.featured) 1.5.dp else 1.dp,
        color = if (entry.featured) entry.accent else MetallicBorder,
        shape = RoundedCornerShape(14.dp),
      )
      .clickable(onClick = onClick)
      .testTag(entry.tag)
      .padding(horizontal = 12.dp, vertical = 10.dp),
  ) {
    Column(
      modifier = Modifier.fillMaxSize(),
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      Box(
        modifier = Modifier
          .size(30.dp)
          .clip(CircleShape)
          .background(entry.accent.copy(alpha = 0.22f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = entry.icon,
          contentDescription = entry.title,
          tint = entry.accent,
          modifier = Modifier.size(18.dp),
        )
      }
      Text(
        text = entry.title,
        color = Color.White,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 12.sp,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        lineHeight = 14.sp,
      )
    }
  }
}
