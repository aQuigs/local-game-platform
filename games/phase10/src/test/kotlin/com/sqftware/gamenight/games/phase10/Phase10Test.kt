package com.sqftware.gamenight.games.phase10

import com.sqftware.gamenight.cards.DeckGameContract
import com.sqftware.gamenight.games.phase10.Phase10.deck
import com.sqftware.gamenight.games.phase10.Phase10.discard
import com.sqftware.gamenight.games.phase10.Phase10.hand
import com.sqftware.gamenight.games.phase10.Phase10.place
import com.sqftware.gamenight.games.phase10.Phase10.undo
import com.sqftware.gamenight.table.CardColor
import com.sqftware.gamenight.table.CardSign
import com.sqftware.gamenight.table.ColorCard
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Offer
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.nextHand
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.seats
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase10ContractTest : DeckGameContract<Phase10State, ColorCard>(Phase10) {
    override val seeds = 1L..2L

    override fun pack(players: Int, rules: Rules) = Phase10.cards

    /** Mostly lays and hits what it can, and otherwise draws and discards what leaves it nearest to its phase: at random, nobody would make one. */
    override fun choose(snapshot: Snapshot, random: Random): Move {
        val view = snapshot.view
        val own = snapshot.moves.firstNotNullOfOrNull { (it as? Move.Play)?.from ?: (it as? Move.Flip)?.to }
        if (own == null || random.nextInt(16) == 0) {
            return snapshot.moves.random(random)
        }

        fun held(pile: PileId) = view.piles.single { it.id == pile }.pieces.map { it as ColorCard }
        val phase = Phase.all[view.facts.first { own.seat in it.seats && it.label in setOf("Phase", "Made phase") }.value.toInt() - 1]

        fun shortfall(move: Move) = when (move) {
            is Move.Flip -> phase.shortfall(held(own) + if (move.from == discard) listOf(held(discard).last()) else emptyList())
            is Move.Play -> phase.shortfall(held(own).filterIndexed { at, _ -> at !in move.positions })
            else -> Int.MAX_VALUE
        }

        return snapshot.moves.filterIsInstance<Move.Play>().filterNot { it.to.seat != null || it.to == discard }.maxByOrNull { it.positions.size } ?: snapshot.moves.shuffled(random).minBy(::shortfall)
    }

    @Test
    fun thereIsAlwaysACardToDrawAndTheRestOfAPhaseToLay() = everyMatch { match, told ->
        assertTrue(told, match.state.table[deck].size + match.state.table[discard].size > 1)
        assertTrue(told, match.state.turn?.let(match::snapshot)?.moves != listOf(undo))
    }
}

/** As `R7`, or `W` for a wild and `S` for a skip, bottom of the pile first. */
private fun cards(text: String) = text.split(" ").filter { it.isNotEmpty() }.map { card ->
    when (card) {
        "W" -> ColorCard(CardSign.WILD)
        "S" -> ColorCard(CardSign.SKIP)
        else -> ColorCard(CardSign.NUMBER, card.drop(1).toInt(), CardColor.entries.single { it.name.first() == card.first() })
    }
}

/** Seat a is in turn. */
class Phase10Test {
    private val a = Seat(0)
    private val b = Seat(1)
    private val c = Seat(2)

    /** Two sets of three. */
    private val one = "R7 B7 G7 R9 B9 G9"

    /** With [phases] for each seat to make, and the first seat's card drawn. */
    private fun game(vararg hands: String, phases: List<Int> = hands.map { 1 }, pile: String = "R1", stock: String = "G1 G2 G3 G4", rules: Rules = Rules.DEFAULT) =
        Phase10.deal(hands.map(::cards), cards(stock), cards(pile), phases.map { it - 1 }, rules).copy(drawn = true)

    private fun Phase10State.moves(seat: Seat? = turn) = Phase10.legalMoves(this, seat!!)

    private fun Phase10State.making(move: Move, seat: Seat? = turn) = Phase10.making(this, seat!!, move)

    private fun Phase10State.drawing(from: PileId = deck) = making(Move.Flip(from, hand(turn!!)))

    private fun Phase10State.play(text: String, to: PileId): Move.Play {
        val held = table[hand(turn!!)].toMutableList<ColorCard?>()
        val positions = cards(text).map { card -> held.indexOf(card).also { held[it] = null } }

        return moves().filterIsInstance<Move.Play>().single { it.positions == positions.sorted() && it.to == to }
    }

    private fun Phase10State.playing(text: String, to: PileId = discard) = making(play(text, to))

    /** With [text] laid by the seat in turn, its parts split by a bar. */
    private fun Phase10State.laying(text: String) = text.split(" | ").foldIndexed(this) { index, state, part -> state.playing(part, place(turn!!, index)) }

    /** What the seat in turn may lay in [to]. */
    private fun Phase10State.plays(to: PileId): Set<String> =
        moves().filterIsInstance<Move.Play>().filter { it.to == to }.map { play -> play.positions.joinToString(" ") { said(table[hand(turn!!)][it]) } }.toSet()

    private fun said(card: ColorCard) = if (card.sign == CardSign.NUMBER) "${card.color!!.name.first()}${card.number}" else card.sign.name.take(1)

    private fun Phase10State.assertPile(text: String, pile: PileId) = assertEquals(text, table[pile].joinToString(" ", transform = ::said))

    private fun Phase10State.assertTold(text: String, seat: Seat? = null, sound: Sound? = null) = assertEquals(Notice(text, seat, sound), Phase10.notice(this, a))

    private fun Phase10State.facts(of: Seat, to: Seat = of) = Phase10.facts(this, to).filter { of in it.seats }.map { "${it.label} ${it.value}".trim() }

    private fun Phase10State.scoring(vararg points: Int) = copy(scores = seats(points.size).associate { setOf(it) to points[it.index] })

    private fun Phase10State.points() = seats(made.size).map { scores.getValue(setOf(it)) }

    /** Seats a and b have both made the last phase, which c was on too, and the hand is over. */
    private val finished = game("R7 B7 G7 Y7 R7 R9 B9 G9 R1 R2", "R8 B8 G8 Y8 R8 R3 B3 G3 B1", "", phases = listOf(10, 10, 10))
        .laying("R7 B7 G7 Y7 R7 | R9 B9 G9").playing("R1").drawing().laying("R8 B8 G8 Y8 R8 | R3 B3 G3").copy(turn = null)

    private fun shortfall(phase: Int, text: String) = Phase.all[phase - 1].shortfall(cards(text))

    @Test
    fun theDeckHas108Cards() {
        assertEquals(mapOf(CardSign.NUMBER to 96, CardSign.WILD to 8, CardSign.SKIP to 4), Phase10.cards.groupingBy { it.sign }.eachCount())
        assertEquals(setOf(2), Phase10.cards.filter { it.sign == CardSign.NUMBER }.groupingBy { it }.eachCount().values.toSet())
    }

    @Test
    fun everyoneIsDealtTenAndAnotherSeatStartsEachHand() {
        val first = Phase10.start(6, Rules.DEFAULT, seed = 1)
        assertEquals(List(6) { 10 } to 1, seats(6).map { first.table[hand(it)].size } to first.table[discard].size)
        assertEquals(a, first.turn)

        val second = first.copy(turn = null).making(nextHand, c)
        assertEquals(b, second.turn)
        assertEquals(List(6) { 10 }, seats(6).map { second.table[hand(it)].size })
    }

    @Test
    fun thePhasesAreInTheOrderTheyAreMade() {
        val said = "2 sets of 3, set of 3 + run of 4, set of 4 + run of 4, run of 7, run of 8, run of 9, 2 sets of 4, 7 of one color, set of 5 + set of 2, set of 5 + set of 3"

        assertEquals(said, Phase.all.joinToString())
    }

    @Test
    fun aTurnStartsWithACardFromTheDeckOrTheDiscards() {
        val start = game("R1", "B1", pile = "R5").copy(drawn = false)
        assertEquals(listOf(Move.Flip(deck, hand(a)), Move.Flip(discard, hand(a))), start.moves())
        assertTrue(start.moves(b).isEmpty())

        start.drawing().run { assertPile("R1 G4", hand(a)) }
        start.drawing().assertTold("draws a card", a)
        start.drawing(discard).run { assertPile("R1 R5", hand(a)) }
        start.drawing(discard).assertTold("takes the red 5", a)
    }

    @Test
    fun aWildMayBeTakenFromTheDiscardsButNotASkip() {
        assertEquals(2, game("R1", "B1", pile = "W").copy(drawn = false).moves().size)
        assertEquals(listOf(Move.Flip(deck, hand(a))), game("R1", "B1", pile = "R5 S").copy(drawn = false).moves())
    }

    @Test
    fun aDiscardEndsTheTurn() {
        val next = game("R1 R2", "B1").playing("R2")

        next.assertPile("R1 R2", discard)
        next.assertTold("discards a red 2", a)
        assertEquals(b to false, next.turn to next.drawn)
    }

    @Test
    fun theDiscardsAreShuffledIntoANewDeckButForTheLast() {
        val drawn = game("R1", "B1", pile = "R5 R6 R7", stock = "G1").copy(drawn = false).drawing()

        drawn.assertPile("R7", discard)
        assertEquals(cards("R5 R6").toSet(), drawn.table[deck].toSet())
        drawn.assertTold("The discards are shuffled into a new deck")
        assertEquals(a to true, drawn.turn to drawn.drawn)
    }

    @Test
    fun aPhaseIsLaidAPartAtATime() {
        val half = game("$one R1 R2", "B1").playing("R7 B7 G7", place(a, 0))
        half.assertTold("lays a set of 3", a)
        assertEquals(listOf("R9 B9 G9").toSet(), half.plays(place(a, 1)))

        val whole = half.playing("R9 B9 G9", place(a, 1))
        whole.assertPile("R7 B7 G7", place(a, 0))
        whole.assertPile("R9 B9 G9", place(a, 1))
        whole.assertPile("R1 R2", hand(a))
        whole.assertTold("makes phase 1!", a, Sound.CHEER)
        assertEquals(a, whole.turn)
    }

    @Test
    fun noPartIsLaidWithoutTheRest() {
        val short = listOf(
            game("R7 B7 G7 R9 B9 R1", "B1"),
            // One of the fives would have to be in both
            game("R5 B5 G5 R4 R6 R7 R12", "B1", phases = listOf(2, 1)),
        )

        short.forEach { assertTrue(it.plays(place(a, 0)).isEmpty() && it.plays(place(a, 1)).isEmpty()) }
    }

    @Test
    fun aPlayerHalfwayThroughAPhaseMayOnlyLayTheRestOrUndoThat() {
        val half = game("$one R1", "B1").playing("R7 B7 G7", place(a, 0))
        assertEquals(setOf(undo, half.play("R9 B9 G9", place(a, 1))), half.moves().toSet())

        val back = half.making(undo)
        assertEquals(cards("$one R1").toSet(), back.table[hand(a)].toSet())
        assertEquals(game("$one R1", "B1").table[place(a, 0)], back.table[place(a, 0)])
        assertTrue(back.plays(discard).isNotEmpty() && back.plays(place(a, 0)).isNotEmpty())
    }

    @Test
    fun bothPartsOfAPhaseMayBeLaidFirst() {
        val state = game("R7 B7 G7 R1 R2 R3 R4 R12", "B1", phases = listOf(2, 1))

        assertEquals(setOf("R7 B7 G7"), state.plays(place(a, 0)))
        assertEquals(setOf("R1 R2 R3 R4"), state.plays(place(a, 1)))
        state.playing("R1 R2 R3 R4", place(a, 1)).playing("R7 B7 G7", place(a, 0)).assertTold("makes phase 2!", a, Sound.CHEER)
    }

    @Test
    fun theSameCardsGoWhereTheirPlayerSays() {
        val state = game("R5 B5 G5 R4 R6 R7 W R12", "B1", phases = listOf(2, 1))
        val ways = listOf("R5 B5 G5" to "R4 R6 R7 W", "R5 B5 W" to "G5 R4 R6 R7")

        for ((set, run) in ways) {
            val laid = state.playing(set, place(a, 0)).playing(run, place(a, 1))

            assertEquals(cards(set).toSet(), laid.table[place(a, 0)].toSet())
            assertEquals(cards(run).toSet(), laid.table[place(a, 1)].toSet())
        }
    }

    @Test
    fun cardsThatWouldDoForEitherPartAreAskedAbout() {
        val state = game("R7 W W W R1 R2 R3 R4 B7 G7 Y7", "B1", phases = listOf(2, 1))
        val snapshot = state.moves()
        val offer = Offer(Phase10.view(state, a), snapshot).run { listOf(0, 1, 2, 3).fold(this) { now, at -> Offer(Phase10.view(state, a), snapshot, now.touch(hand(a), at)) } }

        assertEquals(setOf(place(a, 0), place(a, 1)), offer.ready.keys)
    }

    @Test
    fun ofTwoSetsTheLargerIsWhatManyCardsAreFor() {
        val state = game("R7 B7 G7 Y7 W R9 B9 R7", "B1", phases = listOf(9, 1))

        assertTrue("R7 B7 G7 Y7 W" in state.plays(place(a, 0)))
        assertTrue(state.plays(place(a, 1)).all { it.split(" ").size < 5 })
        assertTrue("R9 B9" in state.plays(place(a, 1)))
    }

    @Test
    fun moreThanAPartNeedsMayBeLaidAtOnce() {
        game("R7 B7 G7 Y7 R9 B9 G9 R1", "B1").laying("R7 B7 G7 Y7 | R9 B9 G9").assertPile("R7 B7 G7 Y7", place(a, 0))
    }

    @Test
    fun theTwoSetsMayBeOfOneNumber() {
        game("R7 B7 G7 R7 B7 G7 R1", "B1").playing("R7 B7 G7", place(a, 0)).run { assertTrue(plays(place(a, 1)).isNotEmpty()) }
    }

    @Test
    fun aWildIsAnyNumberOrColor() {
        game("R7 W W R9 B9 W R1", "B1").laying("R7 W W | R9 B9 W").assertTold("makes phase 1!", a, Sound.CHEER)
        game("R1 R3 R5 R6 R8 W W W S", "B1", phases = listOf(5, 1)).laying("R1 R3 R5 R6 R8 W W W").assertPile("R1 W R3 W R5 R6 W R8", place(a, 0))
        game("R1 R3 R5 R6 R8 W W B1", "B1", phases = listOf(8, 1)).laying("R1 R3 R5 R6 R8 W W").assertPile("R1 R3 R5 R6 R8 W W", place(a, 0))
    }

    @Test
    fun noSetIsOfWildsAlone() {
        assertTrue(game("R7 B7 G7 Y7 R7 W W R1", "B1", phases = listOf(9, 1)).plays(place(a, 1)).none { it == "W W" })
    }

    @Test
    fun aSkipIsNoPartOfAPhase() {
        assertTrue(game("R7 B7 S R9 B9 G9 R1", "B1").plays(place(a, 1)).isEmpty())
    }

    @Test
    fun wildsAtTheEndOfARunGoOnTopUnlessItEndsAtTwelve() {
        game("R1 R4 R5 R6 R7 R8 W W", "B1", phases = listOf(4, 1)).laying("R4 R5 R6 R7 R8 W W").assertPile("R4 R5 R6 R7 R8 W W", place(a, 0))
        game("R1 R7 R8 R9 R10 R11 W W", "B1", phases = listOf(4, 1)).laying("R7 R8 R9 R10 R11 W W").assertPile("W R7 R8 R9 R10 R11 W", place(a, 0))
    }

    @Test
    fun aRunHasEachNumberOnce() {
        assertTrue(game("R1 R2 R3 R4 R5 R6 B6 R12", "B1", phases = listOf(4, 1)).plays(place(a, 0)).isEmpty())
        assertEquals(setOf("R1 R2 R3 R4 R5 R6 R7", "R1 R2 R3 R4 R5 B6 R7"), game("R1 R2 R3 R4 R5 R6 B6 R7", "B1", phases = listOf(4, 1)).plays(place(a, 0)))
    }

    @Test
    fun onlyAPlayerWhoseOwnPhaseIsLaidMayHit() {
        val laid = game("$one R1 R2", "Y7 B1").laying("R7 B7 G7 | R9 B9 G9").playing("R1").drawing()

        assertEquals(b, laid.turn)
        assertTrue(laid.plays(place(a, 0)).isEmpty())
    }

    @Test
    fun cardsAreAddedToAnyPhaseThatTheyFit() {
        // Seat a has made its own, and then seat b
        val start = game("$one R1 R2 R12", "R3 R4 R5 R6 R7 R8 W B2 Y9 R9 B9", phases = listOf(1, 4))
        val state = start.laying("R7 B7 G7 | R9 B9 G9").playing("R12").drawing().laying("R3 R4 R5 R6 R7 R8 W")

        assertEquals(setOf("B2"), state.plays(place(b, 0)).filter { it.split(" ").size == 1 }.toSet())
        assertEquals(setOf("Y9", "R9", "B9", "Y9 R9", "Y9 B9", "R9 B9", "Y9 R9 B9"), state.plays(place(a, 1)))
        assertTrue(state.plays(place(a, 0)).isEmpty())

        state.playing("B2", place(b, 0)).run {
            assertPile("B2 R3 R4 R5 R6 R7 R8 W", place(b, 0))
            assertTold("hits with a blue 2", b)
            assertEquals(b, turn)
        }
        state.playing("Y9 R9", place(a, 1)).assertTold("hits with a yellow 9 and a red 9", b)
    }

    @Test
    fun aRunIsAddedToAtBothEndsAtOnce() {
        val state = game("R4 R5 R6 R7 R8 R9 R10 R3 B2 R11 R12 Y1", "B1", phases = listOf(4, 1)).laying("R4 R5 R6 R7 R8 R9 R10")

        state.playing("B2 R3 R11", place(a, 0)).run {
            assertPile("B2 R3 R4 R5 R6 R7 R8 R9 R10 R11", place(a, 0))
            assertPile("R12 Y1", hand(a))
        }
        assertTrue("R12" !in state.plays(place(a, 0)))
    }

    @Test
    fun aWildIsAddedAtTheEndThatTheCardsWithItNeed() {
        val state = game("R4 R5 R6 R7 R8 R9 R10 R2 W R1 B12", "B1", phases = listOf(4, 1)).laying("R4 R5 R6 R7 R8 R9 R10")

        state.playing("R2 W", place(a, 0)).assertPile("R2 W R4 R5 R6 R7 R8 R9 R10", place(a, 0))
        state.playing("B12 W", place(a, 0)).assertPile("R4 R5 R6 R7 R8 R9 R10 W B12", place(a, 0))
        state.playing("W", place(a, 0)).assertPile("R4 R5 R6 R7 R8 R9 R10 W", place(a, 0))
    }

    @Test
    fun nothingIsAddedToAFullRun() {
        val state = game("R1 R2 R3 R4 R5 R6 R7 R8 R9 R10 R11 R12 W B1", "B1", phases = listOf(4, 1)).laying("R1 R2 R3 R4 R5 R6 R7 R8 R9 R10 R11 R12")

        assertTrue(state.plays(place(a, 0)).isEmpty())
    }

    @Test
    fun aSkipIsDiscardedAtThePlayerWhoThenMissesATurn() {
        val state = game("S R1", "B1", "G1")
        assertEquals(listOf(hand(b), hand(c), discard), state.moves().map { (it as Move.Play).to })

        val skipped = Phase10.play(state, a, state.play("S", hand(b)))
        skipped.assertPile("R1 S", discard)
        skipped.assertTold("gets skipped!", b, Sound.BUST)
        assertTrue("Skipped" in skipped.facts(b))

        val onward = checkNotNull(Phase10.onward(skipped))
        onward.assertTold("misses a turn", b)
        assertEquals(c, onward.turn)
        assertTrue("Skipped" !in onward.facts(b))
    }

    @Test
    fun aPlayerSkippedHasATurnBeforeTheyAreSkippedAgain() {
        val again = game("S S S R1", "B1").playing("S", hand(b)).drawing()
        assertEquals(a, again.turn)
        assertEquals(setOf(discard), again.moves().map { (it as Move.Play).to }.toSet())

        val turns = again.playing("R1").drawing().playing("B1").drawing()
        assertEquals(a, turns.turn)
        assertTrue(turns.plays(hand(b)).isNotEmpty())
    }

    @Test
    fun aSkipTurnedUpFirstSkipsWhoeverWouldStart() {
        val seed = (1L..1000L).first { Phase10.start(3, Rules.DEFAULT, it).table[discard].single().isSkip }
        val start = Phase10.start(3, Rules.DEFAULT, seed)

        start.assertTold("The first card is a skip!")
        assertEquals(b, checkNotNull(Phase10.onward(start)).turn)
    }

    @Test
    fun theLastCardMayBeASkipWhichThenSkipsNobody() {
        val out = game("$one S", "B1", "G1").laying("R7 B7 G7 | R9 B9 G9").playing("S")

        out.assertTold("goes out!", a, Sound.CHEER)
    }

    @Test
    fun aPlayerGoesOutByADiscardOrByAHit() {
        game("$one R1", "B1").laying("R7 B7 G7 | R9 B9 G9").playing("R1").assertTold("goes out!", a, Sound.CHEER)
        game("$one Y9", "B1").laying("R7 B7 G7 | R9 B9 G9").playing("Y9", place(a, 1)).assertTold("goes out!", a, Sound.CHEER)
        game(one, "B1").laying("R7 B7 G7 | R9 B9 G9").assertTold("goes out!", a, Sound.CHEER)
    }

    @Test
    fun theOthersScoreWhatTheyHoldForAllToSee() {
        val out = game("$one R1", "B1 B9 B10 B12 S W", "G5").scoring(5, 10, 0).laying("R7 B7 G7 | R9 B9 G9").playing("R1")

        assertEquals(listOf(5, 10 + 5 + 5 + 10 + 10 + 15 + 25, 5), out.points())
        assertEquals(listOf("Made phase 1", "Points 5 (+0)"), out.facts(a))
        assertEquals(listOf("Still on phase 1", "Points 80 (+70)"), out.facts(b))
        assertEquals(cards("B1 B9 B10 B12 S W"), Phase10.view(out, a).piles.single { it.id == hand(b) }.pieces)
        assertEquals(listOf(nextHand), out.moves(c))
    }

    @Test
    fun whoeverMadeTheirPhaseIsOnToTheNext() {
        val out = game("$one R1", "B1", phases = listOf(1, 1)).laying("R7 B7 G7 | R9 B9 G9").playing("R1")
        val next = out.making(nextHand, b)

        assertEquals(listOf(1, 0), next.made)
        assertEquals(listOf("Phase 2", "0 pts", "set of 3 + run of 4"), next.facts(a, to = b))
        assertTrue(Phase10.view(next, a).piles.any { it.label == "Run of 4" })
    }

    @Test
    fun aPlayerSeesWhereToLayTheirOwnPhaseAndWhatTheOthersHaveLaid() {
        fun Phase10State.places(seat: Seat) = Phase10.view(this, seat).piles.map { it.id }.filter { it.seat == null } - deck - discard

        val state = game("$one R1 R2", "B1", phases = listOf(1, 4))
        assertEquals(listOf(place(a, 0), place(a, 1)), state.places(a))
        assertEquals(listOf(place(b, 0)), state.places(b))

        val laid = state.laying("R7 B7 G7 | R9 B9 G9")
        assertEquals(listOf(place(a, 0), place(a, 1)), laid.places(a))
        assertEquals(listOf(place(a, 0), place(a, 1), place(b, 0)), laid.places(b))
    }

    @Test
    fun aPlayerAloneIsToldHowManyCardsTheyAreShort() {
        val state = game("R7 B7 R9 B9 R1", "B7 B9 B3 R3 R8 W W", "$one R1")
        val secrets = seats(3).map { seat -> Phase10.facts(state, seat).filter { it.isSecret } }

        assertEquals(listOf("2 cards short" to a, "1 card short" to b, "Ready to lay" to c).map { (said, seat) -> listOf(Fact(said, seats = setOf(seat), isSecret = true)) }, secrets)
    }

    @Test
    fun aPhaseIsShortOfWhatNoCardAndNoWildMakesUp() {
        assertEquals(0, shortfall(1, "R7 B7 G7 R7 B7 G7"))
        assertEquals(1, shortfall(1, "R7 B7 G7 R9 B9 R1"))
        assertEquals(2, shortfall(2, "R5 B5 R4 R6 R7 R12"))
        assertEquals(0, shortfall(2, "R5 B5 R4 R6 R7 R12 W W"))
        assertEquals(2, shortfall(4, "R1 R2 R4 R6 R7 S S"))
        assertEquals(3, shortfall(8, "R1 R2 R4 R6 B7 G1"))
    }

    @Test
    fun wildsAloneAreNoPartOfAPhaseHoweverMany() {
        assertEquals(2, shortfall(1, "W W W W W W"))
        assertEquals(1, shortfall(1, "R7 W W W W W"))
        assertEquals(1, shortfall(2, "R4 W W W W W W"))
        assertEquals(0, shortfall(2, "R4 R5 W W W W W"))
    }

    @Test
    fun nothingIsLaidThatLeavesOnlyWildsForTheRest() {
        val state = game("R7 B7 G7 Y7 R7 W W S S", "B1", phases = listOf(9, 1))

        assertTrue("R7 B7 G7 Y7 R7" !in state.plays(place(a, 0)))
        assertTrue("R1 R2 R3 R4 R5 R6 R7 R8" !in game("R1 R2 R3 R4 R5 R6 R7 R8 W W W", "B1", phases = listOf(2, 1)).plays(place(a, 1)))
        state.laying("R7 B7 G7 Y7 W | R7 W").assertTold("makes phase 9!", a, Sound.CHEER)
    }

    @Test
    fun theFirstToMakeTheLastPhaseWinsOnceTheHandIsOver() {
        val last = game("R7 B7 G7 Y7 R7 R9 B9 G9 R1", "B1", "G1", phases = listOf(10, 10, 3)).scoring(200, 0, 0)
        val laid = last.laying("R7 B7 G7 Y7 R7 | R9 B9 G9")
        assertNull(Phase10.outcome(laid))
        laid.assertTold("finishes phase 10!", a, Sound.CHEER)

        val out = laid.playing("R1")
        assertEquals(Outcome(listOf(setOf(a), setOf(b), setOf(c))), Phase10.outcome(out))
        out.assertTold("wins the game", a, Sound.CHEER)
    }

    @Test
    fun ofSeveralWhoMakeTheLastPhaseTheFewestPointsWin() {
        assertEquals(Outcome(listOf(setOf(b), setOf(a), setOf(c))), Phase10.outcome(finished.scoring(20, 10, 5)))
        assertNull(Phase10.outcome(finished.scoring(10, 10, 5)))
    }

    @Test
    fun onlyThoseWhoTieForTheWinPlayOnAndWhoeverOfThemGoesOutWins() {
        val tied = finished.scoring(10, 10, 5).making(nextHand, a)
        tied.assertTold("A tie! Whoever goes out first wins")
        assertEquals(listOf(10, 10, 0), seats(3).map { tied.table[hand(it)].size })
        assertEquals(listOf("Sits out", "5 pts"), tied.facts(c))
        assertEquals(emptyList<PileId>(), Phase10.view(tied, c).piles.map { it.id } - setOf(deck, discard, hand(a), hand(b)))

        val last = game("R7 B7 G7 Y7 R7 R9 B9 G9 R1", "B1", "", phases = listOf(10, 10, 10)).copy(tied = setOf(a, b)).scoring(10, 10, 5)
        val laid = last.laying("R7 B7 G7 Y7 R7 | R9 B9 G9")
        assertEquals(Outcome(listOf(setOf(a), setOf(b), setOf(c))), Phase10.outcome(laid.playing("R1")))
        assertEquals(b, last.copy(turn = a).playing("R1").turn)
        assertEquals(a, last.copy(turn = a).playing("R1").drawing().playing("B1").turn)
    }

    @Test
    fun aShortGameIsOfFivePhases() {
        val rules = Rules.DEFAULT.with(Phase10.phasesOption, 5)
        val out = game("R1 R2 R3 R4 R5 R6 R7 R8 B1", "B1", phases = listOf(5, 5), rules = rules).laying("R1 R2 R3 R4 R5 R6 R7 R8").playing("B1")

        assertEquals(Outcome(listOf(setOf(a), setOf(b))), Phase10.outcome(out))
    }

    @Test
    fun aMatchKeepsToTheSeatInTurnWhileItMissesItsTurn() {
        val skipped = game("S R1", "B1", "G1").let { Phase10.play(it, a, it.play("S", hand(b))) }

        assertEquals(setOf(b), Phase10.waitingOn(skipped, emptySet()))
        assertEquals(setOf(a), Match.start(Phase10, 3, Rules.DEFAULT, seed = 1).toAct)
    }
}
