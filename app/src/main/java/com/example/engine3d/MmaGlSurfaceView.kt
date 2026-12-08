package com.example.engine3d

import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLSurfaceView
import android.view.TextureView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

@Composable
fun MmaGlSurfaceView(
  snapshotProvider: () -> RenderSceneSnapshot,
  modifier: Modifier = Modifier,
) {
  val latestProvider by rememberUpdatedState(snapshotProvider)
  val lifecycleOwner = LocalLifecycleOwner.current

  val renderer = remember { MmaGlRenderer { latestProvider() } }
  val controller = remember { GlTextureController(renderer) }

  DisposableEffect(lifecycleOwner, controller) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_RESUME -> controller.setPaused(false)
        Lifecycle.Event.ON_PAUSE -> controller.setPaused(true)
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
      controller.release()
    }
  }

  AndroidView(
    factory = { ctx ->
      TextureView(ctx).apply {
        isOpaque = true
        surfaceTextureListener = controller
      }
    },
    modifier = modifier,
  )
}

private class GlTextureController(
  private val renderer: GLSurfaceView.Renderer,
) : TextureView.SurfaceTextureListener {

  private var thread: GlRenderThread? = null
  @Volatile private var paused = false

  fun setPaused(isPaused: Boolean) {
    paused = isPaused
    thread?.setPaused(isPaused)
  }

  fun release() {
    thread?.requestExit()
    thread = null
  }

  override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
    thread?.requestExit()
    thread = GlRenderThread(surface, width, height, renderer, paused).also { it.start() }
  }

  override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
    thread?.updateSize(width, height)
  }

  override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
    thread?.requestExit()
    thread = null
    return true
  }

  override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
}

private class GlRenderThread(
  private val surfaceTexture: SurfaceTexture,
  initialWidth: Int,
  initialHeight: Int,
  private val renderer: GLSurfaceView.Renderer,
  @Volatile private var paused: Boolean,
) : Thread("MmaGlRenderThread") {

  @Volatile private var running = true
  @Volatile private var width = initialWidth.coerceAtLeast(1)
  @Volatile private var height = initialHeight.coerceAtLeast(1)
  @Volatile private var sizeChanged = true

  fun setPaused(isPaused: Boolean) {
    paused = isPaused
  }

  fun updateSize(w: Int, h: Int) {
    width = w.coerceAtLeast(1)
    height = h.coerceAtLeast(1)
    sizeChanged = true
  }

  fun requestExit() {
    running = false
    interrupt()
  }

  override fun run() {
    var display: EGLDisplay = EGL14.EGL_NO_DISPLAY
    var context: EGLContext = EGL14.EGL_NO_CONTEXT
    var surface: EGLSurface = EGL14.EGL_NO_SURFACE

    try {
      display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
      if (display == EGL14.EGL_NO_DISPLAY) return
      val version = IntArray(2)
      if (!EGL14.eglInitialize(display, version, 0, version, 1)) return

      val attribList = intArrayOf(
        EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT,
        EGL14.EGL_RED_SIZE, 8,
        EGL14.EGL_GREEN_SIZE, 8,
        EGL14.EGL_BLUE_SIZE, 8,
        EGL14.EGL_ALPHA_SIZE, 8,
        EGL14.EGL_DEPTH_SIZE, 16,
        EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
        EGL14.EGL_NONE,
      )
      val configs = arrayOfNulls<EGLConfig>(1)
      val numConfigs = IntArray(1)
      if (!EGL14.eglChooseConfig(display, attribList, 0, configs, 0, 1, numConfigs, 0) || numConfigs[0] <= 0) {
        return
      }
      val config = configs[0] ?: return

      val ctxAttribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
      context = EGL14.eglCreateContext(display, config, EGL14.EGL_NO_CONTEXT, ctxAttribs, 0)
      if (context == EGL14.EGL_NO_CONTEXT) return

      val surfAttribs = intArrayOf(EGL14.EGL_NONE)
      surface = EGL14.eglCreateWindowSurface(display, config, surfaceTexture, surfAttribs, 0)
      if (surface == EGL14.EGL_NO_SURFACE) return

      if (!EGL14.eglMakeCurrent(display, surface, surface, context)) return

      renderer.onSurfaceCreated(null, null)

      while (running) {
        if (paused) {
          try {
            sleep(50L)
          } catch (_: InterruptedException) {
            if (!running) break
          }
          continue
        }

        val frameStartNs = System.nanoTime()
        if (sizeChanged) {
          sizeChanged = false
          renderer.onSurfaceChanged(null, width, height)
        }
        renderer.onDrawFrame(null)
        EGL14.eglSwapBuffers(display, surface)

        val elapsedMs = (System.nanoTime() - frameStartNs) / 1_000_000L
        val sleepMs = (16L - elapsedMs).coerceAtLeast(2L)
        try {
          sleep(sleepMs)
        } catch (_: InterruptedException) {
          if (!running) break
        }
      }
    } catch (_: Throwable) {
      // Graceful exit on context teardown
    } finally {
      if (display != EGL14.EGL_NO_DISPLAY) {
        EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
        if (surface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, surface)
        if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context)
        EGL14.eglTerminate(display)
      }
    }
  }
}
