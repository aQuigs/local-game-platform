package com.sqftware.gamenight.games.darktower

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.MatchCheck
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.Tower
import com.sqftware.gamenight.table.TowerPicture
import com.sqftware.gamenight.table.TowerTune
import com.sqftware.gamenight.table.contains
import com.sqftware.gamenight.table.legalMoves
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue

class DarkTowerTest : GameContract<DarkTowerState>(DarkTower) {
    // Games are long, and there are many sizes of table
    override val seeds = 1L..1L

    /** Goes the shortest way to what it needs most, fights on, and now and then does anything at all. */
    override fun choose(snapshot: Snapshot, random: Random): Move? {
        val moves = snapshot.moves

        return when {
            moves.singleOrNull() == Say.retreat -> Say.retreat.takeIf { random.nextInt(60) == 0 }
            random.nextInt(25) == 0 || moves.none { it == Say.leave || it == Say.back || it is Move.Play && it.from != den } -> moves.random(random)
            moves.any { it is Move.Play } -> snapshot.walking(random)
            else -> snapshot.shopping(random)
        }
    }

    private fun Snapshot.walking(random: Random): Move {
        val key = moves.firstOrNull { it is Move.Say }
        val steps = moves.filterIsInstance<Move.Play>()
        val at = Realm.space(steps.first().from.name)
        // Or it is the Dragon that is to be set down
        val home = Kingdom.entries.firstOrNull { view.pieces(at)[steps.first().positions.single()].name == "Warrior of ${it.title}" } ?: return moves.random(random)
        val far = ways(goal(home, at))

        fun farFrom(space: Space) = far[space] ?: Int.MAX_VALUE
        val step = steps.minBy { farFrom(Realm.space(it.to.name)) }

        return if (key == null || farFrom(Realm.space(step.to.name)) < farFrom(at)) step else key
    }

    private fun TableView.pieces(at: Space) = piles.first { it.id == at.pile }.pieces.map { it as Token }

    private fun Snapshot.goal(home: Kingdom, at: Space): Space {
        val found = view.piles.firstOrNull { it.id == PileId("tokens", toAct.single()) }?.pieces.orEmpty().count { (it as Token).name.endsWith("Key") }
        val kingdom = if (at.place == Place.FRONTIER && moves.none { it is Move.Say }) at.kingdom.after(1) else at.kingdom
        val crossed = (kingdom.ordinal - home.ordinal).mod(4)
        val (warriors, gold, food) = carried()
        val round = view.facts.first().value.substringBefore(' ').toInt()

        fun place(place: Place) = Realm.space(place, kingdom)

        return when {
            food < 8 && gold >= 9 -> place(Place.BAZAAR)
            warriors <= 4 -> place(if (crossed == 0) Place.CITADEL else Place.SANCTUARY)
            crossed > 0 && found < crossed -> place(if (round % 2 == 0) Place.TOMB else Place.RUIN)
            crossed > 0 || found == 0 -> place(Place.FRONTIER)
            warriors >= 30 -> place(Place.DARKTOWER)
            gold >= 30 -> place(Place.BAZAAR)
            else -> place(if (round % 8 < 4) Place.TOMB else Place.CITADEL)
        }
    }

    private fun Snapshot.carried() = listOf("Warriors", "Gold", "Food").map { label -> view.facts.first { it.label == label }.value.toInt() }

    /** How many steps each space is from [goal] by those of its kingdom, and what leads into that. */
    private fun ways(goal: Space): Map<Space, Int> = buildMap {
        put(goal, 0)
        val next = ArrayDeque(listOf(goal))

        while (next.isNotEmpty()) {
            val space = next.removeFirst()
            (space.touching - keys).filter { it.kingdom == goal.kingdom && it.place == Place.PLAIN || it.place == Place.FRONTIER }.forEach {
                put(it, getValue(space) + 1)
                if (it.place == Place.PLAIN) next += it
            }
        }
    }

    private fun Snapshot.shopping(random: Random): Move {
        val (warriors, gold, food) = carried()
        val lit = (view.piles.first { it.id == tower }.pieces.single() as Tower).picture
        val wanted = if (food < 8) TowerPicture.FOOD else if (gold > 40 && warriors < 20) TowerPicture.HEALER else TowerPicture.WARRIOR
        val pay = moves.firstOrNull { it is Move.Say && it.word.startsWith("Pay") }

        return when {
            pay != null -> Say.more.takeIf { it in moves && gold - (pay as Move.Say).word.substringAfter(' ').toInt() > 8 } ?: pay
            Say.haggle in moves && random.nextInt(3) == 0 -> Say.haggle
            lit == wanted && Say.buy in moves -> Say.buy
            lit == TowerPicture.HEALER -> Say.leave
            else -> Say.next
        }
    }

    override fun checks(playthrough: Playthrough<DarkTowerState>) = super.checks(playthrough) + listOf(::nothingIsSeenBeforeTheTowerShowsIt, ::onlyTheRiddleIsSecret, ::whoeverWatchesSeesWhatStandsOnTheBoard, ::onlyWhoeverStepsLooksCloselyAndAtAllInReach, everyNumberChangesInStepWithTheLight())

    /** What is to come is in the state, but nothing that anyone sees or may do turns on it. */
    private fun nothingIsSeenBeforeTheTowerShowsIt(match: Match<DarkTowerState>, told: String) {
        val state = match.state
        val phase = state.phase
        val blind = state.copy(
            seed = 0,
            brigands = 0,
            riddle = emptyList(),
            now = state.now.copy(world = state.world.copy(hoard = Purse(0, 0), bands = state.world.bands.mapValues { (_, band) -> if (phase is Phase.Stepping) band else band.copy(curse = null, isRested = false) })),
            phase = when (phase) {
                is Phase.Showing -> Phase.Showing(emptyList(), Phase.TurnOver)
                is Phase.Trading -> phase.copy(prices = mapOf(phase.goods to phase.price), haggled = 0)
                else -> phase
            },
        )

        assertAlikeWithoutAPeek(match, blind, told)
    }

    /** So that nobody at a shared phone has to open a look for anything else. */
    private fun onlyTheRiddleIsSecret(match: Match<DarkTowerState>, told: String) {
        if (match.state.phase !is Phase.Riddle) assertFalse(told, seatsSeeDifferentCards(match))
    }

    private fun whoeverWatchesSeesWhatStandsOnTheBoard(match: Match<DarkTowerState>, told: String) {
        fun standing(view: TableView) = view.piles.filter { it.kind == PieceKind.TOKEN }.associate { it.id to (it.pieces to it.place) } to view.turned

        if (match.seats.size > 1) assertEquals(told, standing(match.snapshot(match.seats.first()).view), standing(match.watching.view))
    }

    private fun onlyWhoeverStepsLooksCloselyAndAtAllInReach(match: Match<DarkTowerState>, told: String) {
        val isNext = match.state.run { isAlone && phase is Phase.Showing && !isTowerOut }

        for (seat in match.seats) {
            val view = DarkTower.view(match.state, seat)
            val part = view.closely
            val goals = DarkTower.legalMoves(match.state, seat).mapNotNull { (it as? Move.Play)?.to }

            assertEquals(told, isNext || match.state.phase is Phase.Stepping && seat == match.state.turn, part != null)
            if (part != null) assertTrue("$told: $goals in $part", view.piles.filter { it.id in goals }.all { (it.place as PilePlace.Cell) in part })
        }
    }

    /** Each number changes with the light that shows it, or with what is heard of it, and no notice has one that is not lit. */
    private fun everyNumberChangesInStepWithTheLight(): MatchCheck<DarkTowerState> {
        var before: DarkTowerState? = null

        return { match, told ->
            before?.let { was -> match.seats.forEach { assertInStep(was, match.state, it, "$told, $it") } }
            before = match.state
        }
    }

    private fun assertInStep(was: DarkTowerState, now: DarkTowerState, seat: Seat, told: String) {
        val shown = now.now.tower
        if (now.shown == was.shown || was.phase == Phase.Choosing) return

        val (old, new) = listOf(was, now).map { state -> DarkTower.view(state, seat).let { view -> view.facts.filter { it.seats == setOf(seat) }.associate { it.label to it.value } } }
        val changed = (old.keys + new.keys).filter { old[it] != new[it] }.toSet()
        val isPressed = was.phase !is Phase.Showing
        val isStarving = shown.tune == TowerTune.DEATH_MARCH

        val named = when (shown.picture) {
            TowerPicture.WARRIOR, TowerPicture.WARRIORS -> setOf("Warriors", "Gold")
            TowerPicture.FOOD -> setOf("Food")
            // What is bought comes with the gold that is left
            TowerPicture.GOLD -> setOf("Gold", "Warriors", "Food", "Beast", "Scout", "Healer")
            TowerPicture.SWORD -> setOf("Sword")
            null -> if (isStarving) setOf("Warriors", "Gold") else emptySet()
            else -> emptySet()
        } + if (isPressed || shown.tune in setOf(TowerTune.DEATH_MARCH, TowerTune.LOW_FOOD, TowerTune.TURN_OVER)) setOf("Food") else emptySet()
        assertTrue("$told: $changed with $shown", named.containsAll(changed))

        // What each costs was lit before they are counted
        val said = now.now.said?.takeIf { it != was.now.said }?.text.orEmpty().substringBefore(", ")
        assertTrue("$told: $said with $shown", Regex("(?<!\\{)\\b\\d+").findAll(said).all { it.value.toInt() == shown.digits.toIntOrNull() })

        // Nobody would see it go
        if (was.isTowerOut || now.isTowerOut) assertEquals("$told: what stands on the board", was.world.standing, now.world.standing)
    }
}
