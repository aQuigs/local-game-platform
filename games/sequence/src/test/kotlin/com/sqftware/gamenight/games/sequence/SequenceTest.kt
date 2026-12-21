package com.sqftware.gamenight.games.sequence

import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.cards.pack
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.seats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SequenceTest : GameContract<SequenceState>(Sequence) {
    private val ann = Seat(0)
    private val bob = Seat(1)

    /** Ann's turn with this hand, and chips on these squares, as "a1 b2". */
    private fun turn(hand: String, blue: String = "", green: String = "", deck: String = "2S 3S 4S", sides: Int = 2, players: Int = 2, discarded: String = "") =
        Sequence.deal(listOf(cards(hand)) + List(players - 1) { cards("KC") }, cards(deck), sides, discarded = cards(discarded))
            .copy(chips = squares(blue).associateWith { Side.BLUE } + squares(green).associateWith { Side.GREEN })

    private fun squares(text: String) = text.split(" ").filter { it.isNotEmpty() }.map { name -> Square(name[0] - 'a', name.drop(1).toInt() - 1) }

    private fun SequenceState.places(at: Int = 0) = Sequence.legalMoves(this, turn).filterIsInstance<Move.Play>().filter { it.positions == listOf(at) }.map { it.to.name }.sorted()

    private fun SequenceState.play(place: String, at: Int = 0) = Sequence.play(this, turn, Move.Play(Sequence.hand(turn), listOf(at), PileId(place)))

    private fun SequenceState.making(place: String, at: Int = 0) = Sequence.making(this, turn, Move.Play(Sequence.hand(turn), listOf(at), PileId(place)))

    /** Fives are made one chip at a time, each put on by a wild jack. */
    private fun fives(vararg lines: String) = lines.fold(turn("JC")) { state, line ->
        squares(line).fold(state) { now, square -> now.copy(table = turn("JC").table, turns = 0, step = Step.PLAY).play(square.name) }
    }

    private fun SequenceState.locked() = fives.map { five -> five.squares.sortedWith(compareBy({ it.column }, { it.row })).joinToString(" ") { it.name } }

    private fun SequenceState.winners() = Sequence.outcome(this)?.places?.first()

    @Test
    fun theMatHasEveryCardButTheJacksTwiceAndFourFreeCorners() {
        assertEquals(pack(decks = 2).filterNot { it.rank == Rank.JACK }.groupingBy { it }.eachCount(), Sequence.spaces.values.groupingBy { it }.eachCount())
        assertEquals(listOf("a1", "a10", "j1", "j10"), (0..99).map { Square(it / 10, it % 10) }.filter { it !in Sequence.spaces }.map { it.name })
    }

    @Test
    fun theCardsAreWhereTheyArePrinted() {
        assertEquals(cards("6D 7D 8D 9D 10D QD KD AD"), (0..9).mapNotNull { Sequence.spaces[Square(it, 9)] })

        val ace = Sequence.view(turn("2S"), ann).piles.single { it.label == "A♣" && (it.place as PilePlace.Cell).row < 50 && (it.place as PilePlace.Cell).column > 80 }
        assertEquals(bare(91, 16, 10, 15), ace.place)
    }

    @Test
    fun aCardGoesOnEitherOfItsSpacesAndAnotherIsDrawnForIt() {
        val start = turn("2S KH")
        assertEquals(listOf("d9", "i1"), start.places())

        val played = start.making("d9")
        assertEquals(Side.BLUE, played.chips[Square(3, 8)])
        assertEquals(cards("KH 4S"), played.table[Sequence.hand(ann)])
        assertEquals(cards("2S"), played.table[Sequence.discards])
        assertEquals(bob, played.turn)
        assertEquals(listOf("i1"), played.copy(turns = 2, table = start.table).places())
    }

    @Test
    fun turnsGoAroundTheTableWhicheverSideSitsFirst() {
        for (teams in listOf(listOf(1, 0, 1, 0), listOf(2, 0, 1, 2, 0, 1))) {
            val state = Sequence.teamed(turn("2S", sides = teams.distinct().size, players = teams.size), teams)

            assertEquals(seats(teams.size), teams.indices.map { state.copy(turns = it).turn })
        }
    }

    @Test
    fun aTwoEyedJackGoesOnAnyOpenSpace() {
        for (jack in listOf("JC", "JD")) {
            val places = turn(jack, blue = "b2", green = "c3").places()

            assertEquals(94, places.size)
            assertTrue(places.none { it in listOf("b2", "c3", "a1", "a10", "j1", "j10") })
        }
    }

    @Test
    fun aOneEyedJackTakesAnOpponentsChipOffThatIsInNoFive() {
        val locked = squares("b2 c2 d2 e2 f2").toSet()

        for (jack in listOf("JH", "JS")) {
            val state = turn(jack, blue = "h8", green = "b2 c2 d2 e2 f2 c3").copy(fives = listOf(Five(Side.GREEN, locked)))
            assertEquals(listOf("c3"), state.places())

            val taken = state.making("c3")
            assertTrue(taken.isOpen(Square(2, 2)))
            assertEquals(cards(jack), taken.table[Sequence.discards])
            assertEquals(bob, taken.turn)
            assertEquals(Glow.MOVED, Sequence.view(taken, ann).piles.single { it.id == PileId("c3") }.glow[0])
        }
    }

    @Test
    fun aCardIsSetAsideForASpaceAsLongAsThatCanTakeIt() {
        fun SequenceState.setAside(by: Seat = bob) = Sequence.premoves(this, by).map { (it.first as Move.Play).to.name }.sorted()
        fun waiting(hand: String) = Sequence.deal(listOf(cards("2S"), cards(hand)), cards("3S 4S"))

        assertEquals(listOf("d9", "i1"), waiting("2S").setAside())
        assertEquals("one that Ann takes", listOf("i1"), waiting("2S").play("d9").setAside())
        assertEquals("only her chips come off", listOf("c3"), waiting("JH").copy(chips = turn("2S", blue = "c3", green = "b2").chips).setAside())
        assertEquals("nor on its own turn", emptyList<String>(), waiting("2S").setAside(by = ann))
    }

    @Test
    fun fiveGoAnyWayAndACornerCountsForEveryone() {
        for (line in listOf("c3 d3 e3 f3 g3", "c3 c4 c5 c6 c7", "c3 d4 e5 f6 g7", "g3 f4 e5 d6 c7", "b1 c1 d1 e1", "b9 c8 d7 e6", "j9 j8 j7 j6")) {
            val made = fives(line)

            assertEquals(line, 1, made.fives.size)
            assertTrue(line, made.fives.single().squares.containsAll(squares(line)))
            assertEquals(line, "makes a sequence!", made.notice?.text)
            assertNull(line, made.winners())
            assertEquals(line, squares(line).size, Sequence.view(made, ann).piles.count { it.glow[0] == Glow.WON })
        }
        assertEquals(emptyList<Five>(), fives("c3 d3 e3 f3").fives)

        val others = Sequence.deal(listOf(cards("KC"), cards("JC")), cards("2S")).copy(turns = 1, chips = squares("b1 c1 d1").associateWith { Side.GREEN })
        assertEquals(Side.GREEN, others.play("e1").fives.single().side)
    }

    @Test
    fun twoFivesOfASideShareOneSpaceAtMost() {
        val crossed = fives("c3 d3 e3 f3 g3", "c4 c5 c6 c7")
        assertEquals(listOf("c3 d3 e3 f3 g3", "c3 c4 c5 c6 c7"), crossed.locked())
        assertEquals(setOf(ann), crossed.winners())

        for (longer in 1..3) {
            val long = fives("b3 c3 d3 e3 f3", "g3 h3 i3".split(" ").take(longer).joinToString(" "))

            assertEquals(listOf("b3 c3 d3 e3 f3"), long.locked())
            assertNull(long.winners())
            assertEquals(squares("g3 h3 i3").take(longer).map { it.name }, long.copy(turns = 1, step = Step.PLAY, table = Sequence.deal(listOf(cards("KC"), cards("JH")), cards("2S")).table).places())
        }
    }

    @Test
    fun nineInARowAreTwoFivesWhicheverOfThemMadeOneFirst() {
        for ((first, then) in listOf("b3 c3 d3 e3 f3" to "g3 h3 i3 j3", "d3 e3 f3 g3 h3" to "c3 b3 i3 j3", "c3 d3 e3 f3 g3" to "b3 h3 i3 j3")) {
            val long = fives(first, then)

            assertEquals(first, listOf("b3 c3 d3 e3 f3", "f3 g3 h3 i3 j3"), long.locked())
            assertEquals(first, "makes a sequence!", long.notice?.text)
            assertEquals(first, setOf(ann), long.winners())
        }
        assertEquals(listOf("a1 b1 c1 d1 e1", "f1 g1 h1 i1 j1"), fives("c1 d1 e1 f1 g1", "h1 i1 b1").locked())
    }

    @Test
    fun fourAndFourThatAreJoinedMakeTwoFivesAtOnce() {
        val joined = fives("b3 c3 d3 e3 g3 h3 i3 j3 f3")

        assertEquals(listOf("b3 c3 d3 e3 f3", "f3 g3 h3 i3 j3"), joined.locked())
        assertEquals("makes two sequences at once!", joined.notice?.text)
        assertEquals(setOf(ann), joined.winners())
        assertEquals(2, fives("b3 c3 d3 e3 f4 f5 f6 f7 f3").fives.size)
    }

    @Test
    fun sixToEightThatAreJoinedAtOnceAreOneFiveWithTheNewChipInIt() {
        val joined = fives("b3 c3 d3 f3 g3 h3 e3")

        assertEquals(1, joined.fives.size)
        assertTrue(Square(4, 2) in joined.fives.single().squares)
    }

    @Test
    fun aDeadCardIsTurnedInOnceATurnAndThenTheSeatPlays() {
        val start = turn("2S 2S 5H", green = "d9 i1", deck = "9D 8D")
        assertEquals(listOf("discard"), start.places())

        val replaced = start.making("discard")
        assertEquals(ann, replaced.turn)
        assertEquals(cards("2S 5H 8D"), replaced.table[Sequence.hand(ann)])
        assertEquals(emptyList<String>(), replaced.places())
        assertEquals(2, replaced.places(at = 1).size)

        assertTrue(!replaced.making(replaced.places(at = 1).first(), at = 1).hasTurnedIn)
    }

    @Test
    fun aSeatWithNothingToPlayPasses() {
        val jack = turn("JH")
        assertEquals("a jack with no chip to take is dead", listOf("discard"), jack.places())

        val stuck = turn("2S JS", blue = "d9 i1", deck = "2S 2S").making("discard")
        assertEquals(listOf(Sequence.pass), Sequence.legalMoves(stuck, ann))

        val passed = Sequence.making(stuck, ann, Sequence.pass)
        assertEquals(bob, passed.turn)
        assertEquals(2, passed.table[Sequence.hand(ann)].size)
    }

    @Test
    fun theDiscardsAreShuffledIntoANewDeckOnceThatIsEmpty() {
        val state = turn("2S", deck = "", discarded = "3H 4H 5H").play("d9")
        val shuffled = checkNotNull(Sequence.onward(state))

        assertEquals(cards("2S 3H 4H 5H").toSet(), shuffled.table[Sequence.deck].toSet())
        assertEquals(emptyList<Card>(), shuffled.table[Sequence.discards])
        assertEquals(listOf(1, 3), checkNotNull(Sequence.onward(shuffled)).table.let { listOf(it[Sequence.hand(ann)].size, it[Sequence.deck].size) })
    }

    @Test
    fun sidesTakeTurnsAndSoDoTheSeatsOfEach() {
        fun order(players: Int, rules: Rules = Rules.DEFAULT) = Sequence.start(players, rules, seed = 1).let { start -> (0 until players * 2).map { start.copy(turns = it).turn.index } }

        assertEquals(listOf(0, 1, 2, 3, 4, 1, 0, 3, 2, 1), order(5))
        for (players in listOf(6, 9, 12)) assertEquals((0 until players).toList() * 2, order(players))
        assertEquals((0..5).toList() * 2, order(6, Rules.DEFAULT.with(Sequence.threeSides, true)))

        for (players in listOf(5, 7, 11)) {
            val start = Sequence.start(players, Rules.DEFAULT, seed = 1)
            val round = (0 until players * 2 * players).map { start.copy(turns = it) }

            assertTrue(round.zipWithNext().all { (one, next) -> one.side != next.side })
            assertEquals(seats(players).toSet(), round.map { it.turn }.toSet())
        }
    }

    private operator fun <T> List<T>.times(count: Int) = List(count) { this }.flatten()

    @Test
    fun handsAndSidesAreByHowManyPlay() {
        val three = Rules.DEFAULT.with(Sequence.threeSides, true)
        fun start(players: Int, rules: Rules = Rules.DEFAULT) = Sequence.start(players, rules, seed = 1)

        assertEquals(listOf(7, 6, 6, 6, 5, 5, 4, 4, 3, 3, 3), (2..12).map { start(it).table[Sequence.hand(ann)].size })
        assertEquals(listOf(3, 9), (2..12).filter { start(it).sides == 3 })
        assertEquals(listOf(3, 6, 9, 12), (2..12).filter { start(it, three).sides == 3 })
        assertEquals(seats(5).toSet(), (1L..60L).map { Sequence.start(5, Rules.DEFAULT, it).turn }.toSet())
    }

    @Test
    fun oneFiveWinsForATeamOfThreeSides() {
        val won = turn("JC", blue = "c3 d3 e3 f3", sides = 3, players = 9).play("g3")

        assertEquals(setOf(0, 3, 6).map(::Seat).toSet(), won.winners())
        assertEquals("Blue wins the game", Sequence.view(won, ann).notice?.text)
        assertEquals(listOf("🔵", "🟢", "🔴") * 3, Sequence.view(won, ann).facts.map { it.label })
    }

    @Test
    fun aFullBoardGoesToWhoeverHasTheMostFives() {
        val all = Sequence.spaces.keys.associateWith { Side.BLUE }
        val full = turn("2S").copy(chips = all)
        assertEquals(setOf(ann, bob), full.winners())
        assertEquals("The board is full. It's a tie", Sequence.view(full, ann).notice?.text)

        assertEquals(setOf(bob), full.copy(fives = listOf(Five(Side.GREEN, squares("b2 c2 d2 e2 f2").toSet()))).winners())
    }
}
