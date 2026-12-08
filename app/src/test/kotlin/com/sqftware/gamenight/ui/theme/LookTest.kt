package com.sqftware.gamenight.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import com.sqftware.gamenight.platform.TestStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LookTest {
    @Test
    fun theLookChosenIsTheOneKept() {
        val store = TestStore()
        assertEquals(Look(Felt.GREEN, CardBack.LATTICE, FaceStyle.STORYBOOK), SavedLook(store).current)

        SavedLook(store).current = Look(Felt.PURPLE, CardBack.DOTS, FaceStyle.TRADITIONAL)

        assertEquals(Look(Felt.PURPLE, CardBack.DOTS, FaceStyle.TRADITIONAL), SavedLook(store).current)
    }

    @Test
    fun aChoiceNoLongerOfferedGivesWayToTheAppsOwnAndLeavesTheOther() {
        assertEquals(Look(Felt.GREEN, CardBack.DOTS), SavedLook(TestStore("felt" to "PLAID", "back" to "DOTS")).current)
    }

    @Test
    fun aGuestWearsTheHostsLookButForWhatItsOwnAppDoesNotOffer() {
        val own = Look(Felt.PURPLE, CardBack.DOTS)
        val hosts = Look(Felt.BLUE, CardBack.STRIPES, FaceStyle.TRADITIONAL)

        assertEquals(hosts, own.with(hosts.written::get))
        assertEquals(hosts.copy(felt = Felt.PURPLE), own.with((hosts.written + ("felt" to "PLAID"))::get))
        assertEquals(own, own.with(emptyMap<String, String>()::get))
    }

    @Test
    fun aBrowserHasEveryLookInTheSameColors() {
        val style = checkNotNull(javaClass.classLoader?.getResource("browser/style.css")).readText()
        fun Color.css() = "#%06x".format(toArgb() and 0xFFFFFF)

        val felts = Felt.entries.map {
            with(it) { "[data-felt=$name] { --felt: ${cloth.css()}; --felt-raised: ${raised.css()}; --felt-highest: ${highest.css()}; --outline: ${outline.css()}; --soft: ${soft.css()}; }" }
        }
        val backs = CardBack.entries.map { "[data-back=${it.name}] { --back: ${it.color.css()}; --back-ink: ${it.ink.css()}; --pattern: " }

        for (rule in felts + backs) {
            assertTrue("$rule is not in the browser's stylesheet", rule in style)
        }
    }

    @Test
    fun everyWordOnEveryFeltStandsOut() {
        for (felt in Felt.entries) {
            val scheme = felt.scheme()
            val lit = lit(scheme.surface, scheme.surfaceVariant)
            // The name of a seat that is away is drawn this faint
            val away = scheme.onSurface.copy(alpha = 0.7f).compositeOver(lit)

            // Where the cloth is lightest, so where words on it are hardest to read
            for (words in listOf(scheme.onSurface, scheme.onSurfaceVariant, scheme.primary, scheme.error, away)) {
                assertReadable(felt, words, lit)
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
