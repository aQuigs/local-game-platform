package com.sqftware.gamenight.ui.table

import android.graphics.Bitmap
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLExt
import android.opengl.GLES30
import android.opengl.GLUtils
import android.view.Surface
import androidx.compose.ui.unit.IntSize
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** A [surface] of the app's, for a board that looks as its [print]. */
internal class SurfaceScreen(private val print: Bitmap, surface: Surface) : SolidScreen {
    private val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY).also { EGL14.eglInitialize(it, IntArray(1), 0, IntArray(1), 0) }
    private val config = checkNotNull(config(samples = 4) ?: config(samples = 0)) { "No picture of depth" }
    private val context = EGL14.eglCreateContext(display, config, EGL14.EGL_NO_CONTEXT, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE), 0)
    private val window = EGL14.eglCreateWindowSurface(display, config, surface, intArrayOf(EGL14.EGL_NONE), 0)

    init {
        check(EGL14.eglMakeCurrent(display, window, window, context)) { "Nothing to draw on: ${EGL14.eglGetError()}" }
    }

    override val large get() = listOf(EGL14.EGL_WIDTH, EGL14.EGL_HEIGHT).map { side -> IntArray(1).also { EGL14.eglQuerySurface(display, window, side, it, 0) }.single() }.let { (wide, high) -> IntSize(wide, high) }

    override val frame = 0

    private fun config(samples: Int): EGLConfig? {
        val wanted = intArrayOf(
            EGL14.EGL_RENDERABLE_TYPE, EGLExt.EGL_OPENGL_ES3_BIT_KHR, EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_DEPTH_SIZE, 24, EGL14.EGL_SAMPLES, samples, EGL14.EGL_NONE,
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        val count = IntArray(1)
        EGL14.eglChooseConfig(display, wanted, 0, configs, 0, 1, count, 0)

        // It puts something there even if there is none
        return configs.single().takeIf { count.single() > 0 }
    }

    override fun hand(target: Int, bytes: ByteArray, from: Int, count: Int) =
        GLES30.glBufferData(target, count, ByteBuffer.allocateDirect(count).order(ByteOrder.nativeOrder()).put(bytes, from, count).position(0), GLES30.GL_STATIC_DRAW)

    override fun handPrint() = GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, print, 0)

    override fun show() {
        EGL14.eglSwapBuffers(display, window)
    }

    override fun close() {
        EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
        EGL14.eglDestroySurface(display, window)
        EGL14.eglDestroyContext(display, context)
        EGL14.eglReleaseThread()
    }
}
