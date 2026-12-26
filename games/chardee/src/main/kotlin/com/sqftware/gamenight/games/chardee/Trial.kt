package com.sqftware.gamenight.games.chardee

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.capitalized
import com.sqftware.gamenight.table.members
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.serialization.Serializable

/** Who takes a card on: the team that tries it is [by], [sent] is who each team sends, and [teams] has that of each seat. */
@Serializable
data class Cast(val teams: List<Int>, val by: Int, val sent: List<Seat>) {
    val triers: Set<Seat> get() = teams.members(by)

    /** Those who say how the others did. */
    val judges: Set<Seat> get() = teams.members(by.other)

    val rest: Set<Seat> get() = seats(teams.size).toSet() - sent.toSet()
}

/** What came of a card, told of a team by [how] it went. */
@Serializable
sealed interface Ending {
    val how: String
    val sound: Sound? get() = null

    @Serializable
    data class Won(val team: Int, override val how: String) : Ending

    /** The team that tried it did not make it. */
    @Serializable
    data class Failed(override val how: String, override val sound: Sound? = null) : Ending

    /** What this tells is a sentence of its own. */
    @Serializable
    data class Nobody(override val how: String, override val sound: Sound? = null) : Ending

    /** The card goes to the team that keeps its accent the longest. */
    @Serializable
    data class Speaking(val accents: List<String>, override val how: String = "Both teams keep that up from now on") : Ending

    @Serializable
    data class Renamed(val name: String, override val how: String = "are now called $name") : Ending
}

/** A card as it is played. It knows the players only as its [cast], and never what else is going on. */
@Serializable
sealed interface Trial {
    val card: Card
    val cast: Cast

    /** Whom it waits for, any of whom can go on with it. */
    val awaited: Set<Seat> get() = seats(cast.teams.size).filterTo(mutableSetOf()) { choices(it).isNotEmpty() }

    val ending: Ending? get() = null

    /** How many seconds are left for it, if that is how it is timed. */
    val left: Int? get() = null

    /** How soon it is [ticked] next, and whether something ends with that, which a move just before it is to beat. */
    val tick: Duration get() = 1.seconds
    val endsSomething: Boolean get() = left == 1

    /** Whether it matters who is first to do something. */
    val isContested: Boolean get() = false

    val notice: Notice? get() = if (card.task.isForAll) Notice("${cast.sent.named} are up") else null

    fun ask(seat: Seat): String

    fun choices(seat: Seat): List<Choice<Trial>>

    fun ticked(): Trial = this

    /** Whether another second has gone by with that. */
    val isSecond: Boolean get() = tick == 1.seconds

    /** What happens by itself, after a [pause]. */
    fun onward(): Trial? = null
    val pause: Duration get() = 100.milliseconds

    /** What [seat] sees of it. */
    fun piles(seat: Seat): List<PileView> = listOf(card.face().laid())
}

/** One that keeps hands busy on a screen, where nobody calls a time-out. It takes the place of the plank, on a [board] of its own if it has one, and [facts] are told of it. */
@Serializable
internal sealed interface HandsOn : Trial {
    val board: PrintedBoard? get() = null
    val facts: List<Fact> get() = emptyList()
}

/** This card as it starts for [cast], with whatever is random in it from [random]. */
internal fun Card.trial(cast: Cast, random: Random): Trial = when (task) {
    Task.TRIVIA -> Trivia(this, cast)
    Task.DARE -> Dare(this, cast)
    Task.CLUE -> Clue(this, cast)
    Task.CONTEST -> Contest(this, cast)
    Task.RENAME -> Rename(this, cast)
    Task.BOTTLE -> Bottle(this, cast, SHARDS.indices.shuffled(random))
    Task.GRAPES -> Gobble(this, cast, grapes(random.nextLong()))
    Task.DARTS -> Darts(this, cast, random.nextInt())
    Task.FINGERS -> Holding(this, cast, phase = random.nextInt(9))
    Task.GLOBE -> Globe(this, cast, landing = PLACES.keys.shuffled(random).take(2))
    Task.JAIL, Task.SKIP, Task.GAIN, Task.LOSE -> error("Nobody plays $this")
}

private val nobody = Move.Say("Nobody")
private val failed = Move.Say("Failed")

/** Has [seat], if it is one of [judges], touch the name of the team that won, which [ended] makes of it. */
private fun verdict(seat: Seat, judges: Set<Seat>, how: String, ended: (Ending) -> Trial): List<Choice<Trial>> =
    if (seat !in judges) emptyList()
    else listOf(nobody.then { ended(Ending.Nobody("Nobody gets the card")) }) + (0..1).map { team -> Move.PointAt(tape(team), 0).then { ended(Ending.Won(team, how)) } }

@Serializable
internal data class Trivia(override val card: Card, override val cast: Cast, val isShown: Boolean = false, override val ending: Ending? = null) : Trial {
    override fun ask(seat: Seat) = if (isShown) if (seat in cast.judges) "Touch the team that had it" else "" else if (seat in cast.triers) "Answer out loud" else "Hear their answer first"

    override fun choices(seat: Seat): List<Choice<Trial>> = when {
        isShown -> verdict(seat, cast.judges, "had it") { copy(ending = it) }
        seat in cast.judges -> listOf(show.then { copy(isShown = true) })
        else -> emptyList()
    }

    // It is on the back
    override fun piles(seat: Seat) = listOf((if (isShown) card.face(card.answer, "Answer") else card.face()).laid())

    companion object {
        val show = Move.Say("Show the answer")
    }
}

@Serializable
internal data class Dare(override val card: Card, override val cast: Cast, override val left: Int? = null, override val ending: Ending? = null) : Trial {
    private val start get() = Move.Say("Start the ${card.seconds} seconds")

    override val notice get() = if (left == 0) Notice("Time! Did they do it?", sound = Sound.TIME_UP) else null

    override fun ask(seat: Seat) = if (seat in cast.judges) "You are the judges" else if (left == null) "Get ready" else "Go!"

    override fun choices(seat: Seat): List<Choice<Trial>> = when {
        left == null -> if (seat in cast.triers) listOf(start.then { copy(left = card.seconds) }) else emptyList()
        seat in cast.judges -> listOf(failed.then { copy(ending = Ending.Failed("failed")) }, didIt.then { copy(ending = Ending.Won(cast.by, "did it")) })
        else -> emptyList()
    }

    override fun ticked() = if (left == null || left == 0) this else copy(left = left - 1)

    override fun piles(seat: Seat) = listOf((if (seat in cast.judges && card.answer.isNotEmpty()) card.face("${card.text} ${card.answer}.") else card.face()).laid())

    companion object {
        val didIt = Move.Say("They did it")
    }
}

/** One of each team looks at the clue on their own screen, for at most so many seconds more as are [looking], and has a teammate guess it. */
@Serializable
internal data class Clue(override val card: Card, override val cast: Cast, val ready: Set<Seat> = emptySet(), val looking: Int = 30, override val left: Int? = null, override val ending: Ending? = null) : Trial {
    override val awaited get() = cast.sent.toSet() - ready
    override val isContested get() = left != null
    override val endsSomething get() = left == 1 || left == null && looking == 1

    override fun ask(seat: Seat) = when {
        left != null -> if (seat in cast.sent) "No talking!" else "Guess out loud"
        seat in awaited -> "Peek at the clue, then say so"
        seat in cast.sent -> "Wait for the other team"
        else -> "Turn around"
    }

    override fun choices(seat: Seat): List<Choice<Trial>> = when {
        left != null -> if (seat in cast.sent) listOf(gotIt.then(prompt = card) { copy(ending = Ending.Won(cast.teams[seat.index], "got it. It was ${card.answer}")) }) else emptyList()
        seat in awaited -> listOf(seen.then { copy(ready = ready + seat).started() })
        else -> emptyList()
    }

    private fun started() = if (awaited.isEmpty() || looking == 0) copy(left = card.seconds, ready = cast.sent.toSet()) else this

    override fun ticked(): Trial = when (left) {
        null -> copy(looking = looking - 1).started()
        1 -> copy(left = 0, ending = Ending.Nobody("Time’s up. It was ${card.answer}", Sound.TIME_UP))
        else -> copy(left = left - 1)
    }

    override fun piles(seat: Seat) = super.piles(seat) + cast.sent.zip(CLUES) { artist, place ->
        val isOwn = artist == seat && left == null

        PileView(clue(artist), "Clue", PileLayout.STACK, listOf(null), place, kind = PieceKind.SLIP, secret = if (isOwn) listOf(card.face(card.answer, "The clue")) else emptyList())
    }

    companion object {
        val seen = Move.Say("I’ve seen it")
        val gotIt = Move.Say("They got it!")
    }
}

@Serializable
internal data class Contest(override val card: Card, override val cast: Cast, override val ending: Ending? = null) : Trial {
    override fun ask(seat: Seat) = if (seat in cast.sent) "You are up!" else "Touch the team that wins"

    override fun choices(seat: Seat) = verdict(seat, cast.rest, "outlast them") { copy(ending = it) }
}

/** Whoever is first to say so, the [typist], writes it. */
@Serializable
internal data class Rename(override val card: Card, override val cast: Cast, val typist: Seat? = null, override val ending: Ending? = null) : Trial {
    override fun ask(seat: Seat) = if (seat in cast.judges) "New name?" else "Brace yourselves"

    override fun choices(seat: Seat): List<Choice<Trial>> = when (seat) {
        !in cast.judges -> emptyList()
        typist -> listOf(refuse.then { copy(ending = Ending.Failed("refuse the name")) }, name.then { copy(ending = Ending.Renamed(it.text.split(' ').joinToString(" ", transform = ::capitalized))) })
        else -> listOf((if (typist == null) type else takeOver).then { copy(typist = seat) })
    }

    companion object {
        val type = Move.Say("Name them")

        /** For a teammate of whoever has begun to, as that one may have gone. */
        val takeOver = Move.Say("I’ll type")
        val refuse = Move.Say("They refuse")
        val name = Move.Write("Name them", least = 1, most = 22, spaced = true)
    }
}
