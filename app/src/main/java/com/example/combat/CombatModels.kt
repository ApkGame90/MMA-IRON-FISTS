package com.example.combat

import com.example.engine3d.FighterActionType
import com.example.engine3d.FighterPose3D
import com.example.engine3d.HitSpark3D
import com.example.model.FighterProfile
import com.example.model.MatchMethod

enum class GroundPosition {
  STANDING,
  CLINCH,
  GROUND_TOP,
  GROUND_BOTTOM,
  SUBMISSION_LOCK,
}

data class CombatInput(
  val moveX: Float = 0f,
  val moveY: Float = 0f,
  val punchTap: Boolean = false,
  val kickTap: Boolean = false,
  val blockHeld: Boolean = false,
  val dodgeTap: Boolean = false,
  val heavyTap: Boolean = false,
  val specialTap: Boolean = false,
)

data class FighterRuntimeState(
  val profile: FighterProfile,
  val x: Float,
  val z: Float = 0f,
  val facing: Float,
  val health: Float = 100f,
  val headHealth: Float = 100f,
  val bodyHealth: Float = 100f,
  val legHealth: Float = 100f,
  val stamina: Float = 100f,
  val action: FighterActionType = FighterActionType.IDLE,
  val actionTimer: Float = 0f,
  val actionDuration: Float = 0f,
  val hitApplied: Boolean = false,
  val hitFlash: Float = 0f,
  val comboStep: Int = 0,
  val counterWindow: Float = 0f,
  val knockdowns: Int = 0,
  val groundPos: GroundPosition = GroundPosition.STANDING,
  val strikesLanded: Int = 0,
  val heavyLanded: Int = 0,
  val takedownsLanded: Int = 0,
  val roundPoints: Int = 0,
) {
  val isStaminaExhausted: Boolean get() = stamina < 12f
  val isActionLocked: Boolean
    get() = action !in setOf(
      FighterActionType.IDLE,
      FighterActionType.WALK_FORWARD,
      FighterActionType.WALK_BACKWARD,
      FighterActionType.HIGH_BLOCK,
      FighterActionType.LOW_BLOCK,
      FighterActionType.CLINCH_LOCK,
      FighterActionType.GROUND_TOP,
      FighterActionType.GROUND_BOTTOM,
    )
}

enum class FightPhase {
  PRE_FIGHT,
  FIGHTING,
  ROUND_OVER,
  REPLAY_SLOWMO,
  MATCH_OVER,
}

data class ReplayFrame(
  val pose1: FighterPose3D,
  val pose2: FighterPose3D,
  val sparks: List<HitSpark3D>,
)

data class FightSnapshot(
  val p1: FighterRuntimeState,
  val p2: FighterRuntimeState,
  val pose1: FighterPose3D,
  val pose2: FighterPose3D,
  val phase: FightPhase = FightPhase.PRE_FIGHT,
  val currentRound: Int = 1,
  val totalRounds: Int = 3,
  val roundTimerSec: Float = 90f,
  val roundDurationSec: Float = 90f,
  val cameraShake: Float = 0f,
  val sparks: List<HitSpark3D> = emptyList(),
  val calloutBanner: String = "",
  val calloutBannerFa: String = "",
  val calloutTimer: Float = 0f,
  val submissionMeter: Float = 0f, // 0..1 when submission lock is active
  val submissionAttackerIsP1: Boolean = true,
  val winnerIsP1: Boolean? = null,
  val finishMethod: MatchMethod? = null,
  val p1JudgeScore: Int = 0,
  val p2JudgeScore: Int = 0,
  val refereeX: Float = 0f,
  val refereeWave: Boolean = false,
  val isTrainingMode: Boolean = false,
)
