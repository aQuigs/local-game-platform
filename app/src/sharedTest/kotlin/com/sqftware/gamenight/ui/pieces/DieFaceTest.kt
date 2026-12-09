package com.sqftware.gamenight.ui.pieces

import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sqftware.gamenight.pixels
import com.sqftware.gamenight.show
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.ui.theme.DiceSet
import com.sqftware.gamenight.ui.theme.LocalTableColors
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DieFaceTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun aDieIsDrawnInTheColorsOfItsSet() {
        compose.show {
            Row {
                for (dice in DiceSet.entries) {
                    CompositionLocalProvider(LocalTableColors provides LocalTableColors.current.copy(dice = dice)) { DieFace(Die(1), 40.dp, said = dice.name) }
                }
            }
        }

        for (dice in DiceSet.entries) {
            assertEquals(dice.spot, compose.pixels(compose.onNodeWithContentDescription(dice.name)).run { get(width / 2, height / 2) })
        }
    }
}
