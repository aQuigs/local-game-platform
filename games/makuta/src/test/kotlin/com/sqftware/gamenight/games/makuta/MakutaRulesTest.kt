package com.sqftware.gamenight.games.makuta

import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.endTurn
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.watched
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MakutaRulesTest {
    private val ann = Seat(0)
    private val started = Makuta.start(2, Rules.DEFAULT, 1).copy(toa = listOf(Toa.TAHU, Toa.GALI), turn = ann, phase = Phase.Starting)

    private fun start(column: Int, row: Int) = Spot(Hex(0, 0), Place(column, row))

    // The box has 19 Muaka, one more than the boards have spaces for
    @Test
    fun theBoardsHaveTheSpacesPrintedOnThem() {
        val spaces = Section.entries.flatMap { it.grounds.values }.groupingBy { it }.eachCount()

        assertEquals(mapOf(Ground.KANOHI to 24, Ground.TURAGA to 12, Ground.KEY to 24, Ground.NUI_RAMA to 19, Ground.NUI_JAGA to 19, Ground.MUAKA to 18, Ground.GATE to 6), spaces - setOf(Ground.PORTAL, Ground.BLANK, Ground.LANDING))
    }

    @Test
    fun aLockOpensToItsThreeKeysWithYellowForAny() {
        assertTrue(Lock.H.opensTo(listOf(Key.ONE, Key.TWO, Key.THREE)))
        assertTrue(Lock.H.opensTo(listOf(Key.THREE, Key.ANY, Key.ONE)))
        assertFalse(Lock.H.opensTo(listOf(Key.ONE, Key.TWO)))
        assertFalse(Lock.H.opensTo(listOf(Key.ONE, Key.TWO, Key.FOUR)))
        assertTrue(Lock.I.opensTo(listOf(Key.TWO, Key.FOUR, Key.TWO)))
        assertFalse(Lock.I.opensTo(listOf(Key.TWO, Key.FOUR, Key.FOUR)))
    }

    @Test
    fun aToaKeepsThreeKeysFourKanohiOnlyOneFastDieAndTwoTuraga() {
        assertEquals(listOf(0, 1, 2, 3), listOf(Key.ONE, Key.TWO, Key.ANY, Key.FIVE).excess())
        assertEquals(listOf(1, 2), listOf(Key.ONE, Mask.KAKAMA, Mask.KAUKAU).excess())
        assertEquals(listOf(0, 1, 2), listOf(Elder.NUJU, Elder.VAKAMA, Elder.NUJU, Mask.HAU).excess())
        assertEquals(emptyList<Int>(), listOf(Key.ONE, Key.ONE, Key.ONE, Mask.HAU, Mask.HAU, Mask.PAKARI, Mask.MIRU, Elder.NUJU, Elder.NUJU).excess())
    }

    @Test
    fun aChallengeShowsTheFewestThatWinOrTie() {
        assertEquals(listOf(Elder.VAKAMA), fewest(listOf(Mask.HAU, Elder.VAKAMA, Key.ONE), Toa.TAHU, 3, 10, counts = true))
        assertEquals(listOf(Mask.HAU, Elder.NUJU), fewest(listOf(Mask.HAU, Elder.NUJU, Key.ONE), Toa.TAHU, 3, 12, counts = true))
        assertEquals(listOf(Mask.HAU), fewest(listOf(Mask.HAU), Toa.TAHU, 3, 8, counts = true))
        assertEquals(emptyList<Held>(), fewest(listOf(Mask.HAU), Toa.TAHU, 3, 8, counts = false))
    }

    @Test
    fun aToaNeverGoesPastARahi() {
        val reached = with(Makuta) { started.reach(landing, 3) }.keys

        assertEquals(setOf(start(0, -1), start(1, -1), start(2, -1)), reached)
    }

    @Test
    fun aGateGetsItsLockOnlyOnceABoardMeetsIt() {
        val portal = start(0, -2)
        val laying = started.copy(at = listOf(portal, landing), phase = Phase.Laying(Section.MAKUTA, started.island.turns(portal, Section.MAKUTA)))

        val laid = Makuta.play(laying, ann, Makuta.lay)
        val lair = checkNotNull(laid.lair)
        val locked = laid.on.keys.filter { it.hex == lair }

        assertEquals(listOf(portal), locked.map { laid.island.across(it) })
    }

    @Test
    fun aToaMayLeaveALockFaceDown() {
        val portal = start(0, -2)
        val laying = started.copy(at = listOf(portal, landing), phase = Phase.Laying(Section.MAKUTA, started.island.turns(portal, Section.MAKUTA)))
        val laid = Makuta.play(laying, ann, Makuta.lay)
        val gate = laid.on.keys.single { it.hex == laid.lair }

        val arrived = laid.copy(turn = ann, at = listOf(gate, landing), phase = Phase.AtGate)
        val left = Makuta.play(arrived, ann, endTurn)

        assertEquals(emptySet<Spot>() to Seat(1), left.opened to left.turn)
    }

    // No path leaves the portal at Le-Koro's lower left but to the key beside it
    @Test
    fun aToaFliesOrIsPutOnlyWhereAPathLeadsToTheStart() {
        val portal = start(0, -2)
        val laying = started.copy(at = listOf(portal, landing), phase = Phase.Laying(Section.LE_KORO, started.island.turns(portal, Section.LE_KORO)))
        val laid = Makuta.play(laying, ann, Makuta.lay).copy(turn = ann, held = listOf(listOf(Mask.MIRU), emptyList()), phase = Phase.Starting)
        val hex = laid.island.beyond(portal)
        val (pocket, rest) = Section.LE_KORO.spots.map { Spot(hex, it) }.partition { it.place in setOf(Place(-2, 1), Place(-1, 1)) }
        val stranded = if (laid.island.across(portal) in pocket) rest else pocket

        val flown = (Makuta.play(laid, ann, Move.Play(Makuta.tokens(ann), listOf(0), Makuta.returned, word = "Fly")).phase as Phase.Moving).targets.keys

        assertTrue(stranded.none { it in flown || it in laid.free() })
        assertTrue((Section.LE_KORO.spots.map { Spot(hex, it) } - stranded).any { it in flown })
    }

    @Test
    fun carryingNothingTheHighestRollBeatsAnyRahi() {
        val spot = start(0, -1)
        val fighting = started.copy(at = listOf(spot, landing), on = started.on + (spot to listOf(Rahi(Beast.MUAKA, 20))), phase = Phase.Fighting(start(0, 0)))

        fun fought(seed: Long, held: List<Held> = emptyList()) = Makuta.play(fighting.copy(seed = seed, held = listOf(held, emptyList())), ann, Move.Roll(Makuta.die)).phase as Phase.Fought
        val seed = (1L..100L).first { fought(it).roll == 6 }

        assertTrue(fought(seed).isWon)
        assertFalse(fought(seed, listOf(Key.ONE)).isWon)
    }

    @Test
    fun whatAToaCarriesLiesOnItsCardOnTheSpacesForItsKind() {
        val carrying = started.copy(held = listOf(listOf(Key.ONE, Mask.HAU, Elder.NUJU, Mask.PAKARI), emptyList()))
        val views = listOf(ann, Seat(1)).map { seat -> Makuta.view(carrying, seat) }
        val (own, others, watching) = (views + watched(views, before = null)).map { view -> view.piles.first { it.id == Makuta.tokens(ann) } }

        assertEquals(card.map { it.back }, own.spaces)
        assertEquals("as everyone sees it", listOf(Toa.TAHU.card), listOf(own, others, watching).map { it.on }.distinct())
        assertEquals(listOf(6, 0, 4, 1), own.places)
        assertEquals("as everyone else sees their backs", own.places, others.places)
        assertEquals("as whoever watches does", own.places, watching.places)
    }
}
