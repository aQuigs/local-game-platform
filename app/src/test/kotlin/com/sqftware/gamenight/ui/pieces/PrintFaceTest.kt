package com.sqftware.gamenight.ui.pieces

import android.content.Context
import android.graphics.BitmapFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.ui.imageOf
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
        val resources = context.resources
        val shapes = PieceKind.entries.filter { it.isCard }.map { it.look.aspect }

        for (deck in Print.sheets.keys) {
            val id = resources.getIdentifier(deck.name.lowercase(), if (deck.isDrawn) "raw" else "drawable", context.packageName)
            val (wide, high) = if (deck.isDrawn) imageOf(resources.openRawResource(id).bufferedReader().readText()).run { width to height }
            else BitmapFactory.Options().apply { inJustDecodeBounds = true }.also { BitmapFactory.decodeResource(resources, id, it) }.run { outWidth to outHeight }
            val (across, down) = Print.sheet(deck)
            val shape = high.toFloat() / down / (wide / across)
            val told = "$deck: $across by $down of ${wide}x$high"

            assertTrue(told, wide % across == 0 && high % down == 0)
            assertTrue("$told is $shape", shapes.any { abs(it - shape) < 0.03f })
        }
    }
}
