package com.example.engine3d

import android.opengl.GLES20
import android.opengl.Matrix
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class GlMesh(
  vertices: FloatArray,
  normals: FloatArray,
  indices: ShortArray,
) {
  private val vertexBuffer: FloatBuffer =
    ByteBuffer.allocateDirect(vertices.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
      put(vertices)
      position(0)
    }

  private val normalBuffer: FloatBuffer =
    ByteBuffer.allocateDirect(normals.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
      put(normals)
      position(0)
    }

  private val indexBuffer: ShortBuffer =
    ByteBuffer.allocateDirect(indices.size * 2).order(ByteOrder.nativeOrder()).asShortBuffer().apply {
      put(indices)
      position(0)
    }

  val indexCount: Int = indices.size

  fun draw(posHandle: Int, normHandle: Int) {
    GLES20.glEnableVertexAttribArray(posHandle)
    GLES20.glVertexAttribPointer(posHandle, 3, GLES20.GL_FLOAT, false, 0, vertexBuffer)

    GLES20.glEnableVertexAttribArray(normHandle)
    GLES20.glVertexAttribPointer(normHandle, 3, GLES20.GL_FLOAT, false, 0, normalBuffer)

    GLES20.glDrawElements(GLES20.GL_TRIANGLES, indexCount, GLES20.GL_UNSIGNED_SHORT, indexBuffer)

    GLES20.glDisableVertexAttribArray(posHandle)
    GLES20.glDisableVertexAttribArray(normHandle)
  }
}

object MeshFactory {

  fun createUnitBox(): GlMesh {
    val h = 0.5f
    val v = floatArrayOf(
      // Front
      -h, -h, h, h, -h, h, h, h, h, -h, h, h,
      // Back
      h, -h, -h, -h, -h, -h, -h, h, -h, h, h, -h,
      // Left
      -h, -h, -h, -h, -h, h, -h, h, h, -h, h, -h,
      // Right
      h, -h, h, h, -h, -h, h, h, -h, h, h, h,
      // Top
      -h, h, h, h, h, h, h, h, -h, -h, h, -h,
      // Bottom
      -h, -h, -h, h, -h, -h, h, -h, h, -h, -h, h,
    )
    val n = floatArrayOf(
      0f, 0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f,
      0f, 0f, -1f, 0f, 0f, -1f, 0f, 0f, -1f, 0f, 0f, -1f,
      -1f, 0f, 0f, -1f, 0f, 0f, -1f, 0f, 0f, -1f, 0f, 0f,
      1f, 0f, 0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f, 0f, 0f,
      0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f, 0f, 0f, 1f, 0f,
      0f, -1f, 0f, 0f, -1f, 0f, 0f, -1f, 0f, 0f, -1f, 0f,
    )
    val idx = ShortArray(36)
    for (face in 0 until 6) {
      val base = (face * 4).toShort()
      val i = face * 6
      idx[i] = base
      idx[i + 1] = (base + 1).toShort()
      idx[i + 2] = (base + 2).toShort()
      idx[i + 3] = base
      idx[i + 4] = (base + 2).toShort()
      idx[i + 5] = (base + 3).toShort()
    }
    return GlMesh(v, n, idx)
  }

  fun createSphere(stacks: Int = 10, slices: Int = 14): GlMesh {
    val verts = ArrayList<Float>()
    val norms = ArrayList<Float>()
    val indices = ArrayList<Short>()

    for (i in 0..stacks) {
      val phi = PI * i / stacks
      val y = cos(phi).toFloat() * 0.5f
      val r = sin(phi).toFloat() * 0.5f
      for (j in 0..slices) {
        val theta = 2.0 * PI * j / slices
        val x = (r * cos(theta)).toFloat()
        val z = (r * sin(theta)).toFloat()
        verts.add(x); verts.add(y); verts.add(z)
        val nx = (sin(phi) * cos(theta)).toFloat()
        val ny = cos(phi).toFloat()
        val nz = (sin(phi) * sin(theta)).toFloat()
        norms.add(nx); norms.add(ny); norms.add(nz)
      }
    }
    val ring = slices + 1
    for (i in 0 until stacks) {
      for (j in 0 until slices) {
        val a = (i * ring + j).toShort()
        val b = ((i + 1) * ring + j).toShort()
        val c = ((i + 1) * ring + j + 1).toShort()
        val d = (i * ring + j + 1).toShort()
        indices.add(a); indices.add(b); indices.add(d)
        indices.add(b); indices.add(c); indices.add(d)
      }
    }
    return GlMesh(verts.toFloatArray(), norms.toFloatArray(), indices.toShortArray())
  }

  fun createCylinder(segments: Int = 12): GlMesh {
    val verts = ArrayList<Float>()
    val norms = ArrayList<Float>()
    val indices = ArrayList<Short>()

    for (yRing in listOf(-0.5f, 0.5f)) {
      for (j in 0..segments) {
        val a = 2.0 * PI * j / segments
        val nx = cos(a).toFloat()
        val nz = sin(a).toFloat()
        verts.add(nx * 0.5f); verts.add(yRing); verts.add(nz * 0.5f)
        norms.add(nx); norms.add(0f); norms.add(nz)
      }
    }
    val stride = segments + 1
    for (j in 0 until segments) {
      val b0 = j.toShort()
      val t0 = (stride + j).toShort()
      val b1 = (j + 1).toShort()
      val t1 = (stride + j + 1).toShort()
      indices.add(b0); indices.add(t0); indices.add(b1)
      indices.add(b1); indices.add(t0); indices.add(t1)
    }
    // Top & bottom caps
    val bottomCenterIdx = (verts.size / 3).toShort()
    verts.add(0f); verts.add(-0.5f); verts.add(0f)
    norms.add(0f); norms.add(-1f); norms.add(0f)
    for (j in 0 until segments) {
      indices.add(bottomCenterIdx); indices.add(j.toShort()); indices.add((j + 1).toShort())
    }
    val topCenterIdx = (verts.size / 3).toShort()
    verts.add(0f); verts.add(0.5f); verts.add(0f)
    norms.add(0f); norms.add(1f); norms.add(0f)
    for (j in 0 until segments) {
      indices.add(topCenterIdx); indices.add((stride + j + 1).toShort()); indices.add((stride + j).toShort())
    }
    return GlMesh(verts.toFloatArray(), norms.toFloatArray(), indices.toShortArray())
  }

  fun createOctagonDisc(): GlMesh {
    val verts = ArrayList<Float>()
    val norms = ArrayList<Float>()
    val indices = ArrayList<Short>()
    verts.add(0f); verts.add(0f); verts.add(0f)
    norms.add(0f); norms.add(1f); norms.add(0f)
    for (i in 0..8) {
      val a = (2.0 * PI * i / 8.0) + (PI / 8.0)
      verts.add(cos(a).toFloat()); verts.add(0f); verts.add(sin(a).toFloat())
      norms.add(0f); norms.add(1f); norms.add(0f)
    }
    for (i in 1..8) {
      indices.add(0)
      indices.add((i + 1).toShort())
      indices.add(i.toShort())
    }
    return GlMesh(verts.toFloatArray(), norms.toFloatArray(), indices.toShortArray())
  }
}

class ShaderProgram {
  val programId: Int
  val uMvpHandle: Int
  val uModelHandle: Int
  val uBaseColorHandle: Int
  val uEmissiveHandle: Int
  val uKeyDirHandle: Int
  val uKeyColorHandle: Int
  val uRimColorHandle: Int
  val uAmbientHandle: Int
  val uCameraPosHandle: Int
  val aPosHandle: Int
  val aNormalHandle: Int

  init {
    val vs = compileShader(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER)
    val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER)
    programId = GLES20.glCreateProgram().also {
      GLES20.glAttachShader(it, vs)
      GLES20.glAttachShader(it, fs)
      GLES20.glLinkProgram(it)
    }
    uMvpHandle = GLES20.glGetUniformLocation(programId, "uMvpMatrix")
    uModelHandle = GLES20.glGetUniformLocation(programId, "uModelMatrix")
    uBaseColorHandle = GLES20.glGetUniformLocation(programId, "uBaseColor")
    uEmissiveHandle = GLES20.glGetUniformLocation(programId, "uEmissiveColor")
    uKeyDirHandle = GLES20.glGetUniformLocation(programId, "uKeyLightDir")
    uKeyColorHandle = GLES20.glGetUniformLocation(programId, "uKeyLightColor")
    uRimColorHandle = GLES20.glGetUniformLocation(programId, "uRimLightColor")
    uAmbientHandle = GLES20.glGetUniformLocation(programId, "uAmbientColor")
    uCameraPosHandle = GLES20.glGetUniformLocation(programId, "uCameraPos")
    aPosHandle = GLES20.glGetAttribLocation(programId, "aPosition")
    aNormalHandle = GLES20.glGetAttribLocation(programId, "aNormal")
  }

  private fun compileShader(type: Int, code: String): Int {
    val id = GLES20.glCreateShader(type)
    GLES20.glShaderSource(id, code)
    GLES20.glCompileShader(id)
    return id
  }

  companion object {
    private const val VERTEX_SHADER = """
      uniform mat4 uMvpMatrix;
      uniform mat4 uModelMatrix;
      attribute vec4 aPosition;
      attribute vec3 aNormal;
      varying vec3 vWorldPos;
      varying vec3 vWorldNormal;
      void main() {
        vec4 worldPos = uModelMatrix * aPosition;
        vWorldPos = worldPos.xyz;
        vWorldNormal = normalize(mat3(uModelMatrix) * aNormal);
        gl_Position = uMvpMatrix * aPosition;
      }
    """

    private const val FRAGMENT_SHADER = """
      precision mediump float;
      uniform vec4 uBaseColor;
      uniform vec3 uEmissiveColor;
      uniform vec3 uKeyLightDir;
      uniform vec3 uKeyLightColor;
      uniform vec3 uRimLightColor;
      uniform vec3 uAmbientColor;
      uniform vec3 uCameraPos;
      varying vec3 vWorldPos;
      varying vec3 vWorldNormal;
      void main() {
        vec3 N = normalize(vWorldNormal);
        vec3 L = normalize(uKeyLightDir);
        vec3 V = normalize(uCameraPos - vWorldPos);
        float diff = max(dot(N, L), 0.0);
        vec3 H = normalize(L + V);
        float spec = pow(max(dot(N, H), 0.0), 24.0) * 0.35;
        float rim = pow(1.0 - max(dot(N, V), 0.0), 2.5) * 0.45;
        vec3 color = uBaseColor.rgb * (uAmbientColor + uKeyLightColor * diff)
                   + uKeyLightColor * spec
                   + uRimLightColor * rim
                   + uEmissiveColor;
        gl_FragColor = vec4(clamp(color, 0.0, 1.0), uBaseColor.a);
      }
    """
  }
}

fun argbToRgbFloat(argb: Long): FloatArray {
  val r = ((argb shr 16) and 0xFF) / 255f
  val g = ((argb shr 8) and 0xFF) / 255f
  val b = (argb and 0xFF) / 255f
  return floatArrayOf(r, g, b)
}

fun buildModelMatrix(
  out: FloatArray,
  tx: Float,
  ty: Float,
  tz: Float,
  rx: Float = 0f,
  ry: Float = 0f,
  rz: Float = 0f,
  sx: Float = 1f,
  sy: Float = 1f,
  sz: Float = 1f,
) {
  Matrix.setIdentityM(out, 0)
  Matrix.translateM(out, 0, tx, ty, tz)
  if (ry != 0f) Matrix.rotateM(out, 0, ry, 0f, 1f, 0f)
  if (rx != 0f) Matrix.rotateM(out, 0, rx, 1f, 0f, 0f)
  if (rz != 0f) Matrix.rotateM(out, 0, rz, 0f, 0f, 1f)
  Matrix.scaleM(out, 0, sx, sy, sz)
}
