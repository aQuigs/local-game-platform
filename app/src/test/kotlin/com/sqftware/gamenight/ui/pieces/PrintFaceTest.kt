package com.sqftware.gamenight.ui.pieces

import android.content.Context
import android.graphics.BitmapFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.Print
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PrintFaceTest {
    /** Both screens cut a card's picture out by [Print.sheet], so that a sheet of another shape would show parts of its neighbors. */
    @Test
    fun everyDecksSheetHoldsWholeCardsAsItIsCut() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val shapes = PieceKind.entries.filter { it.isCard }.map { it.look.aspect }

        for (deck in Print.sheets.keys) {
            val id = context.resources.getIdentifier(deck.name.lowercase(), "drawable", context.packageName)
            val image = BitmapFactory.Options().apply { inJustDecodeBounds = true }.also { BitmapFactory.decodeResource(context.resources, id, it) }
            val (across, down) = Print.sheet(deck)
            val shape = image.outHeight.toFloat() / down / (image.outWidth / across)
            val told = "$deck: $across by $down of ${image.outWidth}x${image.outHeight}"

            assertTrue(told, image.outWidth % across == 0 && image.outHeight % down == 0)
            assertTrue("$told is $shape", shapes.any { abs(it - shape) < 0.03f })
        }
    }
}
