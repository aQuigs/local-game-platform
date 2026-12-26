package com.sqftware.gamenight.games.patchwork

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Laid
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Patch
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Quilt
import com.sqftware.gamenight.table.Quilting
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.SquareBoard
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Tiebreaker
import com.sqftware.gamenight.table.TimeBoard
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.atTheEnd
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.lying
import com.sqftware.gamenight.table.patch
import com.sqftware.gamenight.table.placed
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.room
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.then
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.serialization.Serializable

@Serializable
data class PatchworkState(
    val table: Quilting,
    /** How many spaces the time token of whoever's turn it is has yet to go. */
    val toGo: Int = 0,
    /** How many it went last. */
    val gone: Int = 0,
    /** It has just come to a button, for which the quilt has yet to pay. */
    val isPayday: Boolean = false,
    /** Who came to the end of the time board first. */
    val firstDone: Seat? = null,
    val said: Notice? = null,
) {
    internal val turn: Seat? get() = table.turn?.let(::Seat)
    internal val quilt: Quilt get() = table.quilts[checkNotNull(table.turn)]

    /** The other's time token is there. */
    internal val otherAt: Int get() = table.quilts[1 - checkNotNull(table.turn)].at

    internal fun quiltOf(seat: Seat): Quilt = table.quilts[seat.index]
}

/** Patchwork: two quilts are sewn from patches that cost buttons and time, and whoever is behind in time is to play. */
object Patchwork : Game<PatchworkState> {
    override val name = "Patchwork"
    override val overview = "Two players sew quilts from odd-shaped patches, paid for with buttons and time. Leave as few holes as you can."
    override val traits = Traits(Length.MEDIUM, Difficulty.MODERATE)
    override val serializer = PatchworkState.serializer()
    override val players = 2..2
    override val options = emptyList<RuleOption<*>>()
    override val category = GameCategory.BOARD
    override val isNiche = true
    override val inPlay = MidGame(26)
    override val hasHands = false
    override val wire = 241

    internal val board = PileId("board")

    internal const val FIRST_BUTTONS = 5
    internal const val TILE = 7
    internal const val BARE = 2

    private val everywhere = SquareBoard(Quilt.SIZE).squares.toSet()

    /** How many squares wide and high the first quilt has to be filled for the tile. */
    private const val FILLED = 7

    /** The spaces of the time board with a button before them, where those on a quilt pay. */
    private val PAYDAYS = 5..TimeBoard.END step 6

    /** How long a patch, or what a token came to, is there to be seen, in milliseconds. */
    private const val SEEN = 700

    override fun howToPlay(rules: Rules) = lessons()

    /** The neutral token stands after the smallest patch. */
    override fun start(players: Int, rules: Rules, seed: Long): PatchworkState {
        val random = Random(seed)
        val ring = (Patch.entries - Patch.LEATHER - Patch.LEAVES).shuffled(random) + Patch.LEAVES

        return PatchworkState(Quilting(List(players) { Quilt(FIRST_BUTTONS) }, ring, turn = random.nextInt(players)))
    }

    override fun choices(state: PatchworkState, seat: Seat): List<Choice<PatchworkState>> = with(state) {
        if (seat != turn || hasMore) return emptyList()

        val room = quilt.room
        val patches = table.offered.filter { it.price <= quilt.buttons }.map(Patch::lying).filter { it.shape.placed(it.set, room).any() }
            .map { Move.Lay(board, it.set, listOf(it.shape), room).then { made -> sewing(checkNotNull(made.laid)) } }

        if (table.hasLeather) patches else patches + advance.then { advancing() }
    }

    private val PatchworkState.advance get() = Move.Say("Advance for ${buttons(ahead)}")

    /** As far as the space after the other's token, or the end. */
    private val PatchworkState.ahead get() = minOf(otherAt + 1, TimeBoard.END) - quilt.at

    private fun PatchworkState.sewing(piece: Laid): PatchworkState {
        val word = if (table.hasLeather) "sews on a leather patch" else "pays ${buttons(piece.patch.price)} for a patch"

        return copy(table = table.laying(piece), toGo = toGo + piece.patch.time, gone = 0, said = Notice(word, turn)).settled()
    }

    private fun PatchworkState.advancing() = copy(table = table.with(quilt.copy(buttons = quilt.buttons + ahead)), toGo = ahead, gone = 0, said = Notice("advances for ${buttons(ahead)}", turn))

    /** Whether something is yet to happen by itself. */
    private val PatchworkState.hasMore get() = !table.hasLeather && (toGo > 0 || isPayday || isFilledFirst)

    /** On to the next turn, if this one has nothing left to do. */
    private fun PatchworkState.settled(): PatchworkState = when {
        hasMore || table.hasLeather -> this
        table.quilts.all { it.at == TimeBoard.END } -> copy(table = table.copy(turn = null))
        // The last to come to a space lies on top there, and goes on
        quilt.at > otherAt || quilt.at == TimeBoard.END -> copy(table = table.copy(turn = 1 - checkNotNull(table.turn)))
        else -> this
    }

    override fun onward(state: PatchworkState): PatchworkState? = with(state) {
        when {
            turn == null || !hasMore -> null
            isFilledFirst -> copy(table = table.with(quilt.copy(hasTile = true)), gone = 0, said = Notice("is first to fill 7 by 7, for $TILE points", turn, Sound.CHEER))
            isPayday -> copy(table = table.with(quilt.copy(buttons = quilt.buttons + quilt.sewnOn)), gone = 0, isPayday = false, said = Notice("gets ${buttons(quilt.sewnOn)} from the quilt", turn))
            else -> going()
        }
    }?.settled()

    override fun pause(state: PatchworkState): Duration = (SEEN + TimeBoard.STEP * state.gone).milliseconds

    /** The time token goes on, up to the next space where there is something to take. */
    private fun PatchworkState.going(): PatchworkState {
        val last = minOf(quilt.at + toGo, TimeBoard.END)
        val isPaid = quilt.sewnOn > 0
        val stop = (quilt.at + 1..last).firstOrNull { it in table.leathers || it in PAYDAYS && isPaid } ?: last
        val isLeather = stop in table.leathers

        return copy(
            table = table.with(quilt.copy(at = stop)).copy(hasLeather = isLeather && quilt.bare > 0),
            toGo = last - stop,
            gone = stop - quilt.at,
            isPayday = stop in PAYDAYS && isPaid,
            firstDone = firstDone ?: turn?.takeIf { stop == TimeBoard.END },
            said = if (isLeather) Notice("comes to a leather patch", turn) else said,
        )
    }

    /** Whether the quilt of whoever's turn it is has just been the first to have all of a square of seven by seven filled. */
    private val PatchworkState.isFilledFirst: Boolean get() = table.quilts.none { it.hasTile } && quilt.isFilled

    internal val Quilt.isFilled: Boolean get() {
        val starts = 0..Quilt.SIZE - FILLED
        val squares = covered

        return starts.any { left -> starts.any { top -> squares.count { it.column - left in 0 until FILLED && it.row - top in 0 until FILLED } == FILLED * FILLED } }
    }

    private val Quilt.room get() = room(Quilt.SIZE, covered, starts = everywhere)

    internal fun score(quilt: Quilt): Int = quilt.buttons + (if (quilt.hasTile) TILE else 0) - BARE * quilt.bare

    override fun outcome(state: PatchworkState): Outcome? =
        if (state.turn != null) null else placedByHighest(state.table.quilts.size, Tiebreaker("first to the end") { if (it == state.firstDone) 1 else 0 }) { score(state.quiltOf(it)) }

    override val stats: Stats<PatchworkState> = Stats(
        atTheEnd("Patches bought") { seat -> quiltOf(seat).laid.count { it.patch != Patch.LEATHER } },
        atTheEnd("Leather patches") { seat -> quiltOf(seat).laid.count { it.patch == Patch.LEATHER } },
        sum("Buttons from the quilt") { seat -> if (move == null) added { it.quiltOf(seat).buttons } else 0 },
        sum("Buttons for advancing") { seat -> if (moveOf(seat) is Move.Say) added { it.quiltOf(seat).buttons } else 0 },
        atTheEnd("Bare squares") { seat -> quiltOf(seat).bare },
    )

    internal fun pile(table: Quilting) = PileView(board, "Quilts", PileLayout.STACK, listOf(table), kind = PieceKind.QUILTING)

    override fun view(state: PatchworkState, seat: Seat): TableView {
        val outcome = outcome(state)

        return TableView(
            listOf(pile(state.table)),
            outcome?.lastWord() ?: state.said,
            facts = if (outcome == null) emptyList() else seats(state.table.quilts.size).flatMap { state.quiltOf(it).tally(setOf(it)) },
            ask = if (state.table.hasLeather) "Sew on the leather patch" else "Buy a patch, or advance",
        )
    }

    private fun Quilt.tally(whose: Set<Seat>) = listOfNotNull(
        Fact("Score", "${score(this)}", whose),
        Fact("Buttons", "$buttons", whose),
        Fact("7 by 7", "+$TILE", whose).takeIf { hasTile },
        Fact("Bare squares", "-${BARE * bare}", whose),
    )
}

internal fun buttons(count: Int) = if (count == 1) "1 button" else "$count buttons"
