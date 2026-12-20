package com.sqftware.gamenight.games.simon

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Chosen
import com.sqftware.gamenight.table.Contenders
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Lenses
import com.sqftware.gamenight.table.Lesson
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
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.quarter
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/** The lenses clockwise from the upper left, as the sides of a table go round. */
private val CLOCKWISE = listOf(0, 1, 3, 2)

/** How many signals win at each skill level, the last of them the longest sequence there is. */
private val SKILLS = listOf(8, 14, 20, 31)
internal val LONGEST = SKILLS.last()

// All in milliseconds, as a Rev F Simon has them
/** From START to the first signal, which is lit longer than any after it. */
private const val LEAD = 150
private const val FIRST = 680

/** How long each signal of a sequence of up to so many is lit, and dark before the next. */
private class Tempo(val upTo: Int, val on: Int, val off: Int)

private val TEMPOS = listOf(Tempo(5, 480, 90), Tempo(9, 390, 72), Tempo(13, 290, 55), Tempo(LONGEST, 195, 37))

/** From the last press of a sequence to Simon's next, or to its salute. */
private const val REPLAY = 1_050
private const val TO_SALUTE = 1_000

internal val TO_PRESS = 3_300.milliseconds
private const val RAZZ = 2_500

/** From a razz to the new game Simon starts by itself in Choose Your Color. */
private const val RESTART = 1_000

/** The salute: so many short flashes of one lens. */
private const val FLASHES = 8
private const val FLASH_ON = 90
private const val FLASH_OFF = 20

/** The games of Simon's switch. */
enum class Mode(val word: String) {
    SAYS("Simon Says"),
    ADDS("Player Adds"),
    COLORS("Choose Your Color"),
}

enum class Phase {
    /** For [SimonState.turn] to press START. */
    READY,
    STARTING,

    /** Simon plays the sequence. */
    PLAYING,
    REPEATING,

    /** All of it has been pressed back, and Simon plays on or salutes. */
    REPEATED,
    RAZZING,
    SALUTING,
    OVER,
}

/**
 * Simon's [sequence] so far, in a game of [mode] between [contenders], which repeating [toWin] signals wins. [turn] presses START, and repeats
 * but in Choose Your Color, where each seat presses only the lenses it [owns][owners], and one that is nobody's is out. Of a sequence played in
 * the [round], [repeated] have been pressed back, and the [presses] of that show, after the last player's, of so many [pressed] in all. [lit] is
 * the lens a razz lights or a salute flashes.
 */
data class SimonState(
    val mode: Mode,
    val contenders: Contenders,
    val toWin: Int,
    val seed: Long,
    val turn: Seat,
    val owners: List<Seat?>,
    val phase: Phase = Phase.READY,
    val sequence: List<Int> = emptyList(),
    val round: Int = 0,
    val repeated: Int = 0,
    val presses: List<Lenses.Press> = emptyList(),
    val pressed: Int = 0,
    val lit: Int? = null,
    val said: Notice? = null,
) {
    val players: Int get() = contenders.players

    /** Who presses [lens]: in Choose Your Color its owner, if it is still in play, and otherwise the seat whose turn it is. */
    fun ownerOf(lens: Int): Seat? = if (mode == Mode.COLORS) owners[lens] else turn

    /** Those Simon plays, and that can be pressed. */
    val inPlay: List<Int> get() = Lenses.DYES.indices.filter { ownerOf(it) != null }

    val repeaters: Set<Seat> get() = inPlay.mapNotNullTo(mutableSetOf(), ::ownerOf)

    fun lensesOf(seat: Seat): List<Int> = inPlay.filter { ownerOf(it) == seat }

    /** Whether one player is left with lenses in Choose Your Color, or alone with one. */
    val isWon: Boolean get() = repeaters.size == 1 && (players > 1 || inPlay.size == 1)

    /** Whether Simon starts a new sequence by itself once this razz is over, as in Choose Your Color until someone wins. */
    val restarts: Boolean get() = phase == Phase.RAZZING && mode == Mode.COLORS && !isWon

    /** The next signal to press back, or null where all of them have been and one is to be added. */
    val expected: Int? get() = sequence.getOrNull(repeated)
}

/** Simon: repeat a longer and longer sequence of lights and tones, alone, in turns, or each with lenses of their own. */
object Simon : Game<SimonState> {
    val game = RuleOption.Pick("simon.game", "Game", choices = Mode.entries.indices.toList(), default = 0, words = Mode.entries.associate { it.ordinal to it.word }, most = mapOf(Mode.COLORS.ordinal to 4))
    val skill = RuleOption.Pick("simon.skill", "Skill level", choices = SKILLS, default = LONGEST, words = SKILLS.associateWith { "${SKILLS.indexOf(it) + 1}" }, onlyWith = Chosen(game) { it == Mode.SAYS.ordinal })

    override val name = "Simon"
    override val players = 1..8
    override val options = listOf(game, skill)
    override val category = GameCategory.BOARD
    override val inPlay get() = recorded
    override val hasHands = false
    override val wire = 136

    // A press means the same whatever its seat pressed since, so a quick player never goes stale
    override val movesStandAlone = true

    internal val pile = PileId("lenses")
    internal val startButton = Move.Press(pile, button = Lenses.START)

    internal fun press(lens: Int) = Move.Press(pile, button = lens)

    private val Rules.mode get() = Mode.entries[this[game]]

    override fun howToPlay(rules: Rules): List<Lesson> {
        val toWin = rules[skill]
        val missed = "Press a wrong lens, or take more than ${TO_PRESS.inWholeSeconds} seconds over one, and Simon razzes you"

        return when (rules.mode) {
            Mode.SAYS -> paragraphs(
                "Simon Says: press START, and Simon plays a signal: a lens lights up with a tone of its own. Press it back. Then Simon plays it again and adds one, and you repeat both, and so on. It speeds up after the 5th, 9th and 13th signal.",
                "With more players, you take turns, each repeating one sequence.",
                "$missed. Whoever is razzed loses, and everyone else wins.",
                "At skill level ${skill.said(toWin)}, repeat $toWin signals and Simon salutes you: everyone wins.",
            )
            Mode.ADDS -> paragraphs(
                "Player Adds: press START, and Simon plays one signal: a lens lights up with a tone of its own. That's the only one it plays.",
                "Press it back, then add a signal of your own on any lens. The next player repeats both and adds one, and so on around the table, each from memory.",
                "$missed: you're out, and the next player presses START for a new sequence.",
                "The last player left wins. Repeat all $LONGEST signals, and Simon salutes everyone still in.",
            )
            Mode.COLORS -> paragraphs(
                "Choose Your Color, for up to 4 players: each has lenses of their own, the ones nearest them. One each for 3 or 4 players, though with 3 the fourth is left out, two each for 2, and all four alone.",
                "Press START, and Simon plays a signal. Its owner presses it back. Then Simon plays it again and adds one, and each signal is pressed back by its owner, in order.",
                "Press yours out of turn and Simon razzes you: that lens is out. If nobody presses the next within ${TO_PRESS.inWholeSeconds} seconds, its lens is out. Then Simon starts a new sequence by itself with the lenses left.",
                "Lose all your lenses and you're out. The last player with any left wins, and alone you play down to one. Reach $LONGEST signals, and Simon salutes everyone still in.",
                "With more than 4 players, you play Simon Says.",
            )
        }
    }

    override fun start(players: Int, rules: Rules, seed: Long): SimonState {
        val fitted = rules.fitted(options, players)
        val mode = fitted.mode
        val random = Random(seed)

        return SimonState(mode, Contenders(players), if (mode == Mode.SAYS) fitted[skill] else LONGEST, random.nextLong(), Seat(random.nextInt(players)), if (mode == Mode.COLORS) owners(players) else emptyList())
    }

    /** At one phone, the lenses at the corners of each player's side: one for three or four, with three leaving one out, two for two, and all four alone. */
    private fun owners(players: Int): List<Seat?> = Lenses.DYES.indices.map { lens ->
        val at = CLOCKWISE.indexOf(lens)

        seats(players).firstOrNull { seat ->
            val side = seat.quarter(players)

            players == 1 || at == (side + 3) % 4 || players == 2 && at == (side + 2) % 4
        }
    }

    override fun choices(state: SimonState, seat: Seat): List<Choice<SimonState>> = when (state.phase) {
        Phase.READY -> if (seat == state.turn) listOf(startButton.then { state.copy(phase = Phase.STARTING, said = null) }) else emptyList()
        Phase.REPEATING -> state.lensesOf(seat).map { lens -> press(lens).then(prompt = state.round) { state.pressing(seat, lens) } }
        else -> emptyList()
    }

    private fun SimonState.pressing(seat: Seat, lens: Int): SimonState {
        // The last player's presses still show, for a screen that missed them: in Player Adds, Simon never plays the signal they added
        val shown = copy(presses = (if (repeated == 0) presses.takeLast(sequence.size) else presses) + Lenses.Press(lens, seat), pressed = pressed + 1)
        val next = expected ?: return shown.copy(sequence = sequence + lens, round = round + 1, repeated = 0, turn = nextAfter(turn))

        return when {
            lens != next -> shown.razzed(lens)
            repeated + 1 < sequence.size || mode == Mode.ADDS && sequence.size < toWin -> shown.copy(repeated = repeated + 1)
            else -> shown.copy(phase = Phase.REPEATED, repeated = repeated + 1, turn = if (mode == Mode.SAYS && sequence.size < toWin) nextAfter(turn) else turn)
        }
    }

    /** With [lens] lit, if any: the one pressed out of turn, or the one that was next once the time is up. */
    private fun SimonState.razzed(lens: Int?): SimonState {
        val seat = lens?.let(::ownerOf) ?: turn
        val left = owners.mapIndexed { at, owner -> owner.takeIf { at != lens } }
        val said = if (mode == Mode.COLORS) "loses ${Lenses.DYES[checkNotNull(lens)].word}" else "is razzed"

        return copy(phase = Phase.RAZZING, owners = left, contenders = contenders.without(setOf(seat) - left.filterNotNull().toSet()), lit = lens, said = Notice(said, seat))
    }

    /** The next seat after [seat] that is still in. */
    private fun SimonState.nextAfter(seat: Seat): Seat = contenders.stillIn.inTurnAfter(seat).first()

    override fun onward(state: SimonState): SimonState? = with(state) {
        val left = contenders.stillIn

        when (phase) {
            Phase.STARTING -> playing(emptyList())
            Phase.PLAYING -> copy(phase = Phase.REPEATING)
            Phase.REPEATED -> if (sequence.size == toWin) saluting(presses.last().lens, Notice("Simon is beaten!")) else playing(sequence)
            Phase.RAZZING -> when {
                mode == Mode.SAYS || left.isEmpty() -> copy(phase = Phase.OVER)
                mode == Mode.ADDS && left.size == 1 -> copy(phase = Phase.OVER, said = Notice("wins", left.single()))
                mode == Mode.ADDS -> copy(phase = Phase.READY, turn = nextAfter(turn), sequence = emptyList())
                isWon -> saluting(inPlay.first(), Notice("wins with ${Lenses.DYES[inPlay.first()].word}", repeaters.single()))
                else -> playing(emptyList())
            }
            Phase.SALUTING -> copy(phase = Phase.OVER)
            Phase.READY, Phase.REPEATING, Phase.OVER -> null
        }
    }

    /** With Simon playing [sequence] and one more, from the lenses in play. */
    private fun SimonState.playing(sequence: List<Int>) =
        copy(phase = Phase.PLAYING, sequence = sequence + inPlay.random(Random(seed + round)), round = round + 1, repeated = 0, presses = emptyList(), lit = null, said = null)

    private fun SimonState.saluting(lens: Int, said: Notice) = copy(phase = Phase.SALUTING, lit = lens, said = said)

    override fun pause(state: SimonState): Duration = with(state) {
        when (phase) {
            Phase.STARTING -> LEAD
            Phase.PLAYING, Phase.SALUTING -> lenses().millis
            // At the longest, with no pause, but for as long as the last press shows
            Phase.REPEATED -> if (sequence.size < toWin) REPLAY else if (toWin == LONGEST) tempo.on else TO_SALUTE
            Phase.RAZZING -> RAZZ + if (restarts) RESTART else 0
            Phase.READY, Phase.REPEATING, Phase.OVER -> 0
        }.milliseconds
    }

    private val SimonState.tempo get() = TEMPOS.first { sequence.size <= it.upTo }

    // So that nobody is told it is their turn again each time Simon plays
    override fun waitingOn(state: SimonState, able: Set<Seat>) = if (state.phase in setOf(Phase.STARTING, Phase.PLAYING, Phase.REPEATED) || state.restarts) state.repeaters else able

    override fun isContested(state: SimonState) = state.mode == Mode.COLORS && state.phase == Phase.REPEATING && state.repeaters.size > 1

    override fun timer(state: SimonState) = TO_PRESS.takeIf { state.phase == Phase.REPEATING }

    // As holding a lens stops Simon's clock, so every press starts it again
    override fun timerFrom(state: SimonState) = state.pressed

    override fun showsTimer(state: SimonState) = false

    override fun timeUp(state: SimonState) = state.razzed(state.expected)

    override fun view(state: SimonState, seat: Seat) = TableView(
        listOf(PileView(pile, "", PileLayout.STACK, listOf(state.lenses()), kind = PieceKind.LENSES)),
        state.said,
        state.facts(),
        // Pressing the same lens again is often what is meant
        holdsTaps = state.phase != Phase.REPEATING,
        ask = state.ask(seat),
    )

    private fun SimonState.lenses(): Lenses = when (phase) {
        Phase.PLAYING -> Lenses(sequence, if (sequence.size == 1) FIRST else tempo.on, tempo.off)
        Phase.REPEATING, Phase.REPEATED -> Lenses(on = tempo.on, off = tempo.off, presses = presses, pressed = pressed)
        Phase.RAZZING -> Lenses(listOfNotNull(lit), RAZZ, isBuzzing = true)
        Phase.SALUTING -> Lenses(List(FLASHES) { checkNotNull(lit) }, FLASH_ON, FLASH_OFF)
        Phase.READY, Phase.STARTING, Phase.OVER -> Lenses()
    }

    private fun SimonState.facts(): List<Fact> = buildList {
        if (mode == Mode.SAYS) add(Fact("Skill level", skill.said(toWin)))
        if (sequence.isNotEmpty()) add(Fact("Signals", "${sequence.size}"))
        for (seat in seats(players)) {
            val lenses = if (mode == Mode.COLORS) lensesOf(seat) else emptyList()

            if (seat !in contenders.stillIn) add(Fact("Out", seats = setOf(seat))) else if (lenses.isNotEmpty()) add(Fact(lenses.joinToString(" and ") { Lenses.DYES[it].title }, seats = setOf(seat)))
        }
    }

    private fun SimonState.ask(seat: Seat): String = when {
        phase == Phase.READY && seat == turn -> "Press START"
        phase != Phase.REPEATING || lensesOf(seat).isEmpty() -> ""
        expected == null -> "Add a signal"
        mode == Mode.ADDS -> "Repeat the signals, then add one"
        else -> "Repeat the signals"
    }

    override fun outcome(state: SimonState): Outcome? =
        if (state.phase == Phase.OVER) state.contenders.placed { 0 } else null

    override val stats: Stats<SimonState> = Stats(
        most("Longest sequence") { seat -> before.sequence.size.takeIf { repeats() && before.repeated + 1 == before.sequence.size && seat in before.repeaters } },
        count("Signals repeated") { seat -> moveOf(seat) != null && repeats() },
    )

    /** Whether its move pressed back the next signal. */
    private fun Change<SimonState>.repeats() = before.phase == Phase.REPEATING && (move as? Move.Press)?.button == before.expected
}
