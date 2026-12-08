package com.example.combat

import com.example.audio.FightSoundEngine
import com.example.engine3d.FighterActionType
import com.example.engine3d.FighterPoseAnimator
import com.example.engine3d.HitSpark3D
import com.example.model.FighterProfile
import com.example.model.MatchMethod
import kotlin.math.abs

class CombatSimulation(
  p1Profile: FighterProfile,
  p2Profile: FighterProfile,
  private val totalRounds: Int = 3,
  private val roundDurationSec: Float = 90f,
  private val isTrainingMode: Boolean = false,
  private val soundEngine: FightSoundEngine? = null,
) {
  private var p1 = FighterRuntimeState(p1Profile, x = -1.25f, facing = 1f)
  private var p2 = FighterRuntimeState(p2Profile, x = 1.25f, facing = -1f)
  private var phase = if (isTrainingMode) FightPhase.FIGHTING else FightPhase.PRE_FIGHT
  private var preFightTimer = 1.6f
  private var roundOverTimer = 2.4f
  private var currentRound = 1
  private var roundTimerSec = roundDurationSec
  private var elapsedSec = 0f
  private var cameraShake = 0f
  private var sparks = mutableListOf<HitSpark3D>()
  private var callout = if (isTrainingMode) "TRAINING CAMP" else "ROUND 1 - FIGHT!"
  private var calloutFa = if (isTrainingMode) "اردوی تمرینی" else "راند ۱ - مبارزه!"
  private var calloutTimer = 1.8f

  private var submissionMeter = 0f
  private var submissionAttackerP1 = true
  private var winnerIsP1: Boolean? = null
  private var finishMethod: MatchMethod? = null
  private var p1JudgeTotal = 0
  private var p2JudgeTotal = 0

  private val replayBuffer = ArrayDeque<ReplayFrame>(120)
  private var replayIndex = 0
  private var replaySubTimer = 0f
  private var refereeWave = false

  fun step(dtRaw: Float, in1: CombatInput, in2: CombatInput): FightSnapshot {
    val dt = dtRaw.coerceIn(0.001f, 0.05f)
    elapsedSec += dt
    cameraShake = (cameraShake - dt * 2.8f).coerceAtLeast(0f)
    calloutTimer = (calloutTimer - dt).coerceAtLeast(0f)

    // Age sparks
    val iter = sparks.iterator()
    while (iter.hasNext()) {
      val s = iter.next()
      val nextAge = s.age + dt
      if (nextAge >= s.maxAge) iter.remove()
    }
    sparks = sparks.map { it.copy(age = it.age + dt) }.toMutableList()

    when (phase) {
      FightPhase.PRE_FIGHT -> {
        preFightTimer -= dt
        if (preFightTimer <= 0f) {
          phase = FightPhase.FIGHTING
          soundEngine?.playBell()
          soundEngine?.speakReferee("Fight!")
          setCallout("FIGHT!", "شروع مبارزه!", 1.2f)
        }
      }
      FightPhase.FIGHTING -> {
        if (!isTrainingMode) {
          roundTimerSec -= dt
          if (roundTimerSec <= 0f) {
            handleRoundEnd()
          }
        } else {
          // Training auto-refill health & stamina
          p1 = p1.copy(health = (p1.health + dt * 12f).coerceAtMost(100f), stamina = (p1.stamina + dt * 22f).coerceAtMost(100f))
          p2 = p2.copy(health = (p2.health + dt * 10f).coerceAtMost(100f), stamina = (p2.stamina + dt * 22f).coerceAtMost(100f))
        }

        // Update facing when standing
        if (p1.groundPos == GroundPosition.STANDING && p2.groundPos == GroundPosition.STANDING) {
          val p1FacesRight = p2.x >= p1.x
          p1 = p1.copy(facing = if (p1FacesRight) 1f else -1f)
          p2 = p2.copy(facing = if (p1FacesRight) -1f else 1f)
        }

        p1 = updateFighter(dt, p1, p2, in1, isP1 = true)
        p2 = updateFighter(dt, p2, p1, in2, isP1 = false)

        resolveSubmission(dt, in1, in2)
        resolveStrikes(isP1Attacker = true)
        resolveStrikes(isP1Attacker = false)
        enforceArenaBounds()

        // Record replay frame
        val pose1 = buildPose(p1)
        val pose2 = buildPose(p2)
        if (replayBuffer.size >= 110) replayBuffer.removeFirst()
        replayBuffer.addLast(ReplayFrame(pose1, pose2, sparks.toList()))

        checkKnockoutOrTko()
      }
      FightPhase.ROUND_OVER -> {
        roundOverTimer -= dt
        if (roundOverTimer <= 0f) {
          currentRound++
          roundTimerSec = roundDurationSec
          p1 = p1.copy(
            x = -1.25f, facing = 1f,
            stamina = (p1.stamina + 35f).coerceAtMost(100f),
            health = (p1.health + 10f).coerceAtMost(100f),
            action = FighterActionType.IDLE,
            groundPos = GroundPosition.STANDING,
            roundPoints = 0,
            knockdowns = 0,
          )
          p2 = p2.copy(
            x = 1.25f, facing = -1f,
            stamina = (p2.stamina + 35f).coerceAtMost(100f),
            health = (p2.health + 10f).coerceAtMost(100f),
            action = FighterActionType.IDLE,
            groundPos = GroundPosition.STANDING,
            roundPoints = 0,
            knockdowns = 0,
          )
          phase = FightPhase.FIGHTING
          soundEngine?.playBell()
          setCallout("ROUND $currentRound", "راند $currentRound", 1.4f)
        }
      }
      FightPhase.REPLAY_SLOWMO -> {
        replaySubTimer += dt
        if (replaySubTimer >= 0.055f) { // Slow motion ~0.32x speed
          replaySubTimer = 0f
          replayIndex++
          if (replayIndex >= replayBuffer.size) {
            phase = FightPhase.MATCH_OVER
          }
        }
      }
      FightPhase.MATCH_OVER -> Unit
    }

    return buildSnapshot()
  }

  fun skipReplay() {
    if (phase == FightPhase.REPLAY_SLOWMO) {
      phase = FightPhase.MATCH_OVER
    }
  }

  private fun updateFighter(
    dt: Float,
    self: FighterRuntimeState,
    opp: FighterRuntimeState,
    input: CombatInput,
    isP1: Boolean,
  ): FighterRuntimeState {
    var s = self.copy(
      hitFlash = (self.hitFlash - dt * 4.5f).coerceAtLeast(0f),
      counterWindow = (self.counterWindow - dt).coerceAtLeast(0f),
    )

    // Stamina recovery when idle/walking
    if (!s.isActionLocked && s.action != FighterActionType.HIGH_BLOCK && s.action != FighterActionType.LOW_BLOCK) {
      val bodyPenalty = (s.bodyHealth / 100f).coerceIn(0.45f, 1f)
      val recRate = (11f + s.profile.stats.stamina * 0.14f) * bodyPenalty
      s = s.copy(stamina = (s.stamina + dt * recRate).coerceAtMost(100f))
    }

    // Active animation timer
    if (s.isActionLocked) {
      val nextT = s.actionTimer + dt
      if (nextT >= s.actionDuration) {
        val nextIdle = when (s.groundPos) {
          GroundPosition.STANDING -> FighterActionType.IDLE
          GroundPosition.CLINCH -> FighterActionType.CLINCH_LOCK
          GroundPosition.GROUND_TOP -> FighterActionType.GROUND_TOP
          GroundPosition.GROUND_BOTTOM -> FighterActionType.GROUND_BOTTOM
          GroundPosition.SUBMISSION_LOCK -> FighterActionType.SUBMISSION_HOLD
        }
        s = s.copy(action = nextIdle, actionTimer = 0f, actionDuration = 0f, hitApplied = false)
      } else {
        // Movement impulse during takedown or dodge
        var dx = 0f
        if (s.action == FighterActionType.TAKEDOWN_SHOOT) dx = s.facing * dt * 2.6f
        if (s.action == FighterActionType.DODGE_LEFT) dx = -s.facing * dt * 1.4f
        if (s.action == FighterActionType.DODGE_RIGHT) dx = s.facing * dt * 1.4f
        return s.copy(actionTimer = nextT, x = s.x + dx)
      }
    }

    // Ground & Clinch state handling
    if (s.groundPos == GroundPosition.GROUND_TOP) {
      if (input.punchTap || input.heavyTap) {
        return startAction(s, FighterActionType.GROUND_POUND, 0.36f, 9f)
      }
      if (input.specialTap && s.stamina >= 18f) {
        submissionAttackerP1 = isP1
        submissionMeter = 0.28f
        p1 = p1.copy(groundPos = GroundPosition.SUBMISSION_LOCK, action = FighterActionType.SUBMISSION_HOLD)
        p2 = p2.copy(groundPos = GroundPosition.SUBMISSION_LOCK, action = FighterActionType.SUBMISSION_HOLD)
        setCallout("SUBMISSION LOCK!", "قفل سابمیشن!", 1.5f)
        return s.copy(groundPos = GroundPosition.SUBMISSION_LOCK, action = FighterActionType.SUBMISSION_HOLD, stamina = s.stamina - 18f)
      }
      if (input.dodgeTap) {
        // Stand back up
        p1 = p1.copy(groundPos = GroundPosition.STANDING, action = FighterActionType.IDLE)
        p2 = p2.copy(groundPos = GroundPosition.STANDING, action = FighterActionType.IDLE)
        return s.copy(groundPos = GroundPosition.STANDING, action = FighterActionType.IDLE)
      }
      return s.copy(action = FighterActionType.GROUND_TOP)
    }

    if (s.groundPos == GroundPosition.GROUND_BOTTOM) {
      if (input.dodgeTap && s.stamina >= 14f) {
        // Escape back to feet
        val escChance = 0.45f + (s.profile.stats.wrestling - opp.profile.stats.ground) * 0.01f
        if (kotlin.random.Random.nextFloat() < escChance.coerceIn(0.25f, 0.85f)) {
          p1 = p1.copy(groundPos = GroundPosition.STANDING, action = FighterActionType.IDLE)
          p2 = p2.copy(groundPos = GroundPosition.STANDING, action = FighterActionType.IDLE)
          setCallout("ESCAPED TO FEET!", "فرار و بازگشت به سرپا!", 1.1f)
          return s.copy(groundPos = GroundPosition.STANDING, action = FighterActionType.IDLE, stamina = s.stamina - 14f)
        }
        return s.copy(stamina = s.stamina - 10f)
      }
      return s.copy(action = if (input.blockHeld) FighterActionType.HIGH_BLOCK else FighterActionType.GROUND_BOTTOM)
    }

    if (s.groundPos == GroundPosition.CLINCH) {
      if (input.kickTap) {
        return startAction(s, FighterActionType.KNEE_STRIKE, 0.38f, 10f)
      }
      if (input.punchTap) {
        return startAction(s, FighterActionType.ELBOW_STRIKE, 0.34f, 9f)
      }
      if (input.specialTap && s.stamina >= 18f) {
        return startAction(s, FighterActionType.TAKEDOWN_SHOOT, 0.52f, 18f)
      }
      if (input.dodgeTap) {
        p1 = p1.copy(groundPos = GroundPosition.STANDING, action = FighterActionType.IDLE)
        p2 = p2.copy(groundPos = GroundPosition.STANDING, action = FighterActionType.IDLE)
        return s.copy(groundPos = GroundPosition.STANDING, action = FighterActionType.IDLE, x = s.x - s.facing * 0.65f)
      }
      return s.copy(action = FighterActionType.CLINCH_LOCK)
    }

    if (s.groundPos == GroundPosition.SUBMISSION_LOCK) {
      return s.copy(action = FighterActionType.SUBMISSION_HOLD)
    }

    // Standing Offense & Defense
    if (input.blockHeld) {
      val blockAct = if (input.moveY < -0.35f) FighterActionType.LOW_BLOCK else FighterActionType.HIGH_BLOCK
      return s.copy(action = blockAct)
    }

    if (input.dodgeTap && s.stamina >= 10f) {
      soundEngine?.playWhoosh()
      val act = if (input.moveX * s.facing < 0f) FighterActionType.DODGE_LEFT else FighterActionType.DODGE_RIGHT
      return startAction(s, act, 0.32f, 10f).copy(counterWindow = 0.65f)
    }

    val speedFactor = (0.85f + s.profile.stats.speed * 0.003f) * if (s.isStaminaExhausted) 0.72f else 1f
    val dist = abs(s.x - opp.x)

    if (input.punchTap && s.stamina >= 6f) {
      soundEngine?.playWhoosh()
      val nextStep = (s.comboStep + 1) % 5
      val act = when {
        dist < 0.95f && input.moveY > 0.35f -> FighterActionType.UPPERCUT
        dist < 0.95f && nextStep % 2 == 0 -> FighterActionType.ELBOW_STRIKE
        nextStep == 0 -> FighterActionType.JAB
        nextStep == 1 -> FighterActionType.CROSS
        nextStep == 2 -> FighterActionType.LEFT_HOOK
        nextStep == 3 -> FighterActionType.RIGHT_HOOK
        else -> FighterActionType.UPPERCUT
      }
      return startAction(s, act, 0.29f / speedFactor, 7f).copy(comboStep = nextStep)
    }

    if (input.kickTap && s.stamina >= 9f) {
      soundEngine?.playWhoosh()
      val act = when {
        dist < 0.92f -> FighterActionType.KNEE_STRIKE
        input.moveY < -0.35f -> FighterActionType.LOW_KICK
        input.moveY > 0.35f -> FighterActionType.HIGH_KICK
        else -> if (s.comboStep % 2 == 0) FighterActionType.BODY_KICK else FighterActionType.LEFT_KICK
      }
      return startAction(s, act, 0.38f / speedFactor, 11f).copy(comboStep = s.comboStep + 1)
    }

    if (input.heavyTap && s.stamina >= 15f) {
      soundEngine?.playWhoosh()
      return startAction(s, FighterActionType.HEAVY_ATTACK, 0.48f / speedFactor, 16f)
    }

    if (input.specialTap && s.stamina >= 20f) {
      return if (dist < 1.35f && (input.moveY < -0.2f || s.profile.style.name in listOf("WRESTLING", "BJJ"))) {
        if (input.moveY < -0.25f) {
          startAction(s, FighterActionType.TAKEDOWN_SHOOT, 0.50f, 20f)
        } else {
          // Enter Clinch
          p1 = p1.copy(groundPos = GroundPosition.CLINCH, action = FighterActionType.CLINCH_LOCK)
          p2 = p2.copy(groundPos = GroundPosition.CLINCH, action = FighterActionType.CLINCH_LOCK)
          setCallout("CLINCH!", "درگیری نزدیک!", 1.0f)
          s.copy(groundPos = GroundPosition.CLINCH, action = FighterActionType.CLINCH_LOCK, stamina = s.stamina - 10f)
        }
      } else {
        soundEngine?.playWhoosh()
        startAction(s, FighterActionType.SPECIAL_COMBO, 0.62f / speedFactor, 22f)
      }
    }

    // Footwork
    val legFactor = (s.legHealth / 100f).coerceIn(0.55f, 1f)
    val moveSpeed = (2.15f + s.profile.stats.speed * 0.015f) * legFactor
    val walkAct = when {
      input.moveX * s.facing > 0.15f -> FighterActionType.WALK_FORWARD
      input.moveX * s.facing < -0.15f -> FighterActionType.WALK_BACKWARD
      else -> FighterActionType.IDLE
    }
    return s.copy(x = s.x + input.moveX * moveSpeed * dt, action = walkAct)
  }

  private fun startAction(
    s: FighterRuntimeState,
    action: FighterActionType,
    duration: Float,
    staminaCost: Float,
  ): FighterRuntimeState =
    s.copy(
      action = action,
      actionTimer = 0f,
      actionDuration = duration,
      hitApplied = false,
      stamina = (s.stamina - staminaCost).coerceAtLeast(0f),
    )

  private fun resolveSubmission(dt: Float, in1: CombatInput, in2: CombatInput) {
    if (p1.groundPos != GroundPosition.SUBMISSION_LOCK) return
    val attStats = if (submissionAttackerP1) p1.profile.stats else p2.profile.stats
    val defStats = if (submissionAttackerP1) p2.profile.stats else p1.profile.stats
    val attIn = if (submissionAttackerP1) in1 else in2
    val defIn = if (submissionAttackerP1) in2 else in1

    val attPush = (0.14f + attStats.ground * 0.002f) * dt +
      (if (attIn.punchTap || attIn.specialTap) 0.08f else 0f)
    val defPush = (0.06f + defStats.ground * 0.0014f) * dt +
      (if (defIn.punchTap || defIn.dodgeTap) 0.13f else 0f)

    submissionMeter = (submissionMeter + attPush - defPush).coerceIn(0f, 1f)
    if (submissionMeter >= 1f && !isTrainingMode) {
      soundEngine?.playBell()
      soundEngine?.playCrowdRoar()
      soundEngine?.speakReferee("Tap out! Stop! Stop!")
      winnerIsP1 = submissionAttackerP1
      finishMethod = MatchMethod.SUBMISSION
      refereeWave = true
      setCallout("SUBMISSION!", "پیروزی با سابمیشن!", 2.5f)
      phase = FightPhase.REPLAY_SLOWMO
      replayIndex = 0
    } else if (submissionMeter <= 0f) {
      p1 = p1.copy(groundPos = GroundPosition.STANDING, action = FighterActionType.IDLE)
      p2 = p2.copy(groundPos = GroundPosition.STANDING, action = FighterActionType.IDLE)
      setCallout("SUBMISSION ESCAPED!", "رهایی از سابمیشن!", 1.2f)
    }
  }

  private fun resolveStrikes(isP1Attacker: Boolean) {
    val att = if (isP1Attacker) p1 else p2
    val def = if (isP1Attacker) p2 else p1
    if (att.hitApplied || !att.isActionLocked) return

    val progress = if (att.actionDuration > 0f) att.actionTimer / att.actionDuration else 0f
    if (progress < 0.42f) return

    val range = when (att.action) {
      FighterActionType.JAB, FighterActionType.CROSS, FighterActionType.LEFT_HOOK, FighterActionType.RIGHT_HOOK, FighterActionType.UPPERCUT -> 1.28f
      FighterActionType.ELBOW_STRIKE, FighterActionType.KNEE_STRIKE, FighterActionType.GROUND_POUND -> 1.15f
      FighterActionType.LOW_KICK, FighterActionType.BODY_KICK, FighterActionType.HIGH_KICK, FighterActionType.LEFT_KICK, FighterActionType.RIGHT_KICK -> 1.52f
      FighterActionType.HEAVY_ATTACK, FighterActionType.SPECIAL_COMBO -> 1.48f
      FighterActionType.TAKEDOWN_SHOOT -> 1.38f
      else -> return
    }

    val dist = abs(att.x - def.x)
    if (dist > range) return

    // Mark hit attempted
    if (isP1Attacker) p1 = p1.copy(hitApplied = true) else p2 = p2.copy(hitApplied = true)

    // Dodged check
    if (def.action == FighterActionType.DODGE_LEFT || def.action == FighterActionType.DODGE_RIGHT) {
      setCallout("SLIP & COUNTER!", "جاخالی و ضدحمله!", 0.8f)
      return
    }

    // Takedown check
    if (att.action == FighterActionType.TAKEDOWN_SHOOT) {
      val tdChance = 0.55f + (att.profile.stats.wrestling - def.profile.stats.wrestling) * 0.015f
      if (def.action == FighterActionType.LOW_BLOCK) {
        setCallout("TAKEDOWN STUFFED!", "دفاع در برابر زیرگیری!", 1.0f)
        soundEngine?.playBlock()
        return
      }
      if (kotlin.random.Random.nextFloat() < tdChance.coerceIn(0.25f, 0.90f)) {
        soundEngine?.playKoBoom()
        soundEngine?.playCrowdRoar()
        cameraShake = 0.55f
        val newAtt = att.copy(groundPos = GroundPosition.GROUND_TOP, action = FighterActionType.GROUND_TOP, takedownsLanded = att.takedownsLanded + 1, roundPoints = att.roundPoints + 3)
        val newDef = def.copy(groundPos = GroundPosition.GROUND_BOTTOM, action = FighterActionType.GROUND_BOTTOM, health = (def.health - 6f).coerceAtLeast(1f))
        if (isP1Attacker) { p1 = newAtt; p2 = newDef } else { p2 = newAtt; p1 = newDef }
        setCallout("TAKEDOWN!", "اجرای فن خاک!", 1.2f)
      }
      return
    }

    val isLowStrike = att.action in setOf(FighterActionType.LOW_KICK, FighterActionType.LEFT_KICK)
    val isBodyStrike = att.action in setOf(FighterActionType.BODY_KICK, FighterActionType.KNEE_STRIKE)
    val isHeavy = att.action in setOf(FighterActionType.HEAVY_ATTACK, FighterActionType.SPECIAL_COMBO, FighterActionType.HIGH_KICK, FighterActionType.UPPERCUT)
    val isKick = att.action in setOf(FighterActionType.LOW_KICK, FighterActionType.BODY_KICK, FighterActionType.HIGH_KICK, FighterActionType.LEFT_KICK, FighterActionType.RIGHT_KICK, FighterActionType.KNEE_STRIKE)

    val blocked = (isLowStrike && def.action == FighterActionType.LOW_BLOCK) ||
      (!isLowStrike && def.action == FighterActionType.HIGH_BLOCK)

    var baseDmg = when (att.action) {
      FighterActionType.JAB -> 4.5f
      FighterActionType.CROSS -> 6.8f
      FighterActionType.LEFT_HOOK, FighterActionType.RIGHT_HOOK -> 7.6f
      FighterActionType.UPPERCUT -> 9.2f
      FighterActionType.ELBOW_STRIKE -> 8.0f
      FighterActionType.KNEE_STRIKE -> 9.5f
      FighterActionType.LOW_KICK, FighterActionType.LEFT_KICK -> 6.5f
      FighterActionType.BODY_KICK, FighterActionType.RIGHT_KICK -> 8.5f
      FighterActionType.HIGH_KICK -> 12.0f
      FighterActionType.HEAVY_ATTACK -> 13.5f
      FighterActionType.SPECIAL_COMBO -> 15.5f
      FighterActionType.GROUND_POUND -> 7.0f
      else -> 5.0f
    }

    // Stat & Counter modifiers
    baseDmg *= (0.78f + att.profile.stats.strength * 0.0045f)
    baseDmg /= (0.82f + def.profile.stats.defense * 0.0038f)
    if (att.counterWindow > 0f) {
      baseDmg *= 1.5f
      setCallout("COUNTER HIT!", "ضدحمله مرگبار!", 0.9f)
    }
    if (att.isStaminaExhausted) baseDmg *= 0.65f

    if (blocked) {
      baseDmg *= 0.22f
      soundEngine?.playBlock()
      sparks.add(HitSpark3D((att.x + def.x) * 0.5f, 1.35f, 0.1f, floatArrayOf(0.4f, 0.75f, 1.0f), 0f))
      val updDef = def.copy(health = (def.health - baseDmg).coerceAtLeast(1f), stamina = (def.stamina - 4f).coerceAtLeast(0f))
      if (isP1Attacker) p2 = updDef else p1 = updDef
      return
    }

    // Clean Hit!
    if (isKick) soundEngine?.playKick(isHeavy) else soundEngine?.playPunch(isHeavy)
    val impactY = when {
      def.groundPos == GroundPosition.GROUND_BOTTOM -> 0.35f
      isLowStrike -> 0.55f
      isBodyStrike -> 1.05f
      else -> 1.52f
    }
    val sparkColor = if (isHeavy) floatArrayOf(1.0f, 0.30f, 0.15f) else floatArrayOf(1.0f, 0.85f, 0.25f)
    sparks.add(HitSpark3D(def.x, impactY, 0.12f, sparkColor, 0f))
    if (isHeavy) {
      cameraShake = 0.65f
      soundEngine?.playCrowdRoar()
    } else {
      cameraShake = 0.22f
    }

    val newHead = if (!isLowStrike && !isBodyStrike) (def.headHealth - baseDmg * 1.15f).coerceAtLeast(0f) else def.headHealth
    val newBody = if (isBodyStrike) (def.bodyHealth - baseDmg * 1.25f).coerceAtLeast(0f) else def.bodyHealth
    val newLeg = if (isLowStrike) (def.legHealth - baseDmg * 1.35f).coerceAtLeast(0f) else def.legHealth
    val newHealth = (def.health - baseDmg).coerceAtLeast(0f)

    // Knockdown check if heavy strike & head/overall health low
    val triggeredKnockdown = !isTrainingMode &&
      def.groundPos == GroundPosition.STANDING &&
      newHealth > 0f &&
      ((isHeavy && newHead < 35f && kotlin.random.Random.nextFloat() < 0.45f) ||
        (newBody <= 8f && isBodyStrike))

    val hitReaction = when {
      triggeredKnockdown -> FighterActionType.KNOCKDOWN
      def.groundPos == GroundPosition.GROUND_BOTTOM -> FighterActionType.GROUND_BOTTOM
      isLowStrike -> FighterActionType.HIT_LEG
      isBodyStrike -> FighterActionType.HIT_BODY
      else -> FighterActionType.HIT_HEAD
    }

    val knockbacks = if (def.groundPos == GroundPosition.STANDING) def.x + att.facing * (if (isHeavy) 0.38f else 0.16f) else def.x
    val updAtt = att.copy(
      strikesLanded = att.strikesLanded + 1,
      heavyLanded = att.heavyLanded + if (isHeavy) 1 else 0,
      roundPoints = att.roundPoints + if (isHeavy) 2 else 1,
    )
    val updDef = def.copy(
      x = knockbacks,
      health = newHealth,
      headHealth = newHead,
      bodyHealth = newBody,
      legHealth = newLeg,
      hitFlash = 1.0f,
      knockdowns = def.knockdowns + if (triggeredKnockdown) 1 else 0,
      action = hitReaction,
      actionTimer = 0f,
      actionDuration = if (triggeredKnockdown) 0.95f else if (isHeavy) 0.34f else 0.22f,
    )
    if (triggeredKnockdown) {
      setCallout("KNOCKDOWN!", "ناک‌دان!", 1.3f)
      soundEngine?.playKoBoom()
    }

    if (isP1Attacker) {
      p1 = updAtt; p2 = updDef
    } else {
      p2 = updAtt; p1 = updDef
    }
  }

  private fun checkKnockoutOrTko() {
    if (isTrainingMode) return
    val p1Down = p1.health <= 0f || p1.headHealth <= 0f || p1.knockdowns >= 3
    val p2Down = p2.health <= 0f || p2.headHealth <= 0f || p2.knockdowns >= 3
    if (!p1Down && !p2Down) return

    val p1Wins = p2Down
    val loser = if (p1Wins) p2 else p1
    val method = if (loser.knockdowns >= 3 && loser.health > 0f) MatchMethod.TKO else MatchMethod.KO

    if (p1Wins) {
      p1 = p1.copy(action = FighterActionType.VICTORY)
      p2 = p2.copy(action = FighterActionType.KO_DOWN)
    } else {
      p2 = p2.copy(action = FighterActionType.VICTORY)
      p1 = p1.copy(action = FighterActionType.KO_DOWN)
    }

    winnerIsP1 = p1Wins
    finishMethod = method
    refereeWave = true
    cameraShake = 0.9f
    soundEngine?.playKoBoom()
    soundEngine?.playBell()
    soundEngine?.playCrowdRoar()
    soundEngine?.speakReferee(if (method == MatchMethod.KO) "Knockout! It is all over!" else "Technical knockout! Referee stops the fight!")
    setCallout(
      if (method == MatchMethod.KO) "KNOCKOUT!" else "TKO STOPPAGE!",
      if (method == MatchMethod.KO) "ناک‌اوت!" else "توقف داور (TKO)!",
      3.0f,
    )
    phase = if (replayBuffer.size > 15) FightPhase.REPLAY_SLOWMO else FightPhase.MATCH_OVER
    replayIndex = 0
  }

  private fun handleRoundEnd() {
    soundEngine?.playBell()
    // 10-point must judging
    val p1WinsRound = (p1.roundPoints + (p1.health - p2.health) * 0.4f) >= p2.roundPoints
    p1JudgeTotal += if (p1WinsRound) 10 else 9
    p2JudgeTotal += if (p1WinsRound) 9 else 10

    if (currentRound >= totalRounds) {
      val p1Won = p1JudgeTotal > p2JudgeTotal || (p1JudgeTotal == p2JudgeTotal && p1.health >= p2.health)
      winnerIsP1 = p1Won
      finishMethod = MatchMethod.DECISION
      p1 = p1.copy(action = if (p1Won) FighterActionType.VICTORY else FighterActionType.DEFEAT)
      p2 = p2.copy(action = if (!p1Won) FighterActionType.VICTORY else FighterActionType.DEFEAT)
      soundEngine?.playCrowdRoar()
      soundEngine?.speakReferee("And the winner by unanimous decision!")
      setCallout("JUDGES' DECISION!", "رای داوران!", 3.0f)
      phase = FightPhase.MATCH_OVER
    } else {
      phase = FightPhase.ROUND_OVER
      roundOverTimer = 2.4f
      setCallout("END OF ROUND $currentRound", "پایان راند $currentRound", 2.0f)
    }
  }

  private fun enforceArenaBounds() {
    p1 = p1.copy(x = p1.x.coerceIn(-3.75f, 3.75f))
    p2 = p2.copy(x = p2.x.coerceIn(-3.75f, 3.75f))
    if (p1.groundPos == GroundPosition.STANDING && p2.groundPos == GroundPosition.STANDING) {
      val dist = abs(p1.x - p2.x)
      val minDist = 0.72f
      if (dist < minDist) {
        val push = (minDist - dist) * 0.5f
        if (p1.x <= p2.x) {
          p1 = p1.copy(x = (p1.x - push).coerceAtLeast(-3.75f))
          p2 = p2.copy(x = (p2.x + push).coerceAtMost(3.75f))
        } else {
          p1 = p1.copy(x = (p1.x + push).coerceAtMost(3.75f))
          p2 = p2.copy(x = (p2.x - push).coerceAtLeast(-3.75f))
        }
      }
    } else {
      // Keep grappling fighters overlapped closely
      val mid = (p1.x + p2.x) * 0.5f
      p1 = p1.copy(x = mid - 0.14f)
      p2 = p2.copy(x = mid + 0.14f)
    }
  }

  private fun buildPose(s: FighterRuntimeState) =
    FighterPoseAnimator.computePose(
      x = s.x,
      z = s.z,
      facing = s.facing,
      action = s.action,
      progress = if (s.actionDuration > 0f) (s.actionTimer / s.actionDuration) else 0f,
      style = s.profile.style,
      timeSec = elapsedSec,
      hitFlash = s.hitFlash,
    )

  private fun setCallout(en: String, fa: String, duration: Float) {
    callout = en
    calloutFa = fa
    calloutTimer = duration
  }

  private fun buildSnapshot(): FightSnapshot {
    if (phase == FightPhase.REPLAY_SLOWMO && replayBuffer.isNotEmpty()) {
      val rf = replayBuffer.elementAt(replayIndex.coerceIn(0, replayBuffer.size - 1))
      return FightSnapshot(
        p1 = p1, p2 = p2,
        pose1 = rf.pose1, pose2 = rf.pose2,
        phase = phase,
        currentRound = currentRound,
        totalRounds = totalRounds,
        roundTimerSec = roundTimerSec,
        roundDurationSec = roundDurationSec,
        cameraShake = 0f,
        sparks = rf.sparks,
        calloutBanner = callout,
        calloutBannerFa = calloutFa,
        calloutTimer = calloutTimer,
        winnerIsP1 = winnerIsP1,
        finishMethod = finishMethod,
        p1JudgeScore = p1JudgeTotal,
        p2JudgeScore = p2JudgeTotal,
        refereeX = (p1.x + p2.x) * 0.5f,
        refereeWave = refereeWave,
        isTrainingMode = isTrainingMode,
      )
    }
    return FightSnapshot(
      p1 = p1, p2 = p2,
      pose1 = buildPose(p1), pose2 = buildPose(p2),
      phase = phase,
      currentRound = currentRound,
      totalRounds = totalRounds,
      roundTimerSec = roundTimerSec,
      roundDurationSec = roundDurationSec,
      cameraShake = cameraShake,
      sparks = sparks.toList(),
      calloutBanner = callout,
      calloutBannerFa = calloutFa,
      calloutTimer = calloutTimer,
      submissionMeter = submissionMeter,
      submissionAttackerIsP1 = submissionAttackerP1,
      winnerIsP1 = winnerIsP1,
      finishMethod = finishMethod,
      p1JudgeScore = p1JudgeTotal,
      p2JudgeScore = p2JudgeTotal,
      refereeX = ((p1.x + p2.x) * 0.5f).coerceIn(-2.0f, 2.0f),
      refereeWave = refereeWave,
      isTrainingMode = isTrainingMode,
    )
  }
}
