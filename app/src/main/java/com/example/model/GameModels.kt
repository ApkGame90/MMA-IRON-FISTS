package com.example.model

enum class AppLanguage(val code: String, val displayName: String) {
  EN("en", "English"),
  FA("fa", "فارسی"),
}

enum class FightingStyle(
  val titleEn: String,
  val titleFa: String,
) {
  BOXING("Boxing", "بوکس"),
  KICKBOXING("Kickboxing", "کیک‌بوکسینگ"),
  MUAY_THAI("Muay Thai", "موی‌تای"),
  WRESTLING("Wrestling", "کشتی"),
  BJJ("Brazilian Jiu-Jitsu", "جوجیتسو برزیلی"),
  KARATE("Karate", "کاراته"),
  MMA("MMA", "ام‌ام‌ای"),
}

enum class WeightDivision(
  val titleEn: String,
  val titleFa: String,
  val limitKg: Int,
  val limitLbs: Int,
) {
  FLYWEIGHT("Flyweight", "مگس‌وزن", 57, 125),
  BANTAMWEIGHT("Bantamweight", "خروس‌وزن", 61, 135),
  FEATHERWEIGHT("Featherweight", "پر‌وزن", 66, 145),
  LIGHTWEIGHT("Lightweight", "سبک‌وزن", 70, 155),
  WELTERWEIGHT("Welterweight", "ولترویت", 77, 170),
  MIDDLEWEIGHT("Middleweight", "میان‌وزن", 84, 185),
  LIGHT_HEAVYWEIGHT("Light Heavyweight", "نیمه‌سنگین‌وزن", 93, 205),
  HEAVYWEIGHT("Heavyweight", "سنگین‌وزن", 120, 265),
}

enum class BodyType(val titleEn: String, val titleFa: String, val widthScale: Float, val muscleScale: Float) {
  LEAN("Lean", "لاغر و چابک", 0.90f, 0.92f),
  ATHLETIC("Athletic", "ورزشکار", 1.00f, 1.00f),
  MUSCULAR("Muscular", "عضلانی", 1.10f, 1.14f),
  HEAVY("Heavy", "سنگین و قدرتمند", 1.22f, 1.20f),
}

enum class HairStyle(val titleEn: String, val titleFa: String) {
  BUZZ("Buzz Cut", "کوتاه نظامی"),
  MOHAWK("Mohawk", "موهاوک"),
  FADE("High Fade", "فید مدرن"),
  LONG("Long Tied", "بلند بسته"),
  BALD("Shaved Bald", "تراشیده"),
  BRAIDS("Cornrows", "بافت"),
}

enum class BeardStyle(val titleEn: String, val titleFa: String) {
  NONE("Clean Shaven", "بدون ریش"),
  STUBBLE("Stubble", "ته‌ریش"),
  GOATEE("Goatee", "بزی"),
  FULL_BEARD("Full Beard", "ریش کامل"),
  CHIN_STRAP("Chin Strap", "ریش خطی"),
}

enum class TattooStyle(val titleEn: String, val titleFa: String) {
  NONE("None", "بدون خالکوبی"),
  TRIBAL_ARM("Arm Band", "بازوبند"),
  DRAGON_BACK("Back Crest", "نشان پشت"),
  CHEST_CREST("Chest Emblem", "نشان سینه"),
  FULL_SLEEVE("Full Sleeve", "آستین کامل"),
}

enum class EntranceOutfit(val titleEn: String, val titleFa: String) {
  NONE("Fight Kit", "لباس مسابقه"),
  CHAMPION_ROBE("Champion Robe", "شنل قهرمانی"),
  TACTICAL_VEST("Walkout Vest", "جلیقه ورود"),
  KARATE_GI("Martial Gi", "لباس رزمی"),
  MUAY_THAI_JACKET("Ring Jacket", "ژاکت رینگ"),
}

data class FighterAppearance(
  val skinColor: Long,
  val hairStyle: HairStyle,
  val hairColor: Long,
  val beardStyle: BeardStyle,
  val bodyType: BodyType,
  val heightCm: Int,
  val weightKg: Int,
  val tattooStyle: TattooStyle,
  val shortsColor: Long,
  val shortsTrimColor: Long,
  val gloveColor: Long,
  val entranceOutfit: EntranceOutfit = EntranceOutfit.NONE,
  val facePreset: Int = 0,
)

data class FighterStats(
  val strength: Int,
  val speed: Int,
  val stamina: Int,
  val defense: Int,
  val wrestling: Int,
  val ground: Int,
) {
  val overall: Int
    get() = ((strength + speed + stamina + defense + wrestling + ground) / 6f).toInt()
}

data class FighterProfile(
  val id: String,
  val name: String,
  val nickname: String,
  val nicknameFa: String,
  val style: FightingStyle,
  val division: WeightDivision,
  val nationalityCode: String,
  val nationalityFlag: String,
  val stats: FighterStats,
  val specialAbility: String,
  val specialAbilityFa: String,
  val appearance: FighterAppearance,
  val wins: Int = 0,
  val losses: Int = 0,
  val knockouts: Int = 0,
  val submissions: Int = 0,
  val isCustom: Boolean = false,
  val unlockCost: Int = 0,
  val isStarterUnlocked: Boolean = true,
)

enum class ArenaId(
  val titleEn: String,
  val titleFa: String,
  val subtitleEn: String,
  val subtitleFa: String,
  val unlockCost: Int,
  val isStarterUnlocked: Boolean,
) {
  IRON_DOME(
    "IRON DOME",
    "گنبد آهنین",
    "Industrial Steel Cage",
    "قفس فولادی صنعتی",
    0,
    true,
  ),
  UNDERGROUND(
    "UNDERGROUND",
    "زیرزمینی",
    "Gritty Concrete Pit",
    "گودال بتنی زیرزمینی",
    0,
    true,
  ),
  GRAND_CHAMPIONSHIP(
    "GRAND CHAMPIONSHIP",
    "قهرمانی بزرگ",
    "Gold PPV Main Event",
    "رویداد اصلی طلایی",
    800,
    false,
  ),
  NIGHT_FIGHT(
    "NIGHT FIGHT",
    "نبرد شبانه",
    "Neon Open-Air Octagon",
    "اکتاگون نئونی شبانه",
    1200,
    false,
  ),
  WORLD_ARENA(
    "WORLD ARENA",
    "آرنای جهانی",
    "Global Stadium Finale",
    "فینال استادیوم جهانی",
    2000,
    false,
  ),
}

data class ArenaThemeConfig(
  val id: ArenaId,
  val bgTopRgb: FloatArray,
  val bgBottomRgb: FloatArray,
  val matRgb: FloatArray,
  val matRingRgb: FloatArray,
  val postRgb: FloatArray,
  val keyLightRgb: FloatArray,
  val rimLightRgb: FloatArray,
  val crowdTintRgb: FloatArray,
)

enum class AiDifficulty(val titleEn: String, val titleFa: String, val reactionMultiplier: Float) {
  EASY("Easy", "آسان", 0.55f),
  NORMAL("Normal", "معمولی", 0.85f),
  HARD("Hard", "سخت", 1.15f),
  EXPERT("Expert", "استاد", 1.45f),
}

enum class GraphicsQuality(val titleEn: String, val titleFa: String) {
  LOW("Performance (30-60 FPS)", "عملکرد بالا"),
  MEDIUM("Balanced", "متعادل"),
  HIGH("Ultra Shadows & FX", "حداکثر جزئیات"),
}

enum class GameModeType {
  QUICK_FIGHT,
  VS_AI,
  SAME_DEVICE_2P,
  CAREER,
  TOURNAMENT,
  CHAMPIONSHIP,
  TRAINING,
  WIFI_MULTIPLAYER,
}

enum class CareerStage(
  val rankIndex: Int,
  val titleEn: String,
  val titleFa: String,
  val purseCoins: Int,
  val minWinsRequired: Int,
) {
  AMATEUR(0, "Amateur", "آماتور", 250, 0),
  REGIONAL(1, "Regional Fighter", "مبارز منطقه‌ای", 450, 2),
  PROFESSIONAL(2, "Professional", "حرفه‌ای", 800, 5),
  RANKED(3, "Ranked Fighter", "رتبه‌دار", 1300, 8),
  CONTENDER(4, "Contender", "مدعی عنوان", 2000, 11),
  CHAMPION(5, "Champion", "قهرمان", 3200, 14),
  LEGEND(6, "Legend", "اسطوره", 5000, 18),
}

enum class TrainingDrill(
  val titleEn: String,
  val titleFa: String,
  val targetStatEn: String,
  val targetStatFa: String,
  val costCoins: Int,
  val staminaCost: Int,
) {
  HEAVY_BAG("Heavy Bag", "کیسه بوکس سنگین", "Strength +2", "قدرت +۲", 100, 20),
  SPEED_BAG("Speed Training", "تمرین سرعت", "Speed +2", "سرعت +۲", 100, 15),
  STRENGTH("Strength Lift", "بدنسازی قدرتی", "Strength & Wrestling +1", "قدرت و کشتی +۱", 130, 25),
  CARDIO("Cardio Conditioning", "هوازی و استقامت", "Stamina +2", "استقامت +۲", 90, 20),
  WRESTLING("Wrestling Takedowns", "تمرین کشتی و خاک", "Wrestling +2", "کشتی +۲", 120, 22),
  BJJ("BJJ Submissions", "جوجیتسو و سابمیشن", "Ground +2", "نبرد خاکی +۲", 120, 18),
  SPARRING("Live Sparring", "مبارزه تمرینی", "All Stats +1", "همه مهارت‌ها +۱", 180, 30),
  DEFENSE("Defense & Footwork", "دفاع و جابه‌جایی", "Defense +2", "دفاع +۲", 110, 16),
}

enum class MatchMethod(val titleEn: String, val titleFa: String) {
  KO("KO", "ناک‌اوت"),
  TKO("TKO", "ناک‌اوت فنی"),
  SUBMISSION("Submission", "سابمیشن"),
  DECISION("Unanimous Decision", "رای داوران"),
}

data class ControlConfig(
  val scale: Float = 1.0f,
  val sensitivity: Float = 1.0f,
  val swapHands: Boolean = false,
  val showHints: Boolean = true,
)

data class ShopEquipment(
  val id: String,
  val nameEn: String,
  val nameFa: String,
  val categoryEn: String,
  val categoryFa: String,
  val bonusTextEn: String,
  val bonusTextFa: String,
  val costCoins: Int,
  val colorHex: Long,
)
