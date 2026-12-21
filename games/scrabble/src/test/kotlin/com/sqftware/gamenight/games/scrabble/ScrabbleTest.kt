package com.sqftware.gamenight.games.scrabble

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.LetterTile
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.matchFrom
import com.sqftware.gamenight.table.mayResign
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.resigning
import com.sqftware.gamenight.table.results
import com.sqftware.gamenight.table.sensibleMove
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScrabbleTest : GameContract<ScrabbleState>(Scrabble) {
    private val ann = Seat(0)
    private val bea = Seat(1)
    private val cal = Seat(2)
    private val challenged = Rules.DEFAULT.with(Scrabble.wrongOption, Scrabble.CHALLENGED)

    override val seeds = 1L..2L

    override val statsBeyondRandomPlay = setOf("All seven laid")

    /** Puts tiles next to each other, so that they happen to be words, as most would not be anywhere on the board. */
    override fun choose(snapshot: Snapshot, random: Random): Move {
        val taken = snapshot.view.piles.filter { it.id.seat == null && it.pieces.isNotEmpty() }.map { it.id.name } + "h8"
        val near = snapshot.moves.filterIsInstance<Move.Play>().filter { it.from.seat != null && it.to != Scrabble.bag && it.to.name.beside().any(taken::contains) }
        val skip = snapshot.moves.firstOrNull { it == Scrabble.exchange || it == Scrabble.pass }
        val finish = snapshot.moves.firstOrNull { it is Move.Say && it.word.startsWith("Play for") }

        return when {
            skip != null && random.nextInt(3) == 0 -> skip
            finish != null -> if (random.nextBoolean()) finish else Scrabble.takeBack
            near.isEmpty() || random.nextInt(3) == 0 -> Scrabble.takeBack.takeIf { it in snapshot.moves && random.nextBoolean() } ?: checkNotNull(snapshot.sensibleMove(random))
            else -> near.random(random).run { copy(positions = listOf(positions.random(random))) }
        }
    }

    private fun String.beside() = square(this).run { listOf(this, toward(1, 0), toward(-1, 0), toward(0, 1), toward(0, -1)) }.map { it.name }

    private fun square(name: String) = Square(name.first() - 'a', name.drop(1).toInt() - 1)

    /** A `?` is a blank. */
    private fun tiles(letters: String) = letters.map { letter -> Scrabble.TILES.first { it.letter == letter.takeIf { it != '?' } } }

    private fun dealt(anns: String, beas: String = "DOGDOGS", bag: String = "EEEEEEEEEE", rules: Rules = Rules.DEFAULT) =
        Scrabble.start(2, rules, seed = 0).copy(turn = ann, racks = mapOf(ann to tiles(anns), bea to tiles(beas)), bag = tiles(bag))

    private fun ScrabbleState.say(move: Move, by: Seat = turn) = Scrabble.play(this, by, move)

    /** Letter by letter from one square on, past those that are there already. */
    private fun ScrabbleState.lay(letters: String, from: String, isDown: Boolean = false): ScrabbleState {
        val line = (sequenceOf(square(from)) + if (isDown) square(from).line(0, -1) else square(from).line(1, 0)).filter { it !in board }

        return letters.asSequence().zip(line).fold(this) { state, (letter, square) ->
            val rack = state.racks.getValue(turn)

            state.say(Move.Play(Scrabble.rack(turn), listOf(rack.indexOf(tiles("$letter").single())), square.pile, most = 1))
        }
    }

    private fun ScrabbleState.ended() = generateSequence(this, Scrabble::onward).last()

    private val ScrabbleState.moves get() = Scrabble.legalMoves(this, turn)

    private val ScrabbleState.plays get() = moves.filterIsInstance<Move.Say>().filter { it.word.startsWith("Play for") }

    private val ScrabbleState.points get() = scores.mapKeys { it.key.single() }

    @Test
    fun theFirstWordGoesOverTheStarWhichCountsItTwice() {
        val dealt = dealt("CATSEEE")

        assertEquals(emptyList<Move>(), dealt.lay("CAT", "a1").plays)
        assertEquals(emptyList<Move>(), dealt.lay("A", "h8").plays)

        val played = dealt.lay("CAT", "g8").say(Scrabble.playFor(10))
        assertEquals(mapOf(ann to 10, bea to 0), played.points)
        assertEquals(7, played.racks.getValue(ann).size)
        assertEquals(bea, played.turn)
    }

    @Test
    fun everyWordMadeOrAddedToScoresButItsSquaresCountOnce() {
        val cat = dealt("CATSEEE", beas = "SOXXXXX").lay("CAT", "g8").say(Scrabble.playFor(10))

        val laid = cat.lay("SO", "j8", isDown = true)

        // CATS for 6 and SO for 2, with nothing more for the star
        assertEquals(listOf(Scrabble.playFor(8)), laid.plays)
        assertEquals("plays SO for 8", laid.say(Scrabble.playFor(8)).said?.text)
    }

    @Test
    fun tilesLieInOneLineWithNoGapAndJoinTheRest() {
        val cat = dealt("CATSEEE", beas = "SOOXXXX").lay("CAT", "g8").say(Scrabble.playFor(10))

        assertEquals("apart", emptyList<Move>(), cat.lay("SO", "a1").plays)
        assertEquals("with a gap", emptyList<Move>(), cat.lay("S", "j8").lay("O", "l8").plays)
        assertEquals(listOf("Join the other words", "Leave no gaps"), listOf(cat.lay("SO", "a1"), cat.lay("S", "j8").lay("O", "l8")).map { Scrabble.view(it, bea).ask })
        assertFalse("out of line", cat.lay("SO", "j8").moves.any { it is Move.Play && it.from == Scrabble.rack(bea) && it.to == PileId("j7") })
    }

    @Test
    fun allSevenTilesScoreFiftyMore() {
        assertEquals(listOf(Scrabble.playFor(64)), dealt("RETAINS").lay("RETAINS", "e8").plays)
    }

    @Test
    fun aBlankIsALetterForNoPointsUntilItIsTakenBack() {
        val laid = dealt("CA?SEEE").lay("CA?", "g8")
        assertEquals(26, laid.moves.count { it is Move.Say && it.word.length == 1 })
        assertTrue(Scrabble.view(laid, ann).hasKeyboard)
        assertFalse(Scrabble.view(laid, bea).hasKeyboard)

        val named = laid.say(Move.Say("T"))
        assertEquals(listOf(Scrabble.playFor(8)), named.plays)
        assertTrue(LetterTile.BLANK in named.say(Move.Play(PileId("i8"), listOf(0), Scrabble.rack(ann))).racks.getValue(ann))
    }

    @Test
    fun whatIsNotAWordCanBeChangedOrCostsTheTurn() {
        val tried = dealt("CATSEEE").lay("TAC", "g8").say(Scrabble.playFor(10))
        assertEquals("tries TAC, which isn't a word", tried.said?.text)
        assertEquals(listOf(Scrabble.playFor(10)), tried.plays)

        val strict = dealt("CATSEEE", rules = Rules.DEFAULT.with(Scrabble.wrongOption, Scrabble.LOST)).lay("TAC", "g8").say(Scrabble.playFor(10))
        assertEquals(bea to 7, strict.turn to strict.racks.getValue(ann).size)
        assertEquals(0, strict.points[ann])
    }

    private val three = Scrabble.start(3, challenged, seed = 0).run { copy(turn = ann, racks = racks + (ann to tiles("CATSEEE"))) }

    @Test
    fun whatIsPlayedCountsOnceEveryoneElseAcceptsItWordOrNot() {
        val played = three.lay("TAC", "g8").say(Scrabble.playFor(10))
        val answers = listOf(Scrabble.challenge, Scrabble.accept)

        assertEquals("plays TAC for 10", played.said?.text)
        assertEquals(listOf(emptyList(), answers, answers), listOf(ann, bea, cal).map { Scrabble.legalMoves(played, it) })

        val one = played.say(Scrabble.accept, by = bea)
        assertEquals(listOf(emptyList(), emptyList(), answers), listOf(ann, bea, cal).map { Scrabble.legalMoves(one, it) })
        assertEquals(0, one.points[ann])

        val all = one.say(Scrabble.accept, by = cal)
        assertEquals(10 to bea, all.points[ann] to all.turn)
    }

    private fun challenging(word: String) = dealt("CATSEEE", rules = challenged).lay(word, "g8").say(Scrabble.playFor(10)).say(Scrabble.challenge, by = bea)

    @Test
    fun aWordThatIsNotOneComesBackAndLosesTheTurnOnceChallenged() {
        val caught = challenging("TAC")

        assertEquals("challenges TAC, which isn't a word", caught.said?.text)
        assertEquals(emptyMap<Square, LetterTile>(), caught.board + caught.laid)
        assertEquals(0 to 7, caught.points[ann] to caught.racks.getValue(ann).size)
        assertEquals(bea, caught.turn)
        assertTrue(Scrabble.exchange in caught.moves)
    }

    @Test
    fun whoeverIsWrongToChallengeMissesTheirNextTurnAndNoMore() {
        val wrong = challenging("CAT")

        assertEquals("challenges CAT, which is a word, and misses a turn", wrong.said?.text)
        assertEquals(10 to ann, wrong.points[ann] to wrong.turn)
        assertEquals(bea, wrong.say(Scrabble.exchange).say(Scrabble.pass).turn)
    }

    @Test
    fun whoeverIsToMissATurnIsMarkedUntilItHasPassed() {
        val wrong = three.lay("CAT", "g8").say(Scrabble.playFor(10)).say(Scrabble.challenge, by = cal)
        val passed = wrong.say(Scrabble.exchange).say(Scrabble.pass)

        assertEquals(listOf(bea, ann), listOf(wrong, passed).map { it.turn })
        assertEquals(listOf(setOf(cal), emptySet()), listOf(wrong, passed).map { state -> Scrabble.view(state, ann).facts.filter { it.label == "Skipped" }.flatMapTo(mutableSetOf()) { it.seats } })
    }

    @Test
    fun theLastTilesCanBeChallengedBeforeTheyEndTheGame() {
        val last = dealt("TAC", beas = "QX", bag = "", rules = challenged).lay("TAC", "g8").say(Scrabble.playFor(10))

        val ends = listOf(last, last.say(Scrabble.challenge, by = bea), last.say(Scrabble.accept, by = bea)).map { it.end }
        assertEquals(listOf(null, null, End.PLAYED), ends)
    }

    @Test
    fun whatIsLaidCanBeMovedInLineWithTheRest() {
        val moved = dealt("CATSEEE").lay("CA", "g8").say(Move.Play(PileId("g8"), listOf(0), PileId("h9")))

        assertEquals(tiles("AC"), listOf("h8", "h9").map { moved.laid[square(it)] })
        assertFalse(moved.moves.any { it is Move.Play && it.from == Scrabble.rack(ann) && it.to == PileId("g8") })
    }

    @Test
    fun tilesAreExchangedWhileThereAreSevenInTheBag() {
        assertFalse(Scrabble.exchange in dealt("CATSEEE", bag = "EEEEEE").moves)

        val put = dealt("CATSQQQ", bag = "EEEEEEE").say(Scrabble.exchange).say(Move.Play(Scrabble.rack(ann), listOf(4, 5, 6), Scrabble.bag, most = 7, word = "Exchange"))
        assertEquals(10, Scrabble.view(put, bea).piles.single { it.id == Scrabble.bag }.pieces.size)

        val exchanged = checkNotNull(Scrabble.onward(put))
        assertEquals(tiles("CATSEEE"), exchanged.racks.getValue(ann))
        assertEquals(7 to 3, exchanged.bag.size to exchanged.bag.count { it.letter == 'Q' })
        assertEquals(bea, exchanged.turn)
    }

    @Test
    fun whoeverIsOutOfTilesEndsTheGameAndGetsThePointsOfTheRest() {
        val last = dealt("CAT", beas = "QX", bag = "").lay("CAT", "g8").say(Scrabble.playFor(10))
        assertEquals("plays CAT for 10", Scrabble.view(last, bea).notice?.text)

        val out = last.ended()
        assertEquals(mapOf(ann to 10 + 18, bea to -18), out.points)
        assertEquals(outcomeOf(listOf(setOf(ann), setOf(bea))), Scrabble.outcome(out))
    }

    @Test
    fun aTieGoesToWhoeverWasAheadBeforeTheTilesLeftWereCounted() {
        fun ended(anns: Int, beas: Int) = dealt("QX", beas = "CAT").copy(scores = mapOf(setOf(ann) to anns, setOf(bea) to beas), end = End.PLAYED).ended()

        val tied = ended(anns = 113, beas = 100)
        assertEquals(mapOf(ann to 95, bea to 95), tied.points)
        assertEquals(outcomeOf(listOf(setOf(ann), setOf(bea)), mapOf(0 to "more points before leftover tiles")), Scrabble.outcome(tied))
        assertEquals(outcomeOf(listOf(setOf(ann, bea))), Scrabble.outcome(dealt("CAT", beas = "CAT").copy(end = End.PLAYED).ended()))
    }

    @Test
    fun theGameEndsOnceNobodyHasScoredForAWhile() {
        val passed = generateSequence(dealt("CAT", beas = "QX")) { it.say(Scrabble.exchange).say(Scrabble.pass) }.take(7).toList()

        assertEquals(listOf(6), passed.indices.filter { passed[it].end != null })
        assertEquals(mapOf(ann to -5, bea to -18), passed.last().ended().points)
    }

    /** Ann lays the tiles of her rack in this order, in a row over the star. */
    private fun laying(vararg positions: Int, from: String) =
        positions.mapIndexed { at, position -> ann to Move.Play(Scrabble.rack(ann), listOf(position), square(from).toward(1, 0, by = at).pile) }.toTypedArray()

    @Test
    fun onlyWhatScoresCountsAsAWord() {
        val results = Scrabble.results(
            dealt("CAT", bag = ""), players = 2,
            *laying(2, 1, 0, from = "g8"), ann to Scrabble.playFor(10), ann to Scrabble.takeBack,
            *laying(2, 1, 0, from = "g8"), ann to Scrabble.playFor(10),
        )

        assertEquals(listOf(1, 0), results.line("Not a word"))
        assertEquals(listOf(1, 0), results.line("Words made"))
        assertEquals(listOf(3, null), results.line("Longest word"))
        // Without what the other's tiles come to
        assertEquals(listOf(10, null), results.line("Best turn"))
    }

    @Test
    fun allSevenTilesAtOnceAreCounted() {
        val results = Scrabble.results(dealt("RETAINS", bag = ""), players = 2, *laying(0, 0, 0, 0, 0, 0, 0, from = "e8"), ann to Scrabble.playFor(64))

        assertEquals(listOf(1, 0), results.line("All seven laid"))
    }

    @Test
    fun aSeatResignsBeforeItLaysAnythingAndTheOthersPlaceByTheirPoints() {
        val start = three.copy(scores = mapOf(setOf(ann) to 9, setOf(bea) to 1, setOf(cal) to 5))

        assertEquals(listOf(ann), Scrabble.matchFrom(start, players = 3).mayResign)
        assertEquals(emptyList<Seat>(), Scrabble.matchFrom(start.lay("CAT", "g8"), players = 3).mayResign)
        assertEquals(listOf(setOf(bea), setOf(ann), setOf(cal)), Scrabble.matchFrom(start, players = 3).resigning(listOf(ann, cal)).outcome?.places)
    }
}
