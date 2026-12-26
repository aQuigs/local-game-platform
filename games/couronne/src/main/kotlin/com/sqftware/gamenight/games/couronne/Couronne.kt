package com.sqftware.gamenight.games.couronne

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Cueing
import com.sqftware.gamenight.table.Difficulty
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
import com.sqftware.gamenight.table.PocketBoard
import com.sqftware.gamenight.table.PoolCue
import com.sqftware.gamenight.table.PoolTable
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Teams
import com.sqftware.gamenight.table.Total
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.listed
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.teamsAcross
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.wonBy
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

/** The board as it is before the [turn]th shot from a new place, or while something is [under] way: a shot, or where the [cue] has not struck, a breath at a ring that hangs over a pocket. */
@Serializable
data class CouronneState(
    val rules: Rules,

    /** Those on each team, the one that shoots first first, by which its rings go. */
    val teams: List<List<Seat>>,
    val rings: List<Slider>,
    val cue: PoolCue,

    /** How many times the cue has changed hands. */
    val turn: Int = 0,
    val isBreak: Boolean = true,

    /** The rings that were sunk before what is under way, if anything is. */
    val under: Set<Int>? = null,
    val tick: Int = 0,
    val hits: List<PocketBoard.Hit> = emptyList(),
    val bends: Map<Int, List<PoolTable.Bend>> = emptyMap(),

    /** The rings that their team has blown at in this turn, which each may be once. */
    val blown: Set<Int> = emptySet(),

    /** The teams that have won, once it is over: both in a tie. */
    val winners: List<Int> = emptyList(),
    val said: Notice? = null,
) {
    /** Who shoots from which side, in turn: the teams by turns, all around the board, or across it where only two play. */
    @Transient
    val spots: List<Pair<Seat, Int>> = (if (teams.sumOf { it.size } == 2) listOf(0, 2) else listOf(0, 1, 2, 3)).mapIndexed { nth, side ->
        teams[nth % 2].let { it[nth / 2 % it.size] } to side
    }

    val seat: Seat get() = spots[turn % spots.size].first
    val side: Int get() = spots[turn % spots.size].second
    val team: Int get() = turn % 2

    fun left(team: Int): Int = rings.count { it.team == team && it.pocket == null }

    val sunk: Set<Int> get() = rings.filter { it.pocket != null }.map { it.number }.toSet()

    val isAiming: Boolean get() = under == null && winners.isEmpty()

    /** Whether the team that shot first is done, which leaves the other a last turn. */
    val isLast: Boolean get() = left(0) == 0
}

/** The Swedish game of rings shot with a cue, which Danes know as bob, by the rules that its makers print. The host slides the rings, as pool's rolls the balls, and whoever's turn it is holds the cue. */
object Couronne : Game<CouronneState> {
    val board = PileId("board")

    const val MANY = 15
    const val FEW = 9
    val ringsOption = RuleOption.Pick("couronne.rings", "Rings each", listOf(FEW, MANY), MANY)

    val costOption = RuleOption.Switch("couronne.cost", "Sinking both colors costs you a ring", default = false)
    val blowOption = RuleOption.Switch("couronne.blow", "Blow on a ring that hangs over a pocket", default = false)
    val straightOption = RuleOption.Switch("couronne.straight", "No shots flatter than 45°", default = false)
    val leftOption = RuleOption.Switch("couronne.left", "With two, shoot from the line on your left too", default = false)
    val lineOption = Cueing.line("couronne.line")
    val strayOption = Cueing.strays("couronne.stray")

    /** 45 degrees, in thousandths. */
    private const val STRAIGHT = PocketBoard.QUARTER / 2

    override val name = "Couronne"
    override val overview = "Swedish pool with rings: strike the cue ring from your side of a wooden board, and knock all the rings of your color into the corner pockets first. Danes know it as bob."
    override val players = 2..4
    override val serializer = CouronneState.serializer()
    override val category = GameCategory.COORDINATION
    override val traits = Traits(Length.MEDIUM, Difficulty.EASY)
    override val hasHands = false
    override val options = listOf(ringsOption, lineOption, strayOption, costOption, straightOption, leftOption, blowOption)
    override val wire = 279

    override val inPlay = MidGame(12)

    override fun howToPlay(rules: Rules) = howToPlayCouronne(rules)

    override fun start(players: Int, rules: Rules, seed: Long): CouronneState = dealt(rules, List(players) { it % 2 }, first = Seat(Random(seed).nextInt(players)))

    /** With each seat on one of the [teams], which shoot in the order that they sit from the [first] on. */
    private fun dealt(rules: Rules, teams: List<Int>, first: Seat): CouronneState {
        val (with, against) = teams.indices.map { Seat((first.index + it) % teams.size) }.partition { teams[it.index] == teams[first.index] }

        return CouronneState(rules, listOf(with, against), laid(rules[ringsOption]), PoolCue(first)).toAim().copy(said = Notice("breaks", first))
    }

    /** Partners shoot from sides that lie across from each other, and one who plays against two has both of the others. */
    override fun teams(players: Int, rules: Rules) = when (players) {
        2 -> null
        3 -> Teams(listOf("Team 1", "Team 2"), most = 2)
        else -> teamsAcross(2, each = 2)
    }

    /** As they were picked, with the same seat to break. */
    override fun teamed(state: CouronneState, teams: List<Int>): CouronneState = dealt(state.rules, teams, state.seat)

    /** With the cue in the hands of whoever shoots next, straight ahead from the middle of their line, or as near to that as there is room. */
    private fun CouronneState.toAim(): CouronneState {
        // Held already, as there is no room to look for on the board of a cue that has struck
        val held = copy(cue = PoolCue(seat, toward = side * PocketBoard.QUARTER))

        return held.copy(cue = held.cue.with(held.table.holding(PocketBoard.onLine(side, 0.0))))
    }

    override fun choices(state: CouronneState, seat: Seat): List<Choice<CouronneState>> = if (seat != state.seat || !state.isAiming) {
        emptyList()
    } else {
        listOfNotNull(
            state.hanging()?.let { ring -> Move.Say("Blow on it").then { _ -> state.blowing(ring) } },
            Move.Hold(board).then { state.held(it.held as? PoolCue) },
        )
    }

    /** The ring of whoever's turn it is that they may blow at, if they may: one that the pocket shows through, once in a turn. */
    private fun CouronneState.hanging(): Slider? = if (rules[blowOption]) rings.firstOrNull { it.team == team && it.number !in blown && it.isHanging } else null

    private fun CouronneState.blowing(ring: Slider) = copy(
        rings = rings.map { if (it == ring) it.puffed(Random(rings.sumOf { each -> each.at.x.toBits() + each.at.y.toBits() })) else it },
        blown = blown + ring.number,
        said = Notice("blows", seat),
    ).underWay()

    private fun CouronneState.underWay() = copy(under = sunk, tick = 0, hits = emptyList(), bends = emptyMap())

    /** With the cue as its holder says they hold it, where they can. Once it is struck, all it takes to set the rings sliding is there. */
    private fun CouronneState.held(told: PoolCue?): CouronneState {
        if (told == null || told.seat != seat || !table.isHeldRight(told)) return this
        if (!told.isStruck) return copy(cue = told)

        return copy(rings = rings + struck(told), cue = told, isBreak = false, said = null).underWay()
    }

    override fun onward(state: CouronneState): CouronneState? = state.under?.let { state.slidOn(before = it) }

    override fun pause(state: CouronneState) = TICK.seconds

    private fun CouronneState.slidOn(before: Set<Int>): CouronneState {
        if (rings.none(Slider::isMoving)) return judged(before)

        val slide = rings.slid()
        // Heard as the cue has come to the ring, which it does while the board is seen as it was struck
        val strike = if (tick == 0 && cue.isStruck) listOf(PocketBoard.Hit(PocketBoard.On.CUE, 0, PocketBoard.On.CUE.loudness(rings.last().speed.length))) else emptyList()

        return copy(rings = slide.rings, tick = tick + 1, hits = strike + slide.hits, bends = slide.bends)
    }

    /** Once all lie still, and have been seen to, with those sunk [before]. */
    private fun CouronneState.judged(before: Set<Int>): CouronneState {
        val fell = rings.filter { it.pocket != null && it.number !in before }
        val isScratched = fell.any { it.number == 0 }
        val (own, theirs) = listOf(team, 1 - team).map { whose -> fell.count { it.team == whose } }
        val lying = copy(rings = rings.filter { it.number != 0 }, under = null, hits = emptyList(), bends = emptyMap())
        val owed = listOf(isScratched, own > 0 && theirs > 0 && rules[costOption]).count { it }
        val now = (0 until owed).fold(lying) { state, _ -> state.givingBack() }
        val back = now.left(team) - lying.left(team)
        val said = Notice(told(isScratched, own, theirs, back), seat).takeIf { it.text.isNotEmpty() }

        return now.copy(said = said).next(goesOn = !cue.isStruck || own > 0 && theirs == 0 && !isScratched)
    }

    /** In words that fit one line of a phone, as how many each has left is seen anyway. */
    private fun CouronneState.told(isScratched: Boolean, own: Int, theirs: Int, back: Int): String {
        val sunk = when {
            isScratched -> "the cue ring"
            back > 0 -> "both colors"
            else -> listOfNotNull(
                if (own == 0) null else if (own == 1) "a ring" else "$own rings",
                if (theirs == 0) null else "${if (theirs == 1) "one" else "$theirs"} of theirs",
            ).listed()
        }

        return when {
            sunk.isEmpty() -> ""
            !cue.isStruck -> "blows it in"
            else -> "sinks $sunk${if (back == 0) "" else " and puts ${if (back == 1) "one" else "$back"} back"}"
        }
    }

    /** With one of the rings that whoever's turn it is has sunk back in the middle, if they have any. */
    private fun CouronneState.givingBack(): CouronneState {
        val ring = rings.lastOrNull { it.team == team && it.pocket != null } ?: return this

        return copy(rings = rings - ring + Slider(ring.number, ring.team, rings.nearestFree()))
    }

    /**
     * With the cue kept by whoever [goesOn], or else handed on. A team with no ring left has won, but where the one that shot first is done in its own turn, the other
     * has as many turns as it once it has had one more.
     */
    private fun CouronneState.next(goesOn: Boolean): CouronneState {
        val done = (0..1).filter { left(it) == 0 }

        return when {
            1 in done || 0 in done && team == 1 && !goesOn -> copy(winners = done)
            goesOn && left(team) > 0 -> toAim()
            else -> copy(turn = turn + 1, blown = emptySet()).toAim()
        }
    }

    internal val CouronneState.table
        get() = PocketBoard(
            rings.map { PocketBoard.Ring(it.number, it.team, PoolTable.fine(it.at.x), PoolTable.fine(it.at.y), -PoolTable.fine(it.down), bends[it.number].orEmpty()) },
            List(4) { side -> spots.firstOrNull { it.second == side }?.first },
            teams,
            tick,
            hits,
            // Not only while it may be, since it stays there as a ring is blown at
            from = if (cue.isStruck) emptyList() else listOfNotNull(side, ((side + 1) % 4).takeIf { rules[leftOption] && spots.size == 2 }),
            widest = if (rules[straightOption]) STRAIGHT else PocketBoard.WIDEST,
            hasLine = rules[lineOption],
            strays = rules[strayOption],
        )

    override fun view(state: CouronneState, seat: Seat): TableView {
        val left = (0..1).map(state::left)

        return TableView(
            listOf(PileView(board, "Couronne board, with ${left.first()} rings left to sink and ${left.last()}", PileLayout.STACK, listOf(state.cue, state.table), kind = PieceKind.POCKET_BOARD)),
            state.said,
            partners = state.teams.single { seat in it }.toSet() - seat,
            // Nobody shoots by mistake
            holdsTaps = false,
            ask = when {
                seat != state.seat || !state.isAiming -> ""
                state.isBreak -> "Break: slide the cue ring along your line, then shoot"
                state.isLast -> "Last turn: sink all of your rings to tie"
                else -> "Sink one of your rings"
            },
        )
    }

    override fun outcome(state: CouronneState): Outcome? = state.teams.wonBy(state.winners.flatMap(state.teams::get))

    override val stats: Stats<CouronneState> = Stats(
        sum("Rings sunk") { seat -> sank(seat, own = true) },
        most("Most rings in one shot") { seat -> sank(seat, own = true).takeIf { it > 0 } },
        sum("Sunk for the others") { seat -> sank(seat, own = false) },
        count("Cue ring sunk") { seat -> before.under != null && after.under == null && before.seat == seat && before.rings.any { it.number == 0 && it.pocket != null } },
        totals = listOf(Total("shot") { if (before.under == null && after.under != null && after.cue.isStruck) 1 else 0 }),
    )
}

/** How many rings a seat's shot sank as it came to rest. */
private fun Change<CouronneState>.sank(seat: Seat, own: Boolean): Int {
    val already = before.under?.takeIf { after.under == null && before.seat == seat } ?: return 0

    return before.rings.count { it.number != 0 && it.pocket != null && it.number !in already && (it.team == before.team) == own }
}
