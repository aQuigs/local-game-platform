package com.sqftware.gamenight.games.jenga

import com.sqftware.gamenight.table.BlockTower
import com.sqftware.gamenight.table.BlockTower.Stage
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stacking
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.then
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds
import kotlinx.serialization.Serializable

/** The [tower] as whoever's turn it is last told it, which [first] was the first to touch. Once it has fallen, [isDone] when everyone has seen it lie. */
@Serializable
data class JengaState(val players: Int, val tower: BlockTower, val first: Int, val isDone: Boolean = false) {
    val seat: Seat get() = Seat((first + tower.turn) % players)

    val hasFallen: Boolean get() = tower.stage == Stage.FELL

    /** Who stacked a block last, if anyone has. */
    val stacker: Seat? get() = if (tower.turn == 0) null else Seat((first + tower.turn - 1) % players)
}

/**
 * Jenga, as in Hasbro's booklet: take a block out of the tower and lay it on top, in turn, until the tower falls. The last to have stacked one wins. Whoever's
 * turn it is has the tower in hand, so their own screen moves it and says here what became of it, which is only checked.
 */
object Jenga : Game<JengaState> {
    val pile = PileId("tower")

    override val name = "Jenga"
    override val overview = "Slide a block out of the tower and set it on top. It gets taller and shakier until someone brings it all down."
    override val traits = Traits(Length.SHORT, Difficulty.EASY)
    override val serializer = JengaState.serializer()
    override val wire = 228
    override val players = 1..8
    override val options = emptyList<RuleOption<*>>()
    override val category = GameCategory.COORDINATION
    override val inPlay get() = recorded
    override val glimpse = MidGame(6)
    override val hasHands = false
    override val hasChoices = false

    override fun howToPlay(rules: Rules) = howToPlay

    override fun start(players: Int, rules: Rules, seed: Long) = Random(seed).let { random -> JengaState(players, Stacking.built(random), first = random.nextInt(players)) }

    /** The end, once everyone has seen how it fell, which each screen shows by itself. */
    override fun onward(state: JengaState) = if (state.hasFallen && !state.isDone) state.copy(isDone = true) else null

    override fun pause(state: JengaState) = 3.seconds

    /** The tower is as its holder says it is now, where that can have come of how it was, and the next player's once it stood. */
    override fun choices(state: JengaState, seat: Seat): List<Choice<JengaState>> = if (seat != state.seat || state.hasFallen) emptyList() else listOf(
        Move.Hold(pile).then { made ->
            val told = (made.held as? BlockTower)?.let(state.tower::after) ?: state.tower
            state.copy(tower = if (told.stage == Stage.STOOD) told.next() else told)
        },
    )

    override fun view(state: JengaState, seat: Seat): TableView {
        val levels = state.tower.levels.size

        return TableView(
            listOf(PileView(pile, "A tower of $levels levels", PileLayout.STACK, listOf(state.tower), kind = PieceKind.BLOCK_TOWER)),
            // True of a single block as of all of them, since the host doesn't work out which
            notice = if (state.isDone) Notice("makes it fall", state.seat) else null,
            facts = listOf(Fact("Levels", "$levels"), Fact("Blocks stacked", "${state.tower.turn}")),
            holdsTaps = false,
            ask = when {
                seat != state.seat -> ""
                state.tower.stage == Stage.TAKE -> "Tap to feel for a loose block, then drag it out"
                state.tower.stage == Stage.LAY -> "Drag the block over the top, and let go"
                state.tower.stage == Stage.LEFT -> "Wait until the tower stands still"
                else -> ""
            },
        )
    }

    /** The last to have stacked a block wins and whoever made it fall is last, with the rest between them. With nothing stacked, all but one win. */
    override fun outcome(state: JengaState): Outcome? = if (!state.isDone) null else placedByHighest(state.players) { seat ->
        when (seat) {
            state.seat -> 0
            state.stacker -> 2
            else -> 1
        }
    }

    override val stats: Stats<JengaState> = Stats(
        most("Tallest tower, in levels") { after.tower.levels.size.takeIf { after.isDone } },
        count("Blocks stacked") { seat -> seat == before.seat && after.tower.turn > before.tower.turn },
        count("Made it fall") { seat -> seat == after.seat && starts { it.hasFallen } },
    )
}
