package com.sqftware.gamenight.ui.pieces

import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.pixels
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Domino
import com.sqftware.gamenight.ui.theme.DiceSet
import com.sqftware.gamenight.ui.theme.DominoSet
import com.sqftware.gamenight.ui.theme.LocalTableColors
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DominoFaceTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun aDominoIsDrawnInTheColorsOfItsSetWhateverTheDice() {
        compose.show {
            Row {
                for (dominoes in DominoSet.entries) {
                    CompositionLocalProvider(LocalTableColors provides LocalTableColors.current.copy(dice = DiceSet.RUBY, dominoes = dominoes)) {
                        DominoFace(Domino(1, 1), 40.dp, said = dominoes.name)
                    }
                }
            }
        }

        for (dominoes in DominoSet.entries) {
            assertEquals(dominoes.spotOf(1), compose.pixels(compose.onNodeWithContentDescription(dominoes.name)).run { get(width / 2, height / 4) })
        }
    }
}
