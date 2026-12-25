package com.sqftware.gamenight.ui.table

import android.graphics.Bitmap
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLExt
import android.opengl.GLES11Ext
import android.opengl.GLES30.*
import android.opengl.GLUtils
import android.view.Surface
import androidx.compose.ui.unit.IntSize
import com.sqftware.gamenight.table.ContraptionPlan
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

// Draws the parts of a solid thing on a table with OpenGL, all as in the page's solid.js, by the one shader they share: solid.glsl

private const val SHADOWS = 2048

/** Which units the print and the shadows are in, and how many bytes of the file a corner takes. */
private const val PRINT = 0
private const val SHADE = 1
private const val BYTES = 12

private val WHITE = floatArrayOf(1f, 1f, 1f)
private val CLEAR = FloatArray(4)

/** A color as light has it, not a screen. */
internal fun linear(color: Int) = FloatArray(3) { ((color shr (16 - 8 * it) and 255) / 255f).pow(2.2f) }

/** Where a part is that is told by a point of it, is leaned to the left there, tipped away and then turned [yaw] counterclockwise as seen from above, and is so [large]: column by column, to the right, up and near. */
internal fun Pose.placed(yaw: Float = 0f, large: Float = 1f): FloatArray {
    val (ct, st) = cos(tip) to -sin(tip)
    val (cl, sl) = cos(lean) to sin(lean)
    val (cy, sy) = cos(yaw) to sin(yaw)
    fun way(a: Float, b: Float, c: Float) = floatArrayOf((cy * a + sy * c) * large, b * large, (cy * c - sy * a) * large, 0f)

    return way(cl, ct * sl, st * sl) + way(-sl, ct * cl, st * cl) + way(0f, -st, ct) + floatArrayOf(at.x, at.z, -at.y, 1f)
}

/** A [part] with where it is [placed][place], what [tint] it has if its color is not its own, and what it is all drawn [over] in, as red, green, blue and how much of it, if nothing of its own is to be seen. */
internal class Thing(val part: String, val place: FloatArray, val tint: FloatArray = WHITE, val over: FloatArray = CLEAR)

/** What a [camera] sees of some [things]. Those [before] everything else are in front of that wherever they are, and in no shadow. */
internal class SolidSight(val camera: CourtCamera, val things: List<Thing>, val before: List<Thing>)

/** The [solid] whose corners and triangles are in a [file] and whose board looks as its [print], drawn on a [surface]. All of it is used by one thread alone. */
internal class SolidPicture(private val solid: ContraptionPlan.Solid, file: ByteArray, print: Bitmap, surface: Surface) : AutoCloseable {
    private val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY).also { EGL14.eglInitialize(it, IntArray(1), 0, IntArray(1), 0) }
    private val config = checkNotNull(config(samples = 4) ?: config(samples = 0)) { "No picture of depth" }
    private val context = EGL14.eglCreateContext(display, config, EGL14.EGL_NO_CONTEXT, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE), 0)
    private val window = EGL14.eglCreateWindowSurface(display, config, surface, intArrayOf(EGL14.EGL_NONE), 0)
    private val program: Int
    private val uniforms = mutableMapOf<String, Int>()
    private val shadows: Int
    private val cast: Int

    /** What the shadows that are there were cast by. */
    private var casts = emptyList<Thing>()

    init {
        check(EGL14.eglMakeCurrent(display, window, window, context)) { "Nothing to draw on: ${EGL14.eglGetError()}" }
        program = program(ContraptionPlan.shader)
        val bytes = ByteBuffer.allocateDirect(file.size).order(ByteOrder.nativeOrder()).put(file)
        val corners = solid.corners * BYTES

        glBindBuffer(GL_ARRAY_BUFFER, made(::glGenBuffers))
        glBufferData(GL_ARRAY_BUFFER, corners, bytes.position(0), GL_STATIC_DRAW)
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, made(::glGenBuffers))
        glBufferData(GL_ELEMENT_ARRAY_BUFFER, file.size - corners, bytes.position(corners), GL_STATIC_DRAW)
        for (at in 0..1) glEnableVertexAttribArray(at)
        glVertexAttribPointer(0, 4, GL_SHORT, false, BYTES, 0)
        glVertexAttribPointer(1, 3, GL_BYTE, true, BYTES, 8)

        glActiveTexture(GL_TEXTURE0 + PRINT)
        glBindTexture(GL_TEXTURE_2D, made(::glGenTextures))
        GLUtils.texImage2D(GL_TEXTURE_2D, 0, print, 0)
        glGenerateMipmap(GL_TEXTURE_2D)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR_MIPMAP_LINEAR)
        if ("GL_EXT_texture_filter_anisotropic" in glGetString(GL_EXTENSIONS).orEmpty()) glTexParameteri(GL_TEXTURE_2D, GLES11Ext.GL_TEXTURE_MAX_ANISOTROPY_EXT, 8)

        shadows = made(::glGenTextures)
        cast = made(::glGenFramebuffers)
        glActiveTexture(GL_TEXTURE0 + SHADE)
        glBindTexture(GL_TEXTURE_2D, shadows)
        glTexStorage2D(GL_TEXTURE_2D, 1, GL_DEPTH_COMPONENT24, SHADOWS, SHADOWS)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_COMPARE_MODE, GL_COMPARE_REF_TO_TEXTURE)
        for (way in listOf(GL_TEXTURE_MIN_FILTER, GL_TEXTURE_MAG_FILTER)) glTexParameteri(GL_TEXTURE_2D, way, GL_LINEAR)
        for (way in listOf(GL_TEXTURE_WRAP_S, GL_TEXTURE_WRAP_T)) glTexParameteri(GL_TEXTURE_2D, way, GL_CLAMP_TO_EDGE)
        glBindFramebuffer(GL_FRAMEBUFFER, cast)
        glFramebufferTexture2D(GL_FRAMEBUFFER, GL_DEPTH_ATTACHMENT, GL_TEXTURE_2D, shadows, 0)

        glUniform1f(at("fine"), solid.fine)
        glUniform4fv(at("dyes"), solid.dyes.size, solid.dyes.flatMap { (color, kind) -> linear(color).toList() + kind.toFloat() }.toFloatArray(), 0)
        glUniform1i(at("print"), PRINT)
        glUniform1i(at("shadows"), SHADE)
        glEnable(GL_DEPTH_TEST)
        glDepthFunc(GL_LEQUAL)
        glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA)
    }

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

    private fun program(shader: String): Int {
        val program = glCreateProgram()

        val halves = listOf(GL_VERTEX_SHADER to "#define CORNERS\n", GL_FRAGMENT_SHADER to "").map { (type, half) ->
            glCreateShader(type).also {
                glShaderSource(it, "#version 300 es\n$half$shader")
                glCompileShader(it)
                glAttachShader(program, it)
            }
        }
        glLinkProgram(program)
        check(IntArray(1).also { glGetProgramiv(program, GL_LINK_STATUS, it, 0) }.single() == GL_TRUE) { "solid.glsl: ${halves.map(::glGetShaderInfoLog)} ${glGetProgramInfoLog(program)}" }
        glUseProgram(program)

        return program
    }

    private fun made(make: (Int, IntArray, Int) -> Unit) = IntArray(1).also { make(1, it, 0) }.single()

    private fun at(uniform: String) = uniforms.getOrPut(uniform) { glGetUniformLocation(program, uniform) }

    private fun put(thing: Thing) {
        val part = solid.parts.getValue(thing.part)

        glUniformMatrix4fv(at("place"), 1, false, thing.place, 0)
        glUniform3fv(at("tint"), 1, thing.tint, 0)
        glUniform4fv(at("over"), 1, thing.over, 0)
        if (thing.part == FELT || thing.over[3] > 0) glEnable(GL_BLEND) else glDisable(GL_BLEND)
        glDrawElements(GL_TRIANGLES, part.count, GL_UNSIGNED_SHORT, 2 * part.from)
    }

    /** Has them seen as the sun does, which nothing is shaded by while that is drawn. */
    private fun shade(casting: List<Thing>) {
        glBindTexture(GL_TEXTURE_2D, 0)
        glBindFramebuffer(GL_FRAMEBUFFER, cast)
        glViewport(0, 0, SHADOWS, SHADOWS)
        glClear(GL_DEPTH_BUFFER_BIT)
        glUniform1i(at("isShadow"), 1)
        casting.forEach(::put)
        casts = casting

        glBindTexture(GL_TEXTURE_2D, shadows)
        glBindFramebuffer(GL_FRAMEBUFFER, 0)
        glUniform1i(at("isShadow"), 0)
    }

    /** Draws a [sight] of it. */
    fun draw(sight: SolidSight) {
        val large = large
        val casting = sight.things.filter { it.part != FELT && it.over[3] == 0f }
        if (casting.size != casts.size || casting.zip(casts).any { (now, before) -> now.part != before.part || !now.place.contentEquals(before.place) }) shade(casting)

        glViewport(0, 0, large.width, large.height)
        glClearColor(0f, 0f, 0f, 0f)
        glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT)
        glUniformMatrix4fv(at("seen"), 1, false, sight.camera.matrix, 0)
        glUniform3f(at("eye"), sight.camera.eye.x, sight.camera.eye.y, sight.camera.eye.z)
        glUniform1f(at("shaded"), 1f)
        sight.things.forEach(::put)

        glClear(GL_DEPTH_BUFFER_BIT)
        glUniform1f(at("shaded"), 0f)
        sight.before.forEach(::put)
        EGL14.eglSwapBuffers(display, window)

        // What it is drawn on may have been made for a size that the screen had before
        if (large != this.large) draw(sight)
    }

    private val large get() = listOf(EGL14.EGL_WIDTH, EGL14.EGL_HEIGHT).map { side -> IntArray(1).also { EGL14.eglQuerySurface(display, window, side, it, 0) }.single() }.let { (wide, high) -> IntSize(wide, high) }

    /** All that was made goes with its context. */
    override fun close() {
        EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
        EGL14.eglDestroySurface(display, window)
        EGL14.eglDestroyContext(display, context)
        EGL14.eglReleaseThread()
    }
}

/** A floor that only shows the shadows on it. */
internal const val FELT = "FELT"
