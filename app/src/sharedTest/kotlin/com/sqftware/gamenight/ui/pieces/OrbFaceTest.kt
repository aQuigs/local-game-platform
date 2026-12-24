package com.sqftware.gamenight.ui.pieces

import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.pixels
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.MarbleMake
import com.sqftware.gamenight.table.Orb
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.ui.theme.LocalTableColors
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OrbFaceTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun onlyMarblesAreOfTheMakeChosen() {
        val kinds = listOf(PieceKind.MARBLE, PieceKind.OPAQUE_MARBLE, PieceKind.GEM, PieceKind.STONE)

        compose.show {
            Row {
                for (make in MarbleMake.entries) {
                    CompositionLocalProvider(LocalTableColors provides LocalTableColors.current.copy(marbles = make)) {
                        for (kind in kinds) kind.look.Face(Orb(Dye.RED), 20.dp, Modifier.testTag("$make $kind"), speaks = false, dimmed = false, step = 0)
                    }
                }
            }
        }

        // Along its middle, but for its edges, where the shadow of the one beside it falls
        fun looksOf(kind: PieceKind) = MarbleMake.entries.map { make ->
            compose.pixels(compose.onNodeWithTag("$make $kind")).run { (width / 4..width * 3 / 4).map { get(it, height / 2) } }
        }

        val (glass, opaque, gems, stones) = kinds.map(::looksOf)

        // The two kinds of marble differ only where each game has its own
        assertEquals(listOf(false, true, true, true), glass.zip(opaque, ::isAlike))
        assertEquals(List(3) { false }, glass.zipWithNext(::isAlike))
        for (all in listOf(gems, stones)) assertEquals(List(3) { true }, all.zipWithNext(::isAlike))
    }

    /** Whether they differ by no more than where each happens to lie between pixels. */
    private fun isAlike(some: List<Color>, others: List<Color>) =
        some.zip(others).all { (one, other) -> maxOf(abs(one.red - other.red), abs(one.green - other.green), abs(one.blue - other.blue)) < 0.08f }
}
