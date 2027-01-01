package com.sqftware.gamenight.table

import kotlin.jvm.JvmInline
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable

/** A place at the table, counted from 0 in the order the players sit. */
@Serializable
@JvmInline
value class Seat(val index: Int)

/** Whoever sits there, in anything a game says: a table puts the player's name in its place. */
val Seat.named: String get() = "{$index}"

/** Two of them by name, or three, and how many others. */
val Collection<Seat>.named: String get() {
    val told = if (size > 3) take(2).map { it.named } + "${size - 2} others" else map { it.named }

    return if (told.size < 3) told.joinToString(" and ") else "${told[0]}, ${told[1]}, and ${told[2]}"
}

/** The one across from it, in a game for two. */
val Seat.other: Seat get() = Seat(1 - index)

fun seats(count: Int): List<Seat> = List(count, ::Seat)

/** Which of the four sides of a board it has, clockwise from the first seat's. Two [players] sit across from each other. */
fun Seat.quarter(players: Int): Int = if (players == 2) index * 2 else index

/** These seats in turn from the one after [seat], around to [seat] itself where it is one of them. */
fun Collection<Seat>.inTurnAfter(seat: Seat): List<Seat> = sortedBy { it.index }.partition { it.index > seat.index }.let { (after, before) -> after + before }

/** The seat [steps] on from this one of [players], the other way around where play no longer goes [clockwise]. */
fun Seat.after(players: Int, clockwise: Boolean = true, steps: Int = 1): Seat = Seat((index + if (clockwise) steps else -steps).mod(players))

/** Everyone of so many [players] in turn from this seat. */
fun Seat.around(players: Int): List<Seat> = List(players) { after(players, steps = it) }

/** One entry for each seat, with [theirs] for [seat]. */
fun <T> List<T>.with(seat: Seat, theirs: T): List<T> = with(seat.index, theirs)

/**
 * How a game ended: [places] runs from the winners down to last place, by index. The seats of a place are one side, or sides that [tied].
 * [tiebreaks] has the name of the [Tiebreaker] that put a place ahead of the next, where the two came to the same.
 *
 * Only the ways of placing seats in this module make one, such as [placedByHighest] and [wonBy], so none breaks a tie in silence.
 */
@Serializable
@ConsistentCopyVisibility
data class Outcome internal constructor(val places: List<Set<Seat>>, val tiebreaks: Map<Int, String> = emptyMap(), val tied: Set<Int> = emptySet()) {
    companion object {
        /** As another device worked it out, to be shown here. */
        @Relayed
        fun relayed(places: List<Set<Seat>>, tiebreaks: Map<Int, String>, tied: Set<Int>) = Outcome(places, tiebreaks, tied)
    }
}

/** Marks what takes a result that another device worked out, which a game never does. */
@RequiresOptIn("A game makes its result by a way of placing seats, such as wonBy", RequiresOptIn.Level.ERROR)
annotation class Relayed

/** What [each] seat comes away with from a game that is played for money: dollars, or chips that are each worth so many, where the match adds how many each had [boughtIn] for. */
@Serializable
data class Takings(val each: List<Int>, val worth: Int = 1, val boughtIn: List<Int>? = null) {
    /** What it leaves [seat] ahead, in dollars, or behind if less than nothing. */
    fun gained(seat: Seat): Int = (each[seat.index] - (boughtIn?.get(seat.index) ?: 0)) * worth
}

/**
 * A [move] that a seat may make, with its [effect]: the state once it is made, which is a new one, since a host may still be
 * showing the one before. It is given the move as made, which where [move] stands for many is the one chosen of those it covers.
 *
 * [prompt] is what the move answers, such as the card that a slap is at, where seats race to be the first to make it, and null
 * where they do not. The time a seat took is counted from when this last changed, so a change to anything else does not start it again.
 *
 * One made [together] has its effect once every seat offered one has made it, or [Match.PATIENCE] after the first did.
 *
 * One that [isPassing] only lets what was done before it go on, as an OK to it, or ends the turn that was done in, so that the
 * [last move to see again][Game.isReplayed] is still that one.
 */
class Choice<S> @PublishedApi internal constructor(val move: Move, val prompt: Any?, val together: Boolean = false, val isPassing: Boolean = false, val effect: (made: Move) -> S)

inline fun <reified M : Move, S> M.then(prompt: Any? = null, isPassing: Boolean = false, crossinline effect: (made: M) -> S): Choice<S> = Choice(this, prompt, isPassing = isPassing) { effect(it as M) }

/** As [then], whichever of its plays it is made as. */
fun <S> Move.Arrange.thenPlayed(effect: (made: Move.Play) -> S): Choice<S> = Choice(this, prompt = null) { effect(it as Move.Play) }

/** As [then], for what puts away a result that everyone is to have seen first. */
fun <S> Move.Say.together(effect: () -> S): Choice<S> = Choice(this, prompt = null, together = true) { effect() }

/**
 * A [move] that a seat may try, whether or not the rules allow it: where they don't, nothing comes of it but a [refusal] of what it made.
 * In a game of turns without hands everyone reads that, so it is worded for anyone. One that is offered [always] is there to say why even with
 * [showMoves], where what is legal is offered beside it, for a table to show that.
 */
class Try(val move: Move, val always: Boolean = false, val refusal: (made: Move) -> String = { CANNOT_GO })

private const val CANNOT_GO = "That can't go there"

/** A try of any of the [held] pieces of [from] on [to], at most so many at once, and no fewer than [least]. */
fun tryAny(from: PileId, held: Int, to: PileId, most: Int = 1, word: String? = null, always: Boolean = false, least: Int? = null, refusal: (positions: List<Int>) -> String = { CANNOT_GO }): Try =
    Try(Move.Play(from, (0 until held).toList(), to, most, word, least = least), always) { refusal((it as Move.Play).positions) }

/** How many a table seats at a game that any number may play, and before its game is picked. */
const val MOST_SEATED = 40

/** The oldest version that any device still speaks. */
const val FIRST_WIRE = 44

/** The longest a game's [name][Game.name] may be. Another phone cuts what it is told of one to this, and finds the game's picture and votes by it. */
const val LONGEST_GAME_NAME = 40

/** The rules of one game, as pure functions over a state [S]. */
/** Whether it is played by so many [players], or by any number where that is not said. */
fun Game<*>.isFor(players: Int?): Boolean = players == null || players in this.players && (teams(players, Rules.DEFAULT)?.leftOver(players) ?: 0) == 0

/** How many may play it, each of which it [isFor]. */
val Game<*>.sizes: List<Int> get() = players.filter(::isFor)

/** How many a table seats at it: as many as may play it at all where the host [seatsMore], and else no more than it is meant for. */
fun Game<*>.seated(seatsMore: Boolean): IntRange = if (seatsMore) players else players.first..usualMost

/** Whether a host may have more play than it is meant for. */
val Game<*>.canSeatMore: Boolean get() = usualMost < players.last

/** Its house rules that make a difference with [rules], by each one's [RuleOption.onlyWith]. Only these can be changed, and the guide tells only of these. */
fun Game<*>.offered(rules: Rules): List<RuleOption<*>> = options.filter { it.onlyWith(rules) }

interface Game<S> {
    val name: String

    /** What it was called before, if anything, which a game of it that was paused then still has it by. */
    val formerName: String? get() = null

    /** How many may play it at all: up to [MOST_SEATED], unless its rules, its pieces or its board are for fewer. */
    val players: IntRange

    /** The most it is meant for, as its box or the real thing has it, which a table seats unless its host has more play. */
    val usualMost: Int get() = players.last

    val options: List<RuleOption<*>>

    /** What kind of game it is, in a sentence or two, for someone who wonders whether to play it and may know it by another name. What it is all for is [howToPlay]'s to say. */
    val overview: String

    val category: GameCategory

    /** Whether most people would not know it by name, however hard it is, so that it is listed after the games of its [category] that they would. Only for a card or board game: every other category lists all of its games together. */
    val isNiche: Boolean get() = false

    val traits: Traits

    /** Whether a seat ever holds what the others may not see, which one screen could not show to everyone. */
    val hasHands: Boolean

    /** Whether the game starts by dealing each seat a hand of pieces of its own, which its host is said to deal rather than start. */
    val deals: Boolean get() = false

    /**
     * Whether seats act in turn, or all at once a round at a time. Where they act whenever they like, two of them at one
     * phone cannot be told apart, and no moment is one seat's alone to look at its hand.
     */
    val takesTurns: Boolean get() = true

    /** Whether one phone that everyone plays on is passed to each seat in turn, rather than lying between them. */
    val isPassedAround: Boolean get() = hasHands

    /** Whether whoever has that phone peeks at what is theirs, with the others looking on, rather than having it to themselves for their turn. */
    val isPeeked: Boolean get() = hasHands

    /**
     * Whether by these [rules] every seat plays on the screen of the phone that hosts, which lies between its players as the board itself, while
     * the other phones only show what happens there.
     */
    fun isPlayedOnTheHost(rules: Rules): Boolean = false

    /** Whether a seat ever has more than one move to choose from. Where none has, no tap is a mistake, and a table holds none back. */
    val hasChoices: Boolean get() = true

    /**
     * Whether what a move with a [Choice.prompt] does is the same whatever its seat has done since it saw it, as to take one card of
     * many that lie about. Then a seat may make several without waiting to see what came of the first.
     */
    val movesStandAlone: Boolean get() = false

    /**
     * For someone who has never played, a [Lesson] at a time, the first of which says what the game is all for. Pictures carry the rules, and words what a
     * picture cannot show. Every house rule shows in it.
     */
    fun howToPlay(rules: Rules): List<Lesson>

    /** What to look up in the middle of a game, where what pieces come to is more than anyone remembers. */
    fun worths(rules: Rules): List<Worth> = emptyList()

    /** What the pictures of its cards don't show, in up to [MOST_NOTES] sentences each, which its player turns it over to read. */
    fun notes(rules: Rules): Map<Print, List<String>> = emptyMap()

    /**
     * Deals a new game, by [rules] that have been [fitted][Rules.fitted] to its [players]. Everything random in it comes from [seed], so the same moves lead to the same state, and a game that was cut short
     * is played again to go on with it. A newer Kotlin may shuffle differently, so whoever does that checks where it led.
     */
    fun start(players: Int, rules: Rules, seed: Long): S

    /** How a state is written down, for a later version of the app to go on from it, whatever has become of the rules that led there. What one has to hold to for that, [Stand] says. */
    val serializer: KSerializer<S>

    /** The teams that so many [players] pick from before the deal, or null where each plays alone, or who is with whom is a secret. */
    fun teams(players: Int, rules: Rules): Teams? = null

    /** [state], just dealt, with each seat in turn on that one of its [teams]. Not needed with [teamsAcross], whose teams have nothing to tell them apart. */
    fun teamed(state: S, teams: List<Int>): S = state

    /**
     * Everything [seat] may do now. It is not asked once the game is over, nor while something is to happen by itself, unless it [canBeStopped].
     * Buttons lie in this order, so what is said most comes last, where a tap lands again and again, and what a slip would cost most comes first.
     */
    fun choices(state: S, seat: Seat): List<Choice<S>>

    /**
     * What [seat] may try while the table hides which moves are legal, in a game with [showMoves] among its [options]. These are
     * offered in place of the [choices] they cover, so nothing about them may tell which are legal, but for one that is offered
     * [always][Try.always]: any that a set is picked for is, with all that move a piece at the same time, or those would not be shown as legal.
     * Only asked of a seat that has a choice.
     */
    fun tries(state: S, seat: Seat): List<Try> = emptyList()

    /**
     * What [seat] may set aside to make on its next turn while it waits, where that is nearly always still what it would do then, as the
     * card it will play to a trick or the roll that starts its turn. The first move of each names only pieces that [seat] sees, or that lie face down where all of their pile are listed alike, so the list tells it nothing.
     * Asked of every seat that is not waited on, and so also while something happens by itself, when the seat whose turn it is lists none.
     */
    fun premoves(state: S, seat: Seat): List<Premove> = emptyList()

    /**
     * The seats that play stops without, of those [able] to move. The others may still move, as to slap a pile out of turn.
     * While something happens by itself nobody is able, unless it [canBeStopped], but it may be part of a seat's turn, as dice that are yet to lie still are.
     */
    fun waitingOn(state: S, able: Set<Seat>): Set<Seat> = able

    /**
     * What is done for [seat] while its player is gone and the host goes on without them, where play would come to a stop for want of it though others are able to
     * move. Nothing is to be said of a seat that the game [waits on][waitingOn] alone, which always gets its move ([Match.standIn]).
     */
    fun standIn(state: S, seat: Seat): Move? = null

    /**
     * Whether it matters who is first to make a move with a [Choice.prompt], as it does not while a slap would be wrong. While it
     * does, every move is held until the other devices have been heard from.
     */
    fun isContested(state: S): Boolean = true

    /**
     * Whether a guest's screen shows [move] at once, as its gesture alone leaves [view], before the host answers. Not where the host shows
     * something else first, as a marble that hops there one hop at a time or an attack that dice decide: the game contract fails
     * where it does. It is told only what the seat sees, for this to tell nothing more. An arrangement is shown at once as a whole or not at all.
     */
    fun showsAtOnce(move: Move, view: TableView): Boolean = true

    /** [state], which [seat] has just moved to, now that it is known how long it [took]. Only a move that answers a [Choice.prompt] is clocked. */
    fun clocked(state: S, seat: Seat, took: Duration): S = state

    /**
     * What happens by itself once everyone has had a moment to see [state], as a pile that has been burned is swept away. Null
     * when the game waits on a seat. Nobody can move until it has happened, unless it [canBeStopped].
     */
    fun onward(state: S): S? = null

    /** How long that moment is. */
    fun pause(state: S): Duration = 1.seconds

    /** Whether seats have their [choices] in that moment too, as to take back what led to it. Once any is made, it does not happen. */
    fun canBeStopped(state: S): Boolean = false

    /** How long seats have from when this last changed, or from their last [timeUp], until the next, or null while nothing is timed. */
    fun timer(state: S): Duration? = null

    /** What that time is counted from: it starts again whenever this changes, though it lasts as long, as where each of several moves has so long. */
    fun timerFrom(state: S): Any? = null

    /**
     * Whether the end of that time is a deadline, which a move made just before it is to beat even while still on its way, as the price
     * of an offer drops. Not where time only goes by, as balls roll on, which a move does much the same before as after.
     */
    fun isDeadline(state: S): Boolean = true

    /** Whether seats see how much of that they have left. */
    fun showsTimer(state: S): Boolean = true

    /** Whether [seat] sees it too, where [showsTimer] says seats do: one done before the others may not. */
    fun showsTimerTo(state: S, seat: Seat): Boolean = true

    /** How much of the time of a [timer] [seat] has lost, as by a mistake: for that seat alone it is up so much sooner, as [timeUpFor] has it. */
    fun timeLost(state: S, seat: Seat): Duration = Duration.ZERO

    /**
     * Whether seats would gain by studying the table while time stands still, as letters to find words in, so that it is [covered][Snapshot.isCovered] then.
     * True from when those can be seen, even before any time runs, as a screen that loses its line hears of no change. Not where only hands are quick, as with
     * a toy, nor where a race comes up only now and then. Null only where time never counts, which the game contract checks.
     */
    fun isStudied(state: S): Boolean? = null

    /**
     * [state] as it goes on after the game was cut short, when any time that was running starts over, or held for a line that was down. It is
     * another only where a player may have seen what is to come, as a screen without its line runs on by itself.
     */
    fun resumed(state: S): S = state

    /** [state] once the time of a [timer] is up. */
    fun timeUp(state: S): S = state

    /** [state] once the time of [seat] is up before the others', for all that it [lost][timeLost] of it. That seat can do nothing more until theirs is too. */
    fun timeUpFor(state: S, seat: Seat): S = state

    /**
     * The first version of the moves and views on a line, as the platform's `TABLE_WIRE` counts them, with everything in it that this
     * game shows and offers. A device that knows only those before is not let in where this is played, and any other is.
     */
    val wire: Int get() = FIRST_WIRE

    /**
     * What someone at the table without a seat is shown of [state], where each of several seats alike is shown [alike]. A game changes that where it leaves
     * out what everyone knows, as where each seat is shown its own part of it under names they all share, or is asked something in place of what the others
     * are told. Whoever watches may sit beside a player, so nothing in it may tell what some player doesn't know. The game contract finds what a move gives
     * away, but not a secret that is there from the deal.
     */
    fun watched(state: S, alike: TableView): TableView = alike

    /**
     * Whether a player may see the last move again, with all that came of it. Not where seats play on without waiting for one another, when it would
     * keep them from playing, nor where the game is to remember what was shown.
     */
    val isReplayed: Boolean get() = true

    /** Only ever built on the host, so what [seat] may not see never leaves it. */
    fun view(state: S, seat: Seat): TableView

    /** Null while the game is still being played. */
    fun outcome(state: S): Outcome?

    /** How good a [score] is, in the words that its [view] has for it at the end: the higher the better, whatever wins the game. Null where it does not tell a better game from a worse. */
    fun meritOf(score: String): Double? = amountIn(score)

    /**
     * What [state] leaves each seat with, or null for a game that is not played for money, or not for each seat's own. Asked once the game is over.
     */
    fun takings(state: S): Takings? = null

    /** How its players may resign, where who wins is often plain long before the end. Not where it is over soon after, or luck may still turn it around, or where a seat that gives up leaves the others to play on. */
    val resigning: Resigning<S>? get() = null

    /** What there is to know of a game of it once it is over, which every game says for itself, or that it has [Stats.none]. */
    val stats: Stats<S>

    /** What How to play opens with, which every game chooses for itself, or it does not compile. A [Recording] only as it is asked for, since the app makes every game as it opens, and never in Mao, whose rules are never told. */
    val inPlay: InPlay

    /** What plays over and over beside its [overview], a few moves of it from there on. A [Recording] only as it is asked for here too. Another than [inPlay] only where little that the game is known for comes right after that. */
    val glimpse: InPlay get() = inPlay
}
