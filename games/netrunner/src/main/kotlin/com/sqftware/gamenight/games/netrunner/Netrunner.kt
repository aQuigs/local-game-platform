package com.sqftware.gamenight.games.netrunner

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.Resigning
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Teams
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.capitalized
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.wonBy
import kotlin.time.Duration.Companion.milliseconds

/** Android: Netrunner, by its Core Set of 2012: the Corp advances its agendas in servers behind ice, which the Runner breaks into to steal them. */
object Netrunner : Game<Table> {
    override val name = "Netrunner"
    override val overview = "A duel in a cyberpunk future. A corporation hides its plans behind walls of ice, and a hacker breaks in to steal them."
    override val traits = Traits(Length.LONG, Difficulty.HARD)
    override val serializer = Table.serializer()
    override val players = 2..2
    override val category = GameCategory.CARDS
    override val isNiche = true
    override val wire = 239
    override val hasHands = true
    override val deals = true
    override val takesTurns = false
    override val options = emptyList<RuleOption<*>>()
    override val inPlay = MidGame(72, deal = 1037)

    override val stats = Stats<Table>(
        count("Runs") { seat -> after.side(seat) == Side.RUNNER && starts { it.run != null } },
        count("Successful runs") { seat -> after.side(seat) == Side.RUNNER && starts { it.run?.isSuccessful == true } },
        count("Agendas") { seat -> added { it.scored(it.side(seat)).size } > 0 },
        rounds = Rounds("turn", label = "Points after each turn", points = { table -> table.sides.indices.associate { setOf(Seat(it)) to table.points(table.sides[it]) } }) { endsTurn },
    )

    private val Change<Table>.endsTurn: Boolean get() = after.turn.number > before.turn.number || starts { it.end != null }

    override val resigning = Resigning<Table> { state, by -> state.copy(asked = null, end = End(state.side(by), "The other side resigned")) }

    override fun teams(players: Int, rules: Rules) = Teams(Side.entries.map { capitalized(it.name) }, most = 1)
    override fun teamed(state: Table, teams: List<Int>) = state.copy(sides = teams.map { Side.entries[it] })

    override fun howToPlay(rules: Rules) = lessons

    override fun start(players: Int, rules: Rules, seed: Long): Table = opened(seed)

    override fun choices(state: Table, seat: Seat): List<Choice<Table>> {
        val side = state.side(seat)
        val question = state.asked?.question

        fun <T> List<T>.offered(moves: Table.(Side, T) -> List<Move>, effect: Table.(T) -> Table) = flatMap { what -> state.moves(side, what).map { move -> move.then { state.effect(what) } } }

        return when {
            side !in state.waitsFor -> emptyList()
            state.opening != null -> identities(side).indices.map(Pick::Laid).offered(Table::movesFor) { picked(identities(side)[it.at]) }
            question != null -> question.options.offered(Table::movesFor) { afterAnswer(it) }
            else -> state.actions().offered(Table::movesFor) { after(it) }
        }
    }

    override fun isContested(state: Table) = false

    /** What a word plays goes where its gesture puts it, but beside the ice it is hosted on. Where at a server a card comes to lie, or what breaking does, only the rules tell. */
    override fun showsAtOnce(move: Move, view: TableView) = move !is Move.Play || move.word != null && view.pile(move.to)?.kind != PieceKind.WIDE_CARD

    override fun onward(state: Table) = if (state.waitsFor.isEmpty() && state.end == null) state.afterAnswer(Pick.Seen) else null

    /** A line of ice, or a card that is shown, is there to be read. */
    override fun pause(state: Table) = if (state.won != null || state.run?.encounter?.firing != null || state.asked?.question?.cards?.isNotEmpty() == true) 1800.milliseconds else 900.milliseconds

    override fun view(state: Table, seat: Seat): TableView = state.seen(seat)

    override fun outcome(state: Table): Outcome? = state.end?.let { wonBy(listOf(state.seat(it.winner))) }
}
