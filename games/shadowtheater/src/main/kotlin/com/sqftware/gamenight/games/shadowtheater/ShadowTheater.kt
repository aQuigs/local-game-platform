package com.sqftware.gamenight.games.shadowtheater

import com.sqftware.gamenight.games.shadowtheater.ShadowTheaterState.Companion.DOOR
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.Stocked
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Tiebreaker
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.drawn
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.then
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Shadow Theater, a game of our own: a night of questions for the puppets of a Stage Manager who has written how each of them ends. Whoever misses one
 * is on stage for the act after it, which everyone plays, and has a string cut for failing it. One with none left is a ghost, and still in the race to the stage door.
 */
object ShadowTheater : Stocked<ShadowTheaterState> {
    val stringsOption = RuleOption.Pick("shadowtheater.strings", "Strings", choices = listOf(1, 2), default = 2)

    override val name = "Shadow Theater"
    override val overview = "You're a puppet, locked overnight in a haunted theater. Miss a question and face a deadly act, then race everyone, ghosts too, to the stage door."
    override val traits = Traits(Length.SHORT, Difficulty.EASY)
    override val players = 2..10
    override val options = listOf(stringsOption)
    override val category = GameCategory.SOCIAL
    override val isNiche = true
    // The second question, with strings cut and one yet to answer it, before three go on stage by their last string
    override val inPlay = MidGame(after = 11, deal = 7, seats = 4)
    override val wire = 275
    override val hasHands = true
    override val takesTurns = false
    // Each is shown its own answers and what it did in an act under names that every seat shares
    override val isWatched = false
    override val isReplayed = false

    /** How many acts there are before the finale, and how many turns that has at most. */
    internal const val ACTS = 6
    internal const val TURNS = 8

    private val TO_ANSWER = 15.seconds
    private val TO_DARE = 10.seconds

    internal val step = Move.Say("Step into the light")

    internal fun answer(at: Int) = PileId("answer$at")
    internal fun rope(at: Int) = PileId("rope$at")
    internal fun prop(at: Int) = PileId("prop$at")
    internal fun dare(dare: Dare) = PileId(dare.name)
    internal fun touch(pile: PileId) = Move.PointAt(pile, 0)

    /** One letter for each prop's place, which nobody is shown. */
    internal val lines = Move.Write("Say your lines", least = LearnYourLines.LINES, most = LearnYourLines.LINES, signs = "ABCDEF", letters = false, at = List(LearnYourLines.PROPS, ::prop))

    override fun howToPlay(rules: Rules): List<Lesson> = lessons(rules)

    override fun start(players: Int, rules: Rules, seed: Long, had: List<String>): ShadowTheaterState {
        val random = Random(seed)
        fun asked(dare: Dare?, many: Int) = Written.questions.filter { it.dare == dare }.drawn(many, random, had) { it.ask }.map { it.asked(random) }

        return ShadowTheaterState(
            questions = asked(null, ACTS),
            acts = Act.dealt(ACTS, random),
            finale = Dare.entries.associateWith { asked(it, TURNS) },
            strings = List(players) { rules[stringsOption] },
            remarks = remarks.mapValues { (_, said) -> said.shuffled(random) },
        )
    }

    override fun drew(dealt: ShadowTheaterState) = (dealt.questions + dealt.finale.values.flatten()).map { it.ask }

    override fun choices(state: ShadowTheaterState, seat: Seat): List<Choice<ShadowTheaterState>> = with(state) {
        when (phase) {
            Phase.ANSWERING, Phase.RUNNING -> if (seat in replies) emptyList() else List(4) { at -> touch(answer(at)).then { replied(seat, at) } }
            Phase.ACTING -> if (seat in passed) emptyList() else acting(act, seat)
            Phase.DARING -> if (seat in dares) emptyList() else Dare.entries.map { dare -> touch(dare(dare)).then { dared(seat, dare) } }
            else -> emptyList()
        }
    }

    private fun ShadowTheaterState.acting(act: Act, seat: Seat): List<Choice<ShadowTheaterState>> = when (act) {
        is LooseEnds -> List(LooseEnds.ROPES) { at -> touch(rope(at)).then { performed(seat, at == act.slipping, pick = at) } }
        is LearnYourLines -> listOf(lines.then { made -> performed(seat, made.text.map(lines.signs::indexOf) == act.order) })
        // Not known to be any good until it is known how long it took
        is OnCue -> listOf(step.then(prompt = asked) { performed(seat, false) })
        is QuickChange -> act.props.indices.map { at -> touch(prop(at)).then { performed(seat, at == act.changed, pick = at) } }
    }

    /** In the dark nobody is waited on, or whoever steps out last would be told that the others have. */
    override fun waitingOn(state: ShadowTheaterState, able: Set<Seat>) = if (state.phase == Phase.ACTING && state.act == OnCue) emptySet() else able

    override fun isContested(state: ShadowTheaterState) = false

    override fun clocked(state: ShadowTheaterState, seat: Seat, took: Duration) = state.stepped(seat, took)

    override fun onward(state: ShadowTheaterState): ShadowTheaterState? = with(state) {
        when (phase) {
            Phase.READING -> copy(phase = Phase.ANSWERING)
            Phase.LOCKED -> judged()
            Phase.JUDGED -> copy(phase = Phase.SHOWING)
            Phase.SHOWING -> if (shown == act.shown.lastIndex) copy(phase = Phase.ACTING) else copy(shown = shown + 1)
            Phase.FATE -> copy(phase = Phase.TRIAL)
            Phase.TRIAL -> cut()
            Phase.CUT -> fated()
            Phase.HELD -> ran()
            Phase.RAN -> nextTurn()
            Phase.ANSWERING, Phase.ACTING, Phase.DARING, Phase.RUNNING -> null
        }
    }

    /** From the start of an act that was cut short, or whoever was away for what it showed would have nothing to go by. */
    override fun resumed(state: ShadowTheaterState) = if (state.phase == Phase.SHOWING || state.phase == Phase.ACTING) state.unplayed().copy(phase = Phase.SHOWING) else state

    override fun pause(state: ShadowTheaterState): Duration = when (state.phase) {
        Phase.SHOWING -> state.act.shown[state.shown]
        Phase.LOCKED, Phase.HELD -> 1.seconds
        Phase.FATE -> 3.seconds
        Phase.TRIAL -> 2.seconds
        else -> 4.seconds
    }

    override fun timer(state: ShadowTheaterState): Duration? = when (state.phase) {
        Phase.ANSWERING, Phase.RUNNING -> TO_ANSWER
        Phase.ACTING -> state.act.time
        Phase.DARING -> TO_DARE
        else -> null
    }

    override fun showsTimer(state: ShadowTheaterState) = state.phase != Phase.ACTING || state.act != OnCue

    override fun timeUp(state: ShadowTheaterState): ShadowTheaterState = when (state.phase) {
        Phase.ACTING -> state.fate()
        Phase.DARING -> state.running()
        else -> state.locked()
    }

    // Whether anything was right, only the host knows
    override fun showsAtOnce(move: Move, view: TableView) = false

    override fun view(state: ShadowTheaterState, seat: Seat): TableView = state.view(seat)

    override fun outcome(state: ShadowTheaterState): Outcome? =
        if (state.isOver) placedByHighest(state.seats.size, Tiebreaker("right answers") { state.rights[it.index] }) { state.boards[it.index] } else null

    override val stats: Stats<ShadowTheaterState> = Stats(
        count("Right answers") { seat -> after.rights[seat.index] > before.rights[seat.index] },
        count("Acts passed") { seat -> starts { it.phase == Phase.FATE } && after.passed[seat] == true },
        count("Strings lost") { seat -> after.strings[seat.index] < before.strings[seat.index] },
        count("Cruel questions dared") { seat -> starts { it.phase == Phase.RUNNING } && after.dares[seat] == Dare.HARD },
    )

    internal val door get() = DOOR
}
