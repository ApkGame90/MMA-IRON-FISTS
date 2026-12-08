package com.example.engine3d

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.data.RosterCatalog
import com.example.model.ArenaId
import com.example.model.FighterProfile
import com.example.model.GraphicsQuality
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class GlSceneMode {
  MENU_BACKGROUND,
  FIGHTER_PREVIEW,
  FIGHT_ARENA,
}

data class HitSpark3D(
  val x: Float,
  val y: Float,
  val z: Float,
  val color: FloatArray,
  val age: Float,
  val maxAge: Float = 0.32f,
)

data class RenderSceneSnapshot(
  val mode: GlSceneMode = GlSceneMode.MENU_BACKGROUND,
  val arenaId: ArenaId = ArenaId.IRON_DOME,
  val quality: GraphicsQuality = GraphicsQuality.MEDIUM,
  val fighter1: FighterProfile = RosterCatalog.thirtyFighters[0],
  val fighter2: FighterProfile = RosterCatalog.thirtyFighters[1],
  val pose1: FighterPose3D = FighterPose3D(x = -1.2f, facing = 1f),
  val pose2: FighterPose3D = FighterPose3D(x = 1.2f, facing = -1f),
  val p1Champion: Boolean = false,
  val p2Champion: Boolean = false,
  val cameraShake: Float = 0f,
  val slowMoBanner: Boolean = false,
  val previewTurntableDeg: Float = 0f,
  val sparks: List<HitSpark3D> = emptyList(),
  val refereeX: Float = 0f,
  val refereeZ: Float = -1.55f,
  val refereeWave: Boolean = false,
)

class MmaGlRenderer(
  private val snapshotProvider: () -> RenderSceneSnapshot,
) : GLSurfaceView.Renderer {

  private lateinit var shader: ShaderProgram
  private lateinit var boxMesh: GlMesh
  private lateinit var sphereMesh: GlMesh
  private lateinit var cylMesh: GlMesh
  private lateinit var octMesh: GlMesh
  private lateinit var rigDrawer: FighterRigDrawer

  private val projMatrix = FloatArray(16)
  private val viewMatrix = FloatArray(16)
  private val vpMatrix = FloatArray(16)
  private val modelMatrix = FloatArray(16)
  private val mvpMatrix = FloatArray(16)

  private var startTimeMs = System.currentTimeMillis()

  override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
    GLES20.glEnable(GLES20.GL_DEPTH_TEST)
    GLES20.glEnable(GLES20.GL_CULL_FACE)
    GLES20.glEnable(GLES20.GL_BLEND)
    GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

    shader = ShaderProgram()
    boxMesh = MeshFactory.createUnitBox()
    sphereMesh = MeshFactory.createSphere()
    cylMesh = MeshFactory.createCylinder()
    octMesh = MeshFactory.createOctagonDisc()
    rigDrawer = FighterRigDrawer(boxMesh, sphereMesh, cylMesh, shader)
  }

  override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
    GLES20.glViewport(0, 0, width, height)
    val aspect = width.toFloat() / height.coerceAtLeast(1).toFloat()
    Matrix.perspectiveM(projMatrix, 0, 44f, aspect, 0.3f, 60f)
  }

  override fun onDrawFrame(gl: GL10?) {
    val snap = snapshotProvider()
    val arena = RosterCatalog.getArena(snap.arenaId)
    val timeSec = (System.currentTimeMillis() - startTimeMs) / 1000f

    GLES20.glClearColor(arena.bgTopRgb[0], arena.bgTopRgb[1], arena.bgTopRgb[2], 1f)
    GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
    GLES20.glUseProgram(shader.programId)

    val camPos = floatArrayOf(0f, 2.2f, 6.2f)
    when (snap.mode) {
      GlSceneMode.MENU_BACKGROUND -> {
        val orbit = sin(timeSec * 0.35f) * 1.6f
        camPos[0] = orbit
        camPos[1] = 2.0f + cos(timeSec * 0.25f) * 0.2f
        camPos[2] = 5.4f
        Matrix.setLookAtM(viewMatrix, 0, camPos[0], camPos[1], camPos[2], 0f, 1.0f, 0f, 0f, 1f, 0f)
      }
      GlSceneMode.FIGHTER_PREVIEW -> {
        camPos[0] = 0f
        camPos[1] = 1.35f
        camPos[2] = 3.55f
        Matrix.setLookAtM(viewMatrix, 0, camPos[0], camPos[1], camPos[2], 0f, 1.05f, 0f, 0f, 1f, 0f)
      }
      GlSceneMode.FIGHT_ARENA -> {
        val midX = (snap.pose1.x + snap.pose2.x) * 0.5f
        val dist = kotlin.math.abs(snap.pose1.x - snap.pose2.x)
        val zoomZ = (4.6f + dist * 0.72f).coerceIn(4.6f, 7.8f)
        val shakeX = if (snap.cameraShake > 0.01f) sin(timeSec * 55f) * snap.cameraShake * 0.22f else 0f
        val shakeY = if (snap.cameraShake > 0.01f) cos(timeSec * 63f) * snap.cameraShake * 0.16f else 0f
        camPos[0] = midX + shakeX
        camPos[1] = 1.95f + shakeY
        camPos[2] = zoomZ
        Matrix.setLookAtM(viewMatrix, 0, camPos[0], camPos[1], camPos[2], midX, 1.0f, 0f, 0f, 1f, 0f)
      }
    }

    Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

    // Lighting uniforms
    GLES20.glUniform3f(shader.uKeyDirHandle, 0.3f, 1.0f, 0.6f)
    GLES20.glUniform3fv(shader.uKeyColorHandle, 1, arena.keyLightRgb, 0)
    GLES20.glUniform3fv(shader.uRimColorHandle, 1, arena.rimLightRgb, 0)
    GLES20.glUniform3f(shader.uAmbientHandle, 0.34f, 0.34f, 0.38f)
    GLES20.glUniform3fv(shader.uCameraPosHandle, 1, camPos, 0)

    if (snap.mode == GlSceneMode.FIGHTER_PREVIEW) {
      drawPreviewPedestal(arena)
      val turntableAngle = if (snap.previewTurntableDeg != 0f) snap.previewTurntableDeg else (timeSec * 28f)
      val previewPose = FighterPoseAnimator.computePose(
        x = 0f,
        z = 0f,
        facing = 1f,
        action = FighterActionType.IDLE,
        progress = 0f,
        style = snap.fighter1.style,
        timeSec = timeSec,
      ).copy(torsoYaw = turntableAngle - 90f)
      rigDrawer.drawFighter(vpMatrix, snap.fighter1, previewPose, snap.p1Champion)
      return
    }

    drawOctagonArena(arena, snap.quality, timeSec)

    if (snap.mode == GlSceneMode.MENU_BACKGROUND) {
      val demoP1 = FighterPoseAnimator.computePose(
        x = -1.05f, z = 0f, facing = 1f,
        action = if ((timeSec.toInt() % 4) == 1) FighterActionType.JAB else FighterActionType.IDLE,
        progress = (timeSec % 1f),
        style = snap.fighter1.style,
        timeSec = timeSec,
      )
      val demoP2 = FighterPoseAnimator.computePose(
        x = 1.05f, z = 0f, facing = -1f,
        action = if ((timeSec.toInt() % 4) == 3) FighterActionType.HIGH_KICK else FighterActionType.IDLE,
        progress = (timeSec % 1f),
        style = snap.fighter2.style,
        timeSec = timeSec + 0.7f,
      )
      drawShadowDisc(-1.05f, 0f, snap.quality)
      drawShadowDisc(1.05f, 0f, snap.quality)
      rigDrawer.drawFighter(vpMatrix, snap.fighter1, demoP1, true)
      rigDrawer.drawFighter(vpMatrix, snap.fighter2, demoP2, false)
    } else {
      // Fight Arena
      drawShadowDisc(snap.pose1.x, snap.pose1.z, snap.quality)
      drawShadowDisc(snap.pose2.x, snap.pose2.z, snap.quality)
      drawReferee(snap.refereeX, snap.refereeZ, snap.refereeWave, timeSec)
      rigDrawer.drawFighter(vpMatrix, snap.fighter1, snap.pose1, snap.p1Champion)
      rigDrawer.drawFighter(vpMatrix, snap.fighter2, snap.pose2, snap.p2Champion)
      drawHitSparks(snap.sparks)
    }
  }

  private fun drawPreviewPedestal(arena: com.example.model.ArenaThemeConfig) {
    drawMesh(octMesh, 0f, -0.05f, 0f, 0f, 0f, 0f, 1.35f, 1f, 1.35f, arena.matRgb)
    drawMesh(octMesh, 0f, -0.04f, 0f, 0f, 0f, 0f, 1.1f, 1f, 1.1f, arena.matRingRgb, floatArrayOf(arena.matRingRgb[0] * 0.25f, arena.matRingRgb[1] * 0.25f, arena.matRingRgb[2] * 0.25f))
  }

  private fun drawOctagonArena(
    arena: com.example.model.ArenaThemeConfig,
    quality: GraphicsQuality,
    timeSec: Float,
  ) {
    val radius = 4.9f
    // Main octagon mat & elevated platform
    drawMesh(octMesh, 0f, 0f, 0f, 0f, 0f, 0f, radius, 1f, radius, arena.matRgb)
    drawMesh(octMesh, 0f, 0.005f, 0f, 0f, 0f, 0f, 2.2f, 1f, 2.2f, arena.matRingRgb)
    drawMesh(octMesh, 0f, 0.010f, 0f, 0f, 0f, 0f, 1.95f, 1f, 1.95f, arena.matRgb)
    drawMesh(octMesh, 0f, -0.35f, 0f, 0f, 0f, 0f, radius + 0.35f, 0.7f, radius + 0.35f, floatArrayOf(0.08f, 0.09f, 0.12f))

    // 8 Cage Posts + Back/Side Fence Rails (skip front-most panel so camera has unobstructed view!)
    val postCol = arena.postRgb
    val railCol = floatArrayOf(0.28f, 0.31f, 0.36f)
    for (i in 0 until 8) {
      val a = (2.0 * PI * i / 8.0 + PI / 8.0).toFloat()
      val px = cos(a) * radius
      val pz = sin(a) * radius
      // Keep front center posts low/transparent visually by placing cage posts around back & sides
      if (pz < 2.2f) {
        drawMesh(cylMesh, px, 0.85f, pz, 0f, 0f, 0f, 0.18f, 1.75f, 0.18f, postCol)
      }
      val nextA = (2.0 * PI * ((i + 1) % 8) / 8.0 + PI / 8.0).toFloat()
      val nx = cos(nextA) * radius
      val nz = sin(nextA) * radius
      if (pz < 1.2f && nz < 1.2f) {
        val mx = (px + nx) * 0.5f
        val mz = (pz + nz) * 0.5f
        val segLen = kotlin.math.hypot((nx - px).toDouble(), (nz - pz).toDouble()).toFloat()
        val yaw = (-kotlin.math.atan2((nz - pz).toDouble(), (nx - px).toDouble()) * 180.0 / PI).toFloat()
        drawMesh(boxMesh, mx, 1.62f, mz, 0f, yaw, 0f, segLen, 0.08f, 0.08f, railCol)
        drawMesh(boxMesh, mx, 0.85f, mz, 0f, yaw, 0f, segLen, 0.05f, 0.05f, railCol)
        drawMesh(boxMesh, mx, 0.25f, mz, 0f, yaw, 0f, segLen, 0.05f, 0.05f, railCol)
      }
    }

    // Overhead lighting rig + pulsing spotlights
    val pulse = 0.6f + 0.4f * sin(timeSec * 2.2f)
    val glow = floatArrayOf(arena.rimLightRgb[0] * pulse, arena.rimLightRgb[1] * pulse, arena.rimLightRgb[2] * pulse)
    drawMesh(boxMesh, 0f, 4.1f, -1.2f, 0f, 0f, 0f, 6.2f, 0.15f, 0.22f, floatArrayOf(0.16f, 0.18f, 0.22f))
    drawMesh(sphereMesh, -2.1f, 3.95f, -1.2f, 0f, 0f, 0f, 0.35f, 0.22f, 0.35f, arena.keyLightRgb, glow)
    drawMesh(sphereMesh, 0f, 3.95f, -1.2f, 0f, 0f, 0f, 0.42f, 0.24f, 0.42f, arena.keyLightRgb, glow)
    drawMesh(sphereMesh, 2.1f, 3.95f, -1.2f, 0f, 0f, 0f, 0.35f, 0.22f, 0.35f, arena.keyLightRgb, glow)

    // Stadium Crowd Tiers (scaled by quality)
    val crowdCount = when (quality) {
      GraphicsQuality.LOW -> 10
      GraphicsQuality.MEDIUM -> 18
      GraphicsQuality.HIGH -> 28
    }
    for (c in 0 until crowdCount) {
      val angle = -PI.toFloat() * 0.92f + (PI.toFloat() * 0.84f * c / (crowdCount - 1))
      val dist = 6.8f + (c % 2) * 0.85f
      val cx = cos(angle) * dist
      val cz = sin(angle) * dist
      val bob = sin(timeSec * 3.5f + c) * 0.06f
      val cy = 0.55f + (c % 2) * 0.45f + bob
      drawMesh(cylMesh, cx, cy, cz, 0f, 0f, 0f, 0.42f, 0.72f, 0.32f, arena.crowdTintRgb)
      drawMesh(sphereMesh, cx, cy + 0.48f, cz, 0f, 0f, 0f, 0.24f, 0.24f, 0.24f, arena.crowdTintRgb)
    }
  }

  private fun drawShadowDisc(x: Float, z: Float, quality: GraphicsQuality) {
    if (quality == GraphicsQuality.LOW) return
    drawMesh(octMesh, x, 0.015f, z, 0f, 0f, 0f, 0.48f, 1f, 0.38f, floatArrayOf(0.03f, 0.03f, 0.04f))
  }

  private fun drawReferee(x: Float, z: Float, waveOff: Boolean, timeSec: Float) {
    val shirt = floatArrayOf(0.14f, 0.16f, 0.20f)
    val skin = floatArrayOf(0.84f, 0.66f, 0.52f)
    val armAngle = if (waveOff) sin(timeSec * 12f) * 35f else 18f
    drawMesh(cylMesh, x, 0.55f, z, 0f, 0f, 0f, 0.30f, 0.95f, 0.24f, shirt)
    drawMesh(boxMesh, x, 1.18f, z, 0f, 0f, 0f, 0.38f, 0.42f, 0.22f, shirt)
    drawMesh(sphereMesh, x, 1.54f, z, 0f, 0f, 0f, 0.20f, 0.22f, 0.20f, skin)
    drawMesh(cylMesh, x - 0.24f, 1.18f, z, 0f, 0f, armAngle, 0.09f, 0.45f, 0.09f, shirt)
    drawMesh(cylMesh, x + 0.24f, 1.18f, z, 0f, 0f, -armAngle, 0.09f, 0.45f, 0.09f, shirt)
  }

  private fun drawHitSparks(sparks: List<HitSpark3D>) {
    for (s in sparks) {
      val t = (s.age / s.maxAge).coerceIn(0f, 1f)
      val scale = (0.14f + t * 0.35f) * (1f - t * 0.6f)
      drawMesh(sphereMesh, s.x, s.y, s.z, 0f, 0f, 0f, scale, scale, scale, s.color, s.color)
    }
  }

  private fun drawMesh(
    mesh: GlMesh,
    tx: Float,
    ty: Float,
    tz: Float,
    rx: Float,
    ry: Float,
    rz: Float,
    sx: Float,
    sy: Float,
    sz: Float,
    color: FloatArray,
    emissive: FloatArray = floatArrayOf(0f, 0f, 0f),
  ) {
    buildModelMatrix(modelMatrix, tx, ty, tz, rx, ry, rz, sx, sy, sz)
    Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
    GLES20.glUniformMatrix4fv(shader.uMvpHandle, 1, false, mvpMatrix, 0)
    GLES20.glUniformMatrix4fv(shader.uModelHandle, 1, false, modelMatrix, 0)
    GLES20.glUniform4f(shader.uBaseColorHandle, color[0], color[1], color[2], 1f)
    GLES20.glUniform3f(shader.uEmissiveHandle, emissive[0], emissive[1], emissive[2])
    mesh.draw(shader.aPosHandle, shader.aNormalHandle)
  }
}
