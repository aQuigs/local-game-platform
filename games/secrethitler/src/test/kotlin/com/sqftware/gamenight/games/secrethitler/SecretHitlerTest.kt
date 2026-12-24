package com.sqftware.gamenight.games.secrethitler

import com.sqftware.gamenight.games.secrethitler.SecretHitler.discards
import com.sqftware.gamenight.games.secrethitler.SecretHitler.space
import com.sqftware.gamenight.games.secrethitler.SecretHitler.tiles
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.PrintedCard
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.play
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private val L = Policy.LIBERAL
private val F = Policy.FASCIST

/** Seat 0 runs for President first. The last seat is Hitler, and those before it the Fascists. */
class SecretHitlerTest {
    private fun game(players: Int, deck: List<Policy> = List(17) { if (it % 3 == 0) L else F }, fascist: Int = 0, liberal: Int = 0): SecretHitlerState {
        val fascists = (players - 3) / 2
        val roles = SecretHitler.LIBERALS.take(players - fascists - 1) + SecretHitler.FASCISTS.take(fascists) + Print.HITLER

        return SecretHitlerState(roles, Seat(0), seed = 7, deck = deck, enacted = List(fascist) { Enacted(F) } + List(liberal) { Enacted(L) })
    }

    private fun SecretHitlerState.moves(seat: Int) = SecretHitler.legalMoves(this, Seat(seat))

    private fun SecretHitlerState.making(seat: Int, move: Move) = SecretHitler.making(this, Seat(seat), move)

    private fun SecretHitlerState.pointing(at: Int) = making(president.index, Move.Point(Seat(at)))

    private fun SecretHitlerState.pointable() = moves(president.index).filterIsInstance<Move.Point>().map { it.seat.index }.toSet()

    private fun SecretHitlerState.saying(move: Move.Say) = making((if (move == SecretHitler.veto) chancellor!! else president).index, move)

    private fun SecretHitlerState.using(power: Power, at: Int) = pointing(at).saying(Move.Say(power.says))

    /** With the first so many of the living in favor. */
    private fun SecretHitlerState.voting(chancellor: Int, ayes: Int = living.size) = living.withIndex().fold(pointing(chancellor).saying(SecretHitler.callVote)) { state, (at, seat) ->
        state.making(seat.index, if (at < ayes) SecretHitler.ja else SecretHitler.nein)
    }

    /** With a tile of [policy] from the hand of whoever has them played to its place. */
    private fun SecretHitlerState.playing(policy: Policy): SecretHitlerState {
        val holder = if (stage == Stage.Discarding) president else chancellor!!

        return making(holder.index, moves(holder.index).filterIsInstance<Move.Play>().first { held[it.positions.single()] == policy })
    }

    /** With a government of whoever runs and [chancellor] that enacts [policy], with a tile of each kind to choose from at every step. */
    private fun SecretHitlerState.passing(policy: Policy, chancellor: Int) = copy(deck = listOf(L, F, policy) + deck).voting(chancellor).playing(if (policy == L) F else L).playing(policy)

    private fun SecretHitlerState.pile(id: PileId, by: Int) = SecretHitler.view(this, Seat(by)).piles.single { it.id == id }

    private fun SecretHitlerState.marked(seat: Int): Map<String, Set<Int>> =
        SecretHitler.view(this, Seat(seat)).facts.filter { it.isSecret && it.seats.isNotEmpty() }.associate { fact -> fact.label to fact.seats.map { it.index }.toSet() }

    private fun SecretHitlerState.winners() = SecretHitler.outcome(this)?.places?.first()?.map { it.index }?.toSet()

    @Test
    fun theRolesAndTilesAreAsTheRulebookHasThem() {
        val dealt = SecretHitler.players.associateWith { SecretHitler.start(it, Rules.DEFAULT, seed = 1) }

        assertEquals(mapOf(5 to 3, 6 to 4, 7 to 4, 8 to 5, 9 to 5, 10 to 6), dealt.mapValues { (_, state) -> state.roles.count { it in SecretHitler.LIBERALS } })
        for (state in dealt.values) {
            assertEquals(1, state.roles.count { it == Print.HITLER })
            assertEquals(state.roles.distinct(), state.roles)
            assertEquals(mapOf(L to 6, F to 11), state.deck.groupingBy { it }.eachCount())
            assertEquals(emptyList<Enacted>(), state.enacted)
        }
    }

    @Test
    fun rebalancedItStartsWithAPolicyForSixAndHasATileLessForSevenOrNine() {
        val dealt = SecretHitler.players.associateWith { SecretHitler.start(it, Rules.DEFAULT.with(SecretHitler.rebalanced, true), seed = 1) }

        assertEquals(mapOf(5 to 11, 6 to 10, 7 to 10, 8 to 11, 9 to 10, 10 to 11), dealt.mapValues { (_, state) -> state.deck.count { it == F } })
        assertEquals(setOf(6), dealt.filterValues { it.passed(F) == 1 }.keys)
    }

    @Test
    fun fascistsKnowEachOtherAndHitlerKnowsTheirsOnlyWithSixOrFewer() {
        assertEquals(listOf(emptyMap(), emptyMap(), emptyMap(), mapOf("Hitler" to setOf(4)), mapOf("Fascist" to setOf(3))), (0..4).map { game(5).marked(it) })
        assertEquals(mapOf("Fascist" to setOf(4)), game(6).marked(5))
        assertEquals(mapOf("Fascist" to setOf(5), "Hitler" to setOf(6)), game(7).marked(4))
        for (players in 7..10) assertEquals(emptyMap<String, Set<Int>>(), game(players).marked(players - 1))
    }

    @Test
    fun theCandidateMayChangeTheirMindUntilTheVote() {
        val picked = game(5).pointing(2)

        assertEquals(setOf(1, 3, 4), picked.pointable())
        assertEquals(Seat(3), picked.pointing(3).chancellor)
        assertEquals(emptySet<Int>(), picked.saying(SecretHitler.callVote).pointable())
        assertFalse(SecretHitler.callVote in game(5).moves(0))
    }

    @Test
    fun aMajorityElectsAndATieDoesNot() {
        assertEquals(Stage.Discarding, game(6).voting(chancellor = 1, ayes = 4).stage)

        val tied = game(6).voting(chancellor = 1, ayes = 3)
        assertEquals(Stage.Nominating, tied.stage)
        assertEquals(Seat(1), tied.president)
        assertEquals(1, tied.failures)
        assertNull(tied.last)
    }

    @Test
    fun theLastTwoElectedCannotBeChancellorButMayRunForPresident() {
        val passed = game(6).passing(L, chancellor = 2)
        assertEquals(setOf(3, 4, 5), passed.pointable())

        val voted = passed.voting(chancellor = 3, ayes = 0)
        assertEquals(Seat(2), voted.president)
        assertEquals("those who failed to be elected may be Chancellor", setOf(1, 3, 4, 5), voted.pointable())
    }

    @Test
    fun withFiveLeftOnlyTheLastChancellorCannot() {
        assertEquals(setOf(0, 3, 4), game(5).passing(L, chancellor = 2).pointable())
        assertEquals("counting only the living", setOf(0, 3, 4), game(6).copy(dead = setOf(Seat(5))).passing(L, chancellor = 2).pointable())
    }

    @Test
    fun theThirdFailureInARowPassesTheTopPolicyWithoutItsPowerAndForgetsTheLimits() {
        val before = game(7, fascist = 1).passing(L, chancellor = 3).copy(deck = listOf(F, L, L, L))
        val after = before.voting(5, ayes = 0).voting(5, ayes = 0).voting(5, ayes = 0)

        assertEquals(2, after.passed(F))
        assertEquals("no investigation comes of it", Stage.Nominating, after.stage)
        assertEquals(0, after.failures)
        assertEquals(Seat(4), after.president)
        assertEquals(setOf(0, 1, 2, 3, 5, 6), after.pointable())
    }

    @Test
    fun anElectionAloneLeavesTheTrackerAndAPolicyResetsIt() {
        val elected = game(5).voting(1, ayes = 0).voting(2, ayes = 0).voting(3)

        assertEquals(2, elected.failures)
        assertEquals(0, elected.playing(elected.tiles.first()).run { playing(tiles.first()) }.failures)
    }

    @Test
    fun thePresidentDiscardsOneOfThreeAndTheChancellorEnactsOneOfTwo() {
        val elected = game(5, deck = listOf(L, F, F) + List(8) { F }).voting(chancellor = 2)
        assertEquals(3, elected.moves(0).size)
        assertEquals(setOf(PrintedCard(Print.LIBERAL_POLICY), PrintedCard(Print.FASCIST_POLICY)), elected.pile(tiles(Seat(0)), by = 0).secret.toSet())
        assertTrue("nobody else sees them", (1..4).all { seat -> elected.pile(tiles(Seat(0)), seat).run { secret.isEmpty() && pieces.all { it == null } } })
        assertTrue(elected.moves(0).all { (it as Move.Play).to == discards })

        val passed = elected.playing(F)
        assertEquals(listOf(F, L), passed.tiles.sortedByDescending { it.ordinal })
        assertEquals(setOf(space(L, 0), space(F, 0)), passed.moves(2).map { (it as Move.Play).to }.toSet())

        val enacted = passed.playing(L)
        assertEquals(listOf(Enacted(L, setOf(Seat(0), Seat(2)))), enacted.enacted)
        assertEquals(listOf(F, F), enacted.discarded)
        assertEquals(8, enacted.deck.size)
    }

    @Test
    fun theDiscardsAreShuffledInOnceFewerThanThreeAreLeft() {
        val few = game(5, deck = listOf(L, F, F, F, L)).copy(discarded = listOf(L, L)).voting(1).playing(F).playing(F)

        assertEquals(mapOf(L to 4, F to 2), few.deck.groupingBy { it }.eachCount())
        assertEquals(emptyList<Policy>(), few.discarded)

        val enough = game(5, deck = listOf(L, F, F, F, L, L)).voting(1).playing(F).playing(F)
        assertEquals(listOf(F, L, L), enough.deck)
    }

    @Test
    fun theyAreShuffledInBeforeAPeekAndBeforeTheTopPolicyPassesToo() {
        val peeking = game(5, fascist = 2, deck = listOf(L, F)).passing(F, chancellor = 1)
        assertEquals(3, peeking.pile(tiles(Seat(0)), by = 0).secret.size)

        val vetoing = game(5, fascist = 5, deck = listOf(F, F, F)).copy(failures = 2, discarded = List(5) { L }).voting(1).playing(F).saying(SecretHitler.veto)
        assertEquals(emptyList<Policy>(), vetoing.deck)
        assertEquals(1, vetoing.saying(SecretHitler.agree).enacted.count { it.by.isEmpty() } - 5)
    }

    @Test
    fun thePowersAreThoseOnTheBoardForSoManyPlayers() {
        val (peek, look, election, kill) = Power.entries

        for (players in 5..6) assertEquals(listOf(null, null, peek, kill, kill, null), (1..6).map { Power.of(players, it) })
        for (players in 7..8) assertEquals(listOf(null, look, election, kill, kill, null), (1..6).map { Power.of(players, it) })
        for (players in 9..10) assertEquals(listOf(look, look, election, kill, kill, null), (1..6).map { Power.of(players, it) })
    }

    @Test
    fun thePresidentPeeksAtTheNextThreeAndPutsThemBack() {
        val peeking = game(5, fascist = 2, deck = listOf(L, F, L, F, F, F)).passing(F, chancellor = 1)
        assertEquals(Stage.Peeking, peeking.stage)
        assertEquals(listOf(Print.LIBERAL_POLICY, Print.FASCIST_POLICY, Print.LIBERAL_POLICY).map(::PrintedCard), peeking.pile(tiles(Seat(0)), by = 0).secret)

        val after = peeking.saying(SecretHitler.putBack)
        assertEquals(peeking.deck, after.deck)
        assertEquals(Seat(1), after.president)
    }

    @Test
    fun anInvestigationShowsAPartyAndNobodyIsInvestigatedTwice() {
        val picking = game(9).passing(F, chancellor = 1)
        assertEquals((1..8).toSet(), picking.pointable())

        val looking = picking.using(Power.INVESTIGATE, at = 8)
        assertEquals(listOf(PrintedCard(Print.FASCIST_PARTY)), looking.pile(SecretHitler.lent(Seat(0)), by = 0).secret)
        assertEquals(listOf(PrintedCard(Print.PARTY_CARD)), looking.pile(SecretHitler.lent(Seat(0)), by = 3).pieces)

        val after = looking.saying(SecretHitler.giveBack)
        assertEquals("Hitler's card says no more", mapOf("Fascist party" to setOf(8)), after.marked(0))
        assertEquals(emptyMap<String, Set<Int>>(), after.marked(1))
        assertEquals((0..7).toSet() - 1, after.passing(F, chancellor = 3).pointable())
    }

    @Test
    fun afterASpecialElectionTheTurnGoesOnFromWhoCalledIt() {
        val called = game(7, fascist = 2).passing(F, chancellor = 3).using(Power.SPECIAL_ELECTION, at = 1)
        assertEquals(Seat(1), called.president)
        assertEquals("the last Chancellor and President are still limited", setOf(2, 4, 5, 6), called.pointable())
        assertEquals("the same player runs twice in a row", Seat(1), called.voting(2, ayes = 0).president)
    }

    @Test
    fun whoeverIsExecutedIsOutAndTheirRoleStaysSecret() {
        val killed = game(7, fascist = 3).passing(F, chancellor = 2).using(Power.EXECUTION, at = 1)

        assertEquals("their turn is skipped", Seat(2), killed.president)
        assertFalse(1 in killed.pointable())
        assertEquals(emptyList<Move>(), killed.pointing(3).saying(SecretHitler.callVote).moves(1))
        assertEquals(6, killed.voting(3).votes.size)
        assertFalse(killed.isWhoSeen)
        assertTrue("wasn't Hitler" in killed.notice!!.text)
    }

    @Test
    fun theTurnGoesOnEvenWhereWhoeverHadItWasExecuted() {
        val special = game(7, fascist = 2).passing(F, chancellor = 3).using(Power.SPECIAL_ELECTION, at = 4)

        assertEquals(Seat(1), special.passing(F, chancellor = 5).using(Power.EXECUTION, at = 0).president)
    }

    @Test
    fun hitlerWinsAsChancellorOnlyOnceThreeFascistPoliciesHavePassed() {
        assertEquals(Stage.Discarding, game(5, fascist = 2).voting(chancellor = 4).stage)

        val elected = game(5, fascist = 3).voting(chancellor = 4)
        assertEquals(Victory.HITLER_ELECTED, elected.victory)
        assertEquals(setOf(3, 4), elected.winners())

        val other = game(5, fascist = 3).voting(chancellor = 3)
        assertEquals(Stage.Discarding, other.stage)
        assertEquals(setOf(Seat(3)), other.cleared)
        assertTrue("isn't Hitler" in other.notice!!.text)
    }

    @Test
    fun theGameEndsWithHitlersDeathOrTheLastPolicyOfATrack() {
        assertEquals(setOf(0, 1, 2), game(5, fascist = 3).passing(F, chancellor = 1).using(Power.EXECUTION, at = 4).winners())
        assertEquals(setOf(0, 1, 2), game(5, liberal = 4).passing(L, chancellor = 1).winners())
        assertEquals(setOf(3, 4), game(5, fascist = 5).passing(F, chancellor = 1).winners())
        assertEquals("by the people too", setOf(3, 4), game(5, fascist = 5, deck = List(4) { F }).copy(failures = 2).voting(1, ayes = 0).winners())
        assertEquals(outcomeOf(listOf(setOf(0, 1, 2), setOf(3, 4)).map { side -> side.map(::Seat).toSet() }, tied = emptySet()), SecretHitler.outcome(game(5, liberal = 4).passing(L, chancellor = 1)))
    }

    @Test
    fun aVetoTakesBothAndCountsAsAFailureOnceFivePoliciesHavePassed() {
        fun enacting(fascist: Int) = game(5, fascist = fascist, deck = listOf(F, F, L, L, L, L)).voting(1).playing(L)
        assertFalse(SecretHitler.veto in enacting(fascist = 4).moves(1))

        val asked = enacting(fascist = 5).saying(SecretHitler.veto)
        assertEquals(listOf(SecretHitler.refuse, SecretHitler.agree), asked.moves(0))
        assertEquals(emptyList<Move>(), asked.moves(1))

        val refused = asked.saying(SecretHitler.refuse)
        assertEquals("nor is it asked again", listOf(true, true), refused.moves(1).map { it is Move.Play })

        val agreed = asked.saying(SecretHitler.agree)
        assertEquals(1, agreed.failures)
        assertEquals(listOf(L, F, F), agreed.discarded)
        assertEquals("they were elected all the same", Government(Seat(0), Seat(1)), agreed.last)
        assertEquals(Seat(1), agreed.president)
    }

    @Test
    fun aVetoAfterTwoFailuresPassesTheTopPolicy() {
        val vetoed = game(5, fascist = 5, deck = listOf(F, F, L, L, F, F, F)).copy(failures = 2).voting(1).playing(L).saying(SecretHitler.veto).saying(SecretHitler.agree)

        assertEquals(1, vetoed.passed(L))
        assertEquals(0, vetoed.failures)
    }

    @Test
    fun aFailedVoteIsSeenWithItsCandidatesUntilTheNextIsCalled() {
        val voting = game(5).pointing(1).saying(SecretHitler.callVote)
        val failed = SecretHitler.onward((0..4).fold(voting) { state, seat -> SecretHitler.play(state, Seat(seat), SecretHitler.nein) })!!

        assertEquals(Stage.Failed, failed.stage)
        assertEquals(listOf(PrintedCard(Print.PRESIDENT)), failed.pile(SecretHitler.sign(Seat(0)), by = 2).pieces)
        assertEquals(listOf(PrintedCard(Print.CHANCELLOR)), failed.pile(SecretHitler.sign(Seat(1)), by = 2).pieces)

        val next = SecretHitler.onward(failed)!!.pointing(3)
        assertEquals(5, next.votes.size)
        assertEquals(0, next.saying(SecretHitler.callVote).votes.size)
    }

    @Test
    fun whatAPlayerPassedIsStillTheirsOnceTheyAreExecuted() {
        val killed = game(7, fascist = 3).passing(F, chancellor = 1).using(Power.EXECUTION, at = 1)

        assertEquals(setOf("1F" to setOf(Seat(0)), "1F, executed" to setOf(Seat(1))), SecretHitler.view(killed, Seat(2)).facts.filter { it.seats.isNotEmpty() && !it.isSecret }.map { it.label to it.seats }.toSet())
    }

    @Test
    fun nobodySeesAVoteUntilAllAreIn() {
        val voting = game(5).pointing(1).saying(SecretHitler.callVote)
        val voted = SecretHitler.play(voting, Seat(2), SecretHitler.nein)

        for (seat in 0..4) assertEquals(listOf(null), voted.pile(SecretHitler.ballot(Seat(2)), by = seat).pieces)
        assertEquals(listOf(PrintedCard(Print.NEIN)), game(5).voting(1, ayes = 2).pile(SecretHitler.ballot(Seat(2)), by = 0).pieces)
    }
}
