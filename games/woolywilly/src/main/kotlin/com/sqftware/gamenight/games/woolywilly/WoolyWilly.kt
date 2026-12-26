package com.sqftware.gamenight.games.woolywilly

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Filings
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Length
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
import com.sqftware.gamenight.table.Total
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.drawn
import com.sqftware.gamenight.table.imDone
import com.sqftware.gamenight.table.notDone
import com.sqftware.gamenight.table.ofDrawings
import com.sqftware.gamenight.table.then
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds
import kotlinx.serialization.Serializable

/** Of how many ways his hair lies the first is. */
private const val CARDS = 1_000_000

@Serializable
data class WillyState(
    val players: Int,
    /** How his hair lies at the bottom of the card, which is another way each time it is shaken. */
    val card: Int,
    /** Who is asked whether to shake it. */
    val shaking: Set<Seat> = emptySet(),
    /** Who is happy with him as he is, though until everyone is they may go on too. */
    val happy: Set<Seat> = emptySet(),
    val notice: Notice? = null,
    val isOver: Boolean = false,
)

/** Wooly Willy: everyone gives the same bald man hair at once, with a magnet each, until they are all done with him. Nobody wins. */
object WoolyWilly : Game<WillyState> {
    override val name = "Wooly Willy"
    override val overview = "The magnet toy with the bald man under plastic. Drag iron filings around to give him hair, a beard and eyebrows."
    override val traits = Traits(Length.SHORT, Difficulty.EASY)
    override val serializer = WillyState.serializer()
    override val wire = 244
    override val players = 1..8
    override val options = emptyList<RuleOption<*>>()
    override val category = GameCategory.BOARD
    override val inPlay get() = recorded
    override val hasHands = false
    override val takesTurns = false
    override val isReplayed = false

    override fun howToPlay(rules: Rules) = lessons

    private val face = PileId("board")

    val shake = Move.Say("Shake")
    val keepHim = Move.Say("Keep him")
    val shakeHim = Move.Say("Shake it off")

    override fun start(players: Int, rules: Rules, seed: Long) = WillyState(players, card = Random(seed).nextInt(CARDS))

    override fun choices(state: WillyState, seat: Seat): List<Choice<WillyState>> = with(state) {
        when {
            isOver -> emptyList()
            seat in shaking -> listOf(
                shakeHim.then { WillyState(players, card + 1, notice = Notice("shook all of his hair off", seat)) },
                keepHim.then { copy(shaking = shaking - seat) },
            )
            seat in happy -> listOf(notDone.then { copy(happy = happy - seat) })
            else -> listOf(shake.then { copy(shaking = shaking + seat) }, imDone.then { copy(happy = happy + seat) })
        }
    }

    override fun waitingOn(state: WillyState, able: Set<Seat>) = able - state.happy

    override fun onward(state: WillyState) = if (state.isEveryoneHappy) state.copy(isOver = true) else null

    // To look at him, and for the last magnets to be heard from
    override fun pause(state: WillyState) = 5.seconds

    // For the last to be happy to take it back too
    override fun canBeStopped(state: WillyState) = state.isEveryoneHappy

    override fun view(state: WillyState, seat: Seat): TableView = with(state) {
        TableView(
            listOf(cardOf(card)),
            if (isEveryoneHappy || isOver) Notice("Say hello to Wooly Willy!") else notice,
            ask = if (seat in shaking) "Shake it all off?" else "Drag hair onto him",
            draws = card.takeIf { !isOver },
        )
    }

    internal fun cardOf(number: Int) = PileView(face, "Wooly Willy", PileLayout.STACK, listOf(Filings(number)), kind = PieceKind.FILINGS)

    override fun outcome(state: WillyState) = if (state.isOver) drawn(state.players) else null

    override val stats: Stats<WillyState> = Stats(
        ofDrawings("Strokes") { _, drawn -> { seat -> drawn.values.sumOf { it.by(seat.index).lines.size } } },
        ofDrawings("Laps around his head") { _, drawn -> { seat -> (drawn.values.sumOf { it.by(seat.index).far } / AROUND).toInt() } },
        ofDrawings("Hairs on him in the end") { last, drawn -> drawn[last.card]?.placed(last.card).let { placed -> { seat -> placed?.get(seat) ?: 0 } } },
        totals = listOf(Total("shake") { if (move == shakeHim) 1 else 0 }),
    )

    private val WillyState.isEveryoneHappy get() = happy.size == players && !isOver
}
