package com.sqftware.gamenight.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import com.sqftware.gamenight.platform.TestStore
import com.sqftware.gamenight.table.MarbleMake
import com.sqftware.gamenight.table.PocketMake
import com.sqftware.gamenight.table.PoolMake
import com.sqftware.gamenight.ui.pieces.row
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LookTest {
    @Test
    fun theLookChosenIsTheOneKept() {
        val store = TestStore()
        val chosen = Look(Felt.PURPLE, CardBack.DOTS, FaceStyle.TRADITIONAL, DiceSet.RUBY, DominoSet.CHERRY, BlockSet.MAPLE, DiscSet.NEON, MarbleMake.SWIRL, PoolMake.LAGOON)
        assertEquals(Look(Felt.GREEN, CardBack.LATTICE, FaceStyle.STORYBOOK, DiceSet.IVORY, DominoSet.COLORS, BlockSet.WHITE), SavedLook(store).current)

        SavedLook(store).current = chosen

        assertEquals(chosen, SavedLook(store).current)
    }

    @Test
    fun aChoiceNoLongerOfferedGivesWayToTheAppsOwnAndLeavesTheOther() {
        assertEquals(Look(Felt.GREEN, CardBack.DOTS), SavedLook(TestStore("felt" to "PLAID", "back" to "DOTS")).current)
    }

    @Test
    fun aGuestWearsTheHostsLookButForWhatItsOwnAppDoesNotOffer() {
        val own = Look(Felt.PURPLE, CardBack.DOTS)
        val hosts = Look(Felt.BLUE, CardBack.STRIPES, FaceStyle.TRADITIONAL, DiceSet.ONYX, DominoSet.BONE, BlockSet.GOLD, DiscSet.WOOD, MarbleMake.SOLID, PoolMake.GLASS, PocketMake.WALNUT)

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
        val dice = DiceSet.entries.map { "[data-dice=${it.name}] { --die-light: ${it.light.css()}; --die-dark: ${it.dark.css()}; --die-edge: ${it.edge.css()}; --die-spot: ${it.spot.css()}; }" }
        val dominoes = DominoSet.entries.map { "[data-dominoes=${it.name}] { --domino-light: ${it.light.css()}; --domino-dark: ${it.dark.css()}; --domino-edge: ${it.edge.css()}; --domino-spot: ${it.spot.css()}; }" }

        val blocks = BlockSet.entries.map { "[data-blocks=${it.name}] { --blocks: ${it.ordinal}; }" }
        val discs = DiscSet.entries.map { "[data-discs=${it.name}] { --discs: ${it.ordinal}; }" }
        val marbles = MarbleMake.entries.mapNotNull { make -> make.row?.let { "[data-marbles=$make] .card.orb:is(.MARBLE, .OPAQUE_MARBLE)::before { background-position-y: calc($it * 100% / 6); }" } }

        for (rule in felts + backs + dice + dominoes + blocks + discs + marbles) {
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

    @Test
    fun everySpotStandsOut() {
        val spots = DiceSet.entries.map { it to it.spot } + DominoSet.entries.flatMap { set -> (1..12).map { set to set.spotOf(it) } }

        for ((set, spot) in spots) {
            // As WCAG asks of shapes
            assertStandsOut(set, spot, set.light, least = 3f)
            assertStandsOut(set, spot, set.dark, least = 3f)
        }
    }

    /** As the accessibility guidelines (WCAG) ask of text of ordinary size. */
    private fun assertReadable(felt: Felt, words: Color, under: Color) = assertStandsOut(felt, words, under, least = 4.5f)

    private fun assertStandsOut(choice: Any, ink: Color, under: Color, least: Float) {
        val contrast = (maxOf(ink.luminance(), under.luminance()) + 0.05f) / (minOf(ink.luminance(), under.luminance()) + 0.05f)

        assertTrue("$choice: $ink on $under is $contrast to 1", contrast >= least)
    }
}
