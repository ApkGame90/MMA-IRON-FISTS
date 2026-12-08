package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.FightSoundEngine
import com.example.data.CareerBoutRecord
import com.example.data.GameRepository
import com.example.data.RosterCatalog
import com.example.data.local.*
import com.example.i18n.GameStrings
import com.example.i18n.LocalizedStrings
import com.example.model.*
import com.example.multiplayer.LocalWifiMultiplayerManager
import com.example.ui.fight.MatchConfig
import com.example.ui.fight.MatchResultSummary
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

enum class AppScreen {
  MAIN_MENU,
  CAREER,
  QUICK_FIGHT,
  WIFI_MULTIPLAYER,
  TOURNAMENT,
  CHAMPIONSHIP,
  TRAINING_CAMP,
  FIGHTER_SELECT,
  CREATE_FIGHTER,
  SHOP,
  ACHIEVEMENTS,
  STATISTICS,
  SETTINGS,
  FIGHT_ARENA,
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

  private val db = MmaDatabase.getInstance(application)
  private val repo = GameRepository(db.gameDao())
  val soundEngine = FightSoundEngine(application)
  val wifiManager = LocalWifiMultiplayerManager(application)

  private val _screenStack = MutableStateFlow(listOf(AppScreen.MAIN_MENU))
  val currentScreen: StateFlow<AppScreen> =
    _screenStack.map { it.last() }.stateIn(viewModelScope, SharingStarted.Eagerly, AppScreen.MAIN_MENU)

  val profile: StateFlow<ProfileEntity> =
    repo.profile.stateIn(viewModelScope, SharingStarted.Eagerly, ProfileEntity())

  val career: StateFlow<CareerEntity> =
    repo.career.stateIn(viewModelScope, SharingStarted.Eagerly, CareerEntity())

  val settings: StateFlow<SettingsEntity> =
    repo.settings.stateIn(viewModelScope, SharingStarted.Eagerly, SettingsEntity())

  val achievements: StateFlow<List<AchievementEntity>> =
    repo.achievements.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

  val tournament: StateFlow<TournamentEntity> =
    repo.tournament.stateIn(viewModelScope, SharingStarted.Eagerly, TournamentEntity())

  val customFighters: StateFlow<List<FighterProfile>> =
    repo.customFighters.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

  val allFighters: StateFlow<List<FighterProfile>> =
    customFighters.map { custom -> custom + RosterCatalog.thirtyFighters }
      .stateIn(viewModelScope, SharingStarted.Eagerly, RosterCatalog.thirtyFighters)

  val language: StateFlow<AppLanguage> =
    settings.map { if (it.languageCode == AppLanguage.FA.code) AppLanguage.FA else AppLanguage.EN }
      .stateIn(viewModelScope, SharingStarted.Eagerly, AppLanguage.EN)

  val strings: StateFlow<LocalizedStrings> =
    language.map { GameStrings.of(it) }
      .stateIn(viewModelScope, SharingStarted.Eagerly, GameStrings.english)

  private val _selectedP1Id = MutableStateFlow("f01")
  val selectedP1Id: StateFlow<String> = _selectedP1Id.asStateFlow()

  private val _selectedP2Id = MutableStateFlow("f02")
  val selectedP2Id: StateFlow<String> = _selectedP2Id.asStateFlow()

  private val _selectedArena = MutableStateFlow(ArenaId.IRON_DOME)
  val selectedArena: StateFlow<ArenaId> = _selectedArena.asStateFlow()

  private val _activeMatch = MutableStateFlow<MatchConfig?>(null)
  val activeMatch: StateFlow<MatchConfig?> = _activeMatch.asStateFlow()

  private val _toastMessage = MutableStateFlow<String?>(null)
  val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

  init {
    viewModelScope.launch {
      repo.ensureSeeded()
      settings.collect { s ->
        soundEngine.setVolumes(s.sfxVolume, s.musicVolume)
      }
    }
  }

  fun navigateTo(screen: AppScreen) {
    val cur = _screenStack.value
    if (cur.lastOrNull() != screen) {
      _screenStack.value = cur + screen
    }
  }

  fun popBack() {
    val cur = _screenStack.value
    if (cur.size > 1) {
      _screenStack.value = cur.dropLast(1)
    }
  }

  fun resetToMenu() {
    _screenStack.value = listOf(AppScreen.MAIN_MENU)
  }

  fun clearToast() {
    _toastMessage.value = null
  }

  fun showToast(msg: String) {
    _toastMessage.value = msg
  }

  fun setLanguage(lang: AppLanguage) {
    viewModelScope.launch {
      repo.saveSettings(settings.value.copy(languageCode = lang.code))
    }
  }

  fun updateSettings(updated: SettingsEntity) {
    viewModelScope.launch {
      repo.saveSettings(updated)
    }
  }

  fun selectP1(id: String) { _selectedP1Id.value = id }
  fun selectP2(id: String) { _selectedP2Id.value = id }
  fun selectArena(id: ArenaId) { _selectedArena.value = id }

  fun isFighterUnlocked(id: String): Boolean {
    if (customFighters.value.any { it.id == id }) return true
    val set = profile.value.unlockedFightersCsv.split(",")
    return set.contains(id)
  }

  fun isArenaUnlocked(id: ArenaId): Boolean =
    profile.value.unlockedArenasCsv.split(",").contains(id.name)

  fun unlockFighter(f: FighterProfile) {
    viewModelScope.launch {
      val ok = repo.unlockFighter(f.id, f.unlockCost)
      _toastMessage.value = if (ok) "${f.name} Unlocked!" else "Not enough coins!"
    }
  }

  fun unlockArena(arena: ArenaId) {
    viewModelScope.launch {
      val ok = repo.unlockArena(arena, arena.unlockCost)
      _toastMessage.value = if (ok) "${arena.titleEn} Unlocked!" else "Not enough coins!"
    }
  }

  fun buyOrEquipEquipment(eq: ShopEquipment) {
    viewModelScope.launch {
      val ok = repo.buyOrEquipEquipment(eq)
      _toastMessage.value = if (ok) "${eq.nameEn} Equipped!" else "Not enough coins!"
    }
  }

  fun saveCustomFighter(entity: CustomFighterEntity) {
    viewModelScope.launch {
      repo.saveCustomFighter(entity)
      _selectedP1Id.value = entity.id
      _toastMessage.value = "${entity.name} Saved!"
      popBack()
    }
  }

  fun startQuickFight(
    p1: FighterProfile,
    p2: FighterProfile,
    arenaId: ArenaId,
    rounds: Int,
    difficulty: AiDifficulty,
    sameDevice2P: Boolean,
  ) {
    val p1Boosted = applyEquippedGearBonus(p1)
    _activeMatch.value = MatchConfig(
      mode = if (sameDevice2P) GameModeType.SAME_DEVICE_2P else GameModeType.QUICK_FIGHT,
      fighter1 = p1Boosted,
      fighter2 = p2,
      arenaId = arenaId,
      totalRounds = rounds,
      difficulty = difficulty,
      isSameDevice2P = sameDevice2P,
    )
    navigateTo(AppScreen.FIGHT_ARENA)
  }

  fun startTrainingSparring() {
    val p1 = RosterCatalog.findById(_selectedP1Id.value, customFighters.value)
    val p2 = RosterCatalog.findById(_selectedP2Id.value, customFighters.value)
    _activeMatch.value = MatchConfig(
      mode = GameModeType.TRAINING,
      fighter1 = applyEquippedGearBonus(p1),
      fighter2 = p2,
      arenaId = _selectedArena.value,
      totalRounds = 3,
      difficulty = AiDifficulty.EASY,
    )
    navigateTo(AppScreen.FIGHT_ARENA)
  }

  fun startCareer(name: String, nickname: String, flag: String, style: FightingStyle, division: WeightDivision) {
    viewModelScope.launch {
      val divFighters = RosterCatalog.thirtyFighters.filter { it.division == division }
      val firstOpp = divFighters.firstOrNull()?.id ?: "f01"
      val newCareer = CareerEntity(
        active = true,
        fighterId = "career_player",
        fighterName = name.ifBlank { "Aria Iron" },
        nickname = nickname.ifBlank { "The Prospect" },
        nationalityFlag = flag,
        styleName = style.name,
        divisionName = division.name,
        stageIndex = 0,
        week = 1,
        wins = 0,
        losses = 0,
        knockouts = 0,
        submissions = 0,
        reputation = 15,
        ranking = 15,
        rivalId = firstOpp,
        beltDefenses = 0,
        retired = false,
        strength = 70,
        speed = 72,
        stamina = 72,
        defense = 69,
        wrestling = 68,
        ground = 68,
        nextOpponentId = firstOpp,
        historyJson = "[]",
      )
      repo.saveCareer(newCareer)
    }
  }

  fun launchCareerFight() {
    val c = career.value
    if (!c.active || c.retired) return
    val p1 = buildCareerFighterProfile(c)
    val opp = RosterCatalog.findById(c.nextOpponentId, customFighters.value)
    val stage = CareerStage.entries.getOrElse(c.stageIndex) { CareerStage.AMATEUR }
    val diff = when (c.stageIndex) {
      0, 1 -> AiDifficulty.EASY
      2, 3 -> AiDifficulty.NORMAL
      4 -> AiDifficulty.HARD
      else -> AiDifficulty.EXPERT
    }
    val arena = when (c.stageIndex) {
      0 -> ArenaId.UNDERGROUND
      1, 2 -> ArenaId.IRON_DOME
      3, 4 -> ArenaId.NIGHT_FIGHT
      5 -> ArenaId.GRAND_CHAMPIONSHIP
      else -> ArenaId.WORLD_ARENA
    }
    _activeMatch.value = MatchConfig(
      mode = GameModeType.CAREER,
      fighter1 = p1,
      fighter2 = opp,
      arenaId = arena,
      totalRounds = if (stage.rankIndex >= 5) 5 else 3,
      difficulty = diff,
      p1IsChampion = stage.rankIndex >= 5,
      championshipDivision = if (stage.rankIndex >= 4) p1.division else null,
    )
    navigateTo(AppScreen.FIGHT_ARENA)
  }

  fun performTrainingDrill(drill: TrainingDrill) {
    viewModelScope.launch {
      val ok = repo.performTraining(drill)
      _toastMessage.value = if (ok) "${drill.titleEn}: ${drill.targetStatEn}" else "Insufficient Coins or Energy!"
    }
  }

  fun restCareerAndGym() {
    viewModelScope.launch {
      repo.restAndRecover()
      _toastMessage.value = "Energy Restored to 100%"
    }
  }

  fun upgradeGym() {
    viewModelScope.launch {
      val ok = repo.upgradeGym()
      _toastMessage.value = if (ok) "Gym Upgraded!" else "Need more Coins or Max Level"
    }
  }

  fun retireCareer() {
    viewModelScope.launch {
      repo.saveCareer(career.value.copy(retired = true))
    }
  }

  fun resetCareer() {
    viewModelScope.launch {
      repo.saveCareer(CareerEntity(active = false))
    }
  }

  fun startNewTournament(division: WeightDivision, playerFighterId: String) {
    viewModelScope.launch {
      val pool = RosterCatalog.thirtyFighters.filter { it.division == division }.toMutableList()
      val extras = RosterCatalog.thirtyFighters.filter { it.id != playerFighterId && !pool.contains(it) }
      while (pool.size < 7) pool.add(extras[pool.size % extras.size])
      val bracket = (listOf(playerFighterId) + pool.map { it.id }.filter { it != playerFighterId }.take(7))
      repo.saveTournament(
        TournamentEntity(
          active = true,
          divisionName = division.name,
          roundIndex = 0,
          bracketCsv = bracket.joinToString(","),
          winnersCsv = "",
          playerFighterId = playerFighterId,
          championId = "",
        )
      )
    }
  }

  fun launchNextTournamentFight() {
    val t = tournament.value
    if (!t.active || t.roundIndex >= 3) return
    val ids = t.bracketCsv.split(",").filter { it.isNotBlank() }
    val p1 = RosterCatalog.findById(t.playerFighterId, customFighters.value)
    val oppId = ids.firstOrNull { it != t.playerFighterId } ?: "f02"
    val opp = RosterCatalog.findById(oppId, customFighters.value)
    val diff = when (t.roundIndex) {
      0 -> AiDifficulty.NORMAL
      1 -> AiDifficulty.HARD
      else -> AiDifficulty.EXPERT
    }
    _activeMatch.value = MatchConfig(
      mode = GameModeType.TOURNAMENT,
      fighter1 = applyEquippedGearBonus(p1),
      fighter2 = opp,
      arenaId = if (t.roundIndex == 2) ArenaId.GRAND_CHAMPIONSHIP else ArenaId.IRON_DOME,
      totalRounds = if (t.roundIndex == 2) 5 else 3,
      difficulty = diff,
    )
    navigateTo(AppScreen.FIGHT_ARENA)
  }

  fun launchChampionshipBout(division: WeightDivision, challenger: FighterProfile, champion: FighterProfile) {
    _activeMatch.value = MatchConfig(
      mode = GameModeType.CHAMPIONSHIP,
      fighter1 = applyEquippedGearBonus(challenger),
      fighter2 = champion,
      arenaId = ArenaId.GRAND_CHAMPIONSHIP,
      totalRounds = 5,
      difficulty = AiDifficulty.HARD,
      p2IsChampion = true,
      championshipDivision = division,
    )
    navigateTo(AppScreen.FIGHT_ARENA)
  }

  fun launchWifiMatch(isHost: Boolean) {
    val lobby = wifiManager.lobby.value
    val p1 = RosterCatalog.findById(lobby.hostFighterId, customFighters.value)
    val p2 = RosterCatalog.findById(lobby.guestFighterId, customFighters.value)
    _activeMatch.value = MatchConfig(
      mode = GameModeType.WIFI_MULTIPLAYER,
      fighter1 = p1,
      fighter2 = p2,
      arenaId = lobby.arenaId,
      totalRounds = lobby.rounds,
      isWifiHost = isHost,
      isWifiGuest = !isHost,
    )
    navigateTo(AppScreen.FIGHT_ARENA)
  }

  fun onMatchFinished(summary: MatchResultSummary) {
    viewModelScope.launch {
      repo.recordMatchOutcome(
        playerWon = summary.playerWon,
        method = summary.method,
        strikesLanded = summary.strikesLanded,
        takedownsLanded = summary.takedownsLanded,
        rewardCoins = summary.coinsEarned,
        rewardXp = summary.xpEarned,
        wonDivisionBelt = summary.championshipDivision,
      )

      if (summary.mode == GameModeType.CAREER) {
        val c = career.value
        val curStage = CareerStage.entries.getOrElse(c.stageIndex) { CareerStage.AMATEUR }
        val newWins = c.wins + if (summary.playerWon) 1 else 0
        val newLosses = c.losses + if (!summary.playerWon) 1 else 0
        val nextStageIndex = CareerStage.entries.lastOrNull { newWins >= it.minWinsRequired }?.rankIndex ?: c.stageIndex
        val divPool = RosterCatalog.thirtyFighters.filter { it.division.name == c.divisionName }
        val nextOpp = divPool.randomOrNull()?.id ?: RosterCatalog.thirtyFighters.random().id
        val hist = CareerBoutRecord.parseList(c.historyJson) + CareerBoutRecord(
          week = c.week,
          opponentName = summary.opponent.name,
          won = summary.playerWon,
          method = summary.method.titleEn,
          stageTitle = curStage.titleEn,
        )
        repo.saveCareer(
          c.copy(
            week = c.week + 1,
            wins = newWins,
            losses = newLosses,
            knockouts = c.knockouts + if (summary.playerWon && (summary.method == MatchMethod.KO || summary.method == MatchMethod.TKO)) 1 else 0,
            submissions = c.submissions + if (summary.playerWon && summary.method == MatchMethod.SUBMISSION) 1 else 0,
            stageIndex = nextStageIndex,
            ranking = if (summary.playerWon) (c.ranking - 2).coerceAtLeast(1) else (c.ranking + 1).coerceAtMost(15),
            reputation = (c.reputation + if (summary.playerWon) 12 else 2).coerceAtMost(100),
            beltDefenses = c.beltDefenses + if (summary.playerWon && c.stageIndex >= 5) 1 else 0,
            nextOpponentId = nextOpp,
            rivalId = if (!summary.playerWon) summary.opponent.id else c.rivalId,
            historyJson = CareerBoutRecord.toJson(hist),
          )
        )
      }

      if (summary.mode == GameModeType.TOURNAMENT) {
        val t = tournament.value
        val curPool = t.bracketCsv.split(",").filter { it.isNotBlank() }
        if (summary.playerWon) {
          val remaining = curPool.filter { it != t.playerFighterId }.drop(1)
          val nextRoundPool = listOf(t.playerFighterId) + remaining.filterIndexed { index, _ -> index % 2 == 0 }
          val nextRoundIdx = t.roundIndex + 1
          repo.saveTournament(
            t.copy(
              roundIndex = nextRoundIdx,
              bracketCsv = nextRoundPool.joinToString(","),
              championId = if (nextRoundIdx >= 3) t.playerFighterId else "",
              active = nextRoundIdx < 3,
            )
          )
        } else {
          repo.saveTournament(t.copy(active = false, roundIndex = 3, championId = summary.opponent.id))
        }
      }
    }
  }

  fun claimAchievement(id: String) {
    viewModelScope.launch { repo.claimAchievement(id) }
  }

  fun claimDailyMissions() {
    viewModelScope.launch {
      val bonus = repo.claimDailyMissions()
      if (bonus > 0) _toastMessage.value = "+$bonus Coins!"
    }
  }

  suspend fun exportBackup(): String = repo.exportBackupJson()

  fun importBackup(json: String) {
    viewModelScope.launch {
      val ok = repo.importBackupJson(json)
      _toastMessage.value = if (ok) strings.value.backupRestored else "Invalid backup JSON"
    }
  }

  fun buildCareerFighterProfile(c: CareerEntity): FighterProfile {
    val style = runCatching { FightingStyle.valueOf(c.styleName) }.getOrDefault(FightingStyle.MMA)
    val div = runCatching { WeightDivision.valueOf(c.divisionName) }.getOrDefault(WeightDivision.WELTERWEIGHT)
    return applyEquippedGearBonus(
      FighterProfile(
        id = c.fighterId,
        name = c.fighterName,
        nickname = c.nickname,
        nicknameFa = c.nickname,
        style = style,
        division = div,
        nationalityCode = "IR",
        nationalityFlag = c.nationalityFlag,
        stats = FighterStats(c.strength, c.speed, c.stamina, c.defense, c.wrestling, c.ground),
        specialAbility = "Iron Career Blitz",
        specialAbilityFa = "یورش قهرمانی",
        appearance = FighterAppearance(
          skinColor = 0xFFD9A37E,
          hairStyle = HairStyle.FADE,
          hairColor = 0xFF18181B,
          beardStyle = BeardStyle.STUBBLE,
          bodyType = BodyType.ATHLETIC,
          heightCm = 180,
          weightKg = div.limitKg,
          tattooStyle = TattooStyle.TRIBAL_ARM,
          shortsColor = 0xFFE11D48,
          shortsTrimColor = 0xFFF59E0B,
          gloveColor = 0xFF18181B,
        ),
        wins = c.wins,
        losses = c.losses,
        knockouts = c.knockouts,
        submissions = c.submissions,
      )
    )
  }

  private fun applyEquippedGearBonus(base: FighterProfile): FighterProfile {
    val eqId = profile.value.equippedEquipId
    if (eqId.isBlank()) return base
    val s = base.stats
    val boosted = when (eqId) {
      "eq_crimson_wraps" -> s.copy(strength = (s.strength + 4).coerceAtMost(99))
      "eq_gold_gloves" -> s.copy(strength = (s.strength + 6).coerceAtMost(99))
      "eq_carbon_guards" -> s.copy(speed = (s.speed + 5).coerceAtMost(99))
      "eq_titan_shorts" -> s.copy(stamina = (s.stamina + 5).coerceAtMost(99))
      else -> s
    }
    return base.copy(stats = boosted)
  }

  override fun onCleared() {
    super.onCleared()
    soundEngine.release()
    wifiManager.disconnect()
  }
}
