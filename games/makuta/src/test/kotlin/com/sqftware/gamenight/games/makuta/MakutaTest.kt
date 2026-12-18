package com.sqftware.gamenight.games.makuta

import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.without
import kotlin.random.Random

class MakutaTest : GameContract<MakutaState>(Makuta) {
    /** A player that sees the island's paths, as everyone does on its boards but no view spells out. */
    override fun next(match: Match<MakutaState>, random: Random): Pair<Seat, Move> {
        val seat = match.able.random(random)
        val island = match.state.island
        val spots = island.spots.associateBy(Makuta::pile) + (Makuta.returned to landing)

        return seat to sensibly(match.snapshot(seat), random) { goal -> island.steps(spots.getValue(goal)).mapKeys { Makuta.pile(it.key) } }
    }
}

private val faces = (Mask.entries + Elder.entries + Key.entries + Lock.entries).associateBy { it.title }

/**
 * A player that comes to the end, by what its seat sees and [steps] along the island's paths: it challenges Makuta once it is strong, lays a board
 * as it comes, keeps the keys that come nearest to opening a lock it has seen, and moves for a token, a portal and the weakest kind of Rahi before any
 * other space. It makes for a gate it can open, or once the locks it has seen want keys it lacks, for the start to take them.
 */
private fun sensibly(snapshot: Snapshot, random: Random, steps: (toward: PileId) -> Map<PileId, Int>): Move {
    val moves = snapshot.moves
    val piles = snapshot.view.piles.associateBy { it.id }
    fun facesOn(pile: PileView) = pile.pieces.mapNotNull { (it as? Token)?.name?.let(faces::get) }
    val own = snapshot.view.piles.filter { it.id.name == "tokens" }.map(::facesOn).firstOrNull { it.isNotEmpty() }.orEmpty().filterIsInstance<Held>()
    val locks = snapshot.view.piles.flatMap(::facesOn).filterIsInstance<Lock>()

    /** How many of the keys [lock] takes these come to. */
    fun matched(lock: Lock, keys: List<Held>) = keys.filterIsInstance<Key>().let { those ->
        lock.spokes.size - maxOf(0, lock.spokes.without(those.mapNotNull { it.spokes }).size - those.count { it == Key.ANY })
    }

    fun nearest(keys: List<Held>) = locks.maxOfOrNull { matched(it, keys) } ?: 0

    fun worth(move: Move): Int {
        val back = (move as? Move.Play)?.takeIf { it.from == Makuta.returned }?.let { piles.getValue(it.from).pieces[it.positions.single()] as Token }
        if (back != null) return if (back.name == "Key" && nearest(own) < 3) 6 else 0
        val pile = (move as? Move.Play)?.to?.let(piles::get) ?: return 0
        val kinds = pile.pieces.map { (it as? Token)?.name }
        val lock = facesOn(pile).filterIsInstance<Lock>().firstOrNull()

        return when {
            lock != null -> if (matched(lock, own) == 3) 9 else -1
            "Lock" in kinds -> 7
            kinds.any { it in setOf("Kanohi", "Turaga", "Key") } -> 5
            pile.label == Ground.PORTAL.word -> 4
            pile.id == Makuta.landed && piles[Makuta.returned]?.pieces.orEmpty().isNotEmpty() -> 4
            "Nui-Rama" in kinds -> 3
            "Nui-Jaga" in kinds -> 2
            "Muaka" in kinds -> 1
            else -> 0
        }
    }

    val plays = moves.filterIsInstance<Move.Play>()
    val start = piles[Makuta.returned]?.takeIf { it.pieces.isNotEmpty() && locks.isNotEmpty() && nearest(own) < 3 }
    val goal = snapshot.view.piles.firstOrNull { pile -> facesOn(pile).any { it is Lock && matched(it, own) == 3 } } ?: start
    val near = goal?.let { steps(it.id) }.orEmpty()

    val forfeits = plays.filter { it.to == Makuta.returned && it.from.name == "tokens" }
    val fact = { label: String -> snapshot.view.facts.firstOrNull { it.label == label }?.value }
    val toa = Toa.entries.firstOrNull { it.title == fact("You are") }
    val strength = (Dice.entries.firstOrNull { it.word == fact("You roll") } ?: Dice.WHITE).sides + (toa?.let { own.sumOf { held -> held.bonus(it) } } ?: 0)

    return when {
        Makuta.challenge in moves && (strength > 24 || random.nextInt(8) == 0) -> Makuta.challenge
        Makuta.challenge in moves -> (moves - Makuta.challenge).random(random)
        Makuta.lay in moves && random.nextInt(3) > 0 -> Makuta.lay
        forfeits.isNotEmpty() && forfeits.size == moves.size -> forfeits.maxBy { play -> nearest(own.filterIndexed { at, _ -> at !in play.positions }) * 10 + random.nextInt(10) }
        plays.isNotEmpty() && random.nextInt(4) > 0 -> plays.groupBy(::worth).maxBy { it.key }.let { (worth, best) -> plays.filter { worth < 5 && it.to in near }.minByOrNull { near.getValue(it.to) } ?: best.random(random) }
        else -> moves.random(random)
    }
}
