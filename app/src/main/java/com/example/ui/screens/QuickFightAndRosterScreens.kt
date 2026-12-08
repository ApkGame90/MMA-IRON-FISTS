package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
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
import com.example.data.RosterCatalog
import com.example.data.local.CustomFighterEntity
import com.example.data.local.ProfileEntity
import com.example.engine3d.GlSceneMode
import com.example.engine3d.MmaGlSurfaceView
import com.example.engine3d.RenderSceneSnapshot
import com.example.i18n.LocalizedStrings
import com.example.model.*
import com.example.ui.theme.*

@Composable
fun QuickFightSetupScreen(
  strings: LocalizedStrings,
  isPersian: Boolean,
  profile: ProfileEntity,
  fighters: List<FighterProfile>,
  selectedP1Id: String,
  selectedP2Id: String,
  selectedArena: ArenaId,
  graphicsQuality: GraphicsQuality,
  isFighterUnlocked: (String) -> Boolean,
  isArenaUnlocked: (ArenaId) -> Boolean,
  onSelectP1: (String) -> Unit,
  onSelectP2: (String) -> Unit,
  onSelectArena: (ArenaId) -> Unit,
  onStartFight: (FighterProfile, FighterProfile, ArenaId, Int, AiDifficulty, Boolean) -> Unit,
  onBack: () -> Unit,
) {
  BackHandler(onBack = onBack)

  var rounds by remember { mutableIntStateOf(3) }
  var difficulty by remember { mutableStateOf(AiDifficulty.NORMAL) }
  var sameDevice2P by remember { mutableStateOf(false) }
  var pickingForP1 by remember { mutableStateOf(true) }

  val p1 = RosterCatalog.findById(selectedP1Id, fighters)
  val p2 = RosterCatalog.findById(selectedP2Id, fighters)

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(IronBlack)
      .windowInsetsPadding(WindowInsets.safeDrawing),
  ) {
    ScreenTopBar(title = strings.menuQuickFight, coins = profile.coins, strings = strings, onBack = onBack)

    Row(
      modifier = Modifier.fillMaxSize().padding(14.dp),
      horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Left: Matchup Summary + 3D Preview
      Column(
        modifier = Modifier
          .weight(1f)
          .fillMaxHeight()
          .background(ObsidianSurface, RoundedCornerShape(14.dp))
          .border(1.dp, MetallicBorder, RoundedCornerShape(14.dp))
          .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          FilterChip(
            selected = pickingForP1,
            onClick = { pickingForP1 = true },
            label = { Text("${strings.selectP1}: ${p1.name}", maxLines = 1) },
            modifier = Modifier.weight(1f),
          )
          FilterChip(
            selected = !pickingForP1,
            onClick = { pickingForP1 = false },
            label = { Text("${strings.selectP2}: ${p2.name}", maxLines = 1) },
            modifier = Modifier.weight(1f),
          )
        }

        Box(
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f)
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, MetallicBorder, RoundedCornerShape(12.dp)),
        ) {
          MmaGlSurfaceView(
            snapshotProvider = {
              RenderSceneSnapshot(
                mode = GlSceneMode.FIGHTER_PREVIEW,
                arenaId = selectedArena,
                quality = graphicsQuality,
                fighter1 = if (pickingForP1) p1 else p2,
              )
            },
            modifier = Modifier.fillMaxSize(),
          )
          val activeF = if (pickingForP1) p1 else p2
          Column(
            modifier = Modifier
              .align(Alignment.BottomStart)
              .background(Color(0xBB07080B))
              .padding(8.dp),
          ) {
            Text("${activeF.nationalityFlag} ${activeF.name} (${strings.overallLabel} ${activeF.stats.overall})", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text("${if (isPersian) activeF.style.titleFa else activeF.style.titleEn} • ${if (isPersian) activeF.division.titleFa else activeF.division.titleEn}", color = ChampionshipGold, fontSize = 11.sp)
          }
        }

        // Match Settings
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          OutlinedButton(
            onClick = { rounds = if (rounds == 3) 5 else 3 },
            modifier = Modifier.weight(1f),
          ) {
            Text("${strings.selectRounds}: $rounds", fontSize = 11.sp)
          }
          OutlinedButton(
            onClick = {
              val vals = AiDifficulty.entries
              difficulty = vals[(difficulty.ordinal + 1) % vals.size]
            },
            enabled = !sameDevice2P,
            modifier = Modifier.weight(1f),
          ) {
            Text(if (isPersian) difficulty.titleFa else difficulty.titleEn, fontSize = 11.sp)
          }
          FilterChip(
            selected = sameDevice2P,
            onClick = { sameDevice2P = !sameDevice2P },
            label = { Text(strings.sameDevice2P, fontSize = 10.sp) },
          )
        }

        Button(
          onClick = { onStartFight(p1, p2, selectedArena, rounds, difficulty, sameDevice2P) },
          colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("launch_quick_fight_button"),
        ) {
          Icon(Icons.Default.SportsMma, contentDescription = null)
          Spacer(Modifier.width(8.dp))
          Text(strings.fightNow, fontWeight = FontWeight.Black, fontSize = 15.sp)
        }
      }

      // Right: Fighter Roster & Arena Selector
      Column(
        modifier = Modifier
          .weight(1.25f)
          .fillMaxHeight(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(strings.selectArena, color = ChampionshipGold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(ArenaId.entries) { arena ->
            val unlocked = isArenaUnlocked(arena)
            val isSel = selectedArena == arena
            Surface(
              color = if (isSel) CrimsonDark else SteelSurface,
              shape = RoundedCornerShape(10.dp),
              border = androidx.compose.foundation.BorderStroke(1.dp, if (isSel) CrimsonBright else MetallicBorder),
              modifier = Modifier
                .clickable(enabled = unlocked) { onSelectArena(arena) }
                .testTag("arena_chip_${arena.name}"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                if (!unlocked) Icon(Icons.Default.Lock, contentDescription = null, tint = ChampionshipGold, modifier = Modifier.size(14.dp))
                Text(if (isPersian) arena.titleFa else arena.titleEn, color = if (unlocked) Color.White else MutedSteel, fontSize = 12.sp, fontWeight = FontWeight.Bold)
              }
            }
          }
        }

        Text("${strings.menuFighterSelect} (${fighters.size})", color = ChampionshipGold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        LazyColumn(
          verticalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.weight(1f),
        ) {
          items(fighters, key = { it.id }) { f ->
            val unlocked = isFighterUnlocked(f.id)
            val isPicked = (pickingForP1 && f.id == selectedP1Id) || (!pickingForP1 && f.id == selectedP2Id)
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(if (isPicked) CrimsonDark.copy(alpha = 0.6f) else SteelSurface)
                .border(1.dp, if (isPicked) CrimsonBright else MetallicBorder, RoundedCornerShape(10.dp))
                .clickable(enabled = unlocked) {
                  if (pickingForP1) onSelectP1(f.id) else onSelectP2(f.id)
                }
                .padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column {
                Text("${f.nationalityFlag} ${f.name}", color = if (unlocked) Color.White else MutedSteel, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text(
                  "${if (isPersian) f.style.titleFa else f.style.titleEn} • ${if (isPersian) f.division.titleFa else f.division.titleEn}",
                  color = MutedSteel,
                  fontSize = 11.sp,
                )
              }
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${strings.overallLabel} ${f.stats.overall}", color = ChampionshipGold, fontWeight = FontWeight.Black, fontSize = 13.sp)
                if (!unlocked) {
                  Icon(Icons.Default.Lock, contentDescription = strings.locked, tint = ChampionshipGold, modifier = Modifier.size(16.dp))
                } else if (isPicked) {
                  Icon(Icons.Default.Check, contentDescription = null, tint = HealthGreen, modifier = Modifier.size(18.dp))
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun FighterSelectScreen(
  strings: LocalizedStrings,
  isPersian: Boolean,
  profile: ProfileEntity,
  fighters: List<FighterProfile>,
  selectedP1Id: String,
  graphicsQuality: GraphicsQuality,
  isFighterUnlocked: (String) -> Boolean,
  onSelectFighter: (String) -> Unit,
  onUnlockFighter: (FighterProfile) -> Unit,
  onBack: () -> Unit,
) {
  BackHandler(onBack = onBack)

  var divisionFilter by remember { mutableStateOf<WeightDivision?>(null) }
  var previewId by remember { mutableStateOf(selectedP1Id) }
  val filtered = remember(fighters, divisionFilter) {
    if (divisionFilter == null) fighters else fighters.filter { it.division == divisionFilter }
  }
  val previewFighter = RosterCatalog.findById(previewId, fighters)
  val unlocked = isFighterUnlocked(previewFighter.id)

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(IronBlack)
      .windowInsetsPadding(WindowInsets.safeDrawing),
  ) {
    ScreenTopBar(title = strings.menuFighterSelect, coins = profile.coins, strings = strings, onBack = onBack)

    LazyRow(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      item {
        FilterChip(
          selected = divisionFilter == null,
          onClick = { divisionFilter = null },
          label = { Text("ALL (${fighters.size})", fontSize = 11.sp) },
        )
      }
      items(WeightDivision.entries) { div ->
        FilterChip(
          selected = divisionFilter == div,
          onClick = { divisionFilter = div },
          label = { Text(if (isPersian) div.titleFa else div.titleEn, fontSize = 11.sp) },
        )
      }
    }

    Row(
      modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 4.dp),
      horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // 3D Preview + Full Stats
      Column(
        modifier = Modifier
          .weight(1f)
          .fillMaxHeight()
          .background(ObsidianSurface, RoundedCornerShape(14.dp))
          .border(1.dp, MetallicBorder, RoundedCornerShape(14.dp))
          .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f)
            .clip(RoundedCornerShape(10.dp)),
        ) {
          MmaGlSurfaceView(
            snapshotProvider = {
              RenderSceneSnapshot(
                mode = GlSceneMode.FIGHTER_PREVIEW,
                arenaId = ArenaId.GRAND_CHAMPIONSHIP,
                quality = graphicsQuality,
                fighter1 = previewFighter,
              )
            },
            modifier = Modifier.fillMaxSize(),
          )
        }
        Text(
          "${previewFighter.nationalityFlag} ${previewFighter.name} — \"${if (isPersian) previewFighter.nicknameFa else previewFighter.nickname}\"",
          color = Color.White,
          fontWeight = FontWeight.Black,
          fontSize = 14.sp,
        )
        Text(
          "${previewFighter.appearance.heightCm} cm • ${previewFighter.appearance.weightKg} kg • ${previewFighter.wins}W-${previewFighter.losses}L (${previewFighter.knockouts} KO)",
          color = SteelSilver,
          fontSize = 11.sp,
        )
        Text(
          "★ ${if (isPersian) previewFighter.specialAbilityFa else previewFighter.specialAbility}",
          color = ChampionshipGold,
          fontSize = 11.sp,
          fontWeight = FontWeight.Bold,
        )
        FighterStatsPanel(previewFighter.stats, strings)

        if (unlocked) {
          Button(
            onClick = { onSelectFighter(previewFighter.id); onBack() },
            colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
            modifier = Modifier.fillMaxWidth().testTag("confirm_select_fighter"),
          ) {
            Text(if (previewFighter.id == selectedP1Id) strings.equipped else strings.equip)
          }
        } else {
          Button(
            onClick = { onUnlockFighter(previewFighter) },
            colors = ButtonDefaults.buttonColors(containerColor = ChampionshipGold),
            modifier = Modifier.fillMaxWidth().testTag("unlock_fighter_button"),
          ) {
            Text("${strings.buy} (🪙 ${previewFighter.unlockCost})", color = IronBlack, fontWeight = FontWeight.Black)
          }
        }
      }

      // Roster List
      LazyColumn(
        modifier = Modifier.weight(1f).fillMaxHeight(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        items(filtered, key = { it.id }) { f ->
          val fUnlocked = isFighterUnlocked(f.id)
          val selected = previewFighter.id == f.id
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(10.dp))
              .background(if (selected) CrimsonDark.copy(alpha = 0.6f) else SteelSurface)
              .border(1.dp, if (selected) CrimsonBright else MetallicBorder, RoundedCornerShape(10.dp))
              .clickable { previewId = f.id }
              .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column {
              Text("${f.nationalityFlag} ${f.name}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
              Text(
                "${if (isPersian) f.style.titleFa else f.style.titleEn} • ${if (isPersian) f.division.titleFa else f.division.titleEn}",
                color = MutedSteel,
                fontSize = 11.sp,
              )
            }
            Text(
              if (fUnlocked) "${strings.overallLabel} ${f.stats.overall}" else "🔒 🪙${f.unlockCost}",
              color = if (fUnlocked) ChampionshipGold else SteelSilver,
              fontWeight = FontWeight.Bold,
              fontSize = 12.sp,
            )
          }
        }
      }
    }
  }
}

@Composable
fun CreateFighterScreen(
  strings: LocalizedStrings,
  isPersian: Boolean,
  profile: ProfileEntity,
  graphicsQuality: GraphicsQuality,
  onSaveFighter: (CustomFighterEntity) -> Unit,
  onBack: () -> Unit,
) {
  BackHandler(onBack = onBack)

  var name by remember { mutableStateOf("Kurosh Striker") }
  var nickname by remember { mutableStateOf("Iron Heart") }
  var flag by remember { mutableStateOf("🇮🇷") }
  var style by remember { mutableStateOf(FightingStyle.MMA) }
  var division by remember { mutableStateOf(WeightDivision.WELTERWEIGHT) }
  var skinColor by remember { mutableLongStateOf(0xFFD9A37E) }
  var hairStyle by remember { mutableStateOf(HairStyle.FADE) }
  var hairColor by remember { mutableLongStateOf(0xFF18181B) }
  var beardStyle by remember { mutableStateOf(BeardStyle.FULL_BEARD) }
  var bodyType by remember { mutableStateOf(BodyType.ATHLETIC) }
  var tattoo by remember { mutableStateOf(TattooStyle.TRIBAL_ARM) }
  var shortsColor by remember { mutableLongStateOf(0xFFE11D48) }
  var gloveColor by remember { mutableLongStateOf(0xFF18181B) }
  var outfit by remember { mutableStateOf(EntranceOutfit.NONE) }
  var heightCm by remember { mutableIntStateOf(181) }

  val previewProfile = FighterProfile(
    id = "preview_custom",
    name = name,
    nickname = nickname,
    nicknameFa = nickname,
    style = style,
    division = division,
    nationalityCode = "IR",
    nationalityFlag = flag,
    stats = FighterStats(82, 84, 83, 80, 78, 78),
    specialAbility = "Custom Iron Combo",
    specialAbilityFa = "کمبوی اختصاصی",
    appearance = FighterAppearance(
      skinColor = skinColor,
      hairStyle = hairStyle,
      hairColor = hairColor,
      beardStyle = beardStyle,
      bodyType = bodyType,
      heightCm = heightCm,
      weightKg = division.limitKg,
      tattooStyle = tattoo,
      shortsColor = shortsColor,
      shortsTrimColor = 0xFFF59E0B,
      gloveColor = gloveColor,
      entranceOutfit = outfit,
    ),
  )

  val skinSwatches = listOf(0xFFF4D1B8L, 0xFFD9A37EL, 0xFFC1865EL, 0xFF8C5638L, 0xFF4F2F1DL)
  val kitSwatches = listOf(0xFFE11D48L, 0xFF2563EBL, 0xFFF59E0BL, 0xFF16A34AL, 0xFF18181BL, 0xFF9333EAL)
  val flagOptions = listOf("🇮🇷", "🇺🇸", "🇧🇷", "🇯🇵", "🇬🇧", "🇹🇭", "🇩🇪", "🇵🇱")

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(IronBlack)
      .windowInsetsPadding(WindowInsets.safeDrawing),
  ) {
    ScreenTopBar(title = strings.menuCreateFighter, coins = profile.coins, strings = strings, onBack = onBack)

    Row(
      modifier = Modifier.fillMaxSize().padding(14.dp),
      horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Live 3D Turntable Preview
      Box(
        modifier = Modifier
          .weight(0.9f)
          .fillMaxHeight()
          .clip(RoundedCornerShape(14.dp))
          .border(1.dp, MetallicBorder, RoundedCornerShape(14.dp)),
      ) {
        MmaGlSurfaceView(
          snapshotProvider = {
            RenderSceneSnapshot(
              mode = GlSceneMode.FIGHTER_PREVIEW,
              arenaId = ArenaId.NIGHT_FIGHT,
              quality = graphicsQuality,
              fighter1 = previewProfile,
            )
          },
          modifier = Modifier.fillMaxSize(),
        )
        Column(
          modifier = Modifier
            .align(Alignment.BottomStart)
            .fillMaxWidth()
            .background(Color(0xCC07080B))
            .padding(10.dp),
        ) {
          Text("$flag $name", color = Color.White, fontWeight = FontWeight.Black, fontSize = 15.sp)
          Text("\"$nickname\" • $heightCm cm • ${division.limitKg} kg", color = ChampionshipGold, fontSize = 11.sp)
        }
      }

      // Customization Form
      Column(
        modifier = Modifier
          .weight(1.3f)
          .fillMaxHeight()
          .verticalScroll(rememberScrollState())
          .background(ObsidianSurface, RoundedCornerShape(14.dp))
          .border(1.dp, MetallicBorder, RoundedCornerShape(14.dp))
          .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = name,
            onValueChange = { name = it.take(24) },
            label = { Text(strings.fighterName) },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = nickname,
            onValueChange = { nickname = it.take(24) },
            label = { Text(strings.nickname) },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }

        // Flag & Style & Division
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          items(flagOptions) { f ->
            FilterChip(selected = flag == f, onClick = { flag = f }, label = { Text(f, fontSize = 16.sp) })
          }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          items(FightingStyle.entries) { st ->
            FilterChip(selected = style == st, onClick = { style = st }, label = { Text(if (isPersian) st.titleFa else st.titleEn, fontSize = 11.sp) })
          }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          items(WeightDivision.entries) { div ->
            FilterChip(selected = division == div, onClick = { division = div }, label = { Text(if (isPersian) div.titleFa else div.titleEn, fontSize = 11.sp) })
          }
        }

        // Skin tone swatches
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Skin", color = SteelSilver, fontSize = 12.sp, modifier = Modifier.width(56.dp))
          skinSwatches.forEach { c ->
            Box(
              modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(Color(c))
                .border(2.dp, if (skinColor == c) ChampionshipGold else Color.Transparent, CircleShape)
                .clickable { skinColor = c },
            )
          }
        }

        // Shorts & Glove Swatches
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Shorts", color = SteelSilver, fontSize = 12.sp, modifier = Modifier.width(56.dp))
          kitSwatches.forEach { c ->
            Box(
              modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(Color(c))
                .border(2.dp, if (shortsColor == c) Color.White else Color.Transparent, CircleShape)
                .clickable { shortsColor = c },
            )
          }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Gloves", color = SteelSilver, fontSize = 12.sp, modifier = Modifier.width(56.dp))
          kitSwatches.forEach { c ->
            Box(
              modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(Color(c))
                .border(2.dp, if (gloveColor == c) Color.White else Color.Transparent, CircleShape)
                .clickable { gloveColor = c },
            )
          }
        }

        // Hair, Beard, Body, Tattoo, Outfit cyclers
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(
            onClick = { hairStyle = HairStyle.entries[(hairStyle.ordinal + 1) % HairStyle.entries.size] },
            modifier = Modifier.weight(1f),
          ) { Text("Hair: ${if (isPersian) hairStyle.titleFa else hairStyle.titleEn}", fontSize = 11.sp, maxLines = 1) }
          OutlinedButton(
            onClick = { beardStyle = BeardStyle.entries[(beardStyle.ordinal + 1) % BeardStyle.entries.size] },
            modifier = Modifier.weight(1f),
          ) { Text("Beard: ${if (isPersian) beardStyle.titleFa else beardStyle.titleEn}", fontSize = 11.sp, maxLines = 1) }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(
            onClick = { bodyType = BodyType.entries[(bodyType.ordinal + 1) % BodyType.entries.size] },
            modifier = Modifier.weight(1f),
          ) { Text("Body: ${if (isPersian) bodyType.titleFa else bodyType.titleEn}", fontSize = 11.sp, maxLines = 1) }
          OutlinedButton(
            onClick = { tattoo = TattooStyle.entries[(tattoo.ordinal + 1) % TattooStyle.entries.size] },
            modifier = Modifier.weight(1f),
          ) { Text("Tattoo: ${if (isPersian) tattoo.titleFa else tattoo.titleEn}", fontSize = 11.sp, maxLines = 1) }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Height: $heightCm cm", color = SteelSilver, fontSize = 12.sp)
          Slider(
            value = heightCm.toFloat(),
            onValueChange = { heightCm = it.toInt() },
            valueRange = 162f..202f,
            modifier = Modifier.weight(1f),
          )
        }

        Button(
          onClick = {
            onSaveFighter(
              CustomFighterEntity(
                id = "custom_${System.currentTimeMillis()}",
                name = name.ifBlank { "Iron Fighter" },
                nickname = nickname.ifBlank { "The Prospect" },
                styleName = style.name,
                divisionName = division.name,
                nationalityCode = "CUSTOM",
                nationalityFlag = flag,
                strength = 82, speed = 84, stamina = 83, defense = 80, wrestling = 78, ground = 78,
                skinColor = skinColor,
                hairStyleName = hairStyle.name,
                hairColor = hairColor,
                beardStyleName = beardStyle.name,
                bodyTypeName = bodyType.name,
                heightCm = heightCm,
                weightKg = division.limitKg,
                tattooStyleName = tattoo.name,
                shortsColor = shortsColor,
                shortsTrimColor = 0xFFF59E0B,
                gloveColor = gloveColor,
                entranceOutfitName = outfit.name,
                facePreset = 0,
              )
            )
          },
          colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_custom_fighter_button"),
        ) {
          Text(strings.saveFighter, fontWeight = FontWeight.Black)
        }
      }
    }
  }
}
