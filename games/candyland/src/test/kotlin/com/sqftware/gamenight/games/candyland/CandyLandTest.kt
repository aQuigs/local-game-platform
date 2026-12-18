package com.sqftware.gamenight.games.candyland

import com.sqftware.gamenight.games.candyland.CandyLand.draw
import com.sqftware.gamenight.games.candyland.CandyLand.feet
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.PrintedCard
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.results
import org.junit.Assert.assertEquals
import org.junit.Test

class CandyLandTest : GameContract<CandyLandState>(CandyLand) {
    private val ann = Seat(0)
    private val bea = Seat(1)
    private val onlyAhead = Rules.DEFAULT.with(CandyLand.back, false)

    /** With Ann on [space], to draw these cards in this order. */
    private fun at(space: Int, vararg cards: Print, rules: Rules = Rules.DEFAULT) =
        CandyLand.deal((listOf(Print.RED_SINGLE) + cards.reversed()).map(::PrintedCard), listOf(space, 0), ann, rules)

    /** Every state from a card drawn to where somebody is to draw the next. */
    private fun CandyLandState.drawing() = generateSequence(CandyLand.play(this, turn, draw)) { CandyLand.onward(it) }.toList()

    private fun CandyLandState.drawn() = CandyLand.making(this, turn, draw)

    /** Where Ann is, whose turn it is and what was said, once she has drawn one card. */
    private fun after(space: Int, card: Print, rules: Rules = Rules.DEFAULT) = at(space, card, rules = rules).drawn().run { Triple(spaces[0], turn, said.text) }

    @Test
    fun aCardTakesAPawnToTheNextSpaceOfItsColorOneSpaceAtATime() {
        assertEquals(listOf(0, 0, 1, 2, 3, 4), at(0, Print.ORANGE_SINGLE).drawing().map { it.spaces[0] })
        assertEquals(Triple(4, bea, "draws orange"), after(0, Print.ORANGE_SINGLE))
        assertEquals(Triple(9, bea, "draws yellow"), after(2, Print.YELLOW_SINGLE))
        assertEquals(Triple(15, bea, "draws double yellow"), after(2, Print.YELLOW_DOUBLE))
    }

    @Test
    fun aCandyTakesAPawnToItAheadOrBehind() {
        assertEquals(Triple(99, bea, "goes straight to Lollipop Woods"), after(10, Print.LOLLIPOP))
        assertEquals(Triple(8, bea, "goes back to Candy Hearts"), after(134, Print.CANDY_HEART))
        assertEquals(Triple(134, ann, "has passed Candy Hearts, so they draw again"), after(134, Print.CANDY_HEART, onlyAhead))
        assertEquals(Triple(99, bea, "goes straight to Lollipop Woods"), after(10, Print.LOLLIPOP, onlyAhead))
    }

    @Test
    fun aPawnStaysWhereItIsWhenItDrawsTheCandyThere() {
        for (rules in listOf(Rules.DEFAULT, onlyAhead)) {
            assertEquals(Triple(8, bea, "draws the candy heart, and is there already"), after(8, Print.CANDY_HEART, rules))
        }
    }

    @Test
    fun aPawnThatStopsAtATrailTakesItByItsBends() {
        val bends = TRAILS.getValue(5).by.map { PAWNS.place(it.foot) }

        assertEquals(bends, at(0, Print.GREEN_SINGLE).drawing().map { PAWNS.places(it.feet())[ann.index] }.filter { it in bends })
        assertEquals(Triple(59, bea, "takes the Rainbow Trail"), after(0, Print.GREEN_SINGLE))
        assertEquals(Triple(47, bea, "takes the Mountain Pass"), after(33, HUES.getValue(34).one))
        assertEquals(6, after(4, Print.RED_SINGLE).first)
    }

    @Test
    fun aPawnIsStuckUntilACardOfItsColor() {
        assertEquals(Triple(48, bea, "is stuck in the Taffy Pull until yellow comes"), after(47, Print.YELLOW_SINGLE))
        assertEquals(Triple(48, bea, "draws red, but is stuck in the Taffy Pull until yellow comes"), after(48, Print.RED_SINGLE))
        assertEquals(Triple(48, bea, "draws the lollipop, but is stuck in the Taffy Pull until yellow comes"), after(48, Print.LOLLIPOP))
        assertEquals(Triple(54, bea, "draws yellow"), after(48, Print.YELLOW_SINGLE))
        assertEquals(Triple(60, bea, "draws double yellow"), after(48, Print.YELLOW_DOUBLE))
    }

    @Test
    fun aPawnIsHomeWhenNoSpaceOfItsColorIsLeft() {
        val won = at(134, Print.PURPLE_SINGLE).drawn()

        assertEquals("makes it home!", won.said.text)
        assertEquals(listOf(setOf(ann), setOf(bea)), CandyLand.outcome(won)?.places)
        assertEquals(null, CandyLand.outcome(at(134, Print.BLUE_SINGLE).drawn()))
        assertEquals(HOME, after(130, Print.BLUE_DOUBLE).first)
    }

    @Test
    fun theCardsAreShuffledAgainOnceAllAreDrawn() {
        val drawn = at(0, Print.BLUE_SINGLE).drawn().drawn()

        assertEquals(2 to 0, drawn.table[CandyLand.pack].size to drawn.table[CandyLand.discards].size)
        assertEquals("makes it home!", at(134, Print.BLUE_SINGLE).copy(spaces = listOf(134, 136)).drawn().drawn().said.text)
    }

    @Test
    fun theStatsTellWhoWasStuckAndWhoWasSentBack() {
        val start = at(123, Print.BLUE_SINGLE, Print.GREEN_SINGLE, Print.RED_SINGLE, Print.CANDY_HEART, Print.BLUE_DOUBLE, Print.RED_SINGLE, Print.RED_SINGLE)
        val results = CandyLand.results(start, players = 2, ann to draw, bea to draw, ann to draw, bea to draw, ann to draw, bea to draw, ann to draw)

        assertEquals(listOf(0, 1), results.line("Candy drawn"))
        assertEquals(listOf(0, 1), results.line("Trails taken"))
        assertEquals(listOf(1, 0), results.line("Turns stuck"))
        assertEquals(listOf(null, 59 - 8), results.line("Farthest sent back"))
    }

    /** Counted on a photo of the board of 1978, and from a list of its cards. */
    @Test
    fun theBoardAndTheCardsAreTheRealOnes() {
        assertEquals(136, SPACES.size)
        assertEquals(listOf("yellow", "red", "blue"), STICKY.keys.map { HUES.getValue(it).word })
        assertEquals(64, CandyLand.cards.size)
        assertEquals(19, CandyLand.cards.toSet().size)
    }
}
