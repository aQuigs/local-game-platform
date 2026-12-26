package com.sqftware.gamenight.games.chardee

import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scores
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.members
import com.sqftware.gamenight.table.with
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.serialization.Serializable

/** One of the two teams, and how far it has come. */
@Serializable
data class Side(
    val name: String,
    /** How many levels it is past. */
    val passed: Int = 0,
    /** The cards it has won on the one it is on, and how many in all. */
    val won: List<Card> = emptyList(),
    val total: Int = 0,
    /** How often it has bitten off each ingredient of a cake, while it is in jail. */
    val eaten: List<Int>? = null,
    /** How often one of it was sent to play a card, which says whose turn that is next. */
    val sent: Int = 0,
) {
    val level: Level get() = Level.entries[passed.coerceAtMost(Level.entries.lastIndex)]
}

/** The [card] that goes to the team that keeps its accent the longest, of the [accents] that the teams have. */
@Serializable
data class Spoken(val card: Card, val accents: List<String>)

/** What is going on. */
@Serializable
sealed interface Stage {
    /** The clock stands still until someone starts it, as at the start or once the team is past a level. */
    @Serializable
    data object Ritual : Stage
    @Serializable
    data class Break(val team: Int, val why: String) : Stage

    @Serializable
    data object Draw : Stage

    /** A card that only says what becomes of whoever drew it. */
    @Serializable
    data class Chance(val card: Card) : Stage

    @Serializable
    data class Playing(val trial: Trial) : Stage

    /** The team that drew [card] failed at it as that says, and the other may try. */
    @Serializable
    data class Steal(val card: Card, val how: String) : Stage

    /** How a card ended is told for a moment: first on the screen it was played on, if that was one of its own. */
    @Serializable
    data class Ended(val trial: Trial, val isAtPlank: Boolean = trial !is HandsOn) : Stage {
        val ending: Ending get() = checkNotNull(trial.ending)
    }

    /** So many seconds are [left] this turn, from the first bite. */
    @Serializable
    data class Jail(val left: Int? = null) : Stage

    /** A coin is flipped once it is called, and has turned over so many [times]. */
    @Serializable
    data class BlackCard(val isHeads: Boolean? = null, val times: Int = 0) : Stage

    /** The [winner] hits the others' piece until it is in pieces. */
    @Serializable
    data class Smash(val winner: Int, val how: String, val hits: Int = 0, val left: Int = 20) : Stage
}

/** What the Book of Rules has a penalty for, as it is said of whoever did it, and what that is. */
enum class Offense(val did: String, val costs: String) {
    QUESTION("asked a question", "Five seconds"),
    CURSE("cursed in Body", "Five seconds"),
    SPILL("spilled a drink", "Rule 463: five seconds"),
    ACCENT("dropped an accent", "Five seconds, and the other team gets the card"),
    CHEAT("got caught cheating", "The other team moves up a level"),
}

/** The clock stands still for its [caller], who says what somebody did, and then who. That one's whole team then drinks for so many seconds. */
@Serializable
data class TimeOut(val caller: Seat, val offense: Offense? = null, val culprit: Seat? = null, val drunk: Int = 0)

@Serializable
data class ChardeeState(
    val rules: Rules,
    val seed: Long,
    /** The team of each seat. */
    val teams: List<Int>,
    val dealt: Map<Level, List<Card>>,
    /** The team whose turn it is. */
    val turn: Int,
    /** How many seconds are left on the clock. */
    val left: Int,
    val sides: List<Side> = Chardee.NAMES.map(::Side),
    val decks: Map<Level, List<Card>> = dealt,
    val stage: Stage = Stage.Ritual,
    val timeOut: TimeOut? = null,
    val spoken: Spoken? = null,
    /** How many cards have been drawn, for each to have its own chance. */
    val drawn: Int = 0,
    val said: Notice? = null,
)

/** How long the losers drink, how long a turn in jail is, and how many bites there are to each of so many ingredients of a cake. */
internal const val DRINK = 5
private const val SENTENCE = 10
internal const val BITES = 9
internal const val INGREDIENTS = 6

/** How often a piece is hit until it cracks, and until it is in pieces, and how often a coin turns over. */
internal const val CRACKS = 3
internal const val SMASHES = 5
internal const val FLIPS = 8

internal val Int.other get() = 1 - this

internal fun ChardeeState.teamOf(seat: Seat) = teams[seat.index]

/** So many [of] something for each team. */
internal fun ChardeeState.scores(of: (Side) -> Int): Scores = sides.withIndex().associate { (team, side) -> teams.members(team) to of(side) }

internal val ChardeeState.isOver get() = (stage as? Stage.Smash)?.hits == SMASHES

/** The one that is played, or whose end is told. */
internal val ChardeeState.trial get() = (stage as? Stage.Playing)?.trial ?: (stage as? Stage.Ended)?.trial

/** Whether the clock runs, so that someone can stop it. */
internal val ChardeeState.isRunning get() = left > 0 && timeOut == null && when (stage) {
    is Stage.Draw, is Stage.Chance, is Stage.Steal -> true
    is Stage.Playing -> stage.trial !is HandsOn
    is Stage.Jail -> stage.left == null
    else -> false
}

private fun ChardeeState.withSide(team: Int, change: (Side) -> Side) = copy(sides = sides.with(team, change(sides[team])))

internal fun ChardeeState.toNextTurn() = copy(turn = turn.other).toTurn()

/** Has the team whose turn it is take that, if there is time for one. */
internal fun ChardeeState.toTurn() = if (left == 0) buzzed() else copy(stage = if (sides[turn].eaten == null) Stage.Draw else Stage.Jail(), said = null)

/** With the time up and no card in play, whoever is further along wins. */
private fun ChardeeState.buzzed(): ChardeeState {
    val (one, other) = sides.map { it.passed }

    return if (one == other) copy(stage = Stage.BlackCard(), said = Notice("The buzzer! It’s a tie", sound = Sound.BUZZER))
    else copy(stage = Stage.Smash(if (one > other) 0 else 1, "are further along"), said = null)
}

/** Draws the top card of the deck of the team's level, which is shuffled again without those that lie before a team once it runs out. */
internal fun ChardeeState.drawing(): ChardeeState {
    val level = sides[turn].level
    val deck = decks.getValue(level).ifEmpty { (dealt.getValue(level) - sides.flatMap { it.won }.toSet() - setOfNotNull(spoken?.card)).shuffled(Random(seed + drawn)) }
    val card = deck.last()
    val without = copy(decks = decks + (level to deck.dropLast(1)), drawn = drawn + 1, said = null)

    return if (card.isChance) without.copy(stage = Stage.Chance(card)) else without.trying(card, turn)
}

/** Has the team [by] try [card]. */
internal fun ChardeeState.trying(card: Card, by: Int): ChardeeState {
    val sent = sides.mapIndexed { team, side -> teams.members(team).let { it.elementAt(side.sent % it.size) } }
    // Anew for whoever steals it
    val trial = card.trial(Cast(teams, by, sent), Random(31 * (seed + drawn) + by))

    return copy(sides = sides.mapIndexed { team, side -> if (team == by || card.task.isForAll) side.copy(sent = side.sent + 1) else side }, stage = Stage.Playing(trial), said = null)
}

/** Goes on with a card as it now is. */
internal fun ChardeeState.playing(trial: Trial): ChardeeState {
    val ending = trial.ending

    return when {
        // What was said stands until there is something new to tell of the card
        ending == null -> copy(stage = Stage.Playing(trial), said = said.takeIf { trial.notice == this.trial?.notice })
        ending is Ending.Renamed && sides.any { it.name == ending.name } -> copy(said = Notice("That name is taken"))
        else -> copy(stage = Stage.Ended(trial), said = null)
    }
}

internal fun ChardeeState.taking(chance: Card): ChardeeState = when (chance.task) {
    Task.JAIL -> withSide(turn) { it.copy(eaten = List(INGREDIENTS) { 0 }) }.toNextTurn()
    Task.SKIP -> movingUp(turn, "got lucky")
    Task.GAIN -> gaining(turn, chance) { toNextTurn() }
    else -> withSide(turn) { it.copy(won = it.won.dropLast(1)) }.toNextTurn()
}

/** Gives [team] a [card], which goes on as [then] says unless that is the last it needs on its level, after which [next] has a turn. */
private fun ChardeeState.gaining(team: Int, card: Card, next: Int = turn.other, then: ChardeeState.() -> ChardeeState): ChardeeState {
    val with = withSide(team) { it.copy(won = it.won + card, total = it.total + 1) }

    return if (with.sides[team].run { won.size < level.cards }) with.then() else with.movingUp(team, "have all the cards they need", next = next)
}

/** Moves [team] up to where it is past so many levels, for everyone to take a break before [next] has a turn, or for it to win. */
private fun ChardeeState.movingUp(team: Int, why: String, to: Int = sides[team].passed + 1, next: Int = turn.other): ChardeeState {
    val moved = withSide(team) { it.copy(passed = to, won = emptyList()) }.copy(spoken = null, timeOut = null, said = null, turn = next)

    return moved.copy(stage = if (to == Level.entries.size) Stage.Smash(team, why) else Stage.Break(team, why))
}

/** What comes of a card once everyone has been told. */
private fun ChardeeState.settled(ended: Stage.Ended): ChardeeState {
    val card = ended.trial.card
    val by = ended.trial.cast.by

    return when (val ending = ended.ending) {
        is Ending.Won -> gaining(ending.team, card) { toNextTurn() }
        // Whoever has read the answer has nothing left to steal
        is Ending.Failed -> if (by == turn && card.answer.isEmpty()) copy(stage = Stage.Steal(card, ending.how), said = null) else toNextTurn()
        is Ending.Nobody -> toNextTurn()
        is Ending.Speaking -> copy(spoken = Spoken(card, ending.accents)).toNextTurn()
        is Ending.Renamed -> withSide(by) { it.copy(name = ending.name) }.gaining(by, card) { toNextTurn() }
    }
}

internal fun ChardeeState.biting(ingredient: Int): ChardeeState {
    val eaten = sides[turn].eaten.orEmpty().let { it.with(ingredient, it[ingredient] + 1) }
    val isOut = eaten.all { it >= BITES }

    return withSide(turn) { it.copy(eaten = eaten.takeUnless { isOut }) }.run {
        if (isOut) toTurn().copy(said = Notice("${sides[turn].name} ate a whole cake, one ingredient at a time. They still get their turn", sound = Sound.CHEER))
        else copy(stage = Stage.Jail((stage as Stage.Jail).left ?: SENTENCE))
    }
}

internal fun ChardeeState.hitting(smash: Stage.Smash) = copy(stage = smash.copy(hits = smash.hits + 1))

/** The penalty of whoever the caller of a time-out points at. */
internal fun ChardeeState.catching(called: TimeOut, culprit: Seat): ChardeeState =
    if (called.offense == Offense.CHEAT) caughtCheating(teamOf(culprit)) else copy(timeOut = called.copy(culprit = culprit))

internal fun ChardeeState.isOnLast(team: Int) = sides[team].passed == Level.entries.lastIndex

/** The others move up a level, or as far as the cheats if those are further along. From the last level nobody wins like that, so the cheats go back one instead. */
private fun ChardeeState.caughtCheating(cheats: Int): ChardeeState {
    val others = cheats.other
    val (cheated, honest) = sides[cheats].passed to sides[others].passed

    return if (!isOnLast(others)) movingUp(others, "caught them cheating", maxOf(honest + 1, cheated), next = others)
    else movingUp(cheats, "got caught cheating", maxOf(cheated - 1, 0), next = others)
}

/** Another second of a penalty goes by. */
internal fun ChardeeState.drinking(called: TimeOut): ChardeeState {
    val drunk = called.copy(drunk = called.drunk + 1)
    if (drunk.drunk < DRINK) return copy(timeOut = drunk)

    val done = copy(timeOut = null, said = null)
    val card = spoken?.card?.takeIf { called.offense == Offense.ACCENT } ?: return done
    val others = teamOf(checkNotNull(called.culprit)).other

    return done.copy(spoken = null).gaining(others, card, next = turn) { this }
}

/** Whether the other team counts out a penalty of [culprit]'s, as slowly as it likes. */
internal fun ChardeeState.isCountedOut(culprit: Seat) = sides[teamOf(culprit)].level == Level.BODY

/** How soon the next thing that takes time is over, if any is on. */
internal val ChardeeState.tick: Duration? get() = when {
    timeOut != null -> 1.seconds.takeUnless { timeOut.culprit == null || isCountedOut(timeOut.culprit) }
    stage is Stage.Playing -> stage.trial.tick
    stage is Stage.Draw || stage is Stage.Chance || stage is Stage.Steal || stage is Stage.Jail || stage is Stage.Smash -> 1.seconds
    else -> null
}

/** Whether something is over with that, which a move just before is to beat. */
internal val ChardeeState.endsSomething get() = timeOut == null && when (stage) {
    is Stage.Playing -> stage.trial.endsSomething
    is Stage.Draw -> left == 1
    is Stage.Jail -> left == 1 || stage.left == 1
    is Stage.Smash -> stage.left == 1
    else -> false
}

internal fun ChardeeState.ticked(): ChardeeState = if (timeOut != null) drinking(timeOut) else when (stage) {
    is Stage.Playing -> stage.trial.ticked().let { next -> (if (next.isSecond) aSecondLater() else this).playing(next) }
    is Stage.Smash -> copy(stage = if (stage.left > 1) stage.copy(left = stage.left - 1) else stage.copy(hits = SMASHES))
    is Stage.Jail -> if (left == 1) copy(left = 0).buzzed() else if (stage.left == 1) aSecondLater().toNextTurn() else aSecondLater().copy(stage = Stage.Jail(stage.left?.minus(1)))
    is Stage.Draw -> if (left == 1) copy(left = 0).buzzed() else aSecondLater()
    else -> aSecondLater()
}

private fun ChardeeState.aSecondLater() = when (left) {
    0 -> this
    1 -> copy(left = 0, said = Notice("Time’s up! Whoever wins this card keeps it, and then it’s settled", sound = Sound.BUZZER))
    else -> copy(left = left - 1)
}

/** What happens by itself, and after how long. */
internal fun ChardeeState.onward(): ChardeeState? = if (timeOut != null) null else when (stage) {
    is Stage.Playing -> stage.trial.onward()?.let(::playing)
    is Stage.Ended -> if (stage.isAtPlank) settled(stage) else copy(stage = stage.copy(isAtPlank = true))
    is Stage.BlackCard -> when {
        stage.isHeads == null -> null
        stage.times < FLIPS -> copy(stage = stage.copy(times = stage.times + 1), said = null)
        else -> copy(stage = Stage.Smash(if (stage.isHeads == isHeads) turn else turn.other, "win the toss"), said = null)
    }
    else -> null
}

internal val ChardeeState.pause: Duration get() = when (stage) {
    is Stage.Playing -> stage.trial.pause
    is Stage.Ended -> if (stage.isAtPlank) 2500.milliseconds else 1500.milliseconds
    is Stage.BlackCard -> if (stage.times < FLIPS) 160.milliseconds else 2.seconds
    else -> 1.seconds
}

/** How the coin lands. */
private val ChardeeState.isHeads get() = Random(7 * seed + drawn).nextBoolean()

/** The side of it that is seen now. */
internal fun ChardeeState.showsHeads(coin: Stage.BlackCard) = isHeads == ((FLIPS - coin.times) % 2 == 0)
