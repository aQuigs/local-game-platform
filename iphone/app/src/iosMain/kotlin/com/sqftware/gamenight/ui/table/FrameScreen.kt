package com.sqftware.gamenight.ui.table

import android.content.res.Resources
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.unit.IntSize
import com.sqftware.gamenight.R
import com.sqftware.gamenight.ui.phone.picture
import kotlin.native.runtime.GC
import kotlin.native.runtime.NativeRuntimeApi
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.CValuesRef
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.UIntVar
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.interpretCPointer
import kotlinx.cinterop.refTo
import kotlinx.cinterop.usePinned
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.ImageInfo
import platform.EAGL.EAGLContext
import platform.gles3.*

/** kEAGLRenderingAPIOpenGLES3, which Kotlin has no name for. */
private const val OPENGL_ES_3 = 3uL

/** A picture so [large] in memory, since Compose lays nothing of its own over or under what OpenGL draws on a screen of an iPhone. Its rows go from the bottom up. */
@OptIn(ExperimentalForeignApi::class)
internal class FrameScreen(override val large: IntSize, private val onShown: (ImageBitmap) -> Unit) : SolidScreen {
    private val context = EAGLContext(aPI = OPENGL_ES_3)

    /** Drawn on with four samples to a pixel, for its edges to be smooth, and what those come to. */
    override val frame: Int
    private val smoothed: Int

    private val info = ImageInfo(large.width, large.height, ColorType.RGBA_8888, ColorAlphaType.PREMUL)

    /** Used over and over, since each is large and only seen to be let go of now and then. One may still be on its way to the screen while the next is drawn. */
    private val pictures = List(3) { Bitmap().apply { allocPixels(info) } }
    private var shown = 0

    init {
        check(EAGLContext.setCurrentContext(context)) { "Nothing to draw on" }
        frame = framed(samples = 4, GL_COLOR_ATTACHMENT0 to GL_RGBA8, GL_DEPTH_ATTACHMENT to GL_DEPTH_COMPONENT24)
        smoothed = framed(samples = 0, GL_COLOR_ATTACHMENT0 to GL_RGBA8)
    }

    private fun framed(samples: Int, vararg parts: Pair<Int, Int>): Int {
        val frame = named(::glGenFramebuffers)
        glBindFramebuffer(GL_FRAMEBUFFER.toUInt(), frame)

        for ((part, format) in parts) {
            val store = named(::glGenRenderbuffers)
            glBindRenderbuffer(GL_RENDERBUFFER.toUInt(), store)
            glRenderbufferStorageMultisample(GL_RENDERBUFFER.toUInt(), samples, format.toUInt(), large.width, large.height)
            glFramebufferRenderbuffer(GL_FRAMEBUFFER.toUInt(), part.toUInt(), GL_RENDERBUFFER.toUInt(), store)
        }
        check(glCheckFramebufferStatus(GL_FRAMEBUFFER.toUInt()) == GL_FRAMEBUFFER_COMPLETE.toUInt()) { "No picture of $large" }

        return frame.toInt()
    }

    private fun named(make: (Int, CValuesRef<UIntVar>?) -> Unit) = UIntArray(1).also { make(1, it.refTo(0)) }.single()

    override fun hand(target: Int, bytes: ByteArray, from: Int, count: Int) = bytes.usePinned { glBufferData(target.toUInt(), count.toLong(), it.addressOf(from), GL_STATIC_DRAW.toUInt()) }

    override fun handPrint() {
        val print = Resources.picture(R.drawable.mousetrap).asSkiaBitmap()
        val pixels = checkNotNull(print.readPixels(ImageInfo(print.width, print.height, ColorType.RGBA_8888, ColorAlphaType.PREMUL)))

        pixels.usePinned { glTexImage2D(GL_TEXTURE_2D.toUInt(), 0, GL_RGBA, print.width, print.height, 0, GL_RGBA.toUInt(), GL_UNSIGNED_BYTE.toUInt(), it.addressOf(0)) }
    }

    override fun show() {
        glBindFramebuffer(GL_READ_FRAMEBUFFER.toUInt(), frame.toUInt())
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER.toUInt(), smoothed.toUInt())
        glBlitFramebuffer(0, 0, large.width, large.height, 0, 0, large.width, large.height, GL_COLOR_BUFFER_BIT.toUInt(), GL_NEAREST.toUInt())
        glBindFramebuffer(GL_READ_FRAMEBUFFER.toUInt(), smoothed.toUInt())

        // Straight to where it is shown from
        val picture = pictures[++shown % pictures.size]
        glReadPixels(0, 0, large.width, large.height, GL_RGBA.toUInt(), GL_UNSIGNED_BYTE.toUInt(), interpretCPointer<ByteVar>(checkNotNull(picture.peekPixels()).addr))
        onShown(picture.notifyPixelsChanged().asComposeImageBitmap())
    }

    /** All that was made goes with its context, once that is seen to be let go of. */
    @OptIn(NativeRuntimeApi::class)
    override fun close() {
        EAGLContext.setCurrentContext(null)
        GC.schedule()
    }
}
