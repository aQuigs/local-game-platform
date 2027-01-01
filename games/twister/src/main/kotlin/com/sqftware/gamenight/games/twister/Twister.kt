package com.sqftware.gamenight.games.twister

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Contenders
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Finger
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.Mat
import com.sqftware.gamenight.table.Mat.Call
import com.sqftware.gamenight.table.Mat.Fingertip
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.with
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.nullable
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/** As long as the arrow takes to come to rest on a screen, which shows the call only then, and how long a player then has to land the finger called. */
private val SPIN = 1200.milliseconds
internal val CALL = 20.seconds

/** The fingers whose quarters of the spinner follow one another clockwise from straight up, and the colors around each quarter, clockwise too. */
private val QUARTERS = listOf(Finger.MIDDLE, Finger.PINKY, Finger.RING, Finger.INDEX)
private val AROUND = listOf(Dye.RED, Dye.GREEN, Dye.YELLOW, Dye.BLUE)

/** How far from the middle of its dot the arrow may come to rest, in degrees. */
private const val OFF = 7

/** Where the mat is: [ONE] phone between two players, who take turns, or every player's own, where each spin calls everyone at once. */
enum class Mats(val word: String) {
    ONE("On one phone"),
    SHARED("Shared on every phone"),
    EACH("One on each phone"),
}

/** Whose finger is on each dot of a mat, if any. */
internal typealias Held = List<Fingertip?>

/** With nobody's mat as that of seat -1, as null is no key. */
internal object MatsBySeat : KSerializer<Map<Seat?, Held>> {
    private val written = MapSerializer(Int.serializer(), ListSerializer(Fingertip.serializer().nullable))

    override val descriptor = written.descriptor

    override fun serialize(encoder: Encoder, value: Map<Seat?, Held>) = written.serialize(encoder, value.mapKeys { (seat) -> seat?.index ?: -1 })

    override fun deserialize(decoder: Decoder): Map<Seat?, Held> = written.deserialize(decoder).mapKeys { (index) -> if (index < 0) null else Seat(index) }
}

/** The arrow at rest on a [call], so many [degrees] clockwise from straight up. */
@Serializable
data class Spin(val call: Call, val degrees: Int)

/**
 * What is held on [mats], one that everyone plays on, which is nobody's, or one for each seat, after so many [spins], the last of which called the [called] who have yet
 * to land, while its arrow [isSpinning] still. What is [said] of someone who went out is until the next call stands.
 */
@Serializable
data class TwisterState(
    val way: Mats,
    val contenders: Contenders,
    @Serializable(with = MatsBySeat::class)
    val mats: Map<Seat?, Held>,
    val spin: Spin,
    val called: Set<Seat>,
    val spins: Int,
    val isSpinning: Boolean,
    val seed: Long,
    val said: Notice? = null,
) {
    /** Whose of the [mats] a seat plays on. */
    internal fun matOf(seat: Seat): Seat? = seat.takeIf { it in mats }

    /** The dots where [seat] may land the finger called. */
    internal fun free(seat: Seat): List<Int> = mats.getValue(matOf(seat)).free(spin.call.dye)

    internal fun lifting(isLifted: (Fingertip) -> Boolean) = copy(mats = mats.mapValues { (_, held) -> held.map { it?.takeUnless(isLifted) } })
}

/** The dots of [dye] that no finger is on. */
internal fun Held.free(dye: Dye): List<Int> = indices.filter { Mat.colorOf(it) == dye && this[it] == null }

/**
 * The arrow spun the [spins]th time, again and again until it stops on a color with a dot free on each of the [mats], as the referee spins again,
 * and where it comes to rest on that color in the finger's quarter.
 */
internal fun spin(mats: Collection<Held>, seed: Long, spins: Int): Spin {
    val random = Random(seed + spins)
    val call = generateSequence { Call(Finger.entries.random(random), Mat.colors.random(random)) }.first { (_, dye) -> mats.all { it.free(dye).isNotEmpty() } }
    val degrees = 90 * QUARTERS.indexOf(call.finger) + 90.0 / AROUND.size * (AROUND.indexOf(call.dye) + 0.5) + random.nextInt(-OFF, OFF + 1)

    return Spin(call, degrees.roundToInt())
}

/** The arrow as it is spun the [spins]th time over [mats], for all those still in, or on one phone for its players in turn. */
internal fun spinning(way: Mats, contenders: Contenders, mats: Map<Seat?, Held>, seed: Long, spins: Int, said: Notice? = null) =
    TwisterState(way, contenders, mats, spin(mats.values, seed, spins), called = if (way == Mats.ONE) setOf(Seat((spins - 1) % 2)) else contenders.stillIn, spins, isSpinning = true, seed, said)

/**
 * Twister with the fingers of one hand, on a mat as large as a phone's screen: each spin calls a finger to put on a free dot of a color, and whoever
 * lets go of any other, or takes too long, is out.
 */
object Twister : Game<TwisterState> {
    val mats = RuleOption.Pick(
        "twister.mat", "Mat", choices = Mats.entries.map { it.ordinal }, default = Mats.ONE.ordinal, words = Mats.entries.associate { it.ordinal to it.word },
        most = mapOf(Mats.ONE.ordinal to 2, Mats.SHARED.ordinal to 4), apart = setOf(Mats.SHARED.ordinal, Mats.EACH.ordinal),
    )

    override val name = "Twister"
    override val overview = "Twister for your fingers, on a phone lying flat. Put the finger that's called on the color that's called, and don't slip."
    override val traits = Traits(Length.SHORT, Difficulty.EASY)
    override val serializer = TwisterState.serializer()
    override val players = 2..8
    override val options = listOf(mats)
    override val category = GameCategory.COORDINATION
    override val inPlay get() = recorded
    override val glimpse = MidGame(1, deal = 3)
    override val hasHands = false
    override val isReplayed = false
    override val wire = 242

    // On phones of their own, a finger lands or lets go all the same whatever its player's others did since
    override val movesStandAlone = true

    internal val Rules.way get() = Mats.entries[this[mats]]

    override fun isPlayedOnTheHost(rules: Rules) = rules.way == Mats.ONE

    /** The mat everyone plays on, or [seat]'s own. */
    fun board(seat: Seat? = null) = PileId("board", seat)

    override fun howToPlay(rules: Rules) = lessons(rules.way)

    override fun start(players: Int, rules: Rules, seed: Long): TwisterState {
        val mats = (if (rules.way == Mats.EACH) seats(players) else listOf(null)).associateWith { List(Mat.DOTS) { null } }

        return spinning(rules.way, Contenders(players), mats, seed, spins = 1)
    }

    override fun choices(state: TwisterState, seat: Seat): List<Choice<TwisterState>> = with(state) {
        val pile = board(matOf(seat))
        val isAtOnce = way != Mats.ONE

        val downs = if (isSpinning || seat !in called) emptyList() else free(seat).map { dot -> Move.Touch(pile, dot).then(prompt = spins.takeIf { isAtOnce }) { landed(seat, dot) } }
        // The arrow can be read before it has come to rest, so the finger it calls may go by then
        val lifts = mats.getValue(matOf(seat)).withIndex().filter { (_, tip) -> tip?.seat == seat && !(seat in called && tip.finger == spin.call.finger) }.map { (dot, tip) ->
            Move.Touch(pile, dot, isDown = false).then(prompt = tip.takeIf { isAtOnce }) { without(setOf(seat), "let go!") }
        }

        downs + lifts
    }

    private fun TwisterState.landed(seat: Seat, dot: Int): TwisterState {
        val finger = Fingertip(seat, spin.call.finger)
        val held = mats.getValue(matOf(seat)).mapIndexed { at, tip -> if (at == dot) finger else tip.takeUnless { it == finger } }

        return copy(mats = mats + (matOf(seat) to held), called = called - seat).onceLanded()
    }

    private fun TwisterState.without(seats: Set<Seat>, how: String): TwisterState {
        val said = seats.singleOrNull()?.let { Notice(how, it) } ?: Notice("${seats.named} $how")
        val left = lifting { it.seat in seats }.copy(contenders = contenders.without(seats), called = called - seats, said = said)

        return if (left.contenders.outcome == null) left.onceLanded() else left
    }

    /** Where all have landed, or no dot of the color is left for the rest, as the referee spins again, the arrow is spun for the next call. */
    private fun TwisterState.onceLanded(): TwisterState {
        if (called.any { free(it).isNotEmpty() }) return this

        // Lifted to land, with nowhere left to, which is no letting go
        val lifted = called.map { Fingertip(it, spin.call.finger) }
        return spinning(way, contenders, lifting { it in lifted }.mats, seed, spins + 1, said)
    }

    // Everyone still in at once, for none to be told that it is their turn at every spin. Nobody is waited on for the arrow
    override fun waitingOn(state: TwisterState, able: Set<Seat>) = when {
        state.way == Mats.ONE -> able intersect state.called
        state.isSpinning -> emptySet()
        else -> able
    }

    override fun isStudied(state: TwisterState) = false

    override fun timer(state: TwisterState) = if (state.isSpinning) SPIN else CALL

    // While the arrow spins, time only goes by
    override fun isDeadline(state: TwisterState) = !state.isSpinning

    override fun showsTimer(state: TwisterState) = !state.isSpinning

    override fun timeUp(state: TwisterState) = if (state.isSpinning) state.copy(isSpinning = false, said = null) else state.without(state.called, "ran out of time")

    override fun view(state: TwisterState, seat: Seat): TableView = with(state) {
        TableView(
            // Those of anyone who is out too, empty, for the one under a player's fingers never to move
            mats.map { (whose, held) ->
                val landing = called.filter { whose == null || it == whose }.toSet()
                val mat = if (way == Mats.ONE) Mat(held, called.firstOrNull(), spin.call, spin.degrees) else Mat(held, turn = null, spin.call, spin.degrees, landing)

                PileView(board(whose), "", PileLayout.STACK, listOf(mat), kind = PieceKind.MAT, rolls = listOf(spins))
            },
            notice = said ?: called(),
            ask = if (way != Mats.ONE && !isSpinning && called.isNotEmpty() && seat in contenders.stillIn - called) "Waiting on ${called.named}" else "",
        )
    }

    private fun TwisterState.called(): Notice? =
        if (isSpinning) null else Notice("${if (way == Mats.ONE) called.named else "Everyone"}: ${spin.call.finger.name.lowercase()}, ${spin.call.dye.word}")

    override fun outcome(state: TwisterState) = state.contenders.outcome

    override val stats: Stats<TwisterState> = Stats(
        count("Spins survived") { seat -> (moveOf(seat) as? Move.Touch)?.isDown },
        most("Most fingers on the mat") { seat -> after.mats.values.sumOf { mat -> mat.count { it?.seat == seat } } },
    )
}
