package com.sqftware.gamenight.games.battleship

import com.sqftware.gamenight.games.battleship.Battleship.SALVO
import com.sqftware.gamenight.games.battleship.Battleship.UNTIL_A_MISS
import com.sqftware.gamenight.games.battleship.Battleship.hole
import com.sqftware.gamenight.games.battleship.Battleship.namingOption
import com.sqftware.gamenight.games.battleship.Battleship.pegs
import com.sqftware.gamenight.games.battleship.Battleship.pile
import com.sqftware.gamenight.games.battleship.Battleship.shotsOption
import com.sqftware.gamenight.games.battleship.Battleship.start
import com.sqftware.gamenight.games.battleship.Battleship.touchOption
import com.sqftware.gamenight.games.battleship.Battleship.tray
import com.sqftware.gamenight.games.battleship.Ship.BATTLESHIP
import com.sqftware.gamenight.games.battleship.Ship.CARRIER
import com.sqftware.gamenight.games.battleship.Ship.CRUISER
import com.sqftware.gamenight.games.battleship.Ship.DESTROYER
import com.sqftware.gamenight.games.battleship.Ship.SUBMARINE
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.MatchCheck
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Premove
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.matchFrom
import com.sqftware.gamenight.table.other
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.results
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.with
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BattleshipTest : GameContract<BattleshipState>(Battleship) {
    private val ann = Seat(0)
    private val bob = Seat(1)

    override val seeds = 1L..3L

    /** One that fires once it has aimed, or a game would rarely be played out. */
    override fun choose(snapshot: Snapshot, random: Random): Move = snapshot.moves.run {
        firstOrNull { it is Move.Say && (it.word.startsWith("Fire") || it == start) && random.nextInt(4) > 0 } ?: random(random)
    }

    /** Ships are each moved where the other seat has not shot yet, at every step until the end, which must change nothing that it is sent or may do. */
    override fun checks(playthrough: Playthrough<BattleshipState>): List<MatchCheck<BattleshipState>> {
        val random = Random(1)

        return super.checks(playthrough) + { match, _ -> if (match.state.winners.isEmpty()) seats(2).forEach { match.state.assertHidesFleetOf(it, random) } }
    }

    private fun at(name: String) = Square(name.drop(1).toInt() - 1, name[0] - 'A')

    /** Ann's fleet down the left of her tray, every ship in a column of its own, and Bob's along the top of his, every ship in a row of its own. */
    private val annsFleet = Ship.entries.associateWith { Lying(Square(2 * it.ordinal, 0), isDown = true) }
    private val bobsFleet = Ship.entries.associateWith { Lying(Square(0, 2 * it.ordinal)) }

    private fun playing(rules: Rules = Rules.DEFAULT) = BattleshipState(rules, ann, seed = 1, fleets = listOf(annsFleet, bobsFleet), ready = setOf(ann, bob))

    private fun placing(rules: Rules = Rules.DEFAULT, fleet: Fleet = emptyMap()) = BattleshipState(rules, ann, seed = 1, fleets = listOf(fleet, emptyMap()))

    private fun BattleshipState.put(ship: Ship, square: String, seat: Seat = ann) = Battleship.play(this, seat, Move.Play(pile(ship, seat), listOf(0), tray(at(square), seat)))

    private fun BattleshipState.turned(ship: Ship, seat: Seat = ann) = Battleship.play(this, seat, Move.Flip(pile(ship, seat), pile(ship, seat), Battleship.TURN))

    private fun BattleshipState.aim(vararg squares: String) = squares.fold(this) { state, square -> Battleship.play(state, state.turn, Move.Play(pegs(state.turn), listOf(0), hole(at(square), state.turn))) }

    /** [turn] fires at [squares], and hears the answer. */
    private fun BattleshipState.fire(vararg squares: String): BattleshipState {
        val aimed = aim(*squares)
        val word = if (squares.size == 1) "Fire at ${squares.single()}" else "Fire ${squares.size} shots"

        return Battleship.making(aimed, turn, Move.Say(word))
    }

    private fun BattleshipState.heard(seat: Seat) = Battleship.view(this, seat).notice

    @Test
    fun theSeatWaitingSetsAsideAShotAtAnyHoleItHasYetToShootAtWhichIsAimedAndThenFired() {
        fun shot(square: String) = Premove(listOf(Move.Play(pegs(bob), listOf(0), hole(at(square), bob)), Move.Say("Fire at $square")))
        val bobs = playing().copy(turn = bob)
        val fired = bobs.fire("B2")

        assertEquals(emptyList<Premove>(), Battleship.premoves(placing(), bob))
        assertEquals(emptyList<Premove>(), Battleship.premoves(playing(), ann))
        assertEquals(Battleship.legalMoves(bobs, bob).filterIsInstance<Move.Play>(), Battleship.premoves(playing(), bob).map { it.first })
        assertEquals(ann, fired.turn)
        assertEquals(listOf(false, true), listOf("B2", "C3").map { shot(it) in Battleship.premoves(fired, bob) })
        assertEquals("as the turn offers them", shot("C3").moves, shot("C3").moves.filter { it in Battleship.legalMoves(bobs, bob) + Battleship.legalMoves(bobs.aim("C3"), bob) })
    }

    @Test
    fun ofAVolleyOfSeveralOnlyAPegIsSetAside() {
        val salvo = playing(Rules.DEFAULT.with(shotsOption, SALVO))

        assertEquals(setOf(1), Battleship.premoves(salvo, bob).map { it.moves.size }.toSet())
        assertEquals(Battleship.legalMoves(salvo.copy(turn = bob), bob).filterIsInstance<Move.Play>(), Battleship.premoves(salvo, bob).map { it.first })
    }

    @Test
    fun aShipPutDownTooNearTheEdgeGoesWhereItFits() {
        assertEquals(Lying(at("A6")), placing().put(CARRIER, "A9").fleets[0][CARRIER])
        assertEquals(Lying(at("F3"), isDown = true), placing().put(CARRIER, "A3").turned(CARRIER).put(CARRIER, "H3").fleets[0][CARRIER])
    }

    @Test
    fun aShipTurnsAboutItsFirstHoleOrAsNearAsItFits() {
        assertEquals(Lying(at("A1"), isDown = true), placing().put(CARRIER, "A1").turned(CARRIER).fleets[0][CARRIER])
        assertEquals(Lying(at("F2"), isDown = true), placing().put(CARRIER, "H2").turned(CARRIER).fleets[0][CARRIER])
        assertEquals(Lying(at("F6"), isDown = true), placing().put(CARRIER, "H9").turned(CARRIER).fleets[0][CARRIER])
    }

    @Test
    fun aShipStillUnderTheTrayIsPutDownBeforeItIsTurned() {
        assertEquals(Lying(at("A1"), isDown = true), placing().turned(DESTROYER).fleets[0][DESTROYER])
        assertEquals(Lying(at("A2"), isDown = true), placing().put(CARRIER, "A1").turned(CARRIER).turned(DESTROYER).fleets[0][DESTROYER])
    }

    @Test
    fun aShipWaitingUnderTheTrayStaysWhereItIsAsOthersArePutDown() {
        fun lies(state: BattleshipState) = Battleship.view(state, ann).piles.associate { it.id to it.place }.filterKeys { it.name in Ship.entries.map(Ship::word) }

        val before = lies(placing())
        val after = lies(placing().put(CARRIER, "A1").put(CRUISER, "C1"))

        assertEquals(before - pile(CARRIER, ann) - pile(CRUISER, ann), after - pile(CARRIER, ann) - pile(CRUISER, ann))
    }

    @Test
    fun shipsThatMayNotTouchAreNotOfferedSquaresBesideEachOtherCornersToo() {
        fun squares(rules: Rules) = Battleship.legalMoves(placing(rules, mapOf(DESTROYER to Lying(at("C3")))), ann).filterIsInstance<Move.Play>().filter { it.from == pile(SUBMARINE, ann) }.map { it.to.name.removePrefix("tray ") }
        val apart = squares(Rules.DEFAULT.with(touchOption, false))

        for (beside in listOf("B2", "B5", "D4", "C1", "C5")) assertFalse(beside, beside in apart)
        assertTrue("A1" in apart && "E1" in apart && "C6" in apart)
        assertTrue("B2" in squares(Rules.DEFAULT))
    }

    @Test
    fun aShuffleLaysAWholeFleetThatKeepsToTheRules() {
        val rules = Rules.DEFAULT.with(touchOption, false)
        val shuffled = Battleship.play(placing(rules), ann, Battleship.shuffle)
        val fleet = shuffled.fleets[0]

        assertEquals(Ship.entries.toSet(), fleet.keys)
        for ((ship, lying) in fleet) assertTrue("$ship at $lying", fleet.allowing(ship, canTouch = false)(lying))
        assertTrue(start in Battleship.legalMoves(shuffled, ann))
    }

    @Test
    fun playStartsOnceBothSeatsAreReadyWithEveryShipDown() {
        val down = annsFleet - DESTROYER
        assertFalse(start in Battleship.legalMoves(placing(fleet = down), ann))

        val annReady = Battleship.play(placing().copy(fleets = listOf(annsFleet, bobsFleet)), ann, start)
        assertEquals(PrintedBoard.OCEAN_GRID, Battleship.view(annReady, bob).board)
        assertEquals(listOf("Ready", "Placing ships"), Battleship.view(annReady, bob).facts.map { it.words })
        assertEquals(emptyList<Move>(), Battleship.legalMoves(annReady, ann))

        val playing = Battleship.play(annReady, bob, start)
        assertEquals(PrintedBoard.BATTLESHIP, Battleship.view(playing, bob).board)
        assertEquals(Notice("goes first", ann), playing.heard(bob))
        assertEquals("Your shot", Battleship.view(playing, ann).ask)
        assertEquals(listOf("Ships 5", "Ships 5"), Battleship.view(playing, bob).facts.map { it.words })
    }

    @Test
    fun aShotIsAnsweredInTheOtherPlayersNameAndThePlayerShotAtHearsWhatItDid() {
        val missed = playing().fire("J10")
        assertEquals(Notice("says “Miss”", bob), missed.heard(ann))
        assertEquals(Notice("fires at J10: a miss", ann), missed.heard(bob))
        assertEquals(bob, missed.turn)

        val hit = missed.fire("A1")
        assertEquals(Notice("says “Hit”", ann), hit.heard(bob))
        assertEquals(Notice("fires at A1: a hit", bob), hit.heard(ann))
        assertEquals(Notice("says “Hit, cruiser”", bob), playing(Rules.DEFAULT.with(namingOption, true)).fire("E2").heard(ann))
    }

    @Test
    fun aPegIsMovedByAnotherHoleAndTakenBackButOnlyTheButtonFires() {
        val aimed = playing().aim("D4")
        val moves = Battleship.legalMoves(aimed, ann)

        assertFalse(Move.Play(pegs(ann), listOf(0), hole(at("D4"), ann)) in moves)
        assertTrue(Move.Take(hole(at("D4"), ann), pegs(ann)) in moves)
        assertEquals(listOf(at("E5")), aimed.aim("E5").aimed)
        assertEquals(ann, aimed.turn)
        assertTrue(Move.Say("Fire at D4") in moves)
    }

    @Test
    fun theOtherPlayerSeesNothingOfAShotUntilItIsFired() {
        val aimed = playing().aim("A1")

        assertEquals(Battleship.view(playing(), bob), Battleship.view(aimed, bob))
        assertTrue(Battleship.view(aimed, ann).piles.single { it.id == hole(at("A1"), ann) }.faded.isNotEmpty())
    }

    @Test
    fun whoeverWatchesSeesEveryAnsweredShotButNoShipUntilTheEnd() {
        fun BattleshipState.watched() = Battleship.matchFrom(this, 2).watching.view.piles.filter { it.pieces.isNotEmpty() }.map { it.id.name }.toSet()
        val start = playing()

        assertEquals(setOf("pegs"), start.watched())
        assertEquals("nothing of a shot until it is fired", start.watched(), start.aim("J10").watched())
        assertEquals(setOf("pegs", "J10"), start.fire("J10").watched())

        val over = start.copy(winners = setOf(ann)).watched()
        assertTrue("$over", over.containsAll(Ship.entries.flatMap { listOf(it.word, "their ${it.word}") }))
    }

    @Test
    fun aSunkShipBlastsLeavesItsOwnersTrayAndIsCrossedOutAndRingedOnTheChart() {
        val sunk = playing().copy(volleys = listOf(Volley(ann, listOf(at("I1"))))).fire("I2")
        fun ringed(state: BattleshipState) = Battleship.view(state, ann).piles.single { it.id.name == "sunk destroyer" }.glow.isNotEmpty()

        assertEquals(Notice("says “You sank my destroyer!”", bob, Sound.BLAST), sunk.heard(ann))
        assertEquals(Notice("fires at I2: a hit, and sinks your destroyer", ann, Sound.BLAST), sunk.heard(bob))
        assertNull(Battleship.view(sunk, bob).piles.firstOrNull { it.id == pile(DESTROYER, bob) })
        assertTrue(ringed(sunk))
        assertFalse(ringed(sunk.fire("J10")))
        assertEquals(listOf("Ships 5", "Ships 4"), Battleship.view(sunk, ann).facts.map { it.words })
    }

    @Test
    fun untilAMissAHitFiresAgain() {
        val rules = Rules.DEFAULT.with(shotsOption, UNTIL_A_MISS)

        assertEquals(ann, playing(rules).fire("A1").turn)
        assertEquals(bob, playing(rules).fire("A1").fire("J10").turn)
    }

    @Test
    fun aSalvoIsAShotForEveryShipStillAfloatAllAnsweredAtOnce() {
        val rules = Rules.DEFAULT.with(shotsOption, SALVO).with(namingOption, true)
        val aimed = playing(rules).aim("A1", "C1", "J10", "J9", "J8", "J7")

        assertEquals(listOf("A1", "C1", "J10", "J9", "J7").map(::at), aimed.aimed)
        assertEquals("Your 5 shots", Battleship.view(playing(rules), ann).ask)

        val fired = playing(rules).fire("A1", "C1", "C2", "J10", "J9")
        assertEquals(Notice("says “3 hits: carrier, battleship”", bob), fired.heard(ann))
        assertEquals(Notice("fires 5 shots: 3 hits", ann), fired.heard(bob))
        assertEquals(Notice("says “No hits”", ann), fired.fire("J10", "J9", "J8", "J7", "J6").heard(bob))
    }

    @Test
    fun aSalvoIsAsManyShotsAsThereAreShipsLeftAndOpenHoles() {
        val sunkTwo = listOf(Volley(ann, listOf("I1", "I2", "G1", "G2", "G3").map(::at)))
        val state = playing(Rules.DEFAULT.with(shotsOption, SALVO)).copy(volleys = sunkTwo, turn = bob)

        assertEquals(3, state.volley)
        assertEquals(2, state.copy(volleys = sunkTwo + Volley(bob, grid.squares.drop(2))).volley)
    }

    @Test
    fun sinkingTheWholeFleetWinsAndShowsWhereItLay() {
        val nearly = grid.squares.filter { it in bobsFleet.squares } - at("A1")
        val won = playing().copy(volleys = listOf(Volley(ann, nearly))).fire("A1")

        assertEquals(outcomeOf(listOf(setOf(ann), setOf(bob))), Battleship.outcome(won))
        assertEquals(Notice("wins: the whole fleet is sunk", ann), won.heard(bob))
        assertEquals(5, Battleship.view(won, bob).piles.count { it.id.name.startsWith("their ") })
    }

    @Test
    fun theStatsCountShotsHitsTheLongestRunAndShipsLost() {
        val nearly = listOf(at("J10")) + grid.squares.filter { it in bobsFleet.squares } - at("A1")
        val state = playing().copy(volleys = listOf(Volley(ann, nearly), Volley(bob, listOf(at("A1"), at("J10")))), turn = ann)
        val results = Battleship.results(state, 2, ann to Move.Play(pegs(ann), listOf(0), hole(at("A1"), ann)), ann to Move.Say("Fire at A1"))

        assertEquals(listOf(18, 2), results.line("Shots fired"))
        assertEquals(listOf(17, 1), results.line("Hits"))
        assertEquals(listOf(17, 1), results.line("Longest run of hits"))
        assertEquals(listOf(0, 5), results.line("Ships lost"))
    }

    private fun BattleshipState.assertHidesFleetOf(seat: Seat, random: Random) {
        val other = seat.other
        val fleet = fleets[seat.index]
        val shot = shots(other).toSet()
        val canTouch = rules[touchOption]
        val elsewhere = if (!isReady) listOf(laid(random, canTouch), fleet - Ship.entries.random(random)) else fleet.keys.filter { ship -> fleet.getValue(ship).squares(ship).none { it in shot } }.mapNotNull { ship ->
            fleet.everywhere(ship, canTouch).filter { it != fleet[ship] && it.squares(ship).none { square -> square in shot } }.randomOrNull(random)?.let { fleet + (ship to it) }
        }

        for (moved in elsewhere.map { copy(fleets = fleets.with(seat, it)) }) {
            assertEquals(Battleship.view(this, other), Battleship.view(moved, other))
            assertEquals(Battleship.legalMoves(this, other), Battleship.legalMoves(moved, other))
        }
    }

    @Test
    fun everySeatSeesItsOwnShips() {
        assertTrue(Ship.entries.all { ship -> seats(2).all { seat -> Battleship.view(playing(), seat).piles.any { it.id == pile(ship, seat) } } })
    }
}
