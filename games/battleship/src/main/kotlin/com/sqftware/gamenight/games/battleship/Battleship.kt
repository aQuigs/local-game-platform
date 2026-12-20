package com.sqftware.gamenight.games.battleship

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.EarlyEnd
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Premove
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Talk
import com.sqftware.gamenight.table.atTheEnd
import com.sqftware.gamenight.table.longestRun
import com.sqftware.gamenight.table.other
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.with
import com.sqftware.gamenight.table.wonBy
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** The shots a [seat] fired at once, which have been answered. */
data class Volley(val seat: Seat, val at: List<Square>)

data class BattleshipState(
    val rules: Rules,
    /** The seat that goes first. */
    val first: Seat,
    /** What fleets are laid out at random by. */
    val seed: Long,
    val fleets: List<Fleet> = listOf(emptyMap(), emptyMap()),
    /** Who is done putting ships down. */
    val ready: Set<Seat> = emptySet(),
    val turn: Seat = first,
    /** The holes that [turn] has put pegs in to fire at. */
    val aimed: List<Square> = emptyList(),
    /** Whether [aimed] has been fired at, and is yet to be answered. */
    val isFiring: Boolean = false,
    val volleys: List<Volley> = emptyList(),
    val talk: Talk = Talk(),
    val winners: Set<Seat> = emptySet(),
    /** Null where the answer to the last volley is what there is to hear. */
    val said: Notice? = Notice("goes first", first),
) {
    val isReady: Boolean get() = ready.size == 2

    fun shots(seat: Seat): List<Square> = volleys.filter { it.seat == seat }.flatMap { it.at }

    /** [seat]'s ships that every hole of has been hit. */
    fun sunk(seat: Seat): List<Ship> {
        val shots = shots(seat.other).toSet()

        return fleets[seat.index].filter { (ship, lying) -> shots.containsAll(lying.squares(ship)) }.keys.toList()
    }

    fun afloat(seat: Seat): Int = Ship.entries.size - sunk(seat).size

    /** Whether each of [seat]'s shots was a hit, in the order they were fired. */
    fun hits(seat: Seat): List<Boolean> = shots(seat).map(fleets[seat.other.index].squares::containsKey)

    /** How many shots [seat] fires at once: in a salvo, one for each of its ships still afloat. */
    fun volley(seat: Seat): Int = if (rules[Battleship.shotsOption] == Battleship.SALVO) minOf(afloat(seat), SIZE * SIZE - shots(seat).size) else 1

    val volley: Int get() = volley(turn)
}

/** Battleship: two seats hide five ships each on a grid, and take turns calling squares to find and sink the other's. */
object Battleship : Game<BattleshipState> {
    internal const val ONE = 1
    internal const val UNTIL_A_MISS = 2
    internal const val SALVO = 3

    val shotsOption = RuleOption.Pick("battleship.shots", "Shots in a turn", listOf(ONE, UNTIL_A_MISS, SALVO), ONE, words = mapOf(ONE to "One", UNTIL_A_MISS to "Until a miss", SALVO to "Salvo"))
    val touchOption = RuleOption.Switch("battleship.touch", "Ships can touch", default = true)
    val namingOption = RuleOption.Switch("battleship.naming", "Name the ship that is hit", default = false)

    override val name = "Battleship"
    override val wire = 103
    override val players = 2..2
    override val options = listOf(shotsOption, touchOption, namingOption)
    override val category = GameCategory.BOARD
    override val inPlay = MidGame(200, deal = 1)
    override val hasHands = true

    internal const val TURN = "Turn"
    internal val shuffle = Move.Say("Shuffle")
    internal val start = Move.Say("Ready")

    internal fun pegs(seat: Seat) = PileId("pegs", seat)

    internal fun hole(square: Square, seat: Seat) = PileId(square.called, seat)

    internal fun tray(square: Square, seat: Seat) = PileId("tray ${square.called}", seat)

    internal fun pile(ship: Ship, seat: Seat) = PileId(ship.word, seat)

    override fun howToPlay(rules: Rules): List<Lesson> = paragraphs(
        "Sink the other player's five ships before they sink yours: a carrier, 5 holes long, a battleship of 4, a cruiser and a submarine of 3, and a destroyer of 2.",
        "First put your ships on your tray, across or down. Tap a ship, then where its first hole goes, or drag it there. Tap it again to turn it, or shuffle them all." +
            if (rules[touchOption]) "" else " Ships can't touch, even at a corner.",
        "Then take turns. " + when (rules[shotsOption]) {
            SALVO -> "Fire one shot for each of your ships still afloat: put a peg in a hole of your grid for each, and fire them all at once."
            UNTIL_A_MISS -> "Put a peg in a hole of your grid and fire. After a hit, fire again."
            else -> "Put a peg in a hole of your grid and fire."
        },
        "The other player's answer comes by itself: a red peg for a hit, a white one for a miss. " +
            if (rules[namingOption]) "They name the ship that is hit, and say when it is sunk." else "Once every hole of a ship is hit, it is sunk, and they say which one it was.",
        "Sink the whole fleet to win.",
    )

    override fun start(players: Int, rules: Rules, seed: Long): BattleshipState {
        val random = Random(seed)

        return BattleshipState(rules, seats(players).random(random), random.nextLong())
    }

    override fun choices(state: BattleshipState, seat: Seat): List<Choice<BattleshipState>> = when {
        !state.isReady -> if (seat in state.ready) emptyList() else state.placing(seat)
        else -> {
            val talk = state.talk.choices(seat, state.turn, said = { state.copy(talk = it) }, ended = { winners, how -> state.copy(talk = Talk(), winners = winners, said = how) }, ends = listOf(EarlyEnd.RESIGNING))

            if (seat != state.turn || state.talk.asked != null) talk else state.aiming() + talk
        }
    }

    /** A shot at a hole it has yet to shoot at: the peg and then the firing. Of a volley of several, only a peg, since the rest are still to choose. */
    override fun premoves(state: BattleshipState, seat: Seat): List<Premove> =
        if (!state.isReady || seat == state.turn) emptyList() else (grid.squares - state.shots(seat).toSet()).map { Premove(listOfNotNull(aim(it, seat), fire(listOf(it)).takeIf { state.volley(seat) == 1 })) }

    override fun onward(state: BattleshipState): BattleshipState? = if (state.isFiring) state.answered() else null

    /** The same for a miss, a hit and a sinking, so that how long it takes tells nothing. */
    override fun pause(state: BattleshipState): Duration = 1.5.seconds

    override fun outcome(state: BattleshipState): Outcome? = wonBy(state.winners)

    override val stats: Stats<BattleshipState> = Stats(
        atTheEnd("Shots fired") { seat -> shots(seat).size },
        atTheEnd("Hits") { seat -> hits(seat).count { it } },
        atTheEnd("Longest run of hits") { seat -> hits(seat).longestRun() },
        atTheEnd("Ships lost") { seat -> sunk(seat).size },
    )

    // A peg stands upright in a hole, and a ship that would hang over the edge of the tray is put where it fits
    override fun showsAtOnce(move: Move, view: TableView) = false

    override fun view(state: BattleshipState, seat: Seat): TableView {
        val facts = seats(2).map {
            val said = when {
                state.isReady -> "Ships ${state.afloat(it)}"
                it in state.ready -> "Ready"
                else -> "Placing ships"
            }

            Fact(said, seats = setOf(it))
        }
        val ask = when {
            !state.isReady && seat in state.ready -> ""
            !state.isReady && state.fleets[seat.index].size < Ship.entries.size -> "Tap a ship, then where it goes"
            !state.isReady -> "Put your ships where you like"
            seat != state.turn || state.isFiring || state.winners.isNotEmpty() -> ""
            state.volley == 1 -> "Your shot"
            else -> "Your ${state.volley} shots"
        }

        return if (state.isReady) {
            TableView(state.atSea(seat), state.talk.question(seat, state.turn) ?: state.said ?: state.answer(seat), facts, board = PrintedBoard.BATTLESHIP, ask = ask)
        } else {
            TableView(state.ashore(seat), facts = facts, board = PrintedBoard.OCEAN_GRID, ask = ask)
        }
    }

    private fun model(id: PileId, label: String, piece: Piece?, place: PilePlace.Cell, faded: Boolean = false, glows: Boolean = false) =
        PileView(id, label, PileLayout.STACK, listOfNotNull(piece), place, kind = PieceKind.MODEL, faded = if (faded) setOf(0) else emptySet(), glow = if (glows) mapOf(0 to Glow.MOVED) else emptyMap())

    /** The tray from above, with [seat]'s ships on it and under it. */
    private fun BattleshipState.ashore(seat: Seat): List<PileView> {
        val squares = grid.squares.map { model(tray(it, seat), it.called, null, Case.square(it)) }
        val ships = Ship.entries.map { ship ->
            val lying = fleets[seat.index][ship]

            model(pile(ship, seat), ship.word, Case.model(ship, lying?.isDown == true, isAbove = true), lying?.let { Case.placed(ship, it) } ?: Case.waiting(ship))
        }

        return squares + ships
    }

    /** The whole set, with [seat]'s shots in the lid and the other's in its tray. */
    private fun BattleshipState.atSea(seat: Seat): List<PileView> {
        val theirs = fleets[seat.other.index].squares
        val mine = fleets[seat.index]
        val sunk = sunk(seat)
        val last = volleys.lastOrNull().takeIf { !isFiring }
        val shot = shots(seat).toSet()
        val aiming = if (seat == turn) aimed.toSet() else emptySet()
        val holes = grid.squares.map { square ->
            // Nothing about a peg not yet answered tells what is under it
            val peg = when {
                square in aiming -> Case.whiteAbove
                square !in shot -> null
                square in theirs -> Case.redAbove
                else -> Case.whiteAbove
            }

            model(hole(square, seat), square.called, peg, Case.hole(square), faded = square in aiming, glows = last?.seat == seat && square in last.at)
        }
        val afloat = mine.filterKeys { it !in sunk }
        val ships = afloat.map { (ship, lying) -> model(pile(ship, seat), ship.word, Case.model(ship, lying.isDown, isAbove = false), Case.afloat(ship, lying)) }
        val onDeck = afloat.squares
        val wrecks = (mine - afloat.keys).squares
        val pegs = shots(seat.other).filter { it !in wrecks }.map { square ->
            val isHit = square in onDeck

            model(tray(square, seat), square.called, if (isHit) Case.redAslant else Case.whiteAslant, Case.peg(square, isHit), glows = last?.seat == seat.other && square in last.at)
        }
        val sank = if (last?.seat == seat) lastSunk else emptyList()
        val crosses = sunk(seat.other).map { model(PileId("sunk ${it.word}", seat), it.word, Case.cross, Case.chart(it), glows = it in sank) }
        val shown = if (winners.isEmpty()) emptyList() else fleets[seat.other.index].map { (ship, lying) -> model(PileId("their ${ship.word}", seat), ship.word, Case.model(ship, lying.isDown, isAbove = true), Case.found(ship, lying)) }
        val bin = model(pegs(seat), "White pegs", Case.whiteAslant, Case.bin)

        return shown + holes + ships + pegs + crosses + bin
    }

    /** The ships the last volley sank: no square is shot twice, so those it hit that are sunk. */
    private val BattleshipState.lastSunk: List<Ship>
        get() = volleys.lastOrNull()?.let { volley -> volley.at.mapNotNull(fleets[volley.seat.other.index].squares::get).let { hits -> sunk(volley.seat.other).filter { it in hits } } }.orEmpty()

    /** The answer to the last volley, which its caller hears in the other player's words, and that player as what befell their fleet. */
    private fun BattleshipState.answer(seat: Seat): Notice? {
        val volley = volleys.lastOrNull() ?: return null
        val foe = volley.seat.other
        val hits = volley.at.mapNotNull(fleets[foe.index].squares::get)
        val sank = lastSunk.joinToString(" and ") { it.word }
        val isOne = volley.at.size == 1
        val count = if (hits.isEmpty()) "no hits" else "${hits.size} ${if (hits.size == 1) "hit" else "hits"}"
        val sound = Sound.BLAST.takeIf { sank.isNotEmpty() }

        if (seat == volley.seat) {
            val told = when {
                isOne -> if (hits.isEmpty()) "Miss" else "Hit" + if (rules[namingOption]) ", ${hits.single().word}" else ""
                else -> count.replaceFirstChar { it.uppercase() } + if (rules[namingOption] && hits.isNotEmpty()) ": ${hits.distinct().sorted().joinToString { it.word }}" else ""
            }
            val said = if (sank.isEmpty()) told else if (isOne) "You sank my $sank!" else "$told. You sank my $sank!"

            return Notice("says “$said”", foe, sound)
        }

        val fires = if (isOne) "fires at ${volley.at.single().called}" else "fires ${volley.at.size} shots"
        val befell = if (isOne) (if (hits.isEmpty()) "a miss" else "a hit") else count

        return Notice(if (sank.isEmpty()) "$fires: $befell" else "$fires: $befell, and sinks your $sank", volley.seat, sound)
    }

    private fun BattleshipState.placing(seat: Seat): List<Choice<BattleshipState>> {
        val fleet = fleets[seat.index]
        val canTouch = rules[touchOption]
        fun placed(ship: Ship, lying: Lying) = copy(fleets = fleets.with(seat, fleet + (ship to lying)))

        val moves = Ship.entries.flatMap { ship ->
            val id = pile(ship, seat)
            val now = fleet[ship]
            val allows = fleet.allowing(ship, canTouch)
            val puts = grid.squares.mapNotNull { square ->
                val lying = Lying(square, now?.isDown == true).fitted(ship).takeIf { it != now && allows(it) }

                lying?.let { Move.Play(id, listOf(0), tray(square, seat)).then { placed(ship, lying) } }
            }
            // One still under the tray has no room to turn there, so it is put down first
            val turned = if (now == null) grid.squares.map { Lying(it, isDown = true) }.firstOrNull(allows) else now.copy(isDown = !now.isDown).fitted(ship).takeIf(allows)

            puts + listOfNotNull(turned?.let { lying -> Move.Flip(id, id, TURN).then { placed(ship, lying) } })
        }
        val shuffled = shuffle.then { Random(seed).let { copy(fleets = fleets.with(seat, laid(it, canTouch)), seed = it.nextLong()) } }

        return moves + shuffled + listOfNotNull(start.then { copy(ready = ready + seat) }.takeIf { fleet.size == Ship.entries.size })
    }

    private fun BattleshipState.aiming(): List<Choice<BattleshipState>> {
        val open = grid.squares - shots(turn).toSet() - aimed.toSet()
        val puts = open.map { square -> aim(square, turn).then { copy(aimed = (if (aimed.size < volley) aimed else aimed.dropLast(1)) + square) } }
        val takes = aimed.map { square -> Move.Take(hole(square, turn), pegs(turn)).then { copy(aimed = aimed - square) } }
        val fired = called(aimed)

        return puts + takes + listOfNotNull(fire(aimed).takeIf { aimed.size >= volley }?.then { copy(isFiring = true, said = Notice("fires $fired", turn)) })
    }

    private fun aim(square: Square, seat: Seat) = Move.Play(pegs(seat), listOf(0), hole(square, seat))

    /** What fires at all of [aimed], which a seat may set aside before it has put a peg in any. */
    private fun fire(aimed: List<Square>) = Move.Say("Fire ${called(aimed)}")

    /** What a volley at these holes is called, after "Fire" or "fires". */
    private fun called(aimed: List<Square>) = aimed.singleOrNull()?.let { "at ${it.called}" } ?: "${aimed.size} shots"

    private fun BattleshipState.answered(): BattleshipState {
        val foe = turn.other
        val after = copy(aimed = emptyList(), isFiring = false, volleys = volleys + Volley(turn, aimed), said = null)
        val isHit = aimed.any(fleets[foe.index].squares::containsKey)

        return when {
            after.afloat(foe) == 0 -> after.copy(winners = setOf(turn), said = Notice("wins: the whole fleet is sunk", turn))
            isHit && rules[shotsOption] == UNTIL_A_MISS -> after
            else -> after.copy(turn = foe, talk = Talk())
        }
    }
}
