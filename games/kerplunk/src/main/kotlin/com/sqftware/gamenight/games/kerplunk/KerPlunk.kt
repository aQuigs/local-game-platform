package com.sqftware.gamenight.games.kerplunk

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Quaternion
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.Stick
import com.sqftware.gamenight.table.Spun
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.Tube
import com.sqftware.gamenight.table.Vector3
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.later
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.placedByLowest
import com.sqftware.gamenight.table.quarter
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.theLessTheBetter
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.toldAsSpin
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.serialization.Serializable

internal const val MARBLES = 32

/** How far a stick is drawn each tick, and in all, in hundredths of a marble's radius. It is out in as long as it is heard. */
private const val DRAWN = 600
private const val OUT = 2400

/** How many ticks are waited at most for all to lie still. */
internal const val PATIENCE = 100

/** How many marbles in one turn have everyone shout. */
private const val PLUNK = 5

/** Where a marble is, in its radii to the right, away and up from where the holes of the tube start, how far it falls in a second, how it [spins] and how it is [turned]. It goes in at the top after its [wait], in ticks, and is out of play in a [tray]. */
@Serializable
data class Marble(val at: Vector3, val speed: Vector3 = Vector3.NONE, val wait: Int = 0, val tray: Seat? = null, val spins: Vector3 = Vector3.NONE, val turned: Quaternion = Quaternion.NONE) {
    internal val isLoose get() = wait == 0 && tray == null

    companion object {
        private val ready = Vector3(0.0, 0.0, 40.0)

        internal fun waiting(ticks: Int) = Marble(ready, wait = ticks, turned = Quaternion.strewn(ticks))

        internal fun poured(random: Random) = Marble(Vector3(random.nextDouble(-0.8, 0.8), random.nextDouble(-0.8, 0.8), 20.0), Vector3(0.0, 0.0, -35.0))
    }
}

@Serializable
data class KerPlunkState(
    val players: Int,
    val dye: Dye,
    val turn: Seat,
    val seed: Long,
    val sticks: List<Stick> = emptyList(),
    val marbles: List<Marble> = emptyList(),
    /** Whether the marbles are still being poured in. */
    val isFilling: Boolean = true,
    /** Whether a marble or a stick still moves, and how many ticks it has been since that began. */
    val isMoving: Boolean = true,
    val ticks: Int = 0,
    /** When in the last tick a marble hit something hard, in milliseconds. */
    val hits: List<Int> = emptyList(),
    /** How many had fallen before this turn to whoever has it. */
    val had: Int = 0,
    val said: Notice? = null,
) {
    val seats get() = seats(players)

    fun score(seat: Seat) = marbles.count { it.tray == seat }
}

/** KerPlunk: sticks are pulled from under a tube of marbles one by one, and whoever drops the fewest wins. */
object KerPlunk : Game<KerPlunkState> {
    private val dyes = listOf(Dye.YELLOW, Dye.BLUE, Dye.PURPLE)

    val tubeOption = RuleOption.Pick("kerplunk.tube", "Tube", choices = dyes.indices.toList(), default = 0, words = dyes.indices.associateWith { dyes[it].title })

    override val name = "KerPlunk"
    override val overview = "Marbles rest on a web of sticks in a clear tube. Pull the sticks out one by one, and try not to let the marbles drop."
    override val traits = Traits(Length.SHORT, Difficulty.EASY)
    override val serializer = KerPlunkState.serializer()
    override val players = 2..4
    override val options = listOf(tubeOption)
    override val category = GameCategory.MARBLES
    override val inPlay get() = recorded
    override val hasHands = false
    override val wire = 152

    internal val tube = PileId("tube")
    internal val aside = PileId("pulled")

    /** For a stick by its place among them, which are all after the tube itself. */
    internal fun pull(stick: Int) = Move.Play(tube, listOf(stick + 1), aside, word = "Pull")

    override fun howToPlay(rules: Rules) = listOf(
        Lesson("Drop the fewest marbles. They rest on the sticks in the ${dyes[rules[tubeOption]].word} tube, and each stick you pull may let some go."),
        Lesson(
            "On your turn, drag the tube to turn it and look for a safe stick. Tap one to pick it, then slide it out or tap Pull. Until you do, you can pick another. Every marble that falls on your turn lands in your tray.",
            title = "Your turn",
            shows = pulled(rules),
        ),
        Lesson("The game ends when all $MARBLES marbles have fallen, and whoever has the fewest wins."),
    )

    private fun pulled(rules: Rules) = Illustration(
        later {
            fun KerPlunkState.settled() = generateSequence(this) { onward(it) }.last()

            val before = start(players.first, rules, seed = 1).settled()
            val after = generateSequence(before) { it.pulling(0).settled() }.first { state -> state.seats.sumOf(state::score) > 2 }

            listOf(Scene(view(before, Seat(0)), "Pull sticks"), Scene(view(after, Seat(0)), "Marbles fall"))
        },
        "The sticks hold the marbles up in the tube. With some of the sticks pulled, marbles drop past the others into the trays around the foot of the tube.",
        inOrder = true,
    )

    override fun start(players: Int, rules: Rules, seed: Long): KerPlunkState {
        val random = Random(seed)

        return KerPlunkState(players, dyes[rules[tubeOption]], seats(players).random(random), random.nextLong()).filled(random)
    }

    private fun KerPlunkState.filled(random: Random) = copy(sticks = web(random), marbles = List(MARBLES) { Marble.waiting(it + 1) }, ticks = 0, hits = emptyList(), said = null)

    override fun choices(state: KerPlunkState, seat: Seat): List<Choice<KerPlunkState>> =
        if (seat != state.turn) emptyList() else state.sticks.indices.map { stick -> pull(stick).then { state.pulling(stick) } }

    private fun KerPlunkState.pulling(pulled: Int) =
        copy(sticks = sticks.mapIndexed { index, stick -> if (index == pulled) stick.copy(out = DRAWN) else stick }, isMoving = true, ticks = 0, had = score(turn), said = Notice("pulls a stick", turn, Sound.PULL, isPassing = true))

    override fun waitingOn(state: KerPlunkState, able: Set<Seat>) = if (able.isEmpty() && !state.isFilling && outcome(state) == null) setOf(state.turn) else able

    override fun onward(state: KerPlunkState) = if (state.isMoving) state.ticked() else null

    override fun pause(state: KerPlunkState) = Spun.TICK.milliseconds

    private fun KerPlunkState.ticked(): KerPlunkState {
        val random = Random(seed + ticks)
        // With other sticks, should a marble have found a way between these every time it went in, and another seed, or the pour after that would be this one again
        if (isFilling && ticks >= PATIENCE) return copy(seed = random.nextLong()).filled(random)

        val left = sticks.filter { it.out < OUT }.map { if (it.out > 0) it.copy(out = it.out + DRAWN) else it }
        val waited = marbles.map { if (it.wait == 1) Marble.poured(random).copy(turned = it.turned) else it.copy(wait = maxOf(it.wait - 1, 0)) }
        val fall = waited.fallen(left)
        val next = copy(sticks = left, marbles = fall.marbles, ticks = ticks + 1, hits = fall.hits, said = said ?: Notice("In go the marbles")).landed()
        val isStill = next.marbles == marbles && left.none { it.out > 0 }

        return if (isStill || ticks >= PATIENCE) next.rested() else next
    }

    /** With each marble that has come to the floor in the tray of whoever pulled, or if nobody has yet, on its way back to the top. */
    private fun KerPlunkState.landed(): KerPlunkState {
        var lying = if (isFilling) 0 else score(turn)
        val landed = marbles.map { marble ->
            when {
                !marble.isLoose || marble.at.z > Tube.FLOOR -> marble
                isFilling -> Marble.waiting(++lying)
                else -> Marble(spot(side(turn), lying++), tray = turn, turned = marble.turned)
            }
        }
        val dropped = lying - had

        return copy(marbles = landed, said = if (isFilling || dropped == 0) said else dropping(dropped).copy(sound = Sound.DROP, isPassing = true))
    }

    private fun KerPlunkState.dropping(marbles: Int) = when {
        marbles >= PLUNK -> Notice("KerPlunk! ${turn.named} drops $marbles marbles")
        marbles == 0 -> Notice("drops none", turn)
        marbles == 1 -> Notice("drops a marble", turn)
        else -> Notice("drops $marbles marbles", turn)
    }

    /** For the next turn. */
    private fun KerPlunkState.rested() = copy(
        turn = if (isFilling) turn else seats.inTurnAfter(turn).first(),
        isFilling = false,
        isMoving = false,
        said = if (isFilling) Notice("goes first", turn) else dropping(score(turn) - had),
    )

    override fun outcome(state: KerPlunkState) = if (state.marbles.any { it.tray == null }) null else placedByLowest(state.players, score = state::score)

    override fun meritOf(score: String) = theLessTheBetter(score)

    override val stats: Stats<KerPlunkState> = Stats(
        count("Safe pulls") { seat -> isPullOver && dropped(seat) == 0 },
        most("Most in one pull") { seat -> dropped(seat) },
        count("KerPlunks") { seat -> isPullOver && (dropped(seat) ?: 0) >= PLUNK },
    )

    /** The game ends as the last marble falls, before all is still. */
    private val Change<KerPlunkState>.isPullOver get() = !before.isFilling && starts { !it.isMoving || outcome(it) != null }

    /** How many marbles have fallen so far in this turn of [seat]'s, if it is. */
    private fun Change<KerPlunkState>.dropped(seat: Seat): Int? = if (!before.isFilling && before.turn == seat) after.score(seat) - after.had else null

    // What falls when a stick is pulled, only the host knows
    override fun showsAtOnce(move: Move, view: TableView) = false

    override fun view(state: KerPlunkState, seat: Seat): TableView {
        val marbles = state.marbles.map { Tube.Ball(hundredths(it.at.x), hundredths(it.at.y), hundredths(it.at.z), it.turned.told, it.spins.toldAsSpin) }
        val sides = List(4) { side -> state.seats.firstOrNull { state.side(it) == side } }

        return TableView(
            listOf(
                PileView(tube, "${state.marbles.count { it.tray == null }} marbles left", PileLayout.STACK, listOf(Tube(marbles, sides, state.dye, state.hits)) + state.sticks, kind = PieceKind.TUBE),
                PileView(aside, "Sticks pulled", PileLayout.ASIDE, List(STICKS - state.sticks.size) { null }, kind = PieceKind.TUBE),
            ),
            state.said,
            state.seats.map { Fact("Marbles", "${state.score(it)}", setOf(it)) },
            ask = if (state.isMoving) "" else "Pick a stick to pull",
        )
    }

    private fun hundredths(of: Double) = (of * 100).roundToInt()

    /** Where a seat's tray is, of the four. */
    private fun KerPlunkState.side(seat: Seat) = seat.quarter(players)
}
