package com.sqftware.gamenight.games.dicejiujitsu

import com.sqftware.gamenight.games.dicejiujitsu.DiceJiuJitsu.collect
import com.sqftware.gamenight.games.dicejiujitsu.DiceJiuJitsu.dice
import com.sqftware.gamenight.games.dicejiujitsu.DiceJiuJitsu.graveyard
import com.sqftware.gamenight.games.dicejiujitsu.DiceJiuJitsu.hand
import com.sqftware.gamenight.games.dicejiujitsu.DiceJiuJitsu.raised
import com.sqftware.gamenight.games.dicejiujitsu.DiceJiuJitsu.swapGraveyards
import com.sqftware.gamenight.games.dicejiujitsu.DiceJiuJitsu.swapHats
import com.sqftware.gamenight.games.dicejiujitsu.Sort.CARDS
import com.sqftware.gamenight.games.dicejiujitsu.Sort.COLORS
import com.sqftware.gamenight.games.dicejiujitsu.Sort.DOUBLING
import com.sqftware.gamenight.games.dicejiujitsu.Sort.EIGHT
import com.sqftware.gamenight.games.dicejiujitsu.Sort.FOUR
import com.sqftware.gamenight.games.dicejiujitsu.Sort.LARGE_RED
import com.sqftware.gamenight.games.dicejiujitsu.Sort.LETTERS
import com.sqftware.gamenight.games.dicejiujitsu.Sort.MEDIUM_BLUE
import com.sqftware.gamenight.games.dicejiujitsu.Sort.MEDIUM_GREEN
import com.sqftware.gamenight.games.dicejiujitsu.Sort.SMALL_ORANGE
import com.sqftware.gamenight.games.dicejiujitsu.Sort.TEN
import com.sqftware.gamenight.games.dicejiujitsu.Sort.TWELVE
import com.sqftware.gamenight.games.dicejiujitsu.Sort.TWENTY
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.OddDie
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Premove
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.atOnce
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.matchFrom
import com.sqftware.gamenight.table.mayResign
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.offered
import com.sqftware.gamenight.table.other
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.resigning
import com.sqftware.gamenight.table.settled
import com.sqftware.gamenight.table.watched
import com.sqftware.gamenight.table.wonBy
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private infix fun Sort.at(face: Any) = Thrown(this, "$face", from = Seat(0))

private infix fun Side.of(seat: Seat) = copy(thrown = thrown.map { it.copy(from = seat) })

private val DiceJiuJitsuState.boutWinner get() = (step as? Step.Won)?.by

class DiceJiuJitsuContractTest : GameContract<DiceJiuJitsuState>(DiceJiuJitsu) {
    // Games are long, and there are many sizes of table and house rules
    override val seeds = 1L..2L

    /** In a duel, and with the fewest who have a ring, since a game with six is over ten times as long. */
    override fun sizes(rules: Rules) = listOf(2, 3)

    @Test
    fun noDieIsEverLost() = everyMatch { match, told ->
        val there = match.state.sides.values.flatMap { side -> side.hat + side.graveyard + side.thrown.map { it.sort } } + match.state.executed
        val each = DiceJiuJitsu.start(2, match.state.rules, seed = 1).sides.values.first().hat

        assertEquals(told, match.state.rules[DiceJiuJitsu.diceOption], each.size)
        assertEquals(told, List(match.state.sides.size) { each }.flatten().sorted(), there.sorted())
    }
}

class VerdictTest {
    /** That the first wins ("1"), or the second ("2"), it is "war", or one throws "again". */
    private fun assertVerdict(expected: String, first: Thrown, second: Thrown, inSquareOff: Boolean = false) {
        val found = verdict(first, second, inSquareOff)
        val told = when (found) {
            is Verdict.Won -> if (found.die == first) "1" else "2"
            is Verdict.Again -> if (found.die == first) "again1" else "again2"
            is Verdict.War -> "war"
        }

        assertEquals("$first against $second", expected, told)
        assertEquals("the other way around", found, verdict(second, first, inSquareOff))
    }

    @Test
    fun theHigherNumberWinsAndATieIsWarExceptBetweenSpottedDiceOfTwoSizes() {
        assertVerdict("1", TWENTY at 7, LARGE_RED at 6)
        assertVerdict("1", TEN at 0, EIGHT at 8)
        assertVerdict("1", DOUBLING at 64, TWENTY at 20)
        assertVerdict("1", CARDS at "J", TEN at 0)
        assertVerdict("2", CARDS at "A", FOUR at 2)
        assertVerdict("war", FOUR at 4, LARGE_RED at 4)
        assertVerdict("1", LARGE_RED at 4, MEDIUM_BLUE at 4)
        assertVerdict("war", MEDIUM_BLUE at 4, MEDIUM_GREEN at 4)
    }

    @Test
    fun aColorIsWarOnItsMatchAndBeatsOnlyTheHighestFace() {
        assertVerdict("war", COLORS at "red", SMALL_ORANGE at 6)
        assertVerdict("1", COLORS at "blue", SMALL_ORANGE at 6)
        assertVerdict("2", COLORS at "blue", SMALL_ORANGE at 5)
        assertVerdict("1", COLORS at "blue", TEN at 0)
        assertVerdict("war", COLORS at "green", CARDS at "Q")
        assertVerdict("1", COLORS at "green", CARDS at "K")
        assertVerdict("2", COLORS at "green", CARDS at "A")
        assertVerdict("war", COLORS at "green", COLORS at "red")
    }

    @Test
    fun aConsonantBeatsPlainDiceAloneAndAVowelIsThrownAgain() {
        assertVerdict("1", LETTERS at "T", LARGE_RED at 6)
        assertVerdict("1", LETTERS at "T", DOUBLING at 64)
        assertVerdict("2", LETTERS at "T", FOUR at 1)
        assertVerdict("2", LETTERS at "T", COLORS at "red")
        assertVerdict("2", LETTERS at "T", CARDS at "A")
        assertVerdict("again1", LETTERS at "A", FOUR at 1)
        assertVerdict("1", LETTERS at "A", LETTERS at "T")
        assertVerdict("war", LETTERS at "A", LETTERS at "E")
    }

    @Test
    fun inASquareOffEveryLetterIsThrownAgainAndAVowelHasTheOtherThrownToo() {
        assertVerdict("again1", LETTERS at "T", LARGE_RED at 6, inSquareOff = true)
        assertVerdict("war", LETTERS at "A", LARGE_RED at 6, inSquareOff = true)
        assertVerdict("war", LETTERS at "A", LETTERS at "T", inSquareOff = true)
    }

    @Test
    fun anAceBeatsAnyOtherCardButInASquareOff() {
        assertVerdict("1", CARDS at "A", CARDS at "K")
        assertVerdict("2", CARDS at "A", CARDS at "K", inSquareOff = true)
        assertVerdict("1", CARDS at "Q", CARDS at "J")
        assertVerdict("war", CARDS at "Q", CARDS at "Q")
        assertVerdict("war", CARDS at "A", CARDS at "A")
    }
}

class DiceJiuJitsuTest {
    private val a = Seat(0)
    private val b = Seat(1)

    private val plenty = listOf(LARGE_RED, MEDIUM_BLUE, TWENTY)

    private val c = Seat(2)

    /** A bout of a seat for each of these, from the first's, whose last dice are still rolling. */
    private fun bout(vararg sides: Side, rules: Rules = Rules.DEFAULT, seed: Long = 1) = DiceJiuJitsuState(sides.withIndex().associate { (at, side) -> Seat(at) to (side of Seat(at)) }, rules, seed, Step.Rolling)

    private fun side(vararg thrown: Thrown, hat: List<Sort> = plenty, graveyard: List<Sort> = emptyList()) = Side(hat, graveyard, thrown.toList())

    private fun DiceJiuJitsuState.onward() = checkNotNull(DiceJiuJitsu.onward(this))

    private fun DiceJiuJitsuState.collects(by: Seat) = plays(by, collect(this))

    /** What the next two dice of a bout come to, once they have met in the ring. */
    private fun DiceJiuJitsuState.met() = onward().also { assertEquals(Step.Meeting, it.step) }.onward()

    private fun DiceJiuJitsuState.plays(seat: Seat, move: Move) = DiceJiuJitsu.play(this, seat, move)

    private fun DiceJiuJitsuState.moves(seat: Seat) = DiceJiuJitsu.legalMoves(this, seat)

    private fun DiceJiuJitsuState.side(seat: Seat) = sides.getValue(seat)

    private fun DiceJiuJitsuState.seen(pile: PileId, by: Seat) = DiceJiuJitsu.view(this, by).piles.single { it.id == pile }.pieces

    /** [seat] picks a die, of those before it, for [thrower], and once all are picked they are thrown. */
    private fun DiceJiuJitsuState.picks(seat: Seat, sort: Sort, thrower: Seat = seat) = plays(seat, pick(seat, sort, thrower)).let { if (it.step == Step.Picked) it.onward() else it }

    private fun DiceJiuJitsuState.pick(seat: Seat, sort: Sort, thrower: Seat = seat) =
        moves(seat).filterIsInstance<Move.Play>().single { it.to == dice(thrower) && it.positions == listOf(seen(hand(seat), by = seat).indexOf(sort.unthrown)) }

    private fun DiceJiuJitsuState.premoves(seat: Seat) = DiceJiuJitsu.premoves(this, seat)

    /** The dice that [seat] may pick. */
    private fun DiceJiuJitsuState.offered(seat: Seat): List<Sort> =
        moves(seat).filterIsInstance<Move.Play>().map { play -> Sort.entries.first { it.unthrown == seen(play.from, by = seat)[play.positions.single()] } }

    /** A bout that [a] has won with a [card], and collected. */
    private fun won(card: String, over: Thrown = LARGE_RED at 1, mine: Side = side(), theirs: Side = side(), rules: Rules = Rules.DEFAULT, seed: Long = 1) =
        bout(mine.copy(thrown = listOf(CARDS at card)), theirs.copy(thrown = listOf(over)), rules = rules, seed = seed).onward().collects(a)

    /** As [make] has it from the first seed that comes out as [wanted]. */
    private fun withLuck(make: (seed: Long) -> DiceJiuJitsuState, wanted: (DiceJiuJitsuState) -> Boolean) = (1L..10_000).asSequence().map(make).first(wanted)

    @Test
    fun bothPickInSecretAndThenBothAreThrown() {
        val one = DiceJiuJitsu.start(2, Rules.DEFAULT, seed = 1).picks(a, TWENTY)
        assertEquals(listOf(TWENTY.showing("")) to listOf(null), one.seen(dice(a), by = a) to one.seen(dice(a), by = b))
        assertEquals(emptyList<Move>(), one.moves(a))

        val picked = one.plays(b, one.pick(b, TWELVE))
        assertEquals("both lie a moment first", listOf(TWELVE.showing("")) to listOf(null), picked.seen(dice(b), by = b) to picked.seen(dice(b), by = a))

        val thrown = picked.onward()
        assertEquals(listOf(TWENTY, TWELVE), listOf(a, b).map { thrown.side(it).thrown.single().sort })
        assertEquals(thrown.seen(dice(a), by = a), thrown.seen(dice(a), by = b))
        assertTrue(TWENTY !in thrown.side(a).hat)
    }

    @Test
    fun aPickLiesBlankAtOnceAsTheHostThenShowsItWhetherItIsFirstOrLast() {
        fun DiceJiuJitsuState.shown(seat: Seat, view: TableView = DiceJiuJitsu.view(this, seat)) =
            view.piles.filter { it.id == hand(seat) || it.id == dice(seat) }.map { it.pieces to it.counts }
        fun DiceJiuJitsuState.assertAtOnce(seat: Seat, sort: Sort) {
            val move = pick(seat, sort)
            val view = DiceJiuJitsu.view(this, seat)

            assertTrue(DiceJiuJitsu.showsAtOnce(move, view))
            assertEquals(plays(seat, move).shown(seat), shown(seat, checkNotNull(view.atOnce(move)).view))
        }
        val start = DiceJiuJitsu.start(2, Rules.DEFAULT, seed = 1)

        start.assertAtOnce(a, TWENTY)
        start.picks(a, TWENTY).assertAtOnce(b, TWELVE)
    }

    @Test
    fun theNextBoutsDieIsSetAsideOnlyWhileThisOneMayYetEndInAPlainWin() {
        val waiting = DiceJiuJitsu.start(2, Rules.DEFAULT, seed = 1).picks(a, TWENTY)
        assertEquals("still to pick", emptyList<Premove>(), waiting.premoves(b))
        assertEquals(waiting.seen(hand(a), by = a).size, waiting.premoves(a).size)

        fun listed(one: Thrown, two: Thrown) = bout(side(one), side(two)).run { listOf(a, b).map { premoves(it).isNotEmpty() } }
        assertEquals("but the winner's, who collects first", listOf(false, true), listed(TWENTY at 7, FOUR at 1))
        assertEquals("a war", listOf(false, false), listed(FOUR at 4, LARGE_RED at 4))
        assertEquals("a king", listOf(false, false), listed(CARDS at "K", FOUR at 1))
        assertEquals("the other's vowel", listOf(true, false), listed(TWELVE at 5, LETTERS at "A"))

        val war = bout(side(FOUR at 4), side(LARGE_RED at 4)).onward()
        assertEquals("which no premove covers", setOf("Throw again"), war.moves(a).map { (it as Move.Play).word }.toSet())

        val won = bout(side(TWENTY at 7), side(FOUR at 1)).onward()
        assertEquals("what the next bout offers", won.collects(a).moves(b), won.premoves(b).map { it.first })
    }

    @Test
    fun theWinnerCollectsTheDiceAndAnEmptyHatIsFilledFromTheGraveyard() {
        val next = bout(side(TWENTY at 9, hat = emptyList(), graveyard = listOf(FOUR)), side(LARGE_RED at 6)).onward().collects(a)

        assertEquals(listOf(FOUR, TWENTY, LARGE_RED) to emptyList<Sort>(), next.side(a).hat to next.side(a).graveyard)
        assertEquals(plenty, next.side(b).hat)
    }

    @Test
    fun aWarIsForEveryDieAndACardThatWinsItDoesNothing() {
        val war = bout(side(TWENTY at 6), side(FOUR at 6)).onward()
        assertEquals(plenty, war.offered(a))

        val next = war.copy(step = Step.Rolling, sides = mapOf(a to side(TWENTY at 6, CARDS at "J"), b to side(FOUR at 6, LARGE_RED at 1, graveyard = plenty))).onward().collects(a)
        assertEquals(listOf(TWENTY, CARDS, FOUR, LARGE_RED), next.side(a).graveyard)
        assertTrue(next.step is Step.Picking)
    }

    @Test
    fun theWinnerOfAWarMayExecuteTheOthersDiceWhereThatIsTheRule() {
        val executing = Rules.DEFAULT.with(DiceJiuJitsu.executionOption, true)
        fun war(rules: Rules = executing) = bout(side(TWENTY at 6, CARDS at "J"), side(FOUR at 6, LARGE_RED at 1), rules = rules).copy(warred = mapOf(a to (TWENTY at 6), b to (FOUR at 6))).onward()

        assertEquals(listOf(DiceJiuJitsu.execute, collect(war())), war().moves(a))
        assertTrue("a choice holds taps", DiceJiuJitsu.view(war(), a).holdsTaps)
        assertEquals("not by default", listOf(collect(war())), war(Rules.DEFAULT).moves(a))
        assertEquals("nor after a bout without a war", listOf(collect(war())), bout(side(TWENTY at 7), side(FOUR at 1), rules = executing).onward().moves(a))
        val own = DiceJiuJitsuState(mapOf(a to (side(TWENTY at 6, CARDS at "J") of a), b to (side(FOUR at 6, LARGE_RED at 1) of a)), executing, seed = 1, Step.Rolling, squareOff = a).onward()
        assertEquals("nor with only its own dice to win back", listOf(collect(own)), own.moves(a))

        val executed = war().plays(a, DiceJiuJitsu.execute)

        assertEquals(listOf(TWENTY, CARDS) to listOf(FOUR, LARGE_RED), executed.side(a).graveyard to executed.executed)
        assertEquals(plenty to emptyList<Sort>(), executed.side(b).hat to executed.side(b).graveyard)
        assertEquals(2, executed.seen(DiceJiuJitsu.lost, by = b).size)
        assertTrue(executed.step is Step.Picking)
    }

    /** As the owner asked: the best dice cannot win by executing all they can, since their winner's graveyard still fills up from every bout that is not a war. */
    @Test
    fun theBestDiceWinLessOftenByExecutingEveryWar() {
        val best = listOf(TWENTY, DOUBLING)
        val rules = Rules.DEFAULT.with(DiceJiuJitsu.executionOption, true)
        val rest = best.fold(DiceJiuJitsu.start(2, rules, seed = 1).sides.values.flatMap { it.hat }) { left, die -> left - die }

        fun wins(executing: Boolean) = (1L..200).count { seed ->
            val random = Random(seed)
            var state = DiceJiuJitsuState(mapOf(a to Side(best), b to Side(rest)), rules, seed)
            while (DiceJiuJitsu.outcome(state) == null) {
                val (seat, offered) = listOf(a, b).firstNotNullOf { seat -> DiceJiuJitsu.offered(state, seat).takeIf { it.isNotEmpty() }?.let { seat to it } }
                val choice = offered.firstOrNull { executing && seat == a && it.move == DiceJiuJitsu.execute } ?: offered.filter { it.move != DiceJiuJitsu.execute }.random(random)
                state = DiceJiuJitsu.settled(choice.effect(choice.move))
            }
            DiceJiuJitsu.outcome(state)?.places?.first() == setOf(a)
        }

        val (executed, kept) = wins(executing = true) to wins(executing = false)
        assertTrue("$executed wins executing, $kept collecting", executed < kept)
    }

    @Test
    fun aSeatWithNoDieForAWarLosesIt() {
        assertEquals(a, bout(side(TWENTY at 6), side(FOUR at 6, hat = emptyList())).onward().boutWinner)
        assertEquals(Step.Picking(setOf(a, b), isWar = true), bout(side(TWENTY at 6), side(FOUR at 6, hat = emptyList(), graveyard = plenty)).onward().step)
    }

    @Test
    fun aVowelIsFollowedByAnotherDieAgainstTheSameOne() {
        val again = bout(side(LETTERS at "A"), side(TWELVE at 5)).onward()

        assertEquals(plenty to emptyList<Sort>(), again.offered(a) to again.offered(b))
        assertEquals(listOf(LETTERS, TWENTY), again.picks(a, TWENTY).side(a).thrown.map { it.sort })
    }

    @Test
    fun aJackTakesTheLowestDieOfTheGraveyardOrALetterOrColorInstead() {
        fun jack(vararg buried: Sort) = { seed: Long -> won("J", theirs = side(graveyard = buried.toList()), seed = seed) }
        fun DiceJiuJitsuState.taking() = step as Step.Taking

        val numbers = withLuck(jack(FOUR, TWENTY)) { it.taking().dice.first().number < it.taking().dice.last().number }
        assertEquals("takes one of the lowest from ${b.named}'s graveyard", numbers.said?.text)
        val lowest = numbers.taking().dice.first().sort
        assertEquals(listOf(Move.Play(raised, listOf(0), graveyard(a), word = "Take")), numbers.moves(a))
        val took = numbers.plays(a, numbers.moves(a).single())
        assertEquals(true to false, (lowest in took.side(a).graveyard) to (lowest in took.side(b).graveyard + took.side(b).hat - plenty.toSet()))

        val odd = jack(FOUR, LETTERS, COLORS)(1)
        assertEquals(setOf(LETTERS, COLORS), odd.taking().dice.take(2).map { it.sort }.toSet())
        assertEquals(2, odd.moves(a).size)

        val dozens = List(30) { TWENTY }
        assertEquals("every die thrown is shown", dozens.size, jack(*dozens.toTypedArray())(1).taking().dice.size)

        assertTrue("nothing to take", jack()(1).step is Step.Picking)
    }

    @Test
    fun aQueenHasBothPickFromTheLosersHatAndTheWinnerGetsBothDice() {
        val queen = won("Q", theirs = side(hat = listOf(FOUR), graveyard = listOf(TWENTY)))
        assertEquals(listOf(FOUR, TWENTY) to listOf(FOUR, TWENTY), queen.offered(a) to queen.offered(b))
        assertEquals("${listOf(a, b).named} pick from ${b.named}'s hat and graveyard", queen.said?.text)

        val thrown = queen.picks(a, TWENTY).picks(b, FOUR)
        assertEquals(emptyList<Sort>(), thrown.side(b).hat)

        val won = thrown.copy(sides = mapOf(a to thrown.side(a).copy(thrown = listOf(TWENTY at 9)), b to thrown.side(b).copy(thrown = listOf(FOUR at 1)))).onward().collects(a)
        assertEquals(outcomeOf(listOf(setOf(a), setOf(b))), DiceJiuJitsu.outcome(won))
    }

    @Test
    fun aDieThatBothPickOfAQueenGoesToTheGraveyardUnlessThereAreTwo() {
        fun picked(vararg hat: Sort) = won("Q", theirs = side(hat = hat.toList())).picks(a, FOUR).picks(b, FOUR)

        val lone = picked(FOUR, TWENTY)
        assertEquals(listOf(TWENTY) to listOf(FOUR), lone.side(b).hat to lone.side(b).graveyard)
        assertTrue(lone.squareOff == null)

        assertEquals(listOf(1, 1), listOf(a, b).map { picked(FOUR, FOUR).side(it).thrown.size })

        val last = won("Q", theirs = side(hat = listOf(FOUR))).picks(a, FOUR).run { plays(b, pick(b, FOUR)) }
        assertEquals("and the hat it was the last of looks empty until then", Step.Picked to 0, last.step to last.seen(hand(b), by = a).size)
    }

    @Test
    fun cardDiceMayBePickedOfAQueenUnlessTheHouseRuleSaysOtherwise() {
        fun offered(rules: Rules) = won("Q", theirs = side(hat = listOf(FOUR, CARDS)), rules = rules).offered(a)

        assertEquals(listOf(FOUR, CARDS), offered(Rules.DEFAULT))
        assertEquals(listOf(FOUR), offered(Rules.DEFAULT.with(DiceJiuJitsu.cardsOption, false)))
    }

    @Test
    fun aHatOfOnlyCardDiceThrowsOneOfThemAndAQueenTurnsTheSquareOffAround() {
        fun thrown(isQueen: Boolean) = withLuck({ seed -> won("Q", theirs = side(hat = listOf(CARDS, CARDS)), seed = seed) }) { (it.side(b).thrown.single().face == "Q") == isQueen }.onward()

        val off = thrown(isQueen = false)
        assertEquals(null to listOf(CARDS), off.squareOff to off.side(b).graveyard)

        val around = thrown(isQueen = true)
        assertEquals(a, around.squareOff)
        assertEquals((plenty + CARDS + LARGE_RED).toSet(), around.offered(b).toSet())
        assertEquals("back with its owner", listOf(CARDS), around.side(b).graveyard)
    }

    @Test
    fun theDiceOfAWarAreStillToBeWonOnceAQueenTurnsItsSquareOffAround() {
        fun thrown(isQueen: Boolean) = withLuck({ seed ->
            val queen = won("Q", theirs = side(hat = listOf(FOUR, EIGHT, CARDS)), seed = seed).picks(a, FOUR).picks(b, EIGHT)

            queen.copy(sides = mapOf(a to (queen.side(a).copy(thrown = listOf(TWENTY at 10)) of b), b to (queen.side(b).copy(thrown = listOf(CARDS at 10)) of b))).onward()
        }) { (it.side(b).thrown.last().face == "Q") == isQueen }.onward()

        val around = thrown(isQueen = true)
        assertEquals(listOf(TWENTY) to listOf(CARDS), around.side(a).thrown.map { it.sort } to around.side(b).thrown.map { it.sort })
        assertEquals(a to listOf(CARDS), around.squareOff to around.side(b).graveyard)

        assertEquals("all back with their owner", listOf(TWENTY, CARDS, CARDS), thrown(isQueen = false).side(b).hat)

        val same = around.picks(a, MEDIUM_BLUE).picks(b, MEDIUM_BLUE)
        assertEquals("and so they are if nobody wins it then", setOf(TWENTY, CARDS), same.side(b).run { hat + graveyard }.toSet())
        assertEquals(listOf(MEDIUM_BLUE), same.side(a).graveyard)
    }

    @Test
    fun aSquareOffThatGoesOnSaysWhoseHatItIsStillFrom() {
        fun said(one: Thrown, two: Thrown, squareOff: Seat? = b) = bout(side(one), side(two)).copy(squareOff = squareOff).onward().said?.text

        assertEquals("A tie: war! Still from ${b.named}'s hat", said(FOUR at 3, LARGE_RED at 3))
        assertEquals("A vowel: both throw again. Still from ${b.named}'s hat", said(LETTERS at "A", FOUR at 3))
        assertEquals("has a consonant and throws another die. Still from ${b.named}'s hat", said(LETTERS at "T", FOUR at 3))
        assertEquals("A tie: war!", said(FOUR at 4, LARGE_RED at 4, squareOff = null))
    }

    @Test
    fun aHatThatRunsShortInASquareOffLosesIt() {
        val queen = won("Q", theirs = side(hat = listOf(FOUR, EIGHT, TWELVE))).picks(a, FOUR).picks(b, EIGHT)
        val war = queen.copy(sides = mapOf(a to queen.side(a).copy(thrown = listOf(FOUR at 3)), b to queen.side(b).copy(thrown = listOf(EIGHT at 3)))).onward()

        assertEquals(a, war.boutWinner)
    }

    @Test
    fun aKingPicksTheLosersNextDieAndThenItsOwn() {
        val king = won("K", theirs = side(hat = listOf(FOUR)))
        assertEquals(listOf(FOUR) to emptyList<Sort>(), king.offered(a) to king.offered(b))

        val picked = king.picks(a, FOUR, thrower = b)
        assertEquals(listOf(FOUR.showing("")), picked.seen(dice(b), by = a))
        assertEquals(plenty to emptyList<Sort>(), picked.offered(a) to picked.offered(b))
        assertEquals("until it is thrown", listOf(FOUR.showing("")), picked.plays(a, picked.pick(a, TWENTY)).seen(dice(b), by = a))
        assertEquals(listOf(FOUR), picked.picks(a, TWENTY).side(b).thrown.map { it.sort })
    }

    @Test
    fun anAceThatBeatsACardSwapsHatsOrGraveyardsAndItDoesNothingElse() {
        val ace = won("A", over = CARDS at "10", theirs = side(hat = listOf(FOUR), graveyard = listOf(EIGHT)))

        assertEquals(listOf(swapHats, swapGraveyards), ace.moves(a))
        ace.plays(a, swapHats).run { assertEquals(listOf(FOUR) to plenty, side(a).hat to side(b).hat) }
        ace.plays(a, swapGraveyards).run { assertEquals(listOf(EIGHT) to listOf(CARDS, CARDS), side(a).graveyard to side(b).graveyard) }
    }

    @Test
    fun aCardThatBeatsACardDoesWhatBothDoInTheOrderItsWinnerChooses() {
        val both = won("K", over = CARDS at "Q", theirs = side(hat = listOf(FOUR, TWENTY)))
        assertEquals(listOf("King first", "Queen first"), both.moves(a).map { (it as Move.Say).word })

        val kingFirst = both.plays(a, Move.Say("King first"))
        assertEquals("picks both dice of the square-off", listOf(FOUR, TWENTY) to emptyList<Sort>(), kingFirst.offered(a) to kingFirst.offered(b))
    }

    @Test
    fun tapsAreHeldWhereTheyChooseForGoodButNotOnTheButtonToCollect() {
        fun DiceJiuJitsuState.holdsTaps() = DiceJiuJitsu.view(this, a).holdsTaps
        val ace = won("A", over = CARDS at "10")
        val ordinary = bout(side(TWENTY at 7), side(FOUR at 1)).onward()

        assertEquals(List(4) { true }, listOf(ace, won("K", over = CARDS at "Q"), ordinary.collects(a), ace.plays(a, swapHats)).map { it.holdsTaps() })
        assertFalse(ordinary.holdsTaps())
    }

    @Test
    fun withTwoAcesEachCallsTheOthersDiceAndKeepsWhatItCalledRight() {
        val calling = bout(side(CARDS at "A", hat = listOf(FOUR)), side(CARDS at "A", hat = listOf(EIGHT, EIGHT))).onward()
        assertEquals(listOf(8, 4), listOf(a, b).map { calling.moves(it).size })

        fun call(seat: Seat, face: Int) = Move.Play(hand(seat), listOf(face - 1), dice(seat.other), word = "Call")
        val thrown = withLuck({ seed -> calling.copy(seed = seed).plays(a, call(a, 5)).plays(b, call(b, 3)) }) { state -> listOf(a, b).map { state.side(it).thrown.last().face } == listOf("2", "5") }.onward()
        assertEquals(listOf(EIGHT) to listOf(FOUR), thrown.side(a).graveyard to thrown.side(a).hat)
        assertEquals("has none left to call", emptyList<Move>(), thrown.moves(b))

        val last = withLuck({ seed -> thrown.copy(seed = seed).plays(a, call(a, 5)) }) { it.side(b).thrown.last().face != "5" }.onward()
        assertEquals(listOf(EIGHT, CARDS) to listOf(CARDS), last.side(a).graveyard to last.side(b).graveyard)
        assertTrue(last.step is Step.Picking)
    }

    @Test
    fun eitherSeatMayResignAtAnyTime() {
        val match = DiceJiuJitsu.matchFrom(bout(side(LARGE_RED at 1), side(LARGE_RED at 2)), players = 2)

        assertEquals(listOf(a, b), match.mayResign)
        assertEquals(wonBy(setOf(a)), match.resigning(listOf(b)).outcome)
    }

    @Test
    fun withMoreSeatsEachDieMeetsTheOneThatStandsFromTheStartersAndTheLastToStandTakesThemAll() {
        val first = bout(side(TWELVE at 9), side(EIGHT at 6), side(TWENTY at 17)).met()
        assertEquals(Step.Standing to "wins, 9 to 6", first.step to first.said?.text)
        assertEquals("the die it beat dims", setOf(0), DiceJiuJitsu.view(first, c).piles.single { it.id == dice(b) }.faded)

        val won = first.met()
        assertEquals(c, won.boutWinner)

        val next = won.collects(c)
        assertEquals(listOf(TWELVE, EIGHT, TWENTY), next.side(c).graveyard)
        assertEquals("the next seat goes first", b to listOf(b, c, a), next.starter to next.order)
    }

    @Test
    fun withMoreSeatsEveryoneSeesTheChipInFrontOfWhoeverGoesFirst() {
        fun chips(state: DiceJiuJitsuState) = state.sides.keys.map { seat -> DiceJiuJitsu.view(state, seat).piles.filter { DiceJiuJitsu.chip in it.pieces }.map { it.id.seat } }.distinct().single()

        val first = bout(side(TWELVE at 9), side(EIGHT at 6), side(TWENTY at 17))
        assertEquals(listOf(a), chips(first))
        assertEquals(listOf(b), chips(first.met().met().collects(c)))
        assertEquals("with two, both dice meet at once", emptyList<Seat>(), chips(bout(side(TWELVE at 9), side(EIGHT at 6))))
    }

    @Test
    fun theWinnerOfAWarGoesOnWithTheDieThatWonItOrByHouseRuleTheOneThatTied() {
        val war = bout(side(FOUR at 4), side(LARGE_RED at 4), side(TWENTY at 7)).met()
        assertEquals(Step.Picking(setOf(a, b), isWar = true) to emptyList<Move>(), war.step to war.moves(c))
        assertEquals(listOf(FOUR, LARGE_RED), war.warred.values.map { it.sort })

        // A vowel had the first throw again before it tied
        fun won(rules: Rules) = bout(side(LETTERS at "E", FOUR at 4, TWENTY at 9), side(LARGE_RED at 4, EIGHT at 2), side(TWELVE at 7), rules = rules)
            .let { it.copy(warred = mapOf(a to it.side(a).thrown[1], b to it.side(b).thrown[0])) }.met()
        val tied = Rules.DEFAULT.with(DiceJiuJitsu.goesOnOption, DiceJiuJitsu.FIRST)

        assertEquals(a, won(Rules.DEFAULT).met().boutWinner)
        assertEquals(c, won(tied).met().boutWinner)
        assertEquals("what no longer meets another dims", listOf(FOUR.showing("4")), DiceJiuJitsu.view(won(tied), a).piles.single { it.id == dice(a) }.run { pieces.filterIndexed { at, _ -> at !in faded } })

        val queen = bout(side(TWELVE at 5, CARDS at "Q"), side(EIGHT at 5, LARGE_RED at 3), side(CARDS at "K"), rules = tied)
            .let { it.copy(warred = mapOf(a to it.side(a).thrown[0], b to it.side(b).thrown[0])) }.met().met().collects(c)
        assertEquals("a card that wins goes by the die it beat, and not by the queen that won the war before", listOf("K"), queen.owed)
    }

    @Test
    fun diceMeetInTheRingWhereTheOneThatWinsStaysOnItsSide() {
        fun DiceJiuJitsuState.ring() = DiceJiuJitsu.corners.map { seen(it, by = c).singleOrNull() }
        fun DiceJiuJitsuState.lit(seat: Seat) = DiceJiuJitsu.view(this, c).piles.single { it.id == dice(seat) }.run { pieces.size - faded.size }
        val nine = TWELVE.showing("9")

        val rolling = bout(side(EIGHT at 6), side(TWELVE at 9), side(FOUR at 3))
        assertEquals(listOf(null, null) to 1, rolling.ring() to rolling.lit(a))

        val meeting = rolling.onward()
        assertEquals(listOf(EIGHT.showing("6"), nine), meeting.ring())
        assertEquals("each from its own seat", emptyList<OddDie>(), meeting.seen(dice(a), by = c) + meeting.seen(dice(b), by = c))
        assertEquals("whose room is kept", setOf(0), DiceJiuJitsu.view(meeting, c).piles.single { it.id == dice(a) }.gaps)

        val stands = meeting.onward()
        assertEquals(listOf(null, nine) to 0, stands.ring() to stands.lit(a))
        assertEquals(listOf(FOUR.showing("3"), nine), stands.onward().ring())
        assertEquals(listOf(null, nine), stands.met().ring())
        assertEquals("all touched where they lie", listOf(dice(a), dice(c), DiceJiuJitsu.corners[1]), (stands.met().moves(b).single() as Move.Say).at)

        val two = DiceJiuJitsu.view(DiceJiuJitsu.start(2, Rules.DEFAULT, seed = 1), a).piles.map { it.id }
        assertTrue("two players' dice face each other as they lie", DiceJiuJitsu.corners.none { it in two })
    }

    @Test
    fun theDiceOfAWarStayInTheRingUntilTheNextAreThrown() {
        val war = bout(side(FOUR at 4), side(LARGE_RED at 4), side(TWENTY at 7)).met()
        assertEquals(listOf(a, b), war.ring)

        val picked = war.picks(a, TWENTY)
        assertEquals("beside which a pick lies", listOf(TWENTY.showing("")), picked.seen(dice(a), by = a))
        assertEquals(listOf(null, null), picked.picks(b, TWENTY).ring)
    }

    private val everyone = Rules.DEFAULT.with(DiceJiuJitsu.everyoneOption, true)
    private val surrendering = Rules.DEFAULT.with(DiceJiuJitsu.surrenderOption, true)

    @Test
    fun byHouseRuleEveryoneFightsInAWarAndOnlyTheirNewDiceCount() {
        // The first has already lost to the second, which ties with the third
        val war = bout(side(LARGE_RED at 1), side(TWENTY at 6), side(FOUR at 6), rules = everyone).copy(starter = c, order = listOf(c, a, b)).met().met()
        assertEquals(Step.Picking(setOf(a, b, c), isWar = true) to listOf(c, a, b), war.step to war.order)

        val thrown = war.picks(a, TWENTY).picks(b, LARGE_RED).picks(c, MEDIUM_BLUE)
        val fought = thrown.copy(sides = mapOf(a to side(LARGE_RED at 1, TWENTY at 20), b to side(TWENTY at 6, LARGE_RED at 2), c to side(FOUR at 6, MEDIUM_BLUE at 1)))
        assertEquals("the last of each alone is lit", setOf(0), DiceJiuJitsu.view(fought, a).piles.single { it.id == dice(b) }.faded)

        val won = fought.met().met()
        assertEquals(a, won.boutWinner)
        assertEquals("wins all that was thrown", 6, won.collects(a).side(a).graveyard.size)
    }

    @Test
    fun whoeverHasNoDieLeftIsOutOfAWarThatEveryoneFights() {
        fun war(second: Side, third: Side) = bout(side(TWENTY at 6), second, third, rules = everyone).met()

        assertEquals(setOf(a, c), (war(side(FOUR at 6, hat = emptyList()), side(LARGE_RED at 1)).step as Step.Picking).due)

        val alone = bout(side(TWENTY at 6, hat = emptyList()), side(FOUR at 6, hat = emptyList()), side(LARGE_RED at 1), rules = everyone).met()
        assertEquals(c to "has the only die left to throw", alone.boutWinner to alone.said?.text)

        val none = bout(side(TWENTY at 6, hat = emptyList()), side(FOUR at 6, hat = emptyList()), side(LARGE_RED at 1, hat = emptyList()), rules = everyone).met()
        assertEquals("with none at all the dice there go on", listOf(b, c), none.order)
    }

    @Test
    fun aSquareOffIsForItsTwoAloneEvenWhereEveryoneFightsInAWar() {
        val war = bout(side(FOUR at 3), side(LARGE_RED at 3), side(), rules = everyone).copy(squareOff = b, order = listOf(a, b)).met()

        assertEquals(setOf(a, b), (war.step as Step.Picking).due)
    }

    @Test
    fun aSurrenderIsToldOnlyOnceEveryoneAtWarHasPicked() {
        fun war(rules: Rules) = bout(side(FOUR at 4), side(LARGE_RED at 4), side(TWENTY at 7), rules = rules).met()
        fun DiceJiuJitsuState.views() = listOf(a, b, c).map { DiceJiuJitsu.view(this, it) }
        fun DiceJiuJitsuState.watched() = watched(views(), before = watched(war(surrendering).views(), before = null))

        assertFalse("not by default", DiceJiuJitsu.surrender in war(Rules.DEFAULT).moves(a))
        assertFalse("nor outside a war", DiceJiuJitsu.surrender in DiceJiuJitsu.start(3, surrendering, seed = 1).moves(a))
        assertEquals("nor once a die is picked", emptyList<Move>(), war(surrendering).picks(a, TWENTY).moves(a))

        val gave = war(surrendering).plays(b, DiceJiuJitsu.surrender)
        val picked = war(surrendering).picks(b, TWENTY)
        assertEquals("looks like any pick", listOf(a, c).map { DiceJiuJitsu.view(picked, it) }, listOf(a, c).map { DiceJiuJitsu.view(gave, it) })
        assertEquals("to someone without a seat too", picked.watched(), gave.watched())
        assertEquals("has made up its mind", emptyList<Move>(), gave.moves(b))

        val thrown = gave.picks(a, TWENTY)
        assertEquals(Notice("surrenders", b), thrown.said)
        assertEquals("the other's die is at stake", listOf(FOUR, TWENTY), thrown.side(a).thrown.map { it.sort })
        assertEquals("against the next", listOf(a, c), thrown.onward().ring)
    }

    @Test
    fun whoIsLeftGoesOnWhenBothAtWarSurrenderAndWithNobodyLeftAllDiceGoBack() {
        fun DiceJiuJitsuState.bothSurrender() = plays(a, DiceJiuJitsu.surrender).plays(b, DiceJiuJitsu.surrender).onward()

        val left = bout(side(FOUR at 4), side(LARGE_RED at 4), side(CARDS at "J"), rules = surrendering).met().bothSurrender()
        assertEquals("${listOf(a, b).named} surrender", left.said?.text)
        assertEquals(c, left.onward().boutWinner)
        assertEquals("a card that was in no war does what it does", listOf("J"), left.onward().collects(c).owed)

        val none = bout(side(FOUR at 4), side(LARGE_RED at 4), rules = surrendering).onward().bothSurrender()
        assertEquals(listOf(listOf(FOUR), listOf(LARGE_RED)), listOf(a, b).map { none.side(it).graveyard })
        assertTrue(none.step is Step.Picking && none.warred.isEmpty())
    }

    @Test
    fun whoeverSurrendersAWarThatEveryoneFightsStaysOutOfTheNextOfThatBout() {
        val war = bout(side(FOUR at 4), side(LARGE_RED at 4), side(TWENTY at 7), rules = everyone.with(DiceJiuJitsu.surrenderOption, true)).met()
        val thrown = war.plays(b, DiceJiuJitsu.surrender).picks(a, TWENTY).picks(c, LARGE_RED)
        val again = thrown.copy(sides = thrown.sides + mapOf(a to side(FOUR at 4, TWENTY at 3), c to side(TWENTY at 7, LARGE_RED at 3))).met()

        assertEquals(Step.Picking(setOf(a, c), isWar = true), again.step)
        assertEquals(setOf(a, c), again.warred.keys)
    }

    @Test
    fun theDieThatWinsAWarGoesHomeWhereTheOriginalGoesOn() {
        val tied = Rules.DEFAULT.with(DiceJiuJitsu.goesOnOption, DiceJiuJitsu.FIRST)
        val won = bout(side(FOUR at 4, TWENTY at 9), side(LARGE_RED at 4, EIGHT at 2), side(LARGE_RED at 1), rules = tied)
            .let { it.copy(warred = mapOf(a to it.side(a).thrown[0], b to it.side(b).thrown[0])) }.met()
        assertEquals(listOf(null, null), won.ring)

        assertEquals(listOf(FOUR.showing("4")), won.onward().seen(DiceJiuJitsu.corners[0], by = a))
        assertEquals("until the bout is won", listOf(FOUR.showing("4")), won.met().seen(DiceJiuJitsu.corners[0], by = a))
    }

    @Test
    fun withMoreSeatsACardThatWinsWorksOnWhicheverLoserItsWinnerPicks() {
        val won = bout(side(CARDS at "J"), side(LARGE_RED at 1, graveyard = listOf(FOUR)), side(LARGE_RED at 2, graveyard = listOf(TWENTY))).met().met().collects(a)
        assertEquals(Step.Aiming(listOf(b, c)), won.step)
        assertEquals(listOf(b, c).map { Move.Point(it) }, won.moves(a))

        val jack = won.plays(a, won.moves(a).last())
        assertEquals("takes one of the lowest from ${c.named}'s graveyard", jack.said?.text)

        val king = bout(side(CARDS at "K"), side(LARGE_RED at 1), side(LARGE_RED at 2)).met().met().collects(a).run { plays(a, moves(a).first()) }
        assertEquals("picks for the one it picked", plenty to emptyList<Sort>(), king.offered(a) to king.offered(b))
        assertEquals("and sees no other's pick", listOf(null), king.picks(c, TWENTY).seen(dice(c), by = a))
    }

    @Test
    fun aCardEndsWithTheSeatItWasFor() {
        val swapping = DiceJiuJitsuState(mapOf(a to Side(emptyList(), listOf(TWENTY)), b to Side(plenty), c to Side(plenty)), Rules.DEFAULT, seed = 1, Step.Swapping, king = a, loser = b, winner = a)
        val swapped = swapping.plays(a, swapGraveyards)

        assertEquals("its winner swapped away every die it had", setOf(b, c), swapped.contenders.stillIn.toSet())
        assertEquals("so the king it had goes too", null, swapped.king)
        assertTrue(swapped.moves(b).isNotEmpty())
    }

    @Test
    fun aSeatWithNoDiceLeftIsOutAndTheDealGoesPastItUntilOneIsLeft() {
        val won = bout(side(TWENTY at 9), side(FOUR at 1, hat = emptyList()), side(EIGHT at 3)).met().met().collects(a)
        assertEquals(setOf(a, c), won.contenders.stillIn)
        assertEquals(c to listOf(c, a), won.starter to won.order)
        assertEquals(listOf(Fact("Out", seats = setOf(b))), DiceJiuJitsu.view(won, a).facts.filter { b in it.seats })

        val last = won.copy(step = Step.Rolling, sides = won.sides + mapOf(a to (side(TWENTY at 9) of a), c to (side(EIGHT at 3, hat = emptyList()) of c))).met()
        assertEquals(outcomeOf(listOf(setOf(a), setOf(c), setOf(b))), DiceJiuJitsu.outcome(last.collects(a)))
    }
}
