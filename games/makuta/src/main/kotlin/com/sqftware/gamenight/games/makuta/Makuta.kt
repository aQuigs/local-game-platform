package com.sqftware.gamenight.games.makuta

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Hex
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Premove
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Worth
import com.sqftware.gamenight.table.atTheEnd
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.endTurn
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.with
import com.sqftware.gamenight.table.wonBy
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds

/** Bionicle: Quest for Makuta. Toa cross an island that is laid as they explore it, gathering masks, elders and keys, to defeat Makuta in his temple. */
object Makuta : Game<MakutaState> {
    override val name = "Bionicle: Quest for Makuta"
    override val players = 2..6
    override val options = emptyList<RuleOption<*>>()
    override val category = GameCategory.BOARD
    override val inPlay = MidGame(50)
    override val hasHands = true
    override val wire = 135

    internal val challenge = Move.Say("Challenge Makuta")
    internal val lay = Move.Say("Lay it")

    val die = PileId("die")
    val returned = PileId("returned")
    val landed = PileId("landing")

    fun tokens(seat: Seat) = PileId("tokens", seat)

    fun pile(spot: Spot) = if (spot == landing) landed else PileId("${spot.hex.right},${spot.hex.down} ${spot.place.column},${spot.place.row}")

    fun pile(section: Section) = PileId(section.title)

    override fun howToPlay(rules: Rules) = paragraphs(
        "Makuta has taken over the island of Mata Nui. Lead your Toa across it to his temple and defeat him. The first to do it wins.",
        "On your turn, roll your die and move that many spaces up, down, left or right, never onto the same space twice. You can stop early on a token, a portal or a gate, or at the start where tokens lie, but you can't pass a Rahi, or stop where another Toa stands.",
        "Stop on a portal at the edge of the island to lay the next board, turned so that a portal of it meets yours. Toa cross from board to board only where two portals meet. A board that would leave no portal open goes to the bottom of the pile while another can be laid instead.",
        "Stop on a Kanohi, Turaga or key to take it. You can carry 3 keys, 4 Kanohi and 2 Turaga. With one more, put one of them face down on the start, where anyone who stops there may pick a kind and take one of those at random.",
        "Kanohi Hau and Pakari add to your roll in a challenge. Kakama and Kaukau give you another die, but you can't carry both. Miru flies you to any space that a path joins to the start instead of rolling, and Akaku lets you stop on another Toa to take one of their tokens and roll again; each then goes to the start. The Turaga beside your Toa above adds 10 in a challenge, and any other 5.",
        "Stopping on a Rahi starts a challenge against the strength on its face. Roll, and the fewest Kanohi and Turaga it takes are added. Beat it, or roll the highest your die has while carrying nothing, to take whatever lies under it and go again. Lose, and the player on your left puts one of your tokens under it. Lose or tie, and you step back.",
        "On a gate of Makuta's lair, turn its lock over. With three keys that match its three symbols, where a yellow key matches any, you may challenge Makuta: roll the white die to turn his temple, and the color that faces you is his power, from 18 to 28. Then roll and add your Kanohi and Turaga: beat his power to win. If you don't, the player on your left takes one of your tokens to the start and moves your Toa to any empty space that a path joins to the start.",
    )

    /** Each Toa with its own Turaga, each Kanohi with what it does, and each kind of Rahi by its back and its weakest face, so that players know them by sight. */
    override fun worths(rules: Rules) =
        Toa.entries.map { toa -> Worth("Toa ${toa.title}", toa.elder.title, PieceKind.TOKEN, listOf(toa.pawn, toa.elder.face)) } +
            Mask.entries.map { Worth(it.title, it.power, PieceKind.TOKEN, listOf(it.face)) } +
            Beast.entries.map { Rahi(it, it.strengths.first()) }.sortedBy { it.strength }.map { weakest ->
                Worth(weakest.kind, "${weakest.strength} to ${weakest.beast.strengths.last()} strong", PieceKind.TOKEN, listOf(weakest.back, weakest.face))
            }

    override fun start(players: Int, rules: Rules, seed: Long): MakutaState {
        val random = Random(seed)
        val unplaced = mapOf(
            Ground.KANOHI to Mask.entries.flatMap { mask -> List(4) { mask } },
            Ground.TURAGA to Elder.entries.flatMap { elder -> List(2) { elder } },
            Ground.KEY to Key.entries.flatMap { key -> List(4) { key } },
            Ground.NUI_RAMA to Beast.NUI_RAMA.all,
            Ground.NUI_JAGA to Beast.NUI_JAGA.all,
            Ground.MUAKA to Beast.MUAKA.all,
            Ground.GATE to Lock.entries,
        ).mapValues { (_, discs) -> discs.shuffled(random) }

        return MakutaState(
            turn = seats(players).random(random),
            seed = random.nextLong(),
            toa = List(players) { null },
            pile = (Section.entries - Section.START).shuffled(random),
            unplaced = unplaced,
            temple = random.nextInt(6),
        ).placed(landing.hex)
    }

    override fun choices(state: MakutaState, seat: Seat): List<Choice<MakutaState>> = with(state) {
        if (winner != null || seat != mover) return emptyList()

        when (phase) {
            Phase.Choosing -> Toa.entries.filter { it !in toa }.map { pick -> Move.Say(pick.title).then { chosen(pick) } }
            Phase.Starting -> listOfNotNull(
                Move.Roll(Makuta.die).then { rolled() },
                heldBy(turn).indexOf(Mask.MIRU).takeIf { it >= 0 }?.let { miru -> Move.Play(tokens(turn), listOf(miru), Makuta.returned, word = "Fly").then { flying(miru) } },
                challenge.takeIf { opens(turn, here) }?.then { challenging() },
            )
            is Phase.Moving -> phase.targets.keys.map { to -> moving(to).then { arrived(to, phase.targets.getValue(to)) } }
            is Phase.Taking -> listOf(Move.Take(pile(here), tokens(turn)).then { took(phase.again) })
            is Phase.Forfeiting -> heldBy(turn).excess().map { at -> Move.Play(tokens(turn), listOf(at), Makuta.returned, word = "Put it on the start").then { forfeited(at).settled(phase.again) } }
            Phase.Gleaning -> returned.indices.map { at -> Move.Play(Makuta.returned, listOf(at), tokens(turn), word = TAKE).then { gleaned(at) } } + endTurn.then { turnOver() }
            Phase.Stealing -> victims().flatMap { victim -> heldBy(victim).indices.map { at -> Move.Play(tokens(victim), listOf(at), tokens(turn), word = TAKE).then { stole(victim, at) } } }
            is Phase.Laying -> listOfNotNull(
                Move.Say(TURN, listOf(pile(phase.section))).takeIf { phase.turns.size > 1 }?.then { copy(phase = phase.copy(turns = phase.turns.drop(1) + phase.turn)) },
                lay.then { laid(phase) },
            )
            is Phase.Fighting -> listOf(Move.Roll(Makuta.die).then { fought(phase.back, rahi.strength) })
            is Phase.Losing -> heldBy(turn).indices.map { at -> Move.Play(tokens(turn), listOf(at), pile(here), word = "Put it under the Rahi").then { lost(at, phase.back) } }
            Phase.AtGate -> if (here in opened) {
                listOfNotNull(challenge.takeIf { opens(turn, here) }?.then { challenging() }, endTurn.then { turnOver() })
            } else {
                listOf(Move.Flip(pile(here), pile(here), "Turn it over").then { copy(opened = opened + here) })
            }
            Phase.Turning -> listOf(Move.Roll(Makuta.die).then { turned() })
            is Phase.Challenging -> listOf(Move.Roll(Makuta.die).then { fought(null, phase.power) })
            Phase.Defeated -> heldBy(turn).indices.map { at -> Move.Play(tokens(turn), listOf(at), Makuta.returned, word = "Take it to the start").then { forfeited(at).copy(phase = Phase.Placing) } }
            Phase.Placing -> free().map { to -> moving(to).then { movedTo(to).turnOver() } }
            is Phase.Fought -> emptyList()
        }
    }

    /** The roll that starts its next turn, unless it could fly with Kanohi Miru or challenge Makuta then instead. */
    override fun premoves(state: MakutaState, seat: Seat): List<Premove> = with(state) {
        val waits = winner == null && phase != Phase.Choosing && seat != mover && onward(this) == null

        if (waits && Mask.MIRU !in heldBy(seat) && !opens(seat, at[seat.index])) listOf(Premove(Move.Roll(Makuta.die))) else emptyList()
    }

    /** A Toa that cannot move ends its turn, and a challenge is seen for a moment before what comes of it. */
    override fun onward(state: MakutaState): MakutaState? = with(state) {
        when {
            winner != null -> null
            phase is Phase.Moving && phase.targets.isEmpty() -> turnOver()
            phase is Phase.Fought -> after(phase)
            else -> null
        }
    }

    override fun pause(state: MakutaState) = if (state.phase is Phase.Fought) 3.seconds else 1.seconds

    override fun waitingOn(state: MakutaState, able: Set<Seat>) = if (onward(state) == null) able else setOf(state.turn)

    override fun outcome(state: MakutaState): Outcome? = state.winner?.let { wonBy(setOf(it), state.toa.size) }

    override val stats: Stats<MakutaState> = Stats(
        count("Rahi beaten") { seat -> before.turn == seat && starts { (it.phase as? Phase.Fought)?.run { back != null && isWon } == true } },
        count("Lost to a Rahi") { seat -> before.turn == seat && starts { (it.phase as? Phase.Fought)?.run { back != null && !isWon && total < against } == true } },
        count("Boards laid") { seat -> before.turn == seat && after.island.laid.size > before.island.laid.size },
        atTheEnd("Tokens carried") { seat -> heldBy(seat).size },
    )

    // A roll and a lock turned over show what the host decides, a token turns over as it goes to the start or is taken from there unseen, and what is taken from a space leaves its Toa there
    override fun showsAtOnce(move: Move, view: TableView) = when (move) {
        is Move.Play -> returned != move.from && returned != move.to
        is Move.Say -> true
        else -> false
    }

    override fun view(state: MakutaState, seat: Seat): TableView = state.seenBy(seat)

    private const val TURN = "Turn"
    private const val TAKE = "Take it"

    private fun MakutaState.moving(to: Spot) = Move.Play(pile(here), listOf(pawnsOn(here).indexOf(turn)), pile(to))

    /** Each seat chooses in turn from the first, which then starts. */
    private fun MakutaState.chosen(pick: Toa): MakutaState {
        val now = copy(toa = toa.with(turn, pick))

        return if (null in now.toa) now.copy(turn = left) else now.startingTurn(left)
    }

    private fun MakutaState.startingTurn(seat: Seat) = copy(turn = seat, phase = Phase.Starting).holding(dieOf(seat))

    private fun MakutaState.turnOver() = startingTurn(left)

    /** With [dice] on the table, showing what it was last rolled to if it was the last thrown. */
    private fun MakutaState.holding(dice: Dice) = if (dice == die) this else copy(die = dice, face = null)

    /** A roll of [dice], and the seed for the next. */
    private fun MakutaState.thrown(dice: Dice): Pair<MakutaState, Int> {
        val random = Random(seed)
        val face = random.nextInt(1, dice.sides + 1)

        return copy(seed = random.nextLong(), die = dice, face = face, rolls = rolls + 1) to face
    }

    private fun MakutaState.rolled(): MakutaState {
        val (now, face) = thrown(dieOf(turn))

        return now.copy(phase = Phase.Moving(now.reach(here, face), face))
    }

    /** Kanohi Miru goes to the start, and its Toa to any space of the [MakutaState.mainland] it could stop on. */
    private fun MakutaState.flying(miru: Int): MakutaState {
        val now = forfeited(miru)

        return now.copy(phase = Phase.Moving((mainland - here).filter { now.landsOn(it) && (island.ground(it) != Ground.GATE || it in on) }.associateWith { here }))
    }

    /**
     * Where the Toa whose turn it is can be after so many [steps] from [from], each by way of the space before it, one it may step back to where a way allows:
     * exactly so many, never onto the same space twice, or fewer where it may stop early, but never past a Rahi.
     */
    internal fun MakutaState.reach(from: Spot, steps: Int): Map<Spot, Spot> {
        val found = linkedMapOf<Spot, Spot>()
        val seen = mutableSetOf(from)

        fun clear(back: Spot) = back == from || landsOn(back) && on[back].isNullOrEmpty()

        fun walk(spot: Spot, before: Spot, left: Int) {
            if ((left == 0 || stopsAt(spot)) && landsOn(spot) && found[spot]?.let(::clear) != true) found[spot] = before
            if (left == 0 || on[spot]?.lastOrNull() is Rahi) return

            for (next in island.beside(spot)) {
                if (seen.add(next)) walk(next, spot, left - 1).also { seen.remove(next) }
            }
        }

        walk(from, from, steps).also { found.remove(from) }
        return found
    }

    private fun MakutaState.stopsAt(spot: Spot) = on[spot].orEmpty().isNotEmpty() || island.ground(spot) in setOf(Ground.PORTAL, Ground.GATE) || spot == landing && returned.isNotEmpty() || robs(spot)

    private fun MakutaState.landsOn(spot: Spot) = spot == landing || (pawnsOn(spot) - turn).isEmpty() || robs(spot)

    /** Whether the Toa whose turn it is may stop on [spot] to take from another there with Kanohi Akaku. */
    private fun MakutaState.robs(spot: Spot) = Mask.AKAKU in heldBy(turn) && victimsOn(spot).isNotEmpty()

    /** Others on [spot] with anything to take, other than on the start, where everyone may be. */
    private fun MakutaState.victimsOn(spot: Spot) = if (spot == landing) emptyList() else (pawnsOn(spot) - turn).filter { heldBy(it).isNotEmpty() }

    private fun MakutaState.victims() = victimsOn(here)

    private fun MakutaState.movedTo(spot: Spot) = copy(at = at.with(turn, spot))

    private fun MakutaState.arrived(spot: Spot, back: Spot): MakutaState {
        val now = movedTo(spot)
        val top = on[spot]?.lastOrNull()

        return when {
            now.victims().isNotEmpty() -> now.copy(phase = Phase.Stealing)
            top is Rahi -> now.copy(phase = Phase.Fighting(back))
            top is Held -> now.copy(phase = Phase.Taking(again = false))
            island.ground(spot) == Ground.GATE -> now.copy(phase = Phase.AtGate)
            island.isOpen(spot) && pile.isNotEmpty() -> now.drawn()
            spot == landing && returned.isNotEmpty() -> now.copy(phase = Phase.Gleaning)
            else -> now.turnOver()
        }
    }

    private fun MakutaState.challenging() = copy(phase = Phase.Turning, die = Dice.WHITE, face = null)

    private fun MakutaState.gaining(gained: List<Held>) = copy(held = held.with(turn, heldBy(turn) + gained))

    /** On to its next turn, or another where it beat a Rahi, once it carries no more than it may keep. */
    private fun MakutaState.settled(again: Boolean) = when {
        heldBy(turn).excess().isNotEmpty() -> copy(phase = Phase.Forfeiting(again))
        again -> startingTurn(turn)
        else -> turnOver()
    }

    private fun MakutaState.took(again: Boolean) = gaining(on.getValue(here).map { it as Held }).copy(on = on - here).settled(again)

    private fun MakutaState.without(seat: Seat, at: Int) = copy(held = held.with(seat, heldBy(seat).filterIndexed { position, _ -> position != at }))

    /** Puts the token at [at] of whoever's turn it is face down on the start. */
    private fun MakutaState.forfeited(at: Int) = without(turn, at).copy(returned = returned + heldBy(turn)[at])

    /** It picks a back at [at] of those on the start, and takes whichever of that kind, unseen. */
    private fun MakutaState.gleaned(at: Int): MakutaState {
        val random = Random(seed)
        val taken = returned.indices.filter { returned[it].kind == returned[at].kind }.random(random)

        return gaining(listOf(returned[taken])).copy(seed = random.nextLong(), returned = returned.filterIndexed { position, _ -> position != taken }).settled(again = false)
    }

    /** Kanohi Akaku goes to the start once it has taken what is at [at] of what [victim] carries. */
    private fun MakutaState.stole(victim: Seat, at: Int): MakutaState {
        val taken = heldBy(victim)[at]

        return forfeited(heldBy(turn).indexOf(Mask.AKAKU)).without(victim, at).gaining(listOf(taken)).settled(again = true)
    }

    /**
     * The next section from the pile goes beyond the portal the Toa stands on, at the turns it fits at. While another could, it must leave a portal open for the
     * rest, or it goes under the pile: the real rules let the island close with Makuta's lair or the keys for its locks still in the pile. Where none could, the
     * lair goes first.
     */
    private fun MakutaState.drawn(): MakutaState {
        val hex = island.beyond(here)

        // Only a portal that a path reaches counts as open, and the turn that joins the most of the island comes first, as Le-Koro joins only a key by one of its portals
        fun keepingOpen(section: Section): List<Int> {
            val reached = island.turns(here, section).associateWith { turn -> island.with(hex, Laid(section, turn)).run { steps(landing).keys.let { spots -> spots.size to spots.any(this::isOpen) } } }

            return reached.filterValues { (_, isOpen) -> pile.size == 1 || isOpen }.keys.sortedByDescending { reached.getValue(it).first }
        }

        val next = pile.indexOfFirst { keepingOpen(it).isNotEmpty() }.takeIf { it >= 0 } ?: pile.indexOf(Section.MAKUTA).coerceAtLeast(0)
        val section = pile[next]
        // Every edge of the lair is a gate, so it lies alike at any turn
        val turns = keepingOpen(section).ifEmpty { island.turns(here, section) }.take(if (section == Section.MAKUTA) 1 else Int.MAX_VALUE)

        return copy(pile = pile.drop(next + 1) + pile.take(next), phase = Phase.Laying(section, turns))
    }

    private fun MakutaState.laid(phase: Phase.Laying): MakutaState {
        val hex = island.beyond(here)

        return copy(island = island.with(hex, Laid(phase.section, phase.turn))).placed(hex).locked().turnOver()
    }

    /** Each token, Rahi and lock face down on the space of its kind of the section at [hex]. */
    internal fun MakutaState.placed(hex: Hex): MakutaState =
        island.laid.getValue(hex).section.grounds.filterValues { it != Ground.GATE }.keys.map { Spot(hex, it) }.fold(this) { state, spot -> state.dealt(spot) }

    private fun MakutaState.dealt(spot: Spot): MakutaState {
        val ground = island.ground(spot)
        val next = unplaced[ground]?.firstOrNull() ?: return this

        return copy(on = on + (spot to listOf(next)), unplaced = unplaced + (ground to unplaced.getValue(ground).drop(1)))
    }

    /** A lock on each gate of the lair that a portal meets, as soon as one does. */
    private fun MakutaState.locked(): MakutaState {
        val lair = lair ?: return this

        return Section.MAKUTA.spots.map { Spot(lair, it) }.filter { it !in on && island.across(it) != null }.fold(this) { state, gate -> state.dealt(gate) }
    }

    private fun MakutaState.fought(back: Spot?, against: Int): MakutaState {
        val (now, roll) = thrown(dieOf(turn))
        val shown = fewest(heldBy(turn), toaOf(turn), roll, against, counts = back != null)
        val isTop = roll == dieOf(turn).sides && heldBy(turn).isEmpty()

        return now.copy(phase = Phase.Fought(back, roll, shown, roll + shown.sumOf { it.bonus(toaOf(turn)) }, against, isTop))
    }

    private fun MakutaState.turned(): MakutaState {
        val (now, face) = thrown(Dice.WHITE)
        val turned = now.copy(temple = (temple + face) % 6)

        // The white die keeps its roll in sight until the Toa rolls its own
        return turned.copy(phase = Phase.Challenging(turned.powerAt(here)))
    }

    private fun MakutaState.after(fought: Phase.Fought): MakutaState {
        val back = fought.back
        val stack = on.getValue(here)

        return when {
            back == null -> if (fought.isWon) copy(winner = turn) else copy(phase = if (heldBy(turn).isEmpty()) Phase.Placing else Phase.Defeated)
            fought.isWon && stack.size == 1 -> copy(on = on - here).settled(again = true)
            fought.isWon -> copy(on = on + (here to stack.dropLast(1)), phase = Phase.Taking(again = true))
            fought.total == fought.against || heldBy(turn).isEmpty() -> movedTo(back).turnOver()
            else -> copy(phase = Phase.Losing(back))
        }
    }

    private fun MakutaState.lost(at: Int, back: Spot): MakutaState {
        val under = listOf(heldBy(turn)[at]) + on.getValue(here)

        return without(turn, at).copy(on = on + (here to under)).movedTo(back).turnOver()
    }
}
