package com.sqftware.gamenight.games.chardee

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.MOST_SEATED
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Race
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.Stocked
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Teams
import com.sqftware.gamenight.table.Tiebreaker
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.callTimeOut
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.members
import com.sqftware.gamenight.table.outcome
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sum
import com.sqftware.gamenight.table.then
import kotlin.random.Random

/**
 * CharDee MacDennis, the Game of Games, as in It's Always Sunny in Philadelphia: two teams win cards for what they know, bear and do, on their way through
 * Mind, Body and Spirit. Much of it is done in the room, where the other team is the judge, and the rest with a finger on the screen.
 */
object Chardee : Stocked<ChardeeState> {
    internal val NAMES = listOf("The Golden Geese", "The Thundermen")

    internal val clockOption = RuleOption.Pick("chardee.clock", "Clock", choices = listOf(5, 15), default = 15, words = mapOf(5 to "5 minutes", 15 to "15 minutes"))
    internal val drinksOption = RuleOption.Switch("chardee.drinks", "Drinks", default = true)

    override val name = "CharDee MacDennis"
    override val players = 4..MOST_SEATED
    override val usualMost = 8
    override val serializer = ChardeeState.serializer()
    override val options = listOf(clockOption, drinksOption)
    override val category = GameCategory.BOARD
    override val isNiche = true
    override val inPlay get() = recorded
    override val glimpse = MidGame(28, deal = 53)
    override val overview = "The Game of Games from It's Always Sunny in Philadelphia. Two teams get through trivia, dares, pain and humiliation, and whoever wins smashes the others' piece."
    override val traits = Traits(Length.MEDIUM, Difficulty.EASY)

    /** The clues. */
    override val hasHands = true
    override val takesTurns = false
    override val movesStandAlone = true
    override val isReplayed = false
    override val wire = 271

    internal val startClock = Move.Say("Start the clock")
    internal val draw = Move.Say("Draw", at = listOf(deck))
    internal val ok = Move.Say("OK")
    internal val pass = Move.Say("Pass")
    internal val steal = Move.Say("Steal it")
    internal val count = Move.Say("Count")
    internal val heads = Move.Say("Heads")
    internal val tails = Move.Say("Tails")

    override fun howToPlay(rules: Rules) = lessons(rules)

    override fun start(players: Int, rules: Rules, seed: Long, had: List<String>) =
        ChardeeState(rules, seed, List(players) { it % NAMES.size }, decks(Random(seed), had), turn = seed.mod(NAMES.size), left = rules[clockOption] * 60)

    override fun drew(dealt: ChardeeState) = dealt.dealt.values.flatten().map { it.key }

    override fun teams(players: Int, rules: Rules) = Teams(NAMES, most = players - 2)

    override fun teamed(state: ChardeeState, teams: List<Int>) = state.copy(teams = teams)

    override fun choices(state: ChardeeState, seat: Seat): List<Choice<ChardeeState>> = with(state) {
        if (timeOut != null) return choices(timeOut, seat)

        val isUp = teamOf(seat) == turn
        val stops = if (isRunning) listOf(callTimeOut.then { copy(timeOut = TimeOut(seat), said = null) }) else emptyList()

        stops + when (stage) {
            is Stage.Ritual, is Stage.Break -> listOf(startClock.then { toTurn() })
            is Stage.Draw -> if (isUp) listOf(draw.then { drawing() }) else emptyList()
            is Stage.Chance -> if (isUp) listOf(ok.then { taking(stage.card) }) else emptyList()
            is Stage.Playing -> stage.trial.choices(seat).map { choice -> choice.move.then(choice.prompt) { playing(choice.effect(it)) } }
            is Stage.Steal -> if (isUp) emptyList() else listOf(pass.then { toNextTurn() }, steal.then { trying(stage.card, turn.other) })
            is Stage.Jail -> if (!isUp) emptyList() else sides[turn].eaten.orEmpty().withIndex().filter { it.value < BITES }.map { (index) -> Move.PointAt(ingredient(index), 0).then(prompt = index) { biting(index) } }
            is Stage.BlackCard -> if (isUp && stage.isHeads == null) listOf(heads, tails).map { call -> call.then { copy(stage = stage.copy(isHeads = call == heads)) } } else emptyList()
            is Stage.Smash -> if (teamOf(seat) == stage.winner) listOf(Move.PointAt(victim, 0).then(prompt = stage.winner) { hitting(stage) }) else emptyList()
            is Stage.Ended -> emptyList()
        }
    }

    private fun ChardeeState.choices(called: TimeOut, seat: Seat): List<Choice<ChardeeState>> = when {
        called.culprit != null -> if (isCountedOut(called.culprit) && teamOf(seat) != teamOf(called.culprit)) listOf(count.then { drinking(called) }) else emptyList()
        seat != called.caller -> listOf(startClock.then { copy(timeOut = null) })
        else -> listOf(startClock.then { copy(timeOut = null) }) +
            offenses.map { offense -> Move.PointAt(rule(offense), 0).then { copy(timeOut = called.copy(offense = offense)) } } +
            if (called.offense == null) emptyList() else (seats(teams.size) - seat).map { culprit -> Move.Point(culprit).then { catching(called, culprit) } }
    }

    override fun waitingOn(state: ChardeeState, able: Set<Seat>) = with(state) {
        when {
            timeOut != null -> if (timeOut.culprit == null) setOf(timeOut.caller) else able
            stage is Stage.Playing -> able.intersect(stage.trial.awaited)
            // Someone who can only call a time-out holds nothing up
            else -> able.filterTo(mutableSetOf()) { seat -> choices(state, seat).any { it.move != callTimeOut } }
        }
    }

    override fun isStudied(state: ChardeeState) = state.trial !is HandsOn

    override fun isContested(state: ChardeeState) = state.timeOut == null && (state.stage as? Stage.Playing)?.trial?.isContested == true

    override fun showsAtOnce(move: Move, view: TableView) = move !is Move.Play || Bottle.fits(move)

    override fun resumed(state: ChardeeState): ChardeeState {
        val darts = (state.stage as? Stage.Playing)?.trial as? Darts ?: return state

        return state.copy(stage = Stage.Playing(darts.resumed()))
    }

    override fun timer(state: ChardeeState) = if (state.onward() == null) state.tick else null

    /** The clock lies on the table. */
    override fun showsTimer(state: ChardeeState) = false

    override fun isDeadline(state: ChardeeState) = state.endsSomething

    override fun timeUp(state: ChardeeState) = state.ticked()

    override fun onward(state: ChardeeState) = state.onward()

    override fun pause(state: ChardeeState) = state.pause

    override fun view(state: ChardeeState, seat: Seat) = state.viewOf(seat)

    override fun outcome(state: ChardeeState): Outcome? {
        val smash = state.stage as? Stage.Smash ?: return null

        return if (state.isOver) state.scores { it.passed }.outcome(Tiebreaker("black card") { if (state.teamOf(it) == smash.winner) 1 else 0 }) else null
    }

    override val stats: Stats<ChardeeState> = Stats(
        sum("Cards won") { seat -> added { it.sides[it.teamOf(seat)].total } },
        count("Cards stolen") { seat -> ended?.run { trial.cast.by != before.turn && ending == Ending.Won(before.teamOf(seat), ending.how) } },
        sum("Grapes eaten") { seat -> (ended?.trial as? Gobble)?.takeIf { seat in it.cast.sent }?.eaten(before.teamOf(seat)) },
        sum("Darts dodged") { seat -> (ended?.trial as? Darts)?.takeIf { seat == it.victim }?.dodged },
        count("Penalties") { seat -> (move as? Move.Point)?.seat == seat },
        race = Race("Cards won", points = { state -> state.scores { it.total } }) { it.stage != Stage.Ritual },
    )

    /** The card that this put an end to, if any. */
    private val Change<ChardeeState>.ended get() = (after.stage as? Stage.Ended).takeIf { before.stage is Stage.Playing }

    /** What there is a penalty for now. */
    internal val ChardeeState.offenses get() = Offense.entries.filter { offense ->
        when (offense) {
            Offense.CURSE -> sides.any { it.level == Level.BODY }
            Offense.SPILL -> rules[drinksOption]
            Offense.ACCENT -> spoken != null
            Offense.QUESTION, Offense.CHEAT -> true
        }
    }
}
