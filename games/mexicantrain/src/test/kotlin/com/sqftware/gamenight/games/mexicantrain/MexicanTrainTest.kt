package com.sqftware.gamenight.games.mexicantrain

import com.sqftware.gamenight.games.mexicantrain.MexicanTrain.boneyard
import com.sqftware.gamenight.games.mexicantrain.MexicanTrain.foot
import com.sqftware.gamenight.games.mexicantrain.MexicanTrain.hand
import com.sqftware.gamenight.games.mexicantrain.MexicanTrain.mexicanTrain
import com.sqftware.gamenight.games.mexicantrain.MexicanTrain.train
import com.sqftware.gamenight.table.Domino
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.counted
import com.sqftware.gamenight.table.dominoes
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.nextHand
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.showMoves
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MexicanTrainTest : GameContract<MexicanTrainState>(MexicanTrain) {
    private val ann = Seat(0)
    private val bob = Seat(1)
    private val cat = Seat(2)

    /** Ann's turn, at trains from a double twelve that go on as given. */
    private fun turn(vararg hands: String, undrawn: String = "", trains: Map<PileId, String> = emptyMap(), rules: Rules = Rules.DEFAULT) =
        MexicanTrain.deal(Domino(12, 12), hands.map(::dominoes), dominoes(undrawn), rules = rules).let { it.copy(trains = it.trains + trains.mapValues { (_, laid) -> dominoes(laid) }) }

    private fun MexicanTrainState.moves(seat: Seat) = MexicanTrain.legalMoves(this, seat)

    private fun MexicanTrainState.make(seat: Seat, move: Move) = MexicanTrain.making(this, seat, move)

    private fun MexicanTrainState.play(seat: Seat, position: Int, to: PileId) = make(seat, playing(seat, position, to))

    private fun playing(seat: Seat, position: Int, to: PileId, word: String = "Play") = Move.Play(hand(seat), listOf(position), to, word = word)

    private fun goingOut(seat: Seat, to: PileId) = playing(seat, 0, to, word = "Domino!")

    private fun drawing(seat: Seat) = Move.Flip(boneyard, hand(seat), "Draw a tile")

    @Test
    fun theTableAlwaysHoldsExactlyTheSet() = everyMatch { match, told ->
        assertEquals(told, Domino.set(12).counted(), match.state.run { hands.values.flatten() + boneyard + engine + trains.values.flatten() }.counted())
    }

    @Test
    fun theHalvesThatTouchAlwaysMatch() = everyMatch { match, told ->
        for ((id, train) in match.state.trains) {
            val from = id.foot?.let { match.state.trains.getValue(it).last() } ?: match.state.engine
            assertTrue("$told: $train", (listOf(from) + train).zipWithNext().all { (one, next) -> one.second == next.first })
        }
    }

    @Test
    fun theMorePlayersTheFewerTilesEachIsDealt() {
        val dealt = MexicanTrain.players.associateWith { players -> MexicanTrain.start(players, Rules.DEFAULT, seed = 1) }

        assertEquals(mapOf(2 to 15, 3 to 15, 4 to 15, 5 to 12, 6 to 12, 7 to 10, 8 to 10), dealt.mapValues { (_, state) -> state.hands.values.map { it.size }.distinct().single() })
    }

    @Test
    fun aTileGoesOnAnyTrainItMatchesThatIsOnesOwnOrEveryones() {
        val state = turn("12-1 4-3 5-5", "0-0", "1-1", trains = mapOf(train(bob) to "12-4", train(cat) to "12-5"))
        assertEquals(listOf(playing(ann, 0, train(ann)), playing(ann, 0, mexicanTrain)), state.moves(ann))

        assertEquals(listOf(playing(ann, 0, train(ann)), playing(ann, 0, mexicanTrain), playing(ann, 2, train(cat))), state.copy(open = setOf(cat)).moves(ann))
    }

    @Test
    fun aSeatWaitingItsTurnSetsAsideATileForItsOwnTrainOfThoseThatFitWhereMovesAreShownAndOfAnyWhereNot() {
        val hands = arrayOf("12-1", "0-0 12-3 5-12", "1-1")
        val shown = turn(*hands, rules = Rules.DEFAULT.with(showMoves, true))

        assertEquals(emptyList<Move>(), MexicanTrain.premoves(shown, ann))
        assertEquals(listOf(playing(bob, 1, train(bob)), playing(bob, 2, train(bob))), MexicanTrain.premoves(shown, bob).map { it.first })
        assertEquals(List(3) { playing(bob, it, train(bob)) }, MexicanTrain.premoves(turn(*hands), bob).map { it.first })
    }

    @Test
    fun aTileIsTurnedToTouchWhatItMatches() {
        val state = turn("1-12 0-0", "12-3 3-3").play(ann, 0, train(ann))

        assertEquals(dominoes("12-1"), state.trains[train(ann)])
        assertEquals(bob to Notice("plays 12-1", ann), state.turn to state.notice)
    }

    @Test
    fun whoCannotPlayDrawsOneTileAndOpensTheirTrainIfThatDoesNotFitEither() {
        val state = turn("1-1", "12-3 4-4", undrawn = "12-5 2-2")
        assertEquals(listOf(drawing(ann)), state.moves(ann))

        val drew = state.make(ann, drawing(ann))
        assertEquals(dominoes("1-1 2-2"), drew.hands[ann])
        assertEquals(listOf(MexicanTrain.opening(ann)), drew.moves(ann))

        val opened = drew.make(ann, MexicanTrain.opening(ann))
        assertEquals(bob to Notice("opens their train", ann), opened.turn to opened.notice)
        assertEquals(listOf(Fact("Open", seats = setOf(ann))), MexicanTrain.view(opened, bob).facts.filter { it.label == "Open" })
        assertTrue(playing(bob, 0, train(ann)) in opened.moves(bob))
    }

    @Test
    fun aTileThatIsDrawnAndFitsHasToBePlayed() =
        assertEquals(listOf(playing(ann, 1, train(ann)), playing(ann, 1, mexicanTrain)), turn("1-1", "4-4", undrawn = "12-5").make(ann, drawing(ann)).moves(ann))

    @Test
    fun withNothingToDrawATrainIsOpenedAtOnceAndOneThatIsOpenStaysSo() {
        val state = turn("1-1", "12-3 4-4")

        assertEquals(listOf(MexicanTrain.opening(ann)), state.moves(ann))
        assertEquals(setOf(ann), state.copy(open = setOf(ann)).make(ann, MexicanTrain.pass).open)
    }

    @Test
    fun aTrainIsOpenUntilItsOwnerPlaysOnIt() {
        val state = turn("12-1 12-2 3-3", "12-4 5-5").copy(open = setOf(ann))

        assertEquals(setOf(ann), state.play(ann, 0, mexicanTrain).open)
        assertEquals(setOf(ann), state.copy(turn = bob).play(bob, 0, train(ann)).open)
        assertEquals(emptySet<Seat>(), state.play(ann, 0, train(ann)).open)
    }

    @Test
    fun whoPlaysADoubleHasToCoverItBeforeAnythingElse() {
        val state = turn("4-4 4-1 12-2", "0-0", trains = mapOf(train(ann) to "12-4")).play(ann, 0, train(ann))
        assertEquals(ann to Notice("plays 4-4 and has to cover it", ann), state.turn to state.notice)
        assertEquals(listOf(playing(ann, 0, train(ann))), state.moves(ann))

        assertEquals(bob, state.play(ann, 0, train(ann)).turn)
    }

    @Test
    fun aDoubleThatItsPlayerCannotCoverIsForTheNextToCoverEvenOnATrainThatIsNotTheirs() {
        val state = turn("4-4 12-2", "4-1 12-3", "0-0", undrawn = "0-1 0-2", trains = mapOf(train(ann) to "12-4")).play(ann, 0, train(ann))
        assertEquals(listOf(drawing(ann)), state.moves(ann))

        val opened = state.make(ann, drawing(ann)).make(ann, MexicanTrain.opening(ann))
        assertEquals(listOf(playing(bob, 0, train(ann))), opened.moves(bob))
        assertTrue(Fact("Cover the", "4-4") in MexicanTrain.view(opened, bob).facts)

        val covered = opened.play(bob, 0, train(ann))
        assertEquals(cat to emptyList<PileId>(), covered.turn to covered.uncovered)
    }

    @Test
    fun aDoubleNobodyCanEverCoverNeedNotBe() {
        val state = turn("4-4 12-2", "0-0", trains = mapOf(train(ann) to "12-4")).play(ann, 0, train(ann))

        assertEquals(bob to emptyList<PileId>(), state.turn to state.uncovered)
    }

    @Test
    fun theTileAfterADoubleGoesAnywhereWhereThatIsAllowedAndTheNextPlayerCoversWhatIsLeft() {
        val rules = Rules.DEFAULT.with(MexicanTrain.anywhereOption, true)
        val state = turn("4-4 12-12 4-1 12-2 0-0", "4-3 4-5 12-3", "0-1", trains = mapOf(train(ann) to "12-4", train(cat) to "12-4"), rules = rules).copy(open = setOf(cat))

        val again = state.play(ann, 0, train(ann))
        assertEquals(ann to Notice("plays 4-4 and goes again", ann), again.turn to again.notice)
        assertEquals("on the double, or wherever else", setOf(train(ann), train(cat), mexicanTrain), again.moves(ann).map { (it as Move.Play).to }.toSet())

        val twice = again.play(ann, 0, mexicanTrain)
        assertEquals("a second double is one more to play for", ann, twice.turn)

        val left = twice.play(ann, 0, train(cat))
        assertEquals(bob to listOf(train(ann), mexicanTrain), left.turn to left.uncovered)
        assertEquals("the first is covered first, by its own number", setOf(train(ann)), left.moves(bob).map { (it as Move.Play).to }.toSet())
        assertEquals(cat to listOf(mexicanTrain), left.play(bob, 0, train(ann)).run { turn to uncovered })
    }

    @Test
    fun aDoubleThatTheTileAfterItLeavesNobodyToCoverNeedNotBe() {
        val rules = Rules.DEFAULT.with(MexicanTrain.anywhereOption, true)
        val state = turn("4-4 4-1 0-0", "12-2", trains = mapOf(train(ann) to "12-4", mexicanTrain to "12-4"), rules = rules).play(ann, 0, train(ann)).play(ann, 0, mexicanTrain)

        assertEquals(bob to emptyList<PileId>(), state.turn to state.uncovered)
    }

    private val feet = Rules.DEFAULT.with(MexicanTrain.footOption, true)

    private fun toe(seat: Seat, number: Int) = MexicanTrain.toesOf(train(seat))[number - 1]

    private fun MexicanTrainState.goesTo(seat: Seat) = moves(seat).mapNotNull { (it as? Move.Play)?.to }.toSet()

    @Test
    fun aChickenFootTakesThreeTilesFromWhoeverIsInTurnBeforeAnythingElse() {
        val started = turn("4-4 4-1 12-2 0-0", "4-3 12-3 0-1", "4-5 12-5 0-2", trains = mapOf(train(ann) to "12-4"), rules = feet).play(ann, 0, train(ann))
        assertEquals(ann to Notice("plays 4-4 for a chicken foot", ann), started.turn to started.notice)
        assertEquals("whichever of its toes", (1..3).map { toe(ann, it) }.toSet(), started.goesTo(ann))
        assertTrue(Fact("Cover the", "4-4") in MexicanTrain.view(started, bob).facts)

        val second = started.play(ann, 0, toe(ann, 1))
        assertEquals(bob to setOf(toe(ann, 2), toe(ann, 3)), second.turn to second.goesTo(bob))

        val third = second.play(bob, 0, toe(ann, 2))
        assertEquals(cat to setOf(toe(ann, 3)), third.turn to third.goesTo(cat))

        val done = third.play(cat, 0, toe(ann, 3))
        assertEquals(ann to emptyList<PileId>(), done.turn to done.uncovered)
        assertEquals("once it has three, wherever else fits", setOf(mexicanTrain), done.goesTo(ann))
    }

    @Test
    fun eachToeOfAChickenFootGoesOnAsABranchOfItsTrain() {
        val state = turn("1-7 4-2 4-0", "5-6 0-0", rules = feet).let { it.copy(trains = it.trains + mapOf(train(ann) to dominoes("12-4 4-4"), toe(ann, 1) to dominoes("4-1"), toe(ann, 2) to dominoes("4-3"), toe(ann, 3) to dominoes("4-5"))) }

        assertEquals("but not on the double, which has its three", listOf(playing(ann, 0, toe(ann, 1))), state.moves(ann))
        assertEquals("only while the train is open", listOf(emptySet(), setOf(toe(ann, 3))), listOf(state, state.copy(open = setOf(ann))).map { it.copy(turn = bob).goesTo(bob) })
        assertEquals(emptySet<Seat>(), state.copy(open = setOf(ann)).play(ann, 0, toe(ann, 1)).open)

        val again = state.copy(hands = state.hands + (ann to dominoes("1-1 1-7 0-0"))).play(ann, 0, toe(ann, 1))
        assertEquals("a double on a branch has a foot of its own", MexicanTrain.toesOf(toe(ann, 1)).toSet(), again.goesTo(ann))
    }

    @Test
    fun whoCannotAddToAChickenFootOpensTheirTrainOnlyWhileNothingIsOnIt() {
        val bare = turn("4-4 12-2", "4-1 12-3", "0-0 4-5 4-6", trains = mapOf(train(ann) to "12-4"), rules = feet).play(ann, 0, train(ann))
        assertEquals(listOf(MexicanTrain.opening(ann)), bare.moves(ann))

        val begun = bare.make(ann, MexicanTrain.opening(ann)).play(bob, 0, toe(ann, 1)).play(cat, 1, toe(ann, 2))
        assertEquals(listOf(MexicanTrain.pass), begun.copy(open = emptySet()).moves(ann))
    }

    @Test
    fun aChickenFootIsDoneOnceNoTileIsLeftForIt() {
        val state = turn("4-4 4-1 0-0", "12-2", trains = mapOf(train(ann) to "12-4"), rules = feet).play(ann, 0, train(ann)).play(ann, 0, toe(ann, 2))

        assertEquals(bob to emptyList<PileId>(), state.turn to state.uncovered)
        assertEquals("with only the toe it has", setOf(train(ann), toe(ann, 2)), state.trains.keys.filter { it.seat == ann }.toSet())
    }

    @Test
    fun whereMovesAreShownOneToeOfThoseStillBareStandsForAllAheadOfTimeToo() {
        val bare = turn("4-4 4-1 4-0", "12-2", trains = mapOf(train(ann) to "12-4"), rules = feet.with(showMoves, true)).play(ann, 0, train(ann))

        assertEquals(setOf(toe(ann, 1)), bare.goesTo(ann))
        assertEquals(listOf(toe(ann, 2)), MexicanTrain.premoves(bare.play(ann, 0, toe(ann, 1)), ann).map { (it.first as Move.Play).to })
    }

    @Test
    fun whereDoublesNeedNotBeCoveredTheyAreLikeAnyTile() {
        val rules = Rules.DEFAULT.with(MexicanTrain.doublesOption, false)

        assertEquals(bob, turn("4-4 4-1", "0-0", trains = mapOf(train(ann) to "12-4"), rules = rules).play(ann, 0, train(ann)).turn)
    }

    @Test
    fun whoPlaysTheirLastTileGoesOutEvenOnADouble() {
        val out = turn("4-4", "4-1 0-0", "12-2", trains = mapOf(train(ann) to "12-4")).make(ann, goingOut(ann, train(ann)))

        assertEquals(null to Notice("goes out", ann), out.turn to out.notice)
        assertEquals(listOf(0, 5, 14), out.scores.values.toList())
    }

    @Test
    fun theRoundIsOverOnceNoTileFitsAnyTrainAndNoneAreLeft() {
        val state = turn("12-1 2-2", "3-3", trains = mapOf(train(bob) to "12-5", mexicanTrain to "12-6"))
        val blocked = state.play(ann, 0, train(ann))

        assertEquals(null to Notice("Nobody can play, so the round is over"), blocked.turn to blocked.notice)
        assertEquals(listOf(4, 6), blocked.scores.values.toList())
    }

    @Test
    fun theRoundGoesOnWhileATileFitsATrainThatIsNotOpenYet() = assertEquals(bob, turn("12-1 5-2", "3-3", trains = mapOf(train(bob) to "12-5", mexicanTrain to "12-6")).play(ann, 0, train(ann)).turn)

    @Test
    fun onceTheRoundIsOverEveryoneSeesTheSameTilesAndAllAreCounted() {
        val over = turn("12-4", "4-1 0-0").make(ann, goingOut(ann, train(ann)))
        val view = MexicanTrain.view(over, ann)

        // Where they are the same piles too, or a phone that is passed around would go on hiding them
        assertEquals(view.piles.map { it.id to it.pieces }, MexicanTrain.view(over, bob).piles.map { it.id to it.pieces })
        assertEquals(listOf(Fact("Dots", "0", setOf(ann)), Fact("Dots", "5", setOf(bob))), view.facts.filter { it.label == "Dots" })
    }

    @Test
    fun theNextRoundStartsFromTheNextDoubleWithTheNextPlayer() {
        val next = turn("12-4", "4-1 0-0").make(ann, goingOut(ann, train(ann))).make(bob, nextHand)

        assertEquals(Domino(11, 11) to bob, next.engine to next.turn)
        assertEquals(Notice("is next to go first", bob), next.notice)
        assertEquals(listOf(0, 5), next.scores.values.toList())
        assertTrue(Fact("Round", "2 of 5") in MexicanTrain.view(next, ann).facts)
    }

    @Test
    fun theFewestDotsAfterTheLastRoundWin() {
        fun over(engine: Int) = turn("12-4", "4-1 0-0").let { it.copy(engine = Domino(engine, engine), trains = it.trains + (train(ann) to dominoes("$engine-12"))) }.make(ann, goingOut(ann, train(ann)))

        assertEquals(null, MexicanTrain.outcome(over(engine = 9)))
        assertEquals(outcomeOf(listOf(setOf(ann), setOf(bob))), MexicanTrain.outcome(over(engine = 8)))
    }
}
