@file:OptIn(ExperimentalForeignApi::class)

package android.opengl.GLES30

import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.UIntVar
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.cValuesOf
import kotlinx.cinterop.cstr
import kotlinx.cinterop.get
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.refTo
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.toCPointer
import kotlinx.cinterop.toKString
import platform.gles3.GL_FALSE

private const val SAID = 4096

// OpenGL as Android has it, for what is drawn with it there to be drawn the same here. A package rather than a class, for all of it to be imported at once

const val GL_ARRAY_BUFFER = platform.gles3.GL_ARRAY_BUFFER
const val GL_BLEND = platform.gles3.GL_BLEND
const val GL_BYTE = platform.gles3.GL_BYTE
const val GL_CLAMP_TO_EDGE = platform.gles3.GL_CLAMP_TO_EDGE
const val GL_COLOR_BUFFER_BIT = platform.gles3.GL_COLOR_BUFFER_BIT
const val GL_COMPARE_REF_TO_TEXTURE = platform.gles3.GL_COMPARE_REF_TO_TEXTURE
const val GL_DEPTH_ATTACHMENT = platform.gles3.GL_DEPTH_ATTACHMENT
const val GL_DEPTH_BUFFER_BIT = platform.gles3.GL_DEPTH_BUFFER_BIT
const val GL_DEPTH_COMPONENT24 = platform.gles3.GL_DEPTH_COMPONENT24
const val GL_DEPTH_TEST = platform.gles3.GL_DEPTH_TEST
const val GL_ELEMENT_ARRAY_BUFFER = platform.gles3.GL_ELEMENT_ARRAY_BUFFER
const val GL_EXTENSIONS = platform.gles3.GL_EXTENSIONS
const val GL_FRAGMENT_SHADER = platform.gles3.GL_FRAGMENT_SHADER
const val GL_FRAMEBUFFER = platform.gles3.GL_FRAMEBUFFER
const val GL_LEQUAL = platform.gles3.GL_LEQUAL
const val GL_LINEAR = platform.gles3.GL_LINEAR
const val GL_LINEAR_MIPMAP_LINEAR = platform.gles3.GL_LINEAR_MIPMAP_LINEAR
const val GL_LINK_STATUS = platform.gles3.GL_LINK_STATUS
const val GL_ONE = platform.gles3.GL_ONE
const val GL_ONE_MINUS_SRC_ALPHA = platform.gles3.GL_ONE_MINUS_SRC_ALPHA
const val GL_SHORT = platform.gles3.GL_SHORT
const val GL_TEXTURE0 = platform.gles3.GL_TEXTURE0
const val GL_TEXTURE_2D = platform.gles3.GL_TEXTURE_2D
const val GL_TEXTURE_COMPARE_MODE = platform.gles3.GL_TEXTURE_COMPARE_MODE
const val GL_TEXTURE_MAG_FILTER = platform.gles3.GL_TEXTURE_MAG_FILTER
const val GL_TEXTURE_MIN_FILTER = platform.gles3.GL_TEXTURE_MIN_FILTER
const val GL_TEXTURE_WRAP_S = platform.gles3.GL_TEXTURE_WRAP_S
const val GL_TEXTURE_WRAP_T = platform.gles3.GL_TEXTURE_WRAP_T
const val GL_TRIANGLES = platform.gles3.GL_TRIANGLES
const val GL_TRUE = platform.gles3.GL_TRUE
const val GL_UNSIGNED_SHORT = platform.gles3.GL_UNSIGNED_SHORT
const val GL_VERTEX_SHADER = platform.gles3.GL_VERTEX_SHADER

fun glActiveTexture(unit: Int) = platform.gles3.glActiveTexture(unit.toUInt())

fun glAttachShader(program: Int, shader: Int) = platform.gles3.glAttachShader(program.toUInt(), shader.toUInt())

fun glBindBuffer(target: Int, buffer: Int) = platform.gles3.glBindBuffer(target.toUInt(), buffer.toUInt())

fun glBindFramebuffer(target: Int, frame: Int) = platform.gles3.glBindFramebuffer(target.toUInt(), frame.toUInt())

fun glBindTexture(target: Int, texture: Int) = platform.gles3.glBindTexture(target.toUInt(), texture.toUInt())

fun glBlendFunc(from: Int, onto: Int) = platform.gles3.glBlendFunc(from.toUInt(), onto.toUInt())

fun glClear(mask: Int) = platform.gles3.glClear(mask.toUInt())

fun glClearColor(red: Float, green: Float, blue: Float, alpha: Float) = platform.gles3.glClearColor(red, green, blue, alpha)

fun glCompileShader(shader: Int) = platform.gles3.glCompileShader(shader.toUInt())

fun glCreateProgram(): Int = platform.gles3.glCreateProgram().toInt()

fun glCreateShader(type: Int): Int = platform.gles3.glCreateShader(type.toUInt()).toInt()

fun glDepthFunc(way: Int) = platform.gles3.glDepthFunc(way.toUInt())

fun glDisable(what: Int) = platform.gles3.glDisable(what.toUInt())

fun glDrawElements(mode: Int, count: Int, type: Int, from: Int) = platform.gles3.glDrawElements(mode.toUInt(), count, type.toUInt(), from.toLong().toCPointer<UIntVar>())

fun glEnable(what: Int) = platform.gles3.glEnable(what.toUInt())

fun glEnableVertexAttribArray(at: Int) = platform.gles3.glEnableVertexAttribArray(at.toUInt())

fun glFramebufferTexture2D(target: Int, part: Int, kind: Int, texture: Int, level: Int) = platform.gles3.glFramebufferTexture2D(target.toUInt(), part.toUInt(), kind.toUInt(), texture.toUInt(), level)

fun glGenBuffers(count: Int, names: IntArray, from: Int) = platform.gles3.glGenBuffers(count, names.asUIntArray().refTo(from))

fun glGenFramebuffers(count: Int, names: IntArray, from: Int) = platform.gles3.glGenFramebuffers(count, names.asUIntArray().refTo(from))

fun glGenTextures(count: Int, names: IntArray, from: Int) = platform.gles3.glGenTextures(count, names.asUIntArray().refTo(from))

fun glGenerateMipmap(target: Int) = platform.gles3.glGenerateMipmap(target.toUInt())

fun glGetProgramInfoLog(program: Int): String = said { most, into -> platform.gles3.glGetProgramInfoLog(program.toUInt(), most, null, into) }

fun glGetShaderInfoLog(shader: Int): String = said { most, into -> platform.gles3.glGetShaderInfoLog(shader.toUInt(), most, null, into) }

fun glGetProgramiv(program: Int, name: Int, value: IntArray, from: Int) = platform.gles3.glGetProgramiv(program.toUInt(), name.toUInt(), value.refTo(from))

fun glGetString(name: Int): String? = platform.gles3.glGetString(name.toUInt())?.reinterpret<ByteVar>()?.toKString()

fun glGetUniformLocation(program: Int, name: String): Int = platform.gles3.glGetUniformLocation(program.toUInt(), name)

fun glLinkProgram(program: Int) = platform.gles3.glLinkProgram(program.toUInt())

fun glShaderSource(shader: Int, source: String) = memScoped {
    platform.gles3.glShaderSource(shader.toUInt(), 1, cValuesOf(source.cstr.ptr), null)
}

fun glTexParameteri(target: Int, name: Int, value: Int) = platform.gles3.glTexParameteri(target.toUInt(), name.toUInt(), value)

fun glTexStorage2D(target: Int, levels: Int, format: Int, wide: Int, high: Int) = platform.gles3.glTexStorage2D(target.toUInt(), levels, format.toUInt(), wide, high)

fun glUniform1f(at: Int, value: Float) = platform.gles3.glUniform1f(at, value)

fun glUniform1i(at: Int, value: Int) = platform.gles3.glUniform1i(at, value)

fun glUniform3f(at: Int, x: Float, y: Float, z: Float) = platform.gles3.glUniform3f(at, x, y, z)

fun glUniform3fv(at: Int, count: Int, values: FloatArray, from: Int) = platform.gles3.glUniform3fv(at, count, values.refTo(from))

fun glUniform4fv(at: Int, count: Int, values: FloatArray, from: Int) = platform.gles3.glUniform4fv(at, count, values.refTo(from))

fun glUniformMatrix4fv(at: Int, count: Int, isTurned: Boolean, values: FloatArray, from: Int) = platform.gles3.glUniformMatrix4fv(at, count, isTurned.toGl(), values.refTo(from))

fun glUseProgram(program: Int) = platform.gles3.glUseProgram(program.toUInt())

fun glVertexAttribPointer(at: Int, size: Int, type: Int, isWhole: Boolean, stride: Int, from: Int) = platform.gles3.glVertexAttribPointer(at.toUInt(), size, type.toUInt(), isWhole.toGl(), stride, from.toLong().toCPointer<UIntVar>())

fun glViewport(x: Int, y: Int, wide: Int, high: Int) = platform.gles3.glViewport(x, y, wide, high)

private fun Boolean.toGl() = (if (this) platform.gles3.GL_TRUE else GL_FALSE).toUByte()

private fun said(say: (Int, CPointer<ByteVar>) -> Unit) = memScoped {
    allocArray<ByteVar>(SAID).also { say(SAID, it) }.toKString()
}
