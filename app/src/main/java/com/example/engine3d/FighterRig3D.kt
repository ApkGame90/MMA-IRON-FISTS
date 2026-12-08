package com.example.engine3d

import android.opengl.Matrix
import com.example.model.*
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class FighterActionType {
  IDLE,
  WALK_FORWARD,
  WALK_BACKWARD,
  JAB,
  CROSS,
  LEFT_HOOK,
  RIGHT_HOOK,
  UPPERCUT,
  LEFT_KICK,
  RIGHT_KICK,
  LOW_KICK,
  BODY_KICK,
  HIGH_KICK,
  KNEE_STRIKE,
  ELBOW_STRIKE,
  HEAVY_ATTACK,
  SPECIAL_COMBO,
  HIGH_BLOCK,
  LOW_BLOCK,
  DODGE_LEFT,
  DODGE_RIGHT,
  CLINCH_LOCK,
  TAKEDOWN_SHOOT,
  GROUND_TOP,
  GROUND_BOTTOM,
  GROUND_POUND,
  SUBMISSION_HOLD,
  HIT_HEAD,
  HIT_BODY,
  HIT_LEG,
  KNOCKDOWN,
  KO_DOWN,
  VICTORY,
  DEFEAT,
}

data class FighterPose3D(
  val x: Float = 0f,
  val y: Float = 0f,
  val z: Float = 0f,
  val facing: Float = 1f, // +1 faces right, -1 faces left
  val torsoPitch: Float = 0f,
  val torsoYaw: Float = 0f,
  val torsoRoll: Float = 0f,
  val headPitch: Float = 0f,
  val lShoulderPitch: Float = -35f,
  val lShoulderRoll: Float = 18f,
  val lElbowBend: Float = -95f,
  val rShoulderPitch: Float = -40f,
  val rShoulderRoll: Float = -18f,
  val rElbowBend: Float = -105f,
  val lHipPitch: Float = 12f,
  val lKneeBend: Float = 20f,
  val rHipPitch: Float = -14f,
  val rKneeBend: Float = 22f,
  val hitFlash: Float = 0f,
)

object FighterPoseAnimator {

  fun computePose(
    x: Float,
    z: Float,
    facing: Float,
    action: FighterActionType,
    progress: Float,
    style: FightingStyle,
    timeSec: Float,
    hitFlash: Float = 0f,
  ): FighterPose3D {
    val p = progress.coerceIn(0f, 1f)
    val strikeCurve = sin(p * PI).toFloat()
    val bounce = sin(timeSec * 5.2f) * 0.025f
    val guardBob = sin(timeSec * 5.2f) * 4f

    // Base style guard stance
    var y = bounce.coerceAtLeast(0f)
    var torsoPitch = when (style) {
      FightingStyle.WRESTLING -> 16f
      FightingStyle.KARATE -> 4f
      else -> 8f
    }
    var torsoYaw = when (style) {
      FightingStyle.KARATE -> -22f
      FightingStyle.BOXING -> -14f
      else -> -10f
    }
    var torsoRoll = 0f
    var headPitch = 5f
    var lShP = -50f + guardBob
    var lShR = 16f
    var lElb = -95f
    var rShP = -55f - guardBob
    var rShR = -16f
    var rElb = -108f
    var lHipP = 18f
    var lKnee = 24f
    var rHipP = -18f
    var rKnee = 24f

    when (action) {
      FighterActionType.IDLE -> Unit
      FighterActionType.WALK_FORWARD, FighterActionType.WALK_BACKWARD -> {
        val dir = if (action == FighterActionType.WALK_FORWARD) 1f else -1f
        val stride = sin(timeSec * 10f) * 28f * dir
        lHipP = stride
        rHipP = -stride
        lKnee = 28f + cos(timeSec * 10f) * 10f
        rKnee = 28f - cos(timeSec * 10f) * 10f
        y = kotlin.math.abs(sin(timeSec * 10f)) * 0.03f
      }
      FighterActionType.JAB -> {
        torsoYaw += strikeCurve * 26f
        lShP = -88f * strikeCurve + -50f * (1f - strikeCurve)
        lElb = -8f * strikeCurve + -95f * (1f - strikeCurve)
        torsoPitch += strikeCurve * 10f
      }
      FighterActionType.CROSS -> {
        torsoYaw -= strikeCurve * 42f
        rShP = -92f * strikeCurve + -55f * (1f - strikeCurve)
        rElb = -6f * strikeCurve + -108f * (1f - strikeCurve)
        torsoPitch += strikeCurve * 14f
      }
      FighterActionType.LEFT_HOOK -> {
        torsoYaw += strikeCurve * 38f
        lShP = -75f
        lShR = 55f * strikeCurve + 16f * (1f - strikeCurve)
        lElb = -75f
      }
      FighterActionType.RIGHT_HOOK -> {
        torsoYaw -= strikeCurve * 44f
        rShP = -75f
        rShR = -55f * strikeCurve - 16f * (1f - strikeCurve)
        rElb = -75f
      }
      FighterActionType.UPPERCUT -> {
        y = strikeCurve * 0.08f
        torsoPitch -= strikeCurve * 16f
        rShP = -115f * strikeCurve - 30f * (1f - strikeCurve)
        rElb = -90f
      }
      FighterActionType.LEFT_KICK, FighterActionType.LOW_KICK -> {
        torsoRoll = -strikeCurve * 18f
        torsoYaw += strikeCurve * 24f
        lHipP = -62f * strikeCurve
        lKnee = 12f
        rHipP = 8f
      }
      FighterActionType.RIGHT_KICK, FighterActionType.BODY_KICK -> {
        torsoRoll = -strikeCurve * 24f
        torsoYaw -= strikeCurve * 32f
        rHipP = -88f * strikeCurve
        rKnee = 10f
      }
      FighterActionType.HIGH_KICK -> {
        torsoRoll = -strikeCurve * 34f
        torsoYaw -= strikeCurve * 38f
        rHipP = -126f * strikeCurve
        rKnee = 8f
      }
      FighterActionType.KNEE_STRIKE -> {
        y = strikeCurve * 0.12f
        torsoPitch -= strikeCurve * 12f
        rHipP = -98f * strikeCurve
        rKnee = 115f
        lShP = -75f; rShP = -75f
      }
      FighterActionType.ELBOW_STRIKE -> {
        torsoYaw -= strikeCurve * 48f
        rShP = -88f
        rShR = -35f * strikeCurve
        rElb = -135f
      }
      FighterActionType.HEAVY_ATTACK -> {
        y = strikeCurve * 0.10f
        torsoYaw -= strikeCurve * 55f
        torsoPitch += strikeCurve * 22f
        rShP = -98f * strikeCurve - 40f * (1f - strikeCurve)
        rElb = -10f * strikeCurve - 100f * (1f - strikeCurve)
      }
      FighterActionType.SPECIAL_COMBO -> {
        val phase = (p * 3f) % 1f
        val pulse = sin(phase * PI).toFloat()
        torsoYaw += (if (p < 0.5f) 35f else -45f) * pulse
        lShP = -85f * pulse - 45f * (1f - pulse)
        rShP = -95f * (1f - pulse) - 45f * pulse
        lElb = -15f; rElb = -20f
        rHipP = if (p > 0.65f) -105f * pulse else -18f
      }
      FighterActionType.HIGH_BLOCK -> {
        torsoPitch = 14f
        lShP = -95f; rShP = -95f
        lShR = -8f; rShR = 8f
        lElb = -125f; rElb = -125f
        headPitch = 16f
      }
      FighterActionType.LOW_BLOCK -> {
        y = -0.14f
        torsoPitch = 28f
        lShP = -45f; rShP = -45f
        lElb = -110f; rElb = -110f
        lKnee = 52f; rKnee = 52f
      }
      FighterActionType.DODGE_LEFT -> {
        torsoRoll = -26f * strikeCurve
        torsoPitch = 22f * strikeCurve
        y = -0.12f * strikeCurve
      }
      FighterActionType.DODGE_RIGHT -> {
        torsoRoll = 26f * strikeCurve
        torsoPitch = 22f * strikeCurve
        y = -0.12f * strikeCurve
      }
      FighterActionType.CLINCH_LOCK -> {
        torsoPitch = 22f
        lShP = -80f; rShP = -80f
        lElb = -75f; rElb = -75f
      }
      FighterActionType.TAKEDOWN_SHOOT -> {
        y = -0.35f * strikeCurve
        torsoPitch = 56f * strikeCurve
        lShP = -75f; rShP = -75f
        lKnee = 70f * strikeCurve
      }
      FighterActionType.GROUND_TOP -> {
        y = -0.62f
        torsoPitch = 58f
        lHipP = -40f; lKnee = 85f
        rHipP = -40f; rKnee = 85f
      }
      FighterActionType.GROUND_BOTTOM -> {
        y = -0.82f
        torsoPitch = -78f
        lHipP = -65f; lKnee = 75f
        rHipP = -65f; rKnee = 75f
        lShP = -70f; rShP = -70f
      }
      FighterActionType.GROUND_POUND -> {
        y = -0.60f
        torsoPitch = 62f
        torsoYaw = -22f * strikeCurve
        rShP = -115f * strikeCurve - 45f * (1f - strikeCurve)
        rElb = -25f * strikeCurve - 90f * (1f - strikeCurve)
        lHipP = -40f; lKnee = 85f; rHipP = -40f; rKnee = 85f
      }
      FighterActionType.SUBMISSION_HOLD -> {
        y = -0.75f
        torsoPitch = -42f
        lShP = -95f; rShP = -95f
        lElb = -115f; rElb = -115f
        lHipP = -85f; rHipP = -85f
        lKnee = 95f; rKnee = 95f
      }
      FighterActionType.HIT_HEAD -> {
        torsoPitch = -22f * strikeCurve
        headPitch = -35f * strikeCurve
        lShP = -25f; rShP = -25f
      }
      FighterActionType.HIT_BODY -> {
        torsoPitch = 30f * strikeCurve
        y = -0.06f * strikeCurve
        lShP = -25f; rShP = -25f
      }
      FighterActionType.HIT_LEG -> {
        y = -0.10f * strikeCurve
        torsoRoll = 18f * strikeCurve
        lKnee = 45f * strikeCurve + 24f
      }
      FighterActionType.KNOCKDOWN -> {
        val f = p.coerceAtMost(1f)
        y = -0.86f * f
        torsoPitch = -86f * f
        lShP = -120f * f; rShP = -110f * f
        lElb = -20f; rElb = -20f
        lKnee = 15f; rKnee = 25f
      }
      FighterActionType.KO_DOWN -> {
        y = -0.90f
        torsoPitch = -88f
        lShP = -140f; rShP = -125f
        lElb = -15f; rElb = -25f
        lKnee = 12f; rKnee = 28f
      }
      FighterActionType.VICTORY -> {
        val pulse = sin(timeSec * 4f) * 6f
        y = kotlin.math.abs(sin(timeSec * 3f)) * 0.05f
        torsoPitch = -8f
        lShP = -150f + pulse; rShP = -150f - pulse
        lShR = 28f; rShR = -28f
        lElb = -22f; rElb = -22f
      }
      FighterActionType.DEFEAT -> {
        y = -0.42f
        torsoPitch = 40f
        headPitch = 35f
        lShP = -20f; rShP = -20f
        lKnee = 95f; rKnee = 95f
      }
    }

    return FighterPose3D(
      x = x,
      y = y,
      z = z,
      facing = facing,
      torsoPitch = torsoPitch,
      torsoYaw = torsoYaw,
      torsoRoll = torsoRoll,
      headPitch = headPitch,
      lShoulderPitch = lShP,
      lShoulderRoll = lShR,
      lElbowBend = lElb,
      rShoulderPitch = rShP,
      rShoulderRoll = rShR,
      rElbowBend = rElb,
      lHipPitch = lHipP,
      lKneeBend = lKnee,
      rHipPitch = rHipP,
      rKneeBend = rKnee,
      hitFlash = hitFlash,
    )
  }
}

class FighterRigDrawer(
  private val boxMesh: GlMesh,
  private val sphereMesh: GlMesh,
  private val cylMesh: GlMesh,
  private val shader: ShaderProgram,
) {
  private val rootMat = FloatArray(16)
  private val pelvisMat = FloatArray(16)
  private val torsoMat = FloatArray(16)
  private val chestMat = FloatArray(16)
  private val headMat = FloatArray(16)
  private val partMat = FloatArray(16)
  private val jointMat = FloatArray(16)
  private val lowerMat = FloatArray(16)
  private val mvp = FloatArray(16)

  fun drawFighter(
    vpMatrix: FloatArray,
    profile: FighterProfile,
    pose: FighterPose3D,
    isChampion: Boolean = false,
  ) {
    val app = profile.appearance
    val hScale = (app.heightCm / 180f).coerceIn(0.88f, 1.15f)
    val wScale = app.bodyType.widthScale
    val mScale = app.bodyType.muscleScale

    val skin = argbToRgbFloat(app.skinColor)
    val shorts = argbToRgbFloat(app.shortsColor)
    val trim = argbToRgbFloat(app.shortsTrimColor)
    val glove = argbToRgbFloat(app.gloveColor)
    val hair = argbToRgbFloat(app.hairColor)
    val flash = floatArrayOf(pose.hitFlash * 0.7f, pose.hitFlash * 0.15f, pose.hitFlash * 0.15f)

    // Root transform at pelvis height (~0.98m)
    Matrix.setIdentityM(rootMat, 0)
    Matrix.translateM(rootMat, 0, pose.x, 0.98f * hScale + pose.y, pose.z)
    Matrix.rotateM(rootMat, 0, if (pose.facing >= 0f) 90f else -90f, 0f, 1f, 0f)
    Matrix.rotateM(rootMat, 0, pose.torsoYaw, 0f, 1f, 0f)
    Matrix.rotateM(rootMat, 0, pose.torsoPitch, 1f, 0f, 0f)
    Matrix.rotateM(rootMat, 0, pose.torsoRoll, 0f, 0f, 1f)

    // Pelvis / MMA Shorts waist
    drawPart(vpMatrix, rootMat, cylMesh, 0f, 0f, 0f, 0.34f * wScale, 0.22f * hScale, 0.24f * wScale, shorts, flash)
    // Shorts waistband trim or championship belt
    val waistColor = if (isChampion) floatArrayOf(0.96f, 0.75f, 0.18f) else trim
    drawPart(vpMatrix, rootMat, cylMesh, 0f, 0.09f * hScale, 0f, 0.35f * wScale, 0.06f, 0.25f * wScale, waistColor, flash)

    // Torso / Abs + Ribcage
    Matrix.setIdentityM(torsoMat, 0)
    Matrix.translateM(torsoMat, 0, rootMat, 0, 0f, 0.28f * hScale, 0f)
    drawPart(vpMatrix, torsoMat, cylMesh, 0f, 0f, 0f, 0.33f * wScale, 0.28f * hScale, 0.22f * wScale, skin, flash)

    // Chest / Shoulders
    Matrix.setIdentityM(chestMat, 0)
    Matrix.translateM(chestMat, 0, torsoMat, 0, 0f, 0.20f * hScale, 0f)
    drawPart(vpMatrix, chestMat, boxMesh, 0f, 0f, 0f, 0.42f * mScale, 0.22f * hScale, 0.24f * wScale, skin, flash)

    // Optional Tattoo crest or entrance vest on chest
    if (app.entranceOutfit != EntranceOutfit.NONE) {
      val vestColor = when (app.entranceOutfit) {
        EntranceOutfit.CHAMPION_ROBE -> floatArrayOf(0.85f, 0.65f, 0.12f)
        EntranceOutfit.KARATE_GI -> floatArrayOf(0.92f, 0.92f, 0.95f)
        EntranceOutfit.MUAY_THAI_JACKET -> floatArrayOf(0.75f, 0.12f, 0.20f)
        else -> floatArrayOf(0.14f, 0.16f, 0.22f)
      }
      drawPart(vpMatrix, chestMat, boxMesh, 0f, -0.02f, 0f, 0.44f * mScale, 0.25f * hScale, 0.26f * wScale, vestColor, flash)
    } else if (app.tattooStyle == TattooStyle.CHEST_CREST || app.tattooStyle == TattooStyle.DRAGON_BACK) {
      drawPart(vpMatrix, chestMat, boxMesh, 0f, 0.01f, 0.125f * wScale, 0.20f, 0.10f, 0.02f, floatArrayOf(0.12f, 0.16f, 0.20f), flash)
    }

    // Neck & Head
    Matrix.setIdentityM(headMat, 0)
    Matrix.translateM(headMat, 0, chestMat, 0, 0f, 0.20f * hScale, 0f)
    Matrix.rotateM(headMat, 0, pose.headPitch, 1f, 0f, 0f)
    drawPart(vpMatrix, headMat, cylMesh, 0f, -0.05f, 0f, 0.12f, 0.11f, 0.12f, skin, flash)
    drawPart(vpMatrix, headMat, sphereMesh, 0f, 0.07f, 0.01f, 0.22f, 0.26f, 0.23f, skin, flash)

    // Hair & Beard
    when (app.hairStyle) {
      HairStyle.BALD -> Unit
      HairStyle.MOHAWK -> drawPart(vpMatrix, headMat, boxMesh, 0f, 0.18f, 0f, 0.06f, 0.10f, 0.21f, hair, flash)
      HairStyle.LONG -> {
        drawPart(vpMatrix, headMat, sphereMesh, 0f, 0.12f, -0.02f, 0.23f, 0.18f, 0.23f, hair, flash)
        drawPart(vpMatrix, headMat, cylMesh, 0f, 0.02f, -0.12f, 0.08f, 0.18f, 0.08f, hair, flash)
      }
      else -> drawPart(vpMatrix, headMat, sphereMesh, 0f, 0.14f, -0.01f, 0.225f, 0.14f, 0.225f, hair, flash)
    }
    if (app.beardStyle != BeardStyle.NONE) {
      val beardScaleY = if (app.beardStyle == BeardStyle.FULL_BEARD) 0.14f else 0.08f
      drawPart(vpMatrix, headMat, sphereMesh, 0f, -0.01f, 0.06f, 0.18f, beardScaleY, 0.16f, hair, flash)
    }

    // Left & Right Arms
    val armSkin = if (app.tattooStyle == TattooStyle.FULL_SLEEVE || app.tattooStyle == TattooStyle.TRIBAL_ARM) {
      floatArrayOf(skin[0] * 0.65f, skin[1] * 0.68f, skin[2] * 0.72f)
    } else skin
    drawArm(vpMatrix, chestMat, -0.24f * mScale, 0.06f * hScale, pose.lShoulderPitch, pose.lShoulderRoll, pose.lElbowBend, hScale, mScale, armSkin, glove, flash)
    drawArm(vpMatrix, chestMat, 0.24f * mScale, 0.06f * hScale, pose.rShoulderPitch, pose.rShoulderRoll, pose.rElbowBend, hScale, mScale, armSkin, glove, flash)

    // Left & Right Legs (un-rotate torso pitch/yaw slightly so legs stay anchored on ground)
    Matrix.setIdentityM(pelvisMat, 0)
    Matrix.translateM(pelvisMat, 0, pose.x, 0.90f * hScale + pose.y, pose.z)
    Matrix.rotateM(pelvisMat, 0, if (pose.facing >= 0f) 90f else -90f, 0f, 1f, 0f)
    Matrix.rotateM(pelvisMat, 0, pose.torsoYaw * 0.35f, 0f, 1f, 0f)
    if (pose.y < -0.45f) {
      Matrix.rotateM(pelvisMat, 0, pose.torsoPitch * 0.85f, 1f, 0f, 0f)
    }
    drawLeg(vpMatrix, pelvisMat, -0.11f * wScale, pose.lHipPitch, pose.lKneeBend, hScale, wScale, shorts, skin, flash)
    drawLeg(vpMatrix, pelvisMat, 0.11f * wScale, pose.rHipPitch, pose.rKneeBend, hScale, wScale, shorts, skin, flash)
  }

  private fun drawArm(
    vp: FloatArray,
    chest: FloatArray,
    offsetX: Float,
    offsetY: Float,
    shPitch: Float,
    shRoll: Float,
    elbBend: Float,
    hScale: Float,
    mScale: Float,
    skin: FloatArray,
    glove: FloatArray,
    flash: FloatArray,
  ) {
    Matrix.setIdentityM(jointMat, 0)
    Matrix.translateM(jointMat, 0, chest, 0, offsetX, offsetY, 0f)
    Matrix.rotateM(jointMat, 0, shPitch, 1f, 0f, 0f)
    Matrix.rotateM(jointMat, 0, shRoll, 0f, 0f, 1f)
    drawPart(vp, jointMat, sphereMesh, 0f, 0f, 0f, 0.13f * mScale, 0.13f * mScale, 0.13f * mScale, skin, flash)
    drawPart(vp, jointMat, cylMesh, 0f, -0.14f * hScale, 0f, 0.105f * mScale, 0.27f * hScale, 0.105f * mScale, skin, flash)

    Matrix.setIdentityM(lowerMat, 0)
    Matrix.translateM(lowerMat, 0, jointMat, 0, 0f, -0.28f * hScale, 0f)
    Matrix.rotateM(lowerMat, 0, elbBend, 1f, 0f, 0f)
    drawPart(vp, lowerMat, cylMesh, 0f, -0.13f * hScale, 0f, 0.095f * mScale, 0.25f * hScale, 0.095f * mScale, skin, flash)
    // MMA Glove
    drawPart(vp, lowerMat, sphereMesh, 0f, -0.27f * hScale, 0f, 0.135f, 0.14f, 0.155f, glove, flash)
  }

  private fun drawLeg(
    vp: FloatArray,
    pelvis: FloatArray,
    offsetX: Float,
    hipPitch: Float,
    kneeBend: Float,
    hScale: Float,
    wScale: Float,
    shorts: FloatArray,
    skin: FloatArray,
    flash: FloatArray,
  ) {
    Matrix.setIdentityM(jointMat, 0)
    Matrix.translateM(jointMat, 0, pelvis, 0, offsetX, -0.04f, 0f)
    Matrix.rotateM(jointMat, 0, hipPitch, 1f, 0f, 0f)
    // Shorts leg sleeve + thigh
    drawPart(vp, jointMat, cylMesh, 0f, -0.14f * hScale, 0f, 0.17f * wScale, 0.28f * hScale, 0.17f * wScale, shorts, flash)
    drawPart(vp, jointMat, cylMesh, 0f, -0.32f * hScale, 0f, 0.145f * wScale, 0.18f * hScale, 0.145f * wScale, skin, flash)

    Matrix.setIdentityM(lowerMat, 0)
    Matrix.translateM(lowerMat, 0, jointMat, 0, 0f, -0.43f * hScale, 0f)
    Matrix.rotateM(lowerMat, 0, kneeBend, 1f, 0f, 0f)
    drawPart(vp, lowerMat, cylMesh, 0f, -0.20f * hScale, 0f, 0.11f * wScale, 0.40f * hScale, 0.11f * wScale, skin, flash)
    // Foot
    drawPart(vp, lowerMat, boxMesh, 0f, -0.41f * hScale, 0.05f, 0.10f, 0.07f, 0.20f, skin, flash)
  }

  private fun drawPart(
    vp: FloatArray,
    parent: FloatArray,
    mesh: GlMesh,
    tx: Float,
    ty: Float,
    tz: Float,
    sx: Float,
    sy: Float,
    sz: Float,
    color: FloatArray,
    emissive: FloatArray,
  ) {
    Matrix.setIdentityM(partMat, 0)
    Matrix.translateM(partMat, 0, parent, 0, tx, ty, tz)
    Matrix.scaleM(partMat, 0, sx, sy, sz)
    Matrix.multiplyMM(mvp, 0, vp, 0, partMat, 0)

    android.opengl.GLES20.glUniformMatrix4fv(shader.uMvpHandle, 1, false, mvp, 0)
    android.opengl.GLES20.glUniformMatrix4fv(shader.uModelHandle, 1, false, partMat, 0)
    android.opengl.GLES20.glUniform4f(shader.uBaseColorHandle, color[0], color[1], color[2], 1f)
    android.opengl.GLES20.glUniform3f(shader.uEmissiveHandle, emissive[0], emissive[1], emissive[2])
    mesh.draw(shader.aPosHandle, shader.aNormalHandle)
  }
}
