package com.sqftware.gamenight.games.weredoomed

import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.with
import kotlin.random.Random

enum class Action(val does: String) {
    PRODUCE("Produce"),
    INDOCTRINATE("Indoctrinate"),
    PROPAGANDIZE("Propagandize"),
    INVADE("Invade"),
    NUKE("Nuke"),
    ;

    /** Whether it is done to another player. */
    val hasTarget: Boolean get() = this >= PROPAGANDIZE
}

/** In the order that they join as players do: the first four with four players, and each once more past five. */
enum class Civilization(val word: String, val plural: String, val bonus: Action) {
    AUTOCRACY("Autocracy", "Autocracies", Action.NUKE),
    DEMOCRACY("Democracy", "Democracies", Action.INVADE),
    CORPORATOCRACY("Corporatocracy", "Corporatocracies", Action.PROPAGANDIZE),
    THEOCRACY("Theocracy", "Theocracies", Action.INDOCTRINATE),
    TECHNOCRACY("Technocracy", "Technocracies", Action.PRODUCE),
}

enum class Token(val word: String, val many: Int) {
    RESOURCE("Resource", 130),
    INFLUENCE("Influence", 100),
}

/** So [many] of these in words. */
fun Token.counted(many: Int): String = "$many $word" + if (this == Token.RESOURCE && many != 1) "s" else ""

data class Purse(val resources: Int = 0, val influence: Int = 0) {
    val total: Int get() = resources + influence

    operator fun get(token: Token): Int = if (token == Token.RESOURCE) resources else influence

    fun with(token: Token, many: Int): Purse = if (token == Token.RESOURCE) copy(resources = many) else copy(influence = many)
}

enum class Fate {
    IN,
    OUT,

    /** Off on a rocket of their own, or risen to heaven: they have won, and play on no more. */
    AWAY,
}

/**
 * An event on the table, since so many [round]s, that [by] drew or played, and that lies [before] a player if it is about them. One that [isDown] nobody has looked at.
 * One with a button is [held] by whoever it lies before, or has to be in so many seconds of [grace].
 */
data class Laid(val event: Event, val by: Seat, val round: Int, val before: Seat? = null, val isDown: Boolean = false, val held: Boolean = false, val grace: Int = GRACE) {
    val hasButton: Boolean get() = event in BUTTONS

    companion object {
        const val GRACE = 10
        val BUTTONS = setOf(Event.MINEFIELD, Event.MUTUALLY_ASSURED_DESTRUCTION, Event.TERRORIST_DEMANDS)
    }
}

/** An action taken with so many seconds [left], [at] someone if it was, with how many tokens that [took]. No card may answer it that whom it asked have [denied]. */
data class Deed(val by: Seat, val action: Action, val at: Seat?, val took: Int, val left: Int, val denied: Set<Event> = emptySet())

/** So many seconds are [left] for whoever play waits [on] to decide. */
data class Countdown(val left: Int, val on: Set<Seat>)

/** Tokens that [seat] helped itself to on the sly, the last with so many seconds [left]. */
data class Slipped(val seat: Seat, val purse: Purse, val left: Int)

/** Where a round is. */
sealed interface Stage {
    /** Whoever turns the hourglass first starts. */
    data object Flip : Stage

    /** In [Event.ANARCHY], everyone trades civilizations, having had those [before], for so many [seconds] by now. Two who make each other an offer trade. */
    data class Trade(val before: List<Civilization>, val offers: Map<Seat, Seat> = emptyMap(), val seconds: Int = 0) : Stage

    /** It is the turn of [turn] in a round of actions that [first] began. */
    data class Act(val turn: Seat, val first: Seat) : Stage

    /** Anyone may contribute until nobody has for so many seconds more. */
    data class Contribute(val quiet: Int = 8) : Stage

    data object Draw : Stage

    /** An event is under way, and once nothing is asked any more the next round begins. */
    data object Resolve : Stage

    /** With the time up, those [seated] have taken so many of the [seats] there are. The [barred] can't have one. */
    data class Board(val seats: Int, val seated: List<Seat> = emptyList(), val barred: Set<Seat> = emptySet()) : Stage

    data class Over(val seated: List<Seat>) : Stage
}

data class DoomedState(
    val rules: Rules,
    val seed: Long,
    /** How many seconds are left. */
    val left: Int,
    val civilizations: List<Civilization>,
    /** The top card first. */
    val deck: List<Event>,
    /** Each seat's, and then those of the [REPTILIANS] and the [AI], who play along once their cards are out. */
    val purses: List<Purse> = List(civilizations.size + OTHERS) { Purse() },
    val fates: List<Fate> = List(civilizations.size) { Fate.IN } + List(OTHERS) { Fate.OUT },
    val project: Int = 0,
    /** Who has the 1st Player Coin. */
    val coin: Seat = Seat(0),
    val round: Int = 0,
    val stage: Stage = Stage.Flip,
    /** What has to be settled before the round goes on, the last of them first. */
    val asks: List<Ask> = emptyList(),
    /** The clandestine events that each seat holds. */
    val hands: List<List<Event>> = civilizations.map { emptyList() },
    val laid: List<Laid> = emptyList(),
    /** The last action of each, which a card may still answer for a while. */
    val deeds: Map<Seat, Deed> = emptyMap(),
    /** What each seat contributed in this round, or until it comes to that, in the last. */
    val given: List<Int> = civilizations.map { 0 },
    /** For how many rounds in a row each seat has contributed nothing. */
    val idle: List<Int> = civilizations.map { 0 },
    /** Whose next action is not to be, whose is another's to choose, and whose has to be a nuke. */
    val skipped: Set<Seat> = emptySet(),
    val ordered: Map<Seat, Seat> = emptyMap(),
    val vengeful: Set<Seat> = emptySet(),
    /** Whose hidden tokens everyone sees for now, until so many seconds are left. */
    val shown: Map<Pair<Seat, Token>, Int> = emptyMap(),
    val countdown: Countdown? = null,
    /** How many seconds were left when play last went on. */
    val moved: Int = left,
    val slipped: Slipped? = null,
    /** Who has caught someone at what an event forbids, and has yet to say whom. */
    val calling: Map<Seat, Event> = emptyMap(),
    /** How often chance has had a say, for each time to differ. */
    val chances: Int = 0,
    val notice: Notice? = null,
) {
    val everyone: List<Seat> = seats(civilizations.size)

    val reptilians: Seat get() = Seat(everyone.size)
    val ai: Seat get() = Seat(everyone.size + 1)

    val living: List<Seat> = everyone.filter { fates[it.index] == Fate.IN }

    /** With whoever else counts as a player. */
    val players: List<Seat> get() = living + listOf(reptilians, ai).filter(::isIn)

    fun isIn(seat: Seat): Boolean = fates[seat.index] == Fate.IN

    fun isReal(seat: Seat): Boolean = seat.index < everyone.size

    operator fun get(seat: Seat): Purse = purses[seat.index]

    fun isA(seat: Seat, civilization: Civilization): Boolean = isReal(seat) && civilizations[seat.index] == civilization

    fun all(civilization: Civilization): List<Seat> = living.filter { isA(it, civilization) }

    fun nameOf(seat: Seat): String = when (seat) {
        reptilians -> "the Reptilians"
        ai -> "the AI"
        else -> seat.named
    }

    /** Whether [event] lies face up for everyone, or one for the next round is in force in this. */
    fun isUp(event: Event): Boolean = laid.any { it.event == event && !it.isDown && (event.kind != Kind.NEXT_ROUND || it.round == round - 1) }

    fun lies(event: Event): Laid? = laid.firstOrNull { it.event == event && !it.isDown }

    fun isBefore(seat: Seat, event: Event): Boolean = laid.any { it.event == event && it.before == seat && !it.isDown }

    /** Who may vote. */
    val voters: List<Seat> get() = living.filter { !isBefore(it, Event.SACRED_CATACLYSM) && !(isUp(Event.GERRYMANDERING) && isA(it, Civilization.DEMOCRACY)) }

    fun votes(seat: Seat): Int = if (isUp(Event.REVOLUTION) && isA(seat, Civilization.DEMOCRACY)) 4 else 1

    /** Everyone clockwise, with the Reptilians to the left of whoever drew them, who are next after them, and the AI to the right. */
    val circle: List<Seat> get() = everyone.flatMap { seat ->
        listOfNotNull(ai.takeIf { lies(Event.ARTIFICIAL_INTELLIGENCE)?.by == seat }, seat, reptilians.takeIf { lies(Event.REPTILIAN_OVERLORDS)?.by == seat })
    }

    /** The next seats that still play, clockwise after [seat], up to that itself. */
    fun after(seat: Seat): List<Seat> = circle.let { it.drop(it.indexOf(seat) + 1) + it.take(it.indexOf(seat) + 1) }.filter(::isIn)

    /** The living, clockwise from [seat] on. */
    fun from(seat: Seat): List<Seat> = listOf(seat).filter { it in living } + living.minus(seat).inTurnAfter(seat)

    val random: Random get() = Random(seed * 31 + chances)

    fun chanced(): DoomedState = copy(chances = chances + 1)

    /** Whether the others can't see how much of [token] this [seat] has, until that decides who boards. */
    fun isHidden(seat: Seat, token: Token): Boolean = stage !is Stage.Board && stage !is Stage.Over &&
        (isUp(if (token == Token.RESOURCE) Event.ADMIT_NOTHING else Event.DENY_EVERYTHING) || isBefore(seat, Event.OFFSHORE_ACCOUNT)) && shown[seat to token].let { it == null || left < it }

    /** The actions that a card may still answer, as a nuke is for as long as it falls. */
    val fresh: List<Deed> get() = if (left == 0) emptyList() else deeds.values.filter { deed -> deed.left - left < ANSWERING || asks.any { it is Ask.Falling && it.by == deed.by && it.at == deed.at } }

    /** Whoever everyone can see that play waits on. */
    val awaited: Set<Seat> get() = when (val ask = asks.lastOrNull()) {
        null -> when (stage) {
            is Stage.Act -> setOf(chooser(stage.turn)).filterTo(mutableSetOf(), ::isReal)
            Stage.Draw -> setOf(coin)
            Stage.Flip, is Stage.Trade, is Stage.Contribute -> living.toSet()
            else -> emptySet()
        }
        else -> ask.awaited
    }

    /** Whoever of them has yet to decide something. */
    val deciding: Set<Seat> get() = asks.lastOrNull()?.deciding ?: if (stage is Stage.Act || stage is Stage.Draw) awaited else emptySet()

    /** Whoever can be counted down for that, once they have taken a while. */
    val stalling: Set<Seat> get() = if (left > 0 && moved - left < (if (isSlow) SLOW else PATIENCE)) emptySet() else deciding

    private val isSlow: Boolean get() = asks.lastOrNull().let { ask -> if (ask == null) stage is Stage.Act && isBefore(stage.turn, Event.RED_TAPE) else ask.case?.event?.isSlow == true }

    /** Who chooses what [seat] does on its turn. */
    fun chooser(seat: Seat): Seat = ordered[seat] ?: if (isReal(seat) && isUp(Event.SCRAMBLE)) living.reversed().let { it[(it.indexOf(seat) + 1) % it.size] } else seat

    /** How many seats on the rocket the Project makes. */
    val built: Int get() = if (project < FIRST_SEAT) 0 else minOf(1 + (project - FIRST_SEAT) / EACH_SEAT, MOST_SEATS)

    companion object {
        const val FIRST_SEAT = 40
        const val EACH_SEAT = 10
        const val MOST_SEATS = 10

        /** The Reptilians and the AI. */
        const val OTHERS = 2

        /** For how many seconds an action can be answered. */
        const val ANSWERING = 5

        /** For how many seconds nobody is counted down, and for what takes its time. */
        const val PATIENCE = 5
        const val SLOW = 75
    }
}

/** What becomes of tokens: nothing to spend or win is ever less than none, or more than its bag has. */

internal fun DoomedState.holding(seat: Seat, token: Token, many: Int): DoomedState =
    copy(purses = purses.with(seat, this[seat].with(token, if (token == Token.INFLUENCE && isBefore(seat, Event.COVER_UP)) 0 else maxOf(many, 0))))

internal fun DoomedState.bag(token: Token) = token.many - purses.sumOf { it[token] } - if (token == Token.RESOURCE) project else 0

internal fun DoomedState.gaining(seat: Seat, token: Token, many: Int): DoomedState = holding(seat, token, this[seat][token] + minOf(many, bag(token)))

internal fun DoomedState.losing(seat: Seat, token: Token, many: Int = Int.MAX_VALUE): DoomedState = holding(seat, token, this[seat][token] - minOf(many, this[seat][token]))

internal fun DoomedState.moving(from: Seat, to: Seat, token: Token, many: Int = Int.MAX_VALUE): DoomedState =
    minOf(many, this[from][token]).let { moved -> losing(from, token, moved).run { holding(to, token, this[to][token] + moved) } }

internal fun DoomedState.removing(many: Int): DoomedState = copy(project = maxOf(project - many, 0))

/** What [seat] takes from the Project, which gives no more than it has. */
internal fun DoomedState.fromProject(seat: Seat, many: Int): DoomedState = minOf(many, project).let { taken -> removing(taken).run { holding(seat, Token.RESOURCE, this[seat].resources + taken) } }

/** All that there is of [token], in equal parts, without what is left over. */
internal fun DoomedState.sharing(token: Token): DoomedState = (players.sumOf { this[it][token] } / players.size).let { each -> players.fold(this) { state, seat -> state.holding(seat, token, each) } }

internal fun DoomedState.saying(text: String, seat: Seat? = null, sound: Sound? = null): DoomedState = when {
    seat == null || isReal(seat) -> copy(notice = Notice(text, seat, sound))
    else -> copy(notice = Notice("${nameOf(seat).replaceFirstChar(Char::uppercase)} ${if (seat == reptilians) text.ofMany() else text}", sound = sound))
}

/** What one does, as it is said of several. */
private fun String.ofMany(): String {
    val does = substringBefore(' ')
    val each = if (does == "is") "are" else if (does.endsWith("ches")) does.dropLast(2) else does.removeSuffix("s")

    return each + removePrefix(does)
}
