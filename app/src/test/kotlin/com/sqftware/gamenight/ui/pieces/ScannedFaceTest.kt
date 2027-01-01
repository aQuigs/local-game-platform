package com.sqftware.gamenight.ui.pieces

import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.table.CardSet
import com.sqftware.gamenight.table.SharedPaper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScannedFaceTest {
    /** The sets that don't share their paper, and what a try showed. */
    private val withoutPaper = mapOf(
        CardSet.UNO_NO_MERCY to "is drawn by now",
        CardSet.NETRUNNER to "would be 65 KB larger, for each of its 17 frames is on 3 to 8 cards alone",
        CardSet.HANABI to "is one card",
        CardSet.MAGICAL_ATHLETE to "saves at most 3%",
        CardSet.QUIDDLER to "saves 40 KB, for the ropes differ from card to card",
        CardSet.WERE_DOOMED to "is one card",
        CardSet.DOMINION to "saves at most 5%",
        CardSet.EXPLODING_KITTENS to "saves at most 1%",
        CardSet.BIKINI_BOTTOMITES to "saves nothing, for the light on the backdrop differs from photo to photo",
    )

    /** Or a set could come in at its full size, with nobody asking what its cards have in common. */
    @Test
    fun aSetOfScansSharesItsPaperOrSaysWhyNot() {
        val sharing = CardSet.entries.filter { set -> SharedPaper.all.keys.any { it.startsWith("cards/${set.name.lowercase()}/") } }

        assertEquals("Pack a new set with tools/sharedpaper.py, or say here what a try showed", CardSet.entries - withoutPaper.keys, sharing)
    }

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
            val card = checkNotNull(Scans[Scan("cards/four_souls/treasure/the_d4.webp", every)]).asAndroidBitmap()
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

    /** As when the size of the display is changed, or a phone unfolded, while the app is open. */
    @Test
    fun aPaperReadBeforeTheDensityChangedIsDrawnAsLargeAsTheCard() {
        val scan = Scan("cards/four_souls/treasure/the_d20.webp", 4)
        val papers = SharedPaper.all.getValue(scan.picture).papers.map { checkNotNull(Scans[scan.copy(picture = it)]).asAndroidBitmap() }
        val before = papers.map { it.density }

        papers.forEach { it.density *= 2 }
        val paper = checkNotNull(Scans[scan]).asAndroidBitmap().getPixel(60 / scan.every, 700 / scan.every)
        papers.zip(before).forEach { (it, density) -> it.density = density }

        assertTrue("paper is ${paper.toHexString()}", listOf(Color.red(paper), Color.green(paper), Color.blue(paper)).all { it > 215 })
    }

    /** Munchkin's words are brown, and some lie beside the art, on the card's own color rather than the paper that it shares. */
    @Test
    fun aSetsInkIsOfItsOwnColorOnThePaperAndOffIt() {
        val picture = "cards/munchkin/cotion_of_ponfusion.webp"
        val card = checkNotNull(Scans[Scan(picture, 1)]).asAndroidBitmap()
        val patches = SharedPaper.all.getValue(picture).patches

        fun isOnPaper(x: Int, y: Int) = patches.none { x / SharedPaper.SQUARE in it.left..<it.right && y / SharedPaper.SQUARE in it.top..<it.bottom }

        assertEquals(listOf(true, false), listOf(isOnPaper(261, 98), isOnPaper(289, 91)))
        assertEquals(listOf("ff3e0600", "ff3e0600"), listOf(card.getPixel(261, 98), card.getPixel(289, 91)).map { it.toHexString() })
    }
}
