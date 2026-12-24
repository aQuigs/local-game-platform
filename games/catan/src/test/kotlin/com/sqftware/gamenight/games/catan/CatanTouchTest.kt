package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Offer
import com.sqftware.gamenight.table.Pick
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.butToResign
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

/** Whole games played by touch alone, since a move that the rules offer is no use if what was picked before is in its way. */
class CatanTouchTest {
    @Test
    fun everyMoveCanBeMadeByTouchWhateverWasLeftPicked() {
        for (players in Catan.players) play(players, Rules.DEFAULT, seed = 1)

        val others = listOf(Catan.BEGINNER, Catan.RANDOM_NUMBERS).map { Rules.DEFAULT.with(Catan.board, it) } + listOf(Catan.friendly, Catan.allBuild).map { Rules.DEFAULT.with(it, true) }
        // On each of the two islands
        for (rules in others) for (players in listOf(4, 6)) play(players, rules, seed = 2)
    }

    @Test
    fun everyMoveAtSeaCanBeMadeByTouchToo() {
        val rules = Seafarers.scenario.choices.zip(listOf(Seafarers.varied, Catan.friendly, Catan.allBuild)) { voyage, option -> Seafarers.rules.with(Seafarers.scenario, voyage).with(option, true) }

        for ((voyage, players) in rules.zip(listOf(3, 4, 6))) play(players, voyage, seed = 1)
    }

    @Test
    fun everyMoveOfCitiesAndKnightsCanBeMadeByTouchToo() {
        for (players in listOf(3, 6)) play(players, CitiesKnights.rules.with(Catan.allBuild, players == 6), seed = 1)
    }

    @Test
    fun everyMoveOfTradersAndBarbariansCanBeMadeByTouchToo() {
        for ((at, tale) in TradersBarbarians.scenario.choices.withIndex()) play(listOf(3, 4, 6)[at % 3], TradersBarbarians.rules.with(TradersBarbarians.scenario, tale), seed = 1)
    }

    @Test
    fun everyMoveOfExplorersAndPiratesCanBeMadeByTouchToo() {
        for ((voyage, players) in ExplorersPirates.scenario.choices.zip(listOf(2, 6))) play(players, ExplorersPirates.rules.with(ExplorersPirates.scenario, voyage), seed = 1)
    }

    @Test
    fun everyMoveOfTheVariantsCanBeMadeByTouchToo() {
        for ((at, expansion) in EXPANSIONS.filter { it.hasVariants }.withIndex()) play(listOf(3, 6, 4, 5)[at], expansion.rules.with(Catan.harbormaster, true).with(Catan.events, true), seed = 1)
    }

    private fun play(players: Int, rules: Rules, seed: Long) {
        val random = Random(seed)
        var match = Match.start(Catan, players, rules, seed)
        val fingers = match.seats.associateWith(::Finger)

        while (match.outcome == null) {
            check(match.version < 30_000) { "$players players, $rules, seed $seed: still going" }
            for ((seat, finger) in fingers) finger.check(match.snapshot(seat), random, "$players players, $rules, seed $seed, version ${match.version}, $seat in ${match.state.phase}")

            match = match.onward ?: checkNotNull(match.able.randomOrNull(random)) { "$players players, $rules, seed $seed: nobody can move in ${match.state.phase}" }.let { seat ->
                val shown = match.snapshot(seat)
                val move = match.state.sensibly(seat, shown.moves.butToResign, random)
                fingers.getValue(seat).make(shown, move)

                checkNotNull(match.play(seat, move, match.version))
            }
        }
    }
}

/** The touches of one [seat], which keeps what it has picked from one table to the next as the app's screen does. */
private class Finger(private val seat: Seat) {
    private var picked: Pick? = null

    // Kept while the table is as it was, since every move is tried on it
    private val offers = mutableMapOf<Pick?, Offer>()
    private var offered: Snapshot? = null

    fun check(shown: Snapshot, random: Random, told: String) {
        picked = picked?.let { offer(shown).pick }

        val plays = shown.moves.filterIsInstance<Move.Play>()
        val pieces = plays.map { it.from to it.positions.toSet() }.distinct()
        val pick = offer(shown).pick

        if (plays.isEmpty()) assertEquals("$told: still picked", null, pick)
        if (plays.size == shown.moves.butToResign.size && plays.size > 1 && pieces.size == 1 && !Piles.isHand(pieces.single().first)) assertEquals("$told: the one piece to move is not picked", pieces.single(), pick?.let { it.from to it.positions.toSet() })

        for (move in shown.moves) assertNotNull("$told: no touch makes $move with $picked picked", reach(shown, move.some(random)))
    }

    fun make(shown: Snapshot, move: Move) {
        picked = checkNotNull(reach(shown, move)).left
    }

    /** What is left picked. */
    private class Made(val left: Pick?)

    private fun offer(shown: Snapshot, picked: Pick? = this.picked): Offer {
        if (shown !== offered) offers.clear()
        offered = shown

        return offers.getOrPut(picked) { Offer(shown.view, shown.moves, picked, isWaitedOn = seat in shown.toAct) }
    }

    /** [move] made as things are, or once its player has put down what is picked, if they can. */
    private fun reach(shown: Snapshot, move: Move): Made? = made(shown, move, picked) ?: picked?.takeIf { it.from in offer(shown).picking }?.let { made(shown, move, null) }

    private fun made(shown: Snapshot, move: Move, from: Pick?): Made? {
        val offer = offer(shown, from)

        return when (move) {
            is Move.Play -> played(shown, move, from)
            is Move.Swap -> Made(null).takeIf { offer(shown, offer.touch(move.from, move.position)).swap(move.with, move.other) == move }
            is Move.Flip -> Made(from).takeIf { offer.touches[move.from] == move }
            is Move.Say -> Made(from).takeIf { move in offer.says || move == offer.resign }
            is Move.Point -> Made(from).takeIf { offer.points[move.seat] == move }
            is Move.Roll -> Made(from).takeIf { offer.rolling != null }
            is Move.PointAt -> offer.touch(move.pile, move.position).let { held -> Made(held).takeIf { move in offer(shown, held).wanted } }
            else -> null
        }
    }

    /** Each piece is touched that is to be picked or put down, and then the pile they go to. */
    private fun played(shown: Snapshot, move: Move.Play, from: Pick?): Made? {
        var held = from
        var offer = offer(shown, held)
        val had = offer.pick?.takeIf { it.from == move.from }?.positions.orEmpty()
        val wanted = move.positions.toSet()

        for (position in (had - wanted) + (wanted - had)) {
            if (move.from !in offer.picking) return null
            held = offer.touch(move.from, position)
            offer = offer(shown, held)
        }

        val made = (offer.touches[move.to] ?: offer.played) as? Move.Play
        return Made(held.takeIf { offer.staysPicked }).takeIf { made?.from == move.from && made.to == move.to && made.positions.toSet() == wanted }
    }

    /** With any of its cards, where a player says how many. */
    private fun Move.some(random: Random) = if (this is Move.Play && most != null) copy(positions = positions.shuffled(random).take(random.nextInt(1, most!! + 1)).sorted()) else this
}
