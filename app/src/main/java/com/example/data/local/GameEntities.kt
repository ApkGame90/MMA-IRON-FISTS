package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.model.*

@Entity(tableName = "custom_fighters")
data class CustomFighterEntity(
  @PrimaryKey val id: String,
  val name: String,
  val nickname: String,
  val styleName: String,
  val divisionName: String,
  val nationalityCode: String,
  val nationalityFlag: String,
  val strength: Int,
  val speed: Int,
  val stamina: Int,
  val defense: Int,
  val wrestling: Int,
  val ground: Int,
  val skinColor: Long,
  val hairStyleName: String,
  val hairColor: Long,
  val beardStyleName: String,
  val bodyTypeName: String,
  val heightCm: Int,
  val weightKg: Int,
  val tattooStyleName: String,
  val shortsColor: Long,
  val shortsTrimColor: Long,
  val gloveColor: Long,
  val entranceOutfitName: String,
  val facePreset: Int,
  val wins: Int = 0,
  val losses: Int = 0,
  val knockouts: Int = 0,
  val submissions: Int = 0,
) {
  fun toDomain(): FighterProfile =
    FighterProfile(
      id = id,
      name = name,
      nickname = nickname,
      nicknameFa = nickname,
      style = FightingStyle.valueOf(styleName),
      division = WeightDivision.valueOf(divisionName),
      nationalityCode = nationalityCode,
      nationalityFlag = nationalityFlag,
      stats = FighterStats(strength, speed, stamina, defense, wrestling, ground),
      specialAbility = "Custom Iron Combo",
      specialAbilityFa = "کمبوی اختصاصی آهنین",
      appearance =
        FighterAppearance(
          skinColor = skinColor,
          hairStyle = HairStyle.valueOf(hairStyleName),
          hairColor = hairColor,
          beardStyle = BeardStyle.valueOf(beardStyleName),
          bodyType = BodyType.valueOf(bodyTypeName),
          heightCm = heightCm,
          weightKg = weightKg,
          tattooStyle = TattooStyle.valueOf(tattooStyleName),
          shortsColor = shortsColor,
          shortsTrimColor = shortsTrimColor,
          gloveColor = gloveColor,
          entranceOutfit = EntranceOutfit.valueOf(entranceOutfitName),
          facePreset = facePreset,
        ),
      wins = wins,
      losses = losses,
      knockouts = knockouts,
      submissions = submissions,
      isCustom = true,
      unlockCost = 0,
      isStarterUnlocked = true,
    )
}

@Entity(tableName = "profile_progress")
data class ProfileEntity(
  @PrimaryKey val id: Int = 1,
  val coins: Int = 1000,
  val xp: Int = 0,
  val level: Int = 1,
  val unlockedFightersCsv: String = "f01,f02,f03,f04,f05,f06,f07,f08,f09,f10,f11,f12",
  val unlockedArenasCsv: String = "IRON_DOME,UNDERGROUND",
  val unlockedEquipCsv: String = "",
  val equippedEquipId: String = "",
  val championshipBeltsCsv: String = "",
  val gymLevel: Int = 1,
  val energy: Int = 100,
  val totalWins: Int = 0,
  val totalLosses: Int = 0,
  val totalKos: Int = 0,
  val totalTkos: Int = 0,
  val totalSubs: Int = 0,
  val totalDecisions: Int = 0,
  val strikesLanded: Int = 0,
  val takedownsLanded: Int = 0,
  val winStreak: Int = 0,
  val bestStreak: Int = 0,
  val dailyWinsProgress: Int = 0,
  val dailyKosProgress: Int = 0,
  val dailyClaimed: Boolean = false,
  val schemaVersion: Int = 1,
)

@Entity(tableName = "career_state")
data class CareerEntity(
  @PrimaryKey val id: Int = 1,
  val active: Boolean = false,
  val fighterId: String = "career_custom",
  val fighterName: String = "Aria Iron",
  val nickname: String = "The Prospect",
  val nationalityFlag: String = "🇮🇷",
  val styleName: String = FightingStyle.MMA.name,
  val divisionName: String = WeightDivision.WELTERWEIGHT.name,
  val stageIndex: Int = 0,
  val week: Int = 1,
  val wins: Int = 0,
  val losses: Int = 0,
  val knockouts: Int = 0,
  val submissions: Int = 0,
  val reputation: Int = 10,
  val ranking: Int = 15,
  val rivalId: String = "f01",
  val beltDefenses: Int = 0,
  val retired: Boolean = false,
  val strength: Int = 68,
  val speed: Int = 70,
  val stamina: Int = 70,
  val defense: Int = 67,
  val wrestling: Int = 66,
  val ground: Int = 66,
  val nextOpponentId: String = "f01",
  val historyJson: String = "[]",
)

@Entity(tableName = "app_settings")
data class SettingsEntity(
  @PrimaryKey val id: Int = 1,
  val languageCode: String = AppLanguage.EN.code,
  val sfxVolume: Float = 0.85f,
  val musicVolume: Float = 0.65f,
  val graphicsQuality: String = GraphicsQuality.MEDIUM.name,
  val controlScale: Float = 1.0f,
  val controlSensitivity: Float = 1.0f,
  val swapHands: Boolean = false,
  val showHints: Boolean = true,
)

@Entity(tableName = "achievements")
data class AchievementEntity(
  @PrimaryKey val id: String,
  val titleEn: String,
  val titleFa: String,
  val descEn: String,
  val descFa: String,
  val rewardCoins: Int,
  val progress: Int,
  val target: Int,
  val unlocked: Boolean,
  val claimed: Boolean,
)

@Entity(tableName = "tournament_state")
data class TournamentEntity(
  @PrimaryKey val id: Int = 1,
  val active: Boolean = false,
  val divisionName: String = WeightDivision.WELTERWEIGHT.name,
  val roundIndex: Int = 0, // 0=QF, 1=SF, 2=Final, 3=Finished
  val bracketCsv: String = "",
  val winnersCsv: String = "",
  val playerFighterId: String = "f01",
  val championId: String = "",
)
