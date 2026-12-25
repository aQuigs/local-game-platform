package com.sqftware.gamenight.ui.pieces

import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.table.SharedPaper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScannedFaceTest {
    /** Both screens lay one on the other as they are, so that a paper of another size would lie beside its place. */
    @Test
    fun everyPaperIsAsLargeAsItsCards() {
        val sizes = mutableMapOf<String, Pair<Int, Int>>()

        fun size(picture: String) = sizes.getOrPut(picture) {
            val stream = checkNotNull(javaClass.getResourceAsStream("/$picture")) { "$picture is missing" }
            val image = BitmapFactory.Options().apply { inJustDecodeBounds = true }.also { options -> stream.use { BitmapFactory.decodeStream(it, null, options) } }

            image.outWidth to image.outHeight
        }

        for ((card, shared) in SharedPaper.all) assertEquals(card, setOf(size(SharedPaper.file(card))), shared.papers.map(::size).toSet())
    }

    @Test
    fun aCardHasItsInkOnThePaperAndItsOwnPictureOnTop() {
        for (every in listOf(1, 2, 4)) {
            val card = checkNotNull(Scans[Scan("cards/four_souls/treasure/the_d4.webp", every)])
            fun at(x: Int, y: Int) = card.getPixel(x / every, y / every).let { listOf(Color.red(it), Color.green(it), Color.blue(it)) }

            val paper = at(60, 700)
            val word = at(287, 70)
            val frame = at(12, 300)
            val (red, _, blue) = at(64, 650)

            assertTrue("paper is $paper", paper.all { it > 215 })
            assertTrue("a word is $word", word.all { it < 60 })
            assertTrue("the frame is $frame", frame[0] > 200 && frame[2] < 140)
            assertTrue("the tag is ${red to blue}", red - blue > 30)
            assertEquals(255, Color.alpha(card.getPixel(287 / every, 70 / every)))
        }
    }
}
