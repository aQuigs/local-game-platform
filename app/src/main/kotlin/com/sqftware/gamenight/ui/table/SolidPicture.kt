package com.sqftware.gamenight.ui.table

import android.opengl.GLES30.*
import androidx.compose.ui.unit.IntSize
import com.sqftware.gamenight.table.ContraptionPlan

// Draws the parts of a solid thing on a table with OpenGL, all as in the page's solid.js, by the one shader they share: solid.glsl

private const val SHADOWS = 2048

/** Which units the print and the shadows are in, and how many bytes of the file a corner takes. */
private const val PRINT = 0
private const val SHADE = 1
private const val BYTES = 12

/** GL_TEXTURE_MAX_ANISOTROPY_EXT, of an extension that most phones have. */
private const val ANISOTROPY = 0x84FE

/** What a [SolidPicture] is drawn on, for the one thread that made it. */
internal interface SolidScreen : AutoCloseable {
    /** As large as it is now, since that may change with the phone's own screen. */
    val large: IntSize

    /** What OpenGL knows it by, to be drawn on. */
    val frame: Int

    /** Hands so many of the [bytes] to what is bound there, [from] one of them on. */
    fun hand(target: Int, bytes: ByteArray, from: Int, count: Int)

    /** Hands the board's print to the texture that is bound. */
    fun handPrint()

    /** Has what is drawn seen. */
    fun show()
}

/** The [solid] whose corners and triangles are in a [file], drawn on a [screen]. All that was made for it goes with that. */
internal class SolidPicture(private val solid: ContraptionPlan.Solid, file: ByteArray, private val screen: SolidScreen) {
    private val program: Int
    private val uniforms = mutableMapOf<String, Int>()
    private val shadows: Int
    private val cast: Int

    /** What the shadows that are there were cast by. */
    private var casts = emptyList<Thing>()

    init {
        program = program(ContraptionPlan.shader)
        val corners = solid.corners * BYTES

        glBindBuffer(GL_ARRAY_BUFFER, made(::glGenBuffers))
        screen.hand(GL_ARRAY_BUFFER, file, from = 0, count = corners)
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, made(::glGenBuffers))
        screen.hand(GL_ELEMENT_ARRAY_BUFFER, file, from = corners, count = file.size - corners)
        for (at in 0..1) glEnableVertexAttribArray(at)
        glVertexAttribPointer(0, 4, GL_SHORT, false, BYTES, 0)
        glVertexAttribPointer(1, 3, GL_BYTE, true, BYTES, 8)

        glActiveTexture(GL_TEXTURE0 + PRINT)
        glBindTexture(GL_TEXTURE_2D, made(::glGenTextures))
        screen.handPrint()
        glGenerateMipmap(GL_TEXTURE_2D)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR_MIPMAP_LINEAR)
        if ("GL_EXT_texture_filter_anisotropic" in glGetString(GL_EXTENSIONS).orEmpty()) glTexParameteri(GL_TEXTURE_2D, ANISOTROPY, 8)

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
        glUniform1i(at("isShadow"), 0)
    }

    /** Draws a [sight] of it. */
    fun draw(sight: SolidSight) {
        val large = screen.large
        val casting = sight.things.filter { it.part != FELT && it.over[3] == 0f }
        if (casting.size != casts.size || casting.zip(casts).any { (now, before) -> now.part != before.part || !now.place.contentEquals(before.place) }) shade(casting)

        glBindFramebuffer(GL_FRAMEBUFFER, screen.frame)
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
        screen.show()

        // What it is drawn on may have been made for a size that the screen had before
        if (large != screen.large) draw(sight)
    }
}
