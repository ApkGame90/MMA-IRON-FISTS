package com.example.data

import com.example.data.local.*
import com.example.model.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

class GameRepository(private val dao: GameDao) {

  val customFighters: Flow<List<FighterProfile>> =
    dao.observeCustomFighters().map { list -> list.map { it.toDomain() } }

  val profile: Flow<ProfileEntity> =
    dao.observeProfile().map { it ?: ProfileEntity() }

  val career: Flow<CareerEntity> =
    dao.observeCareer().map { it ?: CareerEntity() }

  val settings: Flow<SettingsEntity> =
    dao.observeSettings().map { it ?: SettingsEntity() }

  val achievements: Flow<List<AchievementEntity>> =
    dao.observeAchievements()

  val tournament: Flow<TournamentEntity> =
    dao.observeTournament().map { it ?: TournamentEntity() }

  suspend fun ensureSeeded() {
    if (dao.getProfileOnce() == null) {
      dao.saveProfile(ProfileEntity())
    }
    if (dao.getCareerOnce() == null) {
      dao.saveCareer(CareerEntity())
    }
    if (dao.getSettingsOnce() == null) {
      dao.saveSettings(SettingsEntity())
    }
    if (dao.getTournamentOnce() == null) {
      dao.saveTournament(TournamentEntity())
    }
    if (dao.getAchievementsOnce().isEmpty()) {
      dao.upsertAchievements(defaultAchievements())
    }
  }

  private fun defaultAchievements(): List<AchievementEntity> = listOf(
    AchievementEntity("ach_first_win", "First Blood", "اولین پیروزی", "Win your first MMA bout", "اولین مبارزه خود را ببرید", 250, 0, 1, false, false),
    AchievementEntity("ach_ko_artist", "Iron Fist KO", "مشت آهنین", "Score 5 Knockouts", "۵ ناک‌اوت ثبت کنید", 500, 0, 5, false, false),
    AchievementEntity("ach_sub_master", "Tapout Specialist", "استاد سابمیشن", "Win 3 fights by Submission", "۳ مبارزه را با سابمیشن ببرید", 550, 0, 3, false, false),
    AchievementEntity("ach_streak_5", "Unstoppable", "توقف‌ناپذیر", "Reach a 5-fight win streak", "به ۵ پیروزی متوالی برسید", 750, 0, 5, false, false),
    AchievementEntity("ach_champion", "Undisputed Belt", "کمربند قهرمانی", "Win a Division Championship", "کمربند قهرمانی یک رده وزنی را ببرید", 1200, 0, 1, false, false),
    AchievementEntity("ach_striker_100", "Volume Striker", "مشت‌زن پرکار", "Land 150 total strikes", "۱۵۰ ضربه موفق وارد کنید", 400, 0, 150, false, false),
  )

  suspend fun saveSettings(settings: SettingsEntity) = dao.saveSettings(settings)

  suspend fun saveCustomFighter(entity: CustomFighterEntity) = dao.upsertCustomFighter(entity)

  suspend fun deleteCustomFighter(id: String) = dao.deleteCustomFighter(id)

  suspend fun unlockFighter(fighterId: String, cost: Int): Boolean {
    val p = dao.getProfileOnce() ?: ProfileEntity()
    if (p.coins < cost) return false
    val set = p.unlockedFightersCsv.split(",").filter { it.isNotBlank() }.toMutableSet()
    if (!set.add(fighterId)) return true
    dao.saveProfile(p.copy(coins = p.coins - cost, unlockedFightersCsv = set.joinToString(",")))
    return true
  }

  suspend fun unlockArena(arenaId: ArenaId, cost: Int): Boolean {
    val p = dao.getProfileOnce() ?: ProfileEntity()
    if (p.coins < cost) return false
    val set = p.unlockedArenasCsv.split(",").filter { it.isNotBlank() }.toMutableSet()
    if (!set.add(arenaId.name)) return true
    dao.saveProfile(p.copy(coins = p.coins - cost, unlockedArenasCsv = set.joinToString(",")))
    return true
  }

  suspend fun buyOrEquipEquipment(eq: ShopEquipment): Boolean {
    val p = dao.getProfileOnce() ?: ProfileEntity()
    val owned = p.unlockedEquipCsv.split(",").filter { it.isNotBlank() }.toMutableSet()
    if (owned.contains(eq.id)) {
      dao.saveProfile(p.copy(equippedEquipId = eq.id))
      return true
    }
    if (p.coins < eq.costCoins) return false
    owned.add(eq.id)
    dao.saveProfile(
      p.copy(
        coins = p.coins - eq.costCoins,
        unlockedEquipCsv = owned.joinToString(","),
        equippedEquipId = eq.id,
      )
    )
    return true
  }

  suspend fun recordMatchOutcome(
    playerWon: Boolean,
    method: MatchMethod,
    strikesLanded: Int,
    takedownsLanded: Int,
    rewardCoins: Int,
    rewardXp: Int,
    wonDivisionBelt: WeightDivision? = null,
  ) {
    val p = dao.getProfileOnce() ?: ProfileEntity()
    val newStreak = if (playerWon) p.winStreak + 1 else 0
    val bestStreak = maxOf(p.bestStreak, newStreak)
    val totalXp = p.xp + rewardXp
    val newLevel = 1 + (totalXp / 500)
    val belts = p.championshipBeltsCsv.split(",").filter { it.isNotBlank() }.toMutableSet()
    if (wonDivisionBelt != null && playerWon) {
      belts.add(wonDivisionBelt.name)
    }

    val updatedProfile = p.copy(
      coins = p.coins + rewardCoins,
      xp = totalXp,
      level = newLevel,
      championshipBeltsCsv = belts.joinToString(","),
      totalWins = p.totalWins + if (playerWon) 1 else 0,
      totalLosses = p.totalLosses + if (!playerWon) 1 else 0,
      totalKos = p.totalKos + if (playerWon && method == MatchMethod.KO) 1 else 0,
      totalTkos = p.totalTkos + if (playerWon && method == MatchMethod.TKO) 1 else 0,
      totalSubs = p.totalSubs + if (playerWon && method == MatchMethod.SUBMISSION) 1 else 0,
      totalDecisions = p.totalDecisions + if (playerWon && method == MatchMethod.DECISION) 1 else 0,
      strikesLanded = p.strikesLanded + strikesLanded,
      takedownsLanded = p.takedownsLanded + takedownsLanded,
      winStreak = newStreak,
      bestStreak = bestStreak,
      dailyWinsProgress = p.dailyWinsProgress + if (playerWon) 1 else 0,
      dailyKosProgress = p.dailyKosProgress + if (playerWon && (method == MatchMethod.KO || method == MatchMethod.TKO)) 1 else 0,
    )
    dao.saveProfile(updatedProfile)

    val achs = dao.getAchievementsOnce().ifEmpty { defaultAchievements() }
    val updatedAchs = achs.map { a ->
      val prog = when (a.id) {
        "ach_first_win" -> updatedProfile.totalWins
        "ach_ko_artist" -> updatedProfile.totalKos + updatedProfile.totalTkos
        "ach_sub_master" -> updatedProfile.totalSubs
        "ach_streak_5" -> updatedProfile.bestStreak
        "ach_champion" -> belts.size
        "ach_striker_100" -> updatedProfile.strikesLanded
        else -> a.progress
      }
      a.copy(progress = prog.coerceAtMost(a.target), unlocked = prog >= a.target)
    }
    dao.upsertAchievements(updatedAchs)
  }

  suspend fun claimAchievement(id: String) {
    val list = dao.getAchievementsOnce()
    val target = list.firstOrNull { it.id == id } ?: return
    if (!target.unlocked || target.claimed) return
    val p = dao.getProfileOnce() ?: ProfileEntity()
    dao.saveProfile(p.copy(coins = p.coins + target.rewardCoins))
    dao.upsertAchievements(list.map { if (it.id == id) it.copy(claimed = true) else it })
  }

  suspend fun claimDailyMissions(): Int {
    val p = dao.getProfileOnce() ?: ProfileEntity()
    if (p.dailyClaimed || (p.dailyWinsProgress < 2 && p.dailyKosProgress < 1)) return 0
    val bonus = 350
    dao.saveProfile(p.copy(coins = p.coins + bonus, dailyClaimed = true))
    return bonus
  }

  suspend fun saveCareer(career: CareerEntity) = dao.saveCareer(career)

  suspend fun performTraining(drill: TrainingDrill): Boolean {
    val p = dao.getProfileOnce() ?: ProfileEntity()
    val c = dao.getCareerOnce() ?: CareerEntity()
    if (p.coins < drill.costCoins || p.energy < drill.staminaCost) return false
    val gymBonus = if (p.gymLevel >= 3) 1 else 0
    val newCareer = when (drill) {
      TrainingDrill.HEAVY_BAG -> c.copy(strength = (c.strength + 2 + gymBonus).coerceAtMost(99))
      TrainingDrill.SPEED_BAG -> c.copy(speed = (c.speed + 2 + gymBonus).coerceAtMost(99))
      TrainingDrill.STRENGTH -> c.copy(strength = (c.strength + 1 + gymBonus).coerceAtMost(99), wrestling = (c.wrestling + 1).coerceAtMost(99))
      TrainingDrill.CARDIO -> c.copy(stamina = (c.stamina + 2 + gymBonus).coerceAtMost(99))
      TrainingDrill.WRESTLING -> c.copy(wrestling = (c.wrestling + 2 + gymBonus).coerceAtMost(99))
      TrainingDrill.BJJ -> c.copy(ground = (c.ground + 2 + gymBonus).coerceAtMost(99))
      TrainingDrill.SPARRING -> c.copy(
        strength = (c.strength + 1).coerceAtMost(99),
        speed = (c.speed + 1).coerceAtMost(99),
        stamina = (c.stamina + 1).coerceAtMost(99),
        defense = (c.defense + 1).coerceAtMost(99),
      )
      TrainingDrill.DEFENSE -> c.copy(defense = (c.defense + 2 + gymBonus).coerceAtMost(99))
    }
    dao.saveProfile(p.copy(coins = p.coins - drill.costCoins, energy = (p.energy - drill.staminaCost).coerceAtLeast(0), xp = p.xp + 60))
    dao.saveCareer(newCareer.copy(week = newCareer.week + 1))
    return true
  }

  suspend fun restAndRecover() {
    val p = dao.getProfileOnce() ?: ProfileEntity()
    val c = dao.getCareerOnce() ?: CareerEntity()
    dao.saveProfile(p.copy(energy = 100))
    if (c.active) dao.saveCareer(c.copy(week = c.week + 1))
  }

  suspend fun upgradeGym(): Boolean {
    val p = dao.getProfileOnce() ?: ProfileEntity()
    val cost = p.gymLevel * 600
    if (p.coins < cost || p.gymLevel >= 5) return false
    dao.saveProfile(p.copy(coins = p.coins - cost, gymLevel = p.gymLevel + 1))
    return true
  }

  suspend fun saveTournament(t: TournamentEntity) = dao.saveTournament(t)

  suspend fun exportBackupJson(): String {
    val p = dao.getProfileOnce() ?: ProfileEntity()
    val c = dao.getCareerOnce() ?: CareerEntity()
    val s = dao.getSettingsOnce() ?: SettingsEntity()
    val root = JSONObject()
    root.put("version", 1)
    root.put("profile", JSONObject().apply {
      put("coins", p.coins)
      put("xp", p.xp)
      put("level", p.level)
      put("unlockedFightersCsv", p.unlockedFightersCsv)
      put("unlockedArenasCsv", p.unlockedArenasCsv)
      put("unlockedEquipCsv", p.unlockedEquipCsv)
      put("equippedEquipId", p.equippedEquipId)
      put("championshipBeltsCsv", p.championshipBeltsCsv)
      put("gymLevel", p.gymLevel)
      put("totalWins", p.totalWins)
      put("totalLosses", p.totalLosses)
      put("totalKos", p.totalKos)
      put("totalSubs", p.totalSubs)
      put("strikesLanded", p.strikesLanded)
      put("takedownsLanded", p.takedownsLanded)
      put("bestStreak", p.bestStreak)
    })
    root.put("career", JSONObject().apply {
      put("active", c.active)
      put("fighterName", c.fighterName)
      put("nickname", c.nickname)
      put("styleName", c.styleName)
      put("divisionName", c.divisionName)
      put("stageIndex", c.stageIndex)
      put("week", c.week)
      put("wins", c.wins)
      put("losses", c.losses)
      put("knockouts", c.knockouts)
      put("submissions", c.submissions)
      put("strength", c.strength)
      put("speed", c.speed)
      put("stamina", c.stamina)
      put("defense", c.defense)
      put("wrestling", c.wrestling)
      put("ground", c.ground)
      put("historyJson", c.historyJson)
    })
    root.put("settings", JSONObject().apply {
      put("languageCode", s.languageCode)
      put("sfxVolume", s.sfxVolume)
      put("musicVolume", s.musicVolume)
      put("graphicsQuality", s.graphicsQuality)
    })
    return root.toString()
  }

  suspend fun importBackupJson(raw: String): Boolean {
    return try {
      val root = JSONObject(raw)
      val pJson = root.getJSONObject("profile")
      val p = ProfileEntity(
        coins = pJson.optInt("coins", 1000),
        xp = pJson.optInt("xp", 0),
        level = pJson.optInt("level", 1),
        unlockedFightersCsv = pJson.optString("unlockedFightersCsv", "f01,f02,f03,f04,f05,f06,f07,f08,f09,f10,f11,f12"),
        unlockedArenasCsv = pJson.optString("unlockedArenasCsv", "IRON_DOME,UNDERGROUND"),
        unlockedEquipCsv = pJson.optString("unlockedEquipCsv", ""),
        equippedEquipId = pJson.optString("equippedEquipId", ""),
        championshipBeltsCsv = pJson.optString("championshipBeltsCsv", ""),
        gymLevel = pJson.optInt("gymLevel", 1),
        totalWins = pJson.optInt("totalWins", 0),
        totalLosses = pJson.optInt("totalLosses", 0),
        totalKos = pJson.optInt("totalKos", 0),
        totalSubs = pJson.optInt("totalSubs", 0),
        strikesLanded = pJson.optInt("strikesLanded", 0),
        takedownsLanded = pJson.optInt("takedownsLanded", 0),
        bestStreak = pJson.optInt("bestStreak", 0),
      )
      dao.saveProfile(p)
      if (root.has("career")) {
        val cJson = root.getJSONObject("career")
        dao.saveCareer(
          CareerEntity(
            active = cJson.optBoolean("active", false),
            fighterName = cJson.optString("fighterName", "Aria Iron"),
            nickname = cJson.optString("nickname", "The Prospect"),
            styleName = cJson.optString("styleName", FightingStyle.MMA.name),
            divisionName = cJson.optString("divisionName", WeightDivision.WELTERWEIGHT.name),
            stageIndex = cJson.optInt("stageIndex", 0),
            week = cJson.optInt("week", 1),
            wins = cJson.optInt("wins", 0),
            losses = cJson.optInt("losses", 0),
            knockouts = cJson.optInt("knockouts", 0),
            submissions = cJson.optInt("submissions", 0),
            strength = cJson.optInt("strength", 68),
            speed = cJson.optInt("speed", 70),
            stamina = cJson.optInt("stamina", 70),
            defense = cJson.optInt("defense", 67),
            wrestling = cJson.optInt("wrestling", 66),
            ground = cJson.optInt("ground", 66),
            historyJson = cJson.optString("historyJson", "[]"),
          )
        )
      }
      if (root.has("settings")) {
        val sJson = root.getJSONObject("settings")
        val cur = dao.getSettingsOnce() ?: SettingsEntity()
        dao.saveSettings(
          cur.copy(
            languageCode = sJson.optString("languageCode", cur.languageCode),
            sfxVolume = sJson.optDouble("sfxVolume", cur.sfxVolume.toDouble()).toFloat(),
            musicVolume = sJson.optDouble("musicVolume", cur.musicVolume.toDouble()).toFloat(),
            graphicsQuality = sJson.optString("graphicsQuality", cur.graphicsQuality),
          )
        )
      }
      true
    } catch (_: Exception) {
      false
    }
  }
}

data class CareerBoutRecord(
  val week: Int,
  val opponentName: String,
  val won: Boolean,
  val method: String,
  val stageTitle: String,
) {
  companion object {
    fun parseList(json: String): List<CareerBoutRecord> = try {
      val arr = JSONArray(json)
      (0 until arr.length()).map { i ->
        val obj = arr.getJSONObject(i)
        CareerBoutRecord(
          week = obj.optInt("week", 1),
          opponentName = obj.optString("opponentName", ""),
          won = obj.optBoolean("won", true),
          method = obj.optString("method", "KO"),
          stageTitle = obj.optString("stageTitle", "Amateur"),
        )
      }
    } catch (_: Exception) {
      emptyList()
    }

    fun toJson(list: List<CareerBoutRecord>): String {
      val arr = JSONArray()
      list.takeLast(30).forEach { r ->
        arr.put(JSONObject().apply {
          put("week", r.week)
          put("opponentName", r.opponentName)
          put("won", r.won)
          put("method", r.method)
          put("stageTitle", r.stageTitle)
        })
      }
      return arr.toString()
    }
  }
}
