package com.sqftware.gamenight.games.chardee

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Panel
import com.sqftware.gamenight.table.Phrase
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.callTimeOut
import com.sqftware.gamenight.table.played
import com.sqftware.gamenight.table.sensibleMove
import com.sqftware.gamenight.table.with
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChardeeTest : GameContract<ChardeeState>(Chardee) {
    override val seeds = 1L..2L

    override fun choose(snapshot: Snapshot, random: Random): Move? = snapshot.sensibleMove(random)

    // Dee and Dennis are the Golden Geese, whose turn it is, and Mac and Charlie the Thundermen
    private val dee = Seat(0)
    private val mac = Seat(1)
    private val dennis = Seat(2)
    private val charlie = Seat(3)
    private val table = Chardee.start(players = 4, Rules.DEFAULT, seed = 0).copy(turn = 0, stage = Stage.Draw)
    private val cards = Level.entries.flatMap { table.dealt.getValue(it) }

    private val showAnswer = Move.Say("Show the answer")
    private val failed = Move.Say("Failed")

    private fun card(task: Task) = cards.first { it.task == task }

    private fun ChardeeState.with(task: Task) = trying(card(task), turn)

    private fun ChardeeState.moves(seat: Seat) = Chardee.choices(this, seat).map { it.move }

    private fun ChardeeState.does(seat: Seat, move: Move) = Chardee.choices(this, seat).first { it.move == move }.effect(move)

    /** As it is once nothing more happens by itself. */
    private fun ChardeeState.settled(): ChardeeState = generateSequence(this) { it.onward() }.last()

    private fun ChardeeState.after(seconds: Int): ChardeeState = (1..seconds).fold(this) { state, _ -> state.ticked().settled() }

    private fun ChardeeState.answered(team: Int) = with(Task.TRIVIA).run { cast.judges.first().let { does(it, showAnswer).does(it, Move.PointAt(tape(team), 0)).settled() } }

    private val ChardeeState.cast get() = checkNotNull(trial).cast

    private fun ChardeeState.on(level: Level, team: Int = 0) = copy(sides = sides.mapIndexed { index, side -> if (index == team) side.copy(passed = level.ordinal) else side })

    @Test
    fun theThirdCardOfATeamTakesItToTheNextLevelAndStopsTheClock() {
        val once = table.answered(team = 0)
        val thrice = once.copy(turn = 0).answered(team = 0).copy(turn = 0).answered(team = 0)

        assertEquals(1, once.sides[0].won.size)
        assertEquals(1, once.turn)
        assertEquals(1 to emptyList<Card>(), thrice.sides[0].run { passed to won })
        assertNull(thrice.tick)
        assertEquals(1, thrice.does(charlie, Chardee.startClock).turn)
    }

    @Test
    fun aCardThatIsFailedAloneMayBeStolenOnceAndTheTurnIsTheThievesEitherWay() {
        val dare = Card("Pain", Task.DARE, "Hold an ice cube.", seconds = 3)
        fun ChardeeState.judged(by: Seat, move: Move) = does(cast.triers.first(), Move.Say("Start the 3 seconds")).does(by, move).settled()
        val steal = table.trying(dare, by = 0).judged(mac, failed)

        assertEquals(listOf(callTimeOut), steal.moves(dee))
        val passed = steal.does(mac, Chardee.pass)
        assertEquals(Stage.Draw to 1, passed.stage to passed.turn)

        val stolen = steal.does(charlie, Chardee.steal).judged(dee, Dare.didIt)
        assertEquals(listOf(0, 1), stolen.sides.map { it.won.size })
        assertEquals(1, stolen.turn)

        val lost = steal.does(charlie, Chardee.steal).judged(dee, failed)
        assertEquals(Stage.Draw to 1, lost.stage to lost.turn)
    }

    @Test
    fun aPuzzleWhoseAnswerTheOthersHaveReadCannotBeStolen() {
        val puzzle = table.trying(Card("Puzzles", Task.DARE, "Say the days.", answer = "Friday", seconds = 3), by = 0)
        fun ChardeeState.told(seat: Seat) = viewOf(seat).piles.first { it.id == cardPile }.pieces.map { (it as Phrase).words }.single()

        assertTrue("Friday" in puzzle.told(mac))
        assertFalse("Friday" in puzzle.told(dennis))
        assertEquals(Stage.Draw, puzzle.does(dee, Move.Say("Start the 3 seconds")).does(mac, failed).settled().stage)
    }

    @Test
    fun howToPlayOpensWithACardInPlayBesideThoseThatEachTeamHasWon() {
        val shown = Chardee.played(Chardee.inPlay, seats = 4, Rules.DEFAULT).state

        assertEquals(Task.DARE to listOf(1, 1), shown.trial?.card?.task to shown.sides.map { it.won.size })
    }

    @Test
    fun whoIsSentTakesTurnsWithinATeam() {
        val first = table.with(Task.FINGERS)
        val second = first.with(Task.FINGERS)

        assertEquals(listOf(dee, mac), first.cast.sent)
        assertEquals(listOf(dennis, charlie), second.cast.sent)
    }

    @Test
    fun onlyThoseWhoDrawAClueSeeItAndOnlyBeforeTheTimeRuns() {
        val clue = table.with(Task.CLUE)
        fun ChardeeState.seen(seat: Seat) = viewOf(seat).piles.flatMap { it.secret }.map { (it as Phrase).words }

        assertEquals(listOf(listOf(card(Task.CLUE).answer), emptyList()), listOf(dee, dennis).map(clue::seen))
        val drawing = clue.does(dee, Clue.seen).does(mac, Clue.seen)
        assertEquals(emptyList<String>(), drawing.seen(dee))
        assertEquals(1, drawing.does(mac, Clue.gotIt).settled().sides[1].won.size)
        assertEquals(90, clue.after(seconds = 30).trial?.left)
    }

    @Test
    fun aTeamInJailGetsOutOnceItHasEatenEveryIngredientOfACake() {
        val jailed = table.taking(Card("Chance", Task.JAIL, "Go to jail."))
        val back = jailed.toTurn().copy(turn = 0).toTurn()
        fun ChardeeState.bites(ingredient: Int, times: Int) = (1..times).fold(this) { state, _ -> state.does(dennis, Move.PointAt(ingredient(ingredient), 0)) }

        assertEquals(1, jailed.turn)
        assertEquals(emptyList<Move>(), back.moves(mac) - callTimeOut)

        val late = back.bites(0, times = 4).after(seconds = 10)
        assertEquals(1, late.turn)
        assertEquals(listOf(4, 0, 0, 0, 0, 0), late.sides[0].eaten)

        val out = (0 until INGREDIENTS).fold(back) { state, ingredient -> state.bites(ingredient, BITES) }
        assertNull(out.sides[0].eaten)
        assertEquals(Stage.Draw to 0, out.stage to out.turn)
    }

    private fun ChardeeState.caught(offense: Offense, culprit: Seat) = does(mac, callTimeOut).does(mac, Move.PointAt(rule(offense), 0)).does(mac, Move.Point(culprit))

    @Test
    fun aWholeTeamPaysFiveSecondsWhileTheClockStandsStill() {
        val penalty = table.caught(Offense.QUESTION, dennis)

        assertEquals(emptyList<Move>(), listOf(dee, mac, dennis, charlie).flatMap { penalty.moves(it) })
        val done = penalty.after(seconds = DRINK)
        assertEquals(table.left to null, done.left to done.timeOut)
    }

    @Test
    fun theOthersCountOutAPenaltyInBodyAsSlowlyAsTheyLike() {
        val penalty = table.on(Level.BODY).caught(Offense.CURSE, dee)

        assertNull(penalty.tick)
        assertEquals(listOf(emptyList(), listOf(Chardee.count)), listOf(dennis, charlie).map { penalty.moves(it) })
        assertNull((1..DRINK).fold(penalty) { state, _ -> state.does(charlie, Chardee.count) }.timeOut)
    }

    @Test
    fun aTimeOutCanBeTakenBack() = assertEquals(table, table.does(dee, callTimeOut).does(charlie, Chardee.startClock))

    @Test
    fun theOthersMoveUpWhenATeamIsCaughtCheatingButNeverWinByIt() {
        assertEquals(listOf(0, 1), table.caught(Offense.CHEAT, dee).sides.map { it.passed })
        assertEquals(listOf(2, 2), table.on(Level.SPIRIT).caught(Offense.CHEAT, dee).sides.map { it.passed })
        assertEquals(listOf(1, 2), table.on(Level.SPIRIT).on(Level.SPIRIT, team = 1).caught(Offense.CHEAT, dee).sides.map { it.passed })

        fun ChardeeState.costs() = copy(timeOut = TimeOut(mac)).viewOf(mac).piles.single { it.id == rule(Offense.CHEAT) }.pieces.filterIsInstance<Panel>().single().toString()
        assertTrue("The other team moves up a level" in table.costs())
        assertTrue("They go back a level" in table.on(Level.SPIRIT, team = 1).costs())
    }

    @Test
    fun whoeverDropsAnAccentLosesTheCardToTheOthers() {
        val once = table.with(Task.GLOBE).does(dee, Globe.spin).settled()
        val spun = once.does(mac, Globe.spin).settled().copy(turn = 0)
        val accents = checkNotNull(spun.spoken).accents

        assertTrue(accents[0] in checkNotNull(once.viewOf(dee).notice).text)
        assertEquals(2, accents.distinct().size)
        val dropped = spun.caught(Offense.ACCENT, charlie).after(seconds = DRINK)
        assertEquals(listOf(listOf(card(Task.GLOBE)), emptyList()), dropped.sides.map { it.won })
        assertNull(dropped.spoken)

        val last = spun.on(Level.SPIRIT).run { copy(sides = sides.with(0, sides[0].copy(passed = 1, won = listOf(card(Task.GRAPES))))) }.caught(Offense.ACCENT, charlie).after(seconds = DRINK)
        assertEquals("Nobody loses a turn by it", 2 to 0, last.sides[0].passed to last.turn)
    }

    @Test
    fun theCardInPlayIsFinishedAfterTheBuzzerAndThenWhoeverIsFurtherAlongWins() {
        val late = table.on(Level.BODY, team = 1).copy(left = 1).with(Task.TRIVIA).after(seconds = 1)

        assertEquals(0, late.left)
        assertNotNull(late.trial)
        val won = late.does(mac, showAnswer).does(mac, Move.PointAt(tape(0), 0)).settled()
        assertEquals(1, (won.stage as Stage.Smash).winner)
    }

    @Test
    fun whatIsNewOfACardIsToldAfterTheBuzzerToo() {
        val dare = table.copy(left = 2).trying(Card("Pain", Task.DARE, "Hold an ice cube.", seconds = 4), by = 0).does(dee, Move.Say("Start the 4 seconds"))
        fun told(seconds: Int) = checkNotNull(dare.after(seconds).viewOf(mac).notice).text

        assertTrue("Whoever wins this card" in told(seconds = 3))
        assertEquals("Time! Did they do it?", told(seconds = 4))
    }

    @Test
    fun aTieAtTheBuzzerIsSettledByTheTossOfACoin() {
        val tie = table.copy(left = 1).after(seconds = 1)
        val winners = listOf(Chardee.heads, Chardee.tails).map { call -> tie.does(dennis, call).settled().stage as Stage.Smash }.map { it.winner }

        assertEquals(emptyList<Move>(), tie.moves(mac))
        assertEquals(setOf(0, 1), winners.toSet())
    }

    @Test
    fun theWinnersHaveWonOnceTheOthersPieceIsInPieces() {
        val past = table.copy(sides = table.sides.map { it.copy(passed = 2) }).copy(stage = Stage.Smash(1, "win the toss"))
        val smashed = (1..SMASHES).fold(past) { state, _ -> state.does(mac, Move.PointAt(victim, 0)) }

        assertEquals(emptyList<Move>(), past.moves(dee))
        assertNull(Chardee.outcome(past))
        assertEquals(listOf(setOf(mac, charlie), setOf(dee, dennis)), Chardee.outcome(smashed)?.places?.map { it.toSet() })
        assertEquals(Chardee.outcome(smashed), Chardee.outcome(past.after(seconds = 20)))
    }

    @Test
    fun anyShardMayBeTriedInAnyGapButOnlyItsOwnTakesIt() {
        val bottle = table.with(Task.BOTTLE)
        val wrong = bottle.does(dee, Bottle.fit(0, into = 3))

        assertEquals(SHARDS.size * SHARDS.size, bottle.moves(dennis).size)
        assertEquals(emptyList<Move>(), bottle.moves(mac))
        assertEquals(emptySet<Int>(), (wrong.trial as Bottle).placed)
        val whole = SHARDS.indices.fold(wrong) { state, shard -> state.does(dennis, Bottle.fit(shard)) }
        assertEquals(1, whole.settled().sides[0].won.size)
        val late = wrong.after(seconds = 45)
        assertTrue(late.stage is Stage.Steal)
        assertNotEquals("It breaks anew for the thieves", (wrong.trial as Bottle).scattered, (late.does(mac, Chardee.steal).trial as Bottle).scattered)
    }

    private val down = Move.Touch(Darts.target, 0)
    private val off = Move.Touch(Darts.target, 0, isDown = false)

    @Test
    fun aFingerStaysOnTheBullseyeUntilADartIsOnItsWayAndIsOffItBeforeThatLands() {
        val ready = table.with(Task.DARTS)
        val thrown = ready.does(dee, down).does(mac, Darts.throwDart)
        val dodged = thrown.does(dee, off).ticked()

        assertEquals(emptyList<Move>(), ready.moves(mac))
        assertEquals("took one right through the finger", thrown.ticked().trial?.ending?.how)
        assertNull(dodged.trial?.ending)
        assertEquals("flinched", dodged.does(dee, down).does(dee, off).trial?.ending?.how)

        val brave = (1..3).fold(dodged) { state, _ -> state.does(dee, down).does(charlie, Darts.throwDart).does(dee, off).ticked() }
        assertEquals(1, brave.settled().sides[0].won.size)
    }

    @Test
    fun aDartIsNeitherWaitedForNorThrownAtNobody() {
        val ready = table.with(Task.DARTS)
        val thrown = ready.does(dee, down).does(mac, Darts.throwDart)

        assertTrue(ready.after(seconds = 30).stage is Stage.Steal)
        assertEquals(1, ready.does(dee, down).after(seconds = 30).sides[0].won.size)
        assertEquals("Whoever was gone puts their finger back first", listOf(listOf(down), emptyList()), Chardee.resumed(thrown).let { back -> listOf(dee, mac).map { back.moves(it) } })
    }

    @Test
    fun theFirstFingerToLetGoLosesOnceBothAreDown() {
        fun finger(spot: Int, isDown: Boolean = true) = Move.Touch(Holding.table, spot, isDown)
        val one = table.with(Task.FINGERS).does(dee, finger(0))
        val both = one.does(dee, finger(0, isDown = false)).does(dee, finger(0)).does(mac, finger(1))

        assertNull(one.trial?.ending)
        assertEquals(1, both.after(seconds = 5).does(dee, finger(0, isDown = false)).settled().sides[1].won.size)
        assertEquals("One lifted as the other went down has lost nothing", setOf(mac) to null, (both.does(dee, finger(0, isDown = false)).trial as Holding).run { down to ending })
        assertEquals(Stage.Draw to 1, one.after(seconds = 30).run { stage to turn })
    }

    @Test
    fun whoeverGobblesMoreGrapesGetsTheCard() {
        val gobbling = generateSequence(table.with(Task.GRAPES)) { state -> (if (state.trial is Gobble && state.trial?.ending == null) state.does(mac, Gobble.gobble) else state).ticked() }.first { it.trial?.ending != null }

        assertTrue((gobbling.trial as Gobble).run { eaten(1) > eaten(0) })
        assertEquals(1, gobbling.settled().sides[1].won.size)
    }

    @Test
    fun aNameSticksUnlessTheTeamRefusesIt() {
        val naming = table.with(Task.RENAME).does(charlie, Rename.type)
        val named = Chardee.choices(naming, charlie).first { it.move is Move.Write }.let { it.effect((it.move as Move.Write).copy(text = "wet blankets")) }.settled()

        assertEquals("Wet Blankets" to 1, named.sides[0].run { name to won.size })
        assertTrue(naming.does(charlie, Rename.refuse).settled().stage is Stage.Steal)
    }

    @Test
    fun aTeammateMayTakeOverTheTyping() {
        val naming = table.with(Task.RENAME).does(charlie, Rename.type)
        val taken = naming.does(mac, Rename.takeOver)

        assertEquals(charlie, (naming.trial as Rename).typist)
        assertEquals(mac, (taken.trial as Rename).typist)
        assertTrue(Chardee.choices(taken, charlie).none { it.move is Move.Write })
    }

    @Test
    fun noCardOfSpiritWinsTheGameByLuck() = assertTrue((1L..50L).none { seed -> decks(Random(seed), emptyList()).getValue(Level.SPIRIT).any { it.task == Task.SKIP || it.task == Task.GAIN } })

    @Test
    fun aDeckThatRunsOutIsShuffledAgainWithoutTheCardsThatTeamsHold() {
        val won = table.dealt.getValue(Level.MIND).take(2)
        val empty = table.copy(decks = table.decks + (Level.MIND to emptyList()), sides = table.sides.mapIndexed { team, side -> if (team == 1) side.copy(won = won) else side })

        assertEquals(table.dealt.getValue(Level.MIND).size - won.size - 1, empty.drawing().decks.getValue(Level.MIND).size)
    }
}
