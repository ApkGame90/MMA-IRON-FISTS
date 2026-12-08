package com.example.combat

import com.example.engine3d.FighterActionType
import com.example.model.AiDifficulty
import com.example.model.FightingStyle
import kotlin.math.abs
import kotlin.random.Random

class FighterAiController(
  private val difficulty: AiDifficulty,
) {
  private var decisionCooldown = 0f
  private var moveIntent = 0f
  private var blockIntent = false
  private var blockTimer = 0f
  private var tacticMode = 0 // 0=pressure, 1=counter, 2=grapple, 3=recover
  private var tacticTimer = 2.5f

  fun computeInput(
    dt: Float,
    self: FighterRuntimeState,
    opponent: FighterRuntimeState,
  ): CombatInput {
    decisionCooldown -= dt
    blockTimer -= dt
    tacticTimer -= dt

    val dist = abs(self.x - opponent.x)
    val dirToOpponent = if (opponent.x > self.x) 1f else -1f

    if (tacticTimer <= 0f) {
      tacticTimer = 2.2f + Random.nextFloat() * 1.8f
      tacticMode = when {
        self.stamina < 32f -> 3
        self.profile.style == FightingStyle.WRESTLING || self.profile.style == FightingStyle.BJJ ->
          if (Random.nextFloat() < 0.55f) 2 else 0
        opponent.action == FighterActionType.HIGH_BLOCK -> 2
        else -> Random.nextInt(0, 3)
      }
    }

    // Ground / Submission AI response
    if (self.groundPos == GroundPosition.SUBMISSION_LOCK || opponent.groundPos == GroundPosition.SUBMISSION_LOCK) {
      val mash = decisionCooldown <= 0f
      if (mash) decisionCooldown = (0.28f / difficulty.reactionMultiplier).coerceIn(0.10f, 0.45f)
      return CombatInput(punchTap = mash, dodgeTap = mash)
    }

    if (self.groundPos == GroundPosition.GROUND_TOP) {
      if (decisionCooldown <= 0f) {
        decisionCooldown = (0.45f / difficulty.reactionMultiplier).coerceIn(0.20f, 0.70f)
        val trySub = self.profile.style == FightingStyle.BJJ && Random.nextFloat() < 0.42f
        return CombatInput(punchTap = !trySub, specialTap = trySub)
      }
      return CombatInput()
    }

    if (self.groundPos == GroundPosition.GROUND_BOTTOM) {
      if (decisionCooldown <= 0f) {
        decisionCooldown = (0.50f / difficulty.reactionMultiplier).coerceIn(0.22f, 0.80f)
        return CombatInput(dodgeTap = true, blockHeld = Random.nextFloat() < 0.4f)
      }
      return CombatInput(blockHeld = true)
    }

    // Reactive defense when opponent attacks close
    val oppAttacking = opponent.isActionLocked &&
      opponent.action !in setOf(FighterActionType.HIT_HEAD, FighterActionType.HIT_BODY, FighterActionType.HIT_LEG, FighterActionType.KNOCKDOWN)
    if (oppAttacking && dist < 1.65f && blockTimer <= 0f) {
      val reactChance = when (difficulty) {
        AiDifficulty.EASY -> 0.22f
        AiDifficulty.NORMAL -> 0.44f
        AiDifficulty.HARD -> 0.66f
        AiDifficulty.EXPERT -> 0.84f
      }
      if (Random.nextFloat() < reactChance) {
        if (Random.nextFloat() < 0.35f && self.stamina > 25f) {
          blockTimer = 0.4f
          return CombatInput(dodgeTap = true, moveY = if (Random.nextBoolean()) 0.5f else -0.5f)
        } else {
          blockIntent = true
          blockTimer = 0.45f + Random.nextFloat() * 0.3f
        }
      }
    }

    if (blockTimer > 0f && blockIntent) {
      val lowBlock = opponent.action == FighterActionType.LOW_KICK || opponent.action == FighterActionType.BODY_KICK
      return CombatInput(blockHeld = true, moveY = if (lowBlock) -0.8f else 0f)
    }
    blockIntent = false

    // Footwork spacing
    val idealDist = when (self.profile.style) {
      FightingStyle.WRESTLING, FightingStyle.BJJ -> 0.95f
      FightingStyle.BOXING -> 1.10f
      else -> 1.32f
    }

    moveIntent = when {
      tacticMode == 3 -> -dirToOpponent * 0.85f
      dist > idealDist + 0.30f -> dirToOpponent
      dist < 0.72f -> -dirToOpponent * 0.5f
      else -> 0f
    }

    if (decisionCooldown > 0f || self.stamina < 18f) {
      return CombatInput(moveX = moveIntent)
    }

    decisionCooldown = (0.58f / difficulty.reactionMultiplier).coerceIn(0.18f, 0.95f)

    if (dist < 1.55f) {
      // Clinch or Takedown for grapplers or when opponent blocks high
      if (tacticMode == 2 && dist < 1.25f && Random.nextFloat() < 0.45f) {
        return CombatInput(moveX = dirToOpponent, specialTap = true)
      }
      val roll = Random.nextFloat()
      val lowMix = if (opponent.action == FighterActionType.HIGH_BLOCK) -0.8f else 0f
      return when {
        roll < 0.38f -> CombatInput(moveX = moveIntent, moveY = lowMix, punchTap = true)
        roll < 0.68f -> CombatInput(moveX = moveIntent, moveY = if (roll < 0.52f) -0.8f else 0.7f, kickTap = true)
        roll < 0.86f -> CombatInput(moveX = moveIntent, heavyTap = true)
        else -> CombatInput(moveX = moveIntent, specialTap = true)
      }
    }

    return CombatInput(moveX = moveIntent)
  }
}
