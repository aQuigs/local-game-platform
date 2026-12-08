package com.sqftware.gamenight.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.sqftware.gamenight.platform.TestStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LookTest {
    @Test
    fun theLookChosenIsTheOneKept() {
        val store = TestStore()
        assertEquals(Look(Felt.GREEN, CardBack.LATTICE, FaceStyle.MODERN), SavedLook(store).current)

        SavedLook(store).current = Look(Felt.PURPLE, CardBack.DOTS, FaceStyle.TRADITIONAL)

        assertEquals(Look(Felt.PURPLE, CardBack.DOTS, FaceStyle.TRADITIONAL), SavedLook(store).current)
    }

    @Test
    fun aChoiceNoLongerOfferedGivesWayToTheAppsOwnAndLeavesTheOther() {
        assertEquals(Look(Felt.GREEN, CardBack.DOTS), SavedLook(TestStore("felt" to "PLAID", "back" to "DOTS")).current)
    }

    @Test
    fun everyWordOnEveryFeltStandsOut() {
        for (felt in Felt.entries) {
            val scheme = felt.scheme()
            // The name of a seat that is away is drawn this faint
            val away = scheme.onSurface.copy(alpha = 0.6f).compositeOver(scheme.surface)

            for (words in listOf(scheme.onSurface, scheme.onSurfaceVariant, scheme.primary, scheme.error, away)) {
                assertReadable(felt, words, scheme.surface)
            }
            for (under in listOf(scheme.surfaceVariant, scheme.surfaceContainerHigh, scheme.surfaceContainerHighest)) {
                assertReadable(felt, scheme.onSurface, under)
                assertReadable(felt, scheme.onSurfaceVariant, under)
            }
            assertReadable(felt, scheme.onSecondaryContainer, scheme.secondaryContainer)
        }
    }

    /** As the accessibility guidelines (WCAG) ask of text of ordinary size. */
    private fun assertReadable(felt: Felt, words: Color, under: Color) {
        val contrast = (maxOf(words.luminance(), under.luminance()) + 0.05f) / (minOf(words.luminance(), under.luminance()) + 0.05f)

        assertTrue("$felt: $words on $under is $contrast to 1", contrast >= 4.5f)
    }
}
