package com.sqftware.gamenight.games.explodingkittens

import com.sqftware.gamenight.table.Contenders
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.with
import kotlin.random.Random
import kotlinx.serialization.Serializable

/** How many cards See the Future shows, and how many turns an attack is worth. */
internal const val SEEN = 3
private const val ATTACK = 2

private const val DEALT = 7
private const val SPARE_DEFUSES = 2

/** What cards were played for, which happens once nobody stops it. */
@Serializable
sealed interface Deed {
    /** By that card itself. */
    @Serializable
    data class Alone(val card: Card) : Deed

    @Serializable
    data class Favor(val of: Seat) : Deed

    /** By two alike. */
    @Serializable
    data class Steal(val of: Seat) : Deed

    /** By three alike. */
    @Serializable
    data class Ask(val of: Seat, val card: Card) : Deed

    /** By five different ones. */
    @Serializable
    data object Retrieve : Deed
}

/** What the game waits for, which is for the seat in turn to do but where it says otherwise. */
@Serializable
sealed interface Stage {
    /** One that was drawn, until it is hidden again or gets its player. */
    val kitten: Copy? get() = null

    @Serializable
    data object Playing : Stage

    /** To name the card that three alike are to get. */
    @Serializable
    data class Naming(val of: Seat) : Stage

    /** For everyone but whoever played [last] to let a [deed] be or stop it. So many [nopes] lie on it, each stopping what is under it. */
    @Serializable
    data class Pending(val deed: Deed, val last: Seat, val nopes: Int = 0, val okayed: Set<Seat> = emptySet()) : Stage {
        val isStopped: Boolean get() = nopes % 2 == 1
    }

    @Serializable
    data object Peeking : Stage

    /** For the seat asked a Favor to choose what it gives. */
    @Serializable
    data class Giving(val of: Seat) : Stage

    @Serializable
    data class Stealing(val of: Seat) : Stage

    @Serializable
    data object Retrieving : Stage

    /** To defuse a kitten, or for everyone to have seen it where nothing can. */
    @Serializable
    data class Drawn(override val kitten: Copy) : Stage

    /** To put it back into the deck. */
    @Serializable
    data class Hiding(override val kitten: Copy) : Stage
}

/** [hands] are by seat, and the last card of the [deck] and of the [discards] is on top. What lies in the middle until it is over is [played], and [lost] has the kitten that got each seat. */
@Serializable
data class KittensState(
    val hands: List<List<Copy>>,
    val deck: List<Copy>,
    val contenders: Contenders,
    /** Feeds whatever is random next. */
    val seed: Long,
    /** How long there is to stop what is played, or null for as long as it takes. */
    val seconds: Int? = null,
    val hasFives: Boolean = true,
    val discards: List<Copy> = emptyList(),
    val played: List<Copy> = emptyList(),
    val lost: Map<Seat, Copy> = emptyMap(),
    val turn: Seat = Seat(0),
    /** How many turns the seat in turn still owes to an attack, this one too, or 0 where nobody attacked it. */
    val attacked: Int = 0,
    val stage: Stage = Stage.Playing,
    val notice: Notice? = null,
) {
    operator fun get(seat: Seat): List<Copy> = hands[seat.index]

    /** Whoever is asked to let what was played be, or stop it: everyone with cards, whatever they are, for that to tell nothing. Nobody is once every Nope has been seen. */
    val asked: Set<Seat> get() = when {
        stage !is Stage.Pending || (discards + played).count { it.card == Card.NOPE } == Card.NOPE.copies * Card.boxesFor(hands.size) -> emptySet()
        else -> withCards(besides = stage.last)
    }

    val waitsFor: Set<Seat> get() = when {
        contenders.outcome != null -> emptySet()
        stage is Stage.Pending -> asked - stage.okayed
        stage is Stage.Giving -> setOf(stage.of)
        else -> setOf(turn)
    }

    fun withCards(besides: Seat): Set<Seat> = contenders.stillIn.filterTo(mutableSetOf()) { it != besides && this[it].isNotEmpty() }
}

internal fun dealt(players: Int, seed: Long, seconds: Int?, hasFives: Boolean, isFaster: Boolean): KittensState {
    val random = Random(seed)
    val boxes = Card.boxesFor(players)
    val (kittens, others) = Card.deck(boxes).shuffled(random).partition { it.card == Card.EXPLODING_KITTEN }
    val (defuses, rest) = others.partition { it.card == Card.DEFUSE }
    val shuffled = (rest + defuses.drop(players).take(SPARE_DEFUSES * boxes)).shuffled(random)
    val left = shuffled.drop(DEALT * players).let { if (isFaster) it.drop(it.size / 3) else it }

    return KittensState(
        hands = shuffled.take(DEALT * players).chunked(DEALT).zip(defuses) { hand, defuse -> hand + defuse },
        deck = (left + kittens.take(players - 1)).shuffled(random),
        contenders = Contenders(players),
        seed = random.nextLong(),
        seconds = seconds,
        hasFives = hasFives,
    )
}

/** A game of these cards, for How to play and for tests. The last of the [deck] and of the [discards] is on top. */
internal fun dealt(hands: List<List<Card>>, deck: List<Card>, discards: List<Card> = emptyList(), attacked: Int = 0, seconds: Int? = null): KittensState {
    val used = mutableMapOf<Card, Int>()
    fun List<Card>.copies() = map { card -> Copy(card, used[card] ?: 0).also { used[card] = it.number + 1 } }

    return KittensState(hands.map { it.copies() }, deck.copies(), Contenders(hands.size), seed = 1, seconds, discards = discards.copies(), attacked = attacked)
}

private fun KittensState.with(seat: Seat, hand: List<Copy>) = copy(hands = hands.with(seat, hand))

private fun KittensState.lays(seat: Seat, positions: List<Int>) =
    with(seat, this[seat].filterIndexed { at, _ -> at !in positions }).copy(played = played + positions.map(this[seat]::get))

/** Whatever lies in the middle is over. */
private fun KittensState.swept() = copy(discards = discards + played, played = emptyList(), stage = Stage.Playing)

internal fun KittensState.plays(positions: List<Int>, deed: Deed): KittensState = lays(turn, positions).means(deed)

/** [deed] is to happen, now that the cards for it lie there. */
internal fun KittensState.means(deed: Deed): KittensState = copy(stage = Stage.Pending(deed, turn), notice = Notice(deed.told, turn))

private val Deed.told: String get() = when (this) {
    is Deed.Alone -> "plays ${card.title}"
    is Deed.Favor -> "asks a favor of ${of.named}"
    is Deed.Steal -> "steals from ${of.named}"
    is Deed.Ask -> "wants ${of.named}'s ${card.title}"
    Deed.Retrieve -> "wants a card from the discards"
}

/** Three alike are for [of], whose player has yet to hear which card is wanted. */
internal fun KittensState.playsThree(positions: List<Int>, of: Seat): KittensState = lays(turn, positions).copy(stage = Stage.Naming(of), notice = Notice("wants a card of ${of.named}'s", turn))

internal fun KittensState.nopes(seat: Seat, position: Int): KittensState {
    val pending = stage as Stage.Pending

    return lays(seat, listOf(position)).copy(
        stage = Stage.Pending(pending.deed, seat, pending.nopes + 1),
        notice = Notice(if (pending.isStopped) "says Yup!" else "says Nope!", seat, Sound.KNOCK),
    )
}

internal fun KittensState.okays(seat: Seat): KittensState {
    val pending = stage as Stage.Pending
    val okayed = copy(stage = pending.copy(okayed = pending.okayed + seat))

    return if (okayed.waitsFor.isEmpty()) okayed.settled() else okayed
}

/** What was played last is let be. */
internal fun KittensState.settled(): KittensState {
    val pending = stage as Stage.Pending

    return if (pending.isStopped) swept().copy(notice = Notice("is Noped", turn)) else swept().happens(pending.deed)
}

private fun KittensState.happens(deed: Deed): KittensState = when (deed) {
    is Deed.Alone -> when (deed.card) {
        Card.ATTACK -> passes(attacked + ATTACK)
        Card.SKIP -> endsTurn()
        Card.SHUFFLE -> Random(seed).let { copy(deck = deck.shuffled(it), seed = it.nextLong(), notice = Notice("shuffles the deck", turn)) }
        Card.SEE_THE_FUTURE -> copy(stage = Stage.Peeking, notice = Notice("sees the future", turn))
        else -> error("$deed does nothing")
    }

    is Deed.Favor -> from(deed.of, Stage.Giving(deed.of))
    is Deed.Steal -> from(deed.of, Stage.Stealing(deed.of))

    is Deed.Ask -> when (val position = this[deed.of].indexOfFirst { it.card == deed.card }) {
        -1 -> copy(notice = Notice("has no ${deed.card.title}", deed.of))
        else -> gives(deed.of, position, Notice("gives up the ${deed.card.title}", deed.of))
    }

    Deed.Retrieve -> copy(stage = Stage.Retrieving)
}

/** Whoever is to lose a card may have played the last of theirs on a Nope. */
private fun KittensState.from(seat: Seat, next: Stage) = if (this[seat].isEmpty()) copy(notice = Notice("has no cards left", seat)) else copy(stage = next)

internal fun KittensState.gives(seat: Seat, position: Int, notice: Notice = Notice("gives a card", seat)): KittensState {
    val card = this[seat][position]

    return with(seat, this[seat] - card).with(turn, this[turn] + card).copy(stage = Stage.Playing, notice = notice)
}

/** Nobody chooses which card it is. */
internal fun KittensState.stealsFrom(seat: Seat): KittensState {
    val random = Random(seed)

    return gives(seat, this[seat].indices.random(random), Notice("steals a card from ${seat.named}", turn)).copy(seed = random.nextLong())
}

/** The cards that five different ones may get, the last to be discarded of each. */
internal val KittensState.retrievable: List<Copy> get() = discards.asReversed().distinctBy { it.card }.sortedBy { it.card }

internal fun KittensState.retrieves(copy: Copy): KittensState =
    with(turn, this[turn] + copy).copy(discards = discards - copy, stage = Stage.Playing, notice = Notice("takes the ${copy.card.title}", turn))

internal fun KittensState.draws(): KittensState {
    val top = deck.last()
    val drawn = copy(deck = deck.dropLast(1))

    return if (top.card == Card.EXPLODING_KITTEN) {
        drawn.copy(stage = Stage.Drawn(top), notice = Notice("draws an Exploding Kitten!", turn, Sound.BUZZER))
    } else {
        drawn.with(turn, this[turn] + top).copy(notice = Notice("draws a card", turn)).endsTurn()
    }
}

internal fun KittensState.defuses(position: Int): KittensState =
    lays(turn, listOf(position)).copy(stage = Stage.Hiding((stage as Stage.Drawn).kitten), notice = Notice("defuses it!", turn, Sound.CHEER))

/** Puts the kitten back with so many cards [above] it. */
internal fun KittensState.hides(above: Int): KittensState {
    val kitten = (stage as Stage.Hiding).kitten
    val at = deck.size - above

    return swept().copy(deck = deck.take(at) + kitten + deck.drop(at), notice = Notice("hides it in the deck", turn)).endsTurn()
}

internal fun KittensState.explodes(): KittensState = copy(
    contenders = contenders.without(setOf(turn)),
    lost = lost + (turn to (stage as Stage.Drawn).kitten),
    stage = Stage.Playing,
    notice = Notice("explodes!", turn, Sound.BLAST),
).passes(0)

private fun KittensState.endsTurn() = if (attacked > 1) copy(attacked = attacked - 1) else passes(0)

private fun KittensState.passes(attacked: Int) = copy(turn = contenders.stillIn.inTurnAfter(turn).first(), attacked = attacked)
