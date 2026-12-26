package com.sqftware.gamenight.games.dominion

import com.sqftware.gamenight.table.Count
import com.sqftware.gamenight.table.Questions
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.after
import com.sqftware.gamenight.table.finishes
import kotlin.coroutines.RestrictsSuspension
import kotlin.random.Random
import kotlinx.serialization.Serializable

/** Where a card goes to. */
enum class Goes { DISCARD, DECK, HAND, TRASH, PLAY }

/** One thing that a seat may do for what it is asked. */
@Serializable
sealed interface Option {
    /** Up to so many cards of its hand, from those [at] these positions, go there. A button [says] so. */
    @Serializable
    data class FromHand(val at: List<Int>, val to: Goes, val says: String, val most: Int = 1) : Option

    /** One from the supply. */
    @Serializable
    data class Gain(val card: Card, val to: Goes) : Option

    /** One of the cards laid out for it alone. */
    @Serializable
    data class Laid(val at: Int, val says: String) : Option

    /** One that [isPassing] lets what another did go on. */
    @Serializable
    data class Word(val says: String, val isPassing: Boolean = false) : Option
}

/** What a seat is asked, with [laid] before it alone to pick from. */
@Serializable
data class Ask(val says: String, val options: List<Option>, val laid: List<Card> = emptyList())

/** What [by] chose, and [at] which positions where that is of its hand. */
@Serializable
data class Answer(val by: Seat, val option: Option, val at: List<Int> = emptyList())

/** What each of several seats is asked at once, whoever answers first. With none, there is only something to see, for longer where it [isToRead]. */
@Serializable
data class Question(val asks: Map<Seat, Ask>, val isToRead: Boolean = false)

/** What a player does in their turn, that everything else comes of. */
@Serializable
sealed interface Deed {
    @Serializable
    data class PlaysAction(val at: Int) : Deed
    @Serializable
    data object GoesToBuy : Deed
    @Serializable
    data class PlaysTreasures(val at: List<Int>) : Deed
    @Serializable
    data class Buys(val card: Card) : Deed
    @Serializable
    data object CleansUp : Deed
}

/** That [deed] has got as far as [question], having begun [from] a table and heard these [answers] since, of which one to what was only there to be seen is null. */
@Serializable
data class Asked(val question: Question, val deed: Deed, val from: Realm, val answers: List<Answer?>)

fun Realm.does(deed: Deed, answers: List<Answer?> = emptyList()): Realm {
    val doing = Doing(this, answers)
    val isDone = doing.finishes { happens(deed) }

    return if (isDone) doing.realm else doing.realm.copy(asked = Asked(checkNotNull(doing.question), deed, this, answers))
}

/** Once a seat has given its [answer], or everyone has seen what there was to see. */
fun Realm.after(answer: Answer?): Realm = checkNotNull(asked).run { from.does(deed, answers + answer) }

/** The [realm] while something happens to it, and all that a card can do. */
@RestrictsSuspension
class Doing(var realm: Realm, answers: List<Answer?>) {
    private val questions = Questions<Question, Answer?>(answers)
    val question: Question? get() = questions.open

    /** Whose turn it is. */
    val me: Seat get() = realm.turn.seat

    // Asking

    /** Lets what happened be seen before anything else does. */
    suspend fun beat(isToRead: Boolean = false) {
        questions.ask { Question(emptyMap(), isToRead) }
    }

    suspend fun ask(seat: Seat, says: String, options: List<Option>, laid: List<Card> = emptyList()): Answer =
        checkNotNull(questions.ask { Question(mapOf(seat to Ask(says, options, laid))) })

    suspend fun wants(seat: Seat, says: String, yes: String, no: String, laid: List<Card> = emptyList()): Boolean = Option.Word(yes).let { ask(seat, says, listOf(Option.Word(no), it), laid).option == it }

    /** Asks all [seats] at once for as long as there is something to [ask] any of them, and does what each answers as it comes. */
    suspend fun askEach(seats: List<Seat>, ask: (Seat) -> Ask?, does: (Answer) -> Unit) {
        while (true) {
            val asks = seats.mapNotNull { seat -> ask(seat)?.let { seat to it } }.toMap().ifEmpty { return }
            does(checkNotNull(questions.ask { Question(asks) }))
        }
    }

    // Moving cards

    fun change(seat: Seat, change: Player.() -> Player) {
        realm = realm.with(seat, change)
    }

    fun changeTurn(change: Turn.() -> Turn) {
        realm = realm.copy(turn = realm.turn.change())
    }

    fun tell(text: String, seat: Seat = me) {
        realm = realm.copy(told = Told(text, seat))
    }

    fun put(seat: Seat, cards: List<Card>, to: Goes) = when (to) {
        Goes.DISCARD -> change(seat) { copy(discard = discard + cards) }
        Goes.DECK -> change(seat) { copy(deck = deck + cards) }
        Goes.HAND -> change(seat) { copy(hand = (hand + cards).sortedWith(Card.IN_HAND)) }
        Goes.TRASH -> realm = realm.copy(trash = realm.trash + cards)
        Goes.PLAY -> change(seat) { copy(inPlay = inPlay + cards) }
    }

    /** Moves the cards [at] these places of a hand, and gives them. */
    fun move(seat: Seat, at: List<Int>, to: Goes): List<Card> {
        val cards = at.map(realm[seat].hand::get)
        change(seat) { copy(hand = hand.filterIndexed { place, _ -> place !in at }) }
        put(seat, cards, to)

        return cards
    }

    /** Takes up to so many cards off the top of a deck, the first of them the top one, with the discards shuffled under it where it has too few. */
    fun take(seat: Seat, many: Int): List<Card> {
        if (realm[seat].deck.size < many && realm[seat].discard.isNotEmpty()) {
            val random = Random(realm.seed)
            change(seat) { copy(deck = discard.shuffled(random) + deck, discard = emptyList()) }
            realm = realm.copy(seed = random.nextLong())
        }

        return realm[seat].deck.takeLast(many).reversed().also { change(seat) { copy(deck = deck.dropLast(many)) } }
    }

    fun draw(many: Int, seat: Seat = me) = put(seat, take(seat, many), Goes.HAND)

    /** Whether there was one left to gain. */
    fun gain(card: Card, seat: Seat = me, to: Goes = Goes.DISCARD): Boolean {
        val left = realm.supply.getValue(card)
        if (left == 0) return false
        realm = realm.copy(supply = realm.supply + (card to left - 1))
        put(seat, listOf(card), to)

        return true
    }

    fun gives(cards: Int = 0, actions: Int = 0, buys: Int = 0, coins: Int = 0) {
        draw(cards)
        changeTurn { copy(actions = this.actions + actions, buys = this.buys + buys, coins = this.coins + coins) }
    }

    // A turn

    suspend fun happens(deed: Deed) = when (deed) {
        is Deed.PlaysAction -> {
            changeTurn { copy(actions = actions - 1) }
            play(move(me, listOf(deed.at), Goes.PLAY).single())
        }
        Deed.GoesToBuy -> changeTurn { copy(hasGoneToBuy = true) }
        is Deed.PlaysTreasures -> playTreasures(deed.at)
        is Deed.Buys -> {
            if (realm.toLay.isNotEmpty()) playTreasures(realm.toLay)
            changeTurn { copy(hasBought = true, buys = buys - 1, coins = coins - deed.card.cost) }
            gain(deed.card)
            tell("buys ${deed.card.title}")
        }
        Deed.CleansUp -> cleanUp()
    }

    /** What [card], now in play, says, for as often as it is played. */
    suspend fun play(card: Card, times: Int = 1) {
        repeat(times) { time ->
            tell("plays ${card.title}${if (time == 0) "" else " again"}")
            if (time > 0) beat()
            does(card)
        }
    }

    private fun playTreasures(at: List<Int>) {
        val coins = realm.coinsOf(at)
        val treasures = move(me, at, Goes.PLAY)
        changeTurn { copy(coins = this.coins + coins, merchants = if (Card.SILVER in treasures) 0 else merchants) }
        tell("plays ${if (treasures.size == 1) treasures.single().title else "$coins coins"}")
    }

    private suspend fun cleanUp() {
        changeTurn { copy(actions = 0, buys = 0, coins = 0) }
        change(me) { copy(discard = discard + hand + inPlay, hand = emptyList(), inPlay = emptyList(), turns = turns + 1) }
        if (!realm.turn.hasBought) tell("buys nothing")
        // Swept up before any of it is shuffled
        beat()
        draw(Player.HAND)

        realm = if (realm.isLast) realm.copy(isOver = true) else realm.copy(turn = Turn(me.after(realm.players.size)))
    }

    // What more than one card does

    /** One card of the supply that costs at most so much, if there is any. */
    suspend fun gains(coins: Int, to: Goes = Goes.DISCARD, isOne: (Card) -> Boolean = { true }) {
        val among = realm.costingUpTo(coins).filter(isOne).ifEmpty { return }
        val card = among.singleOrNull() ?: (ask(me, "Gain a card costing up to $coins", among.map { Option.Gain(it, to) }).option as Option.Gain).card
        gain(card, to = to)
        tell("gains ${card.title}")
    }

    /** Up to so many cards that [are] so from a player's own hand, or with [not] none of them, which that says. Where there is nothing to choose, it happens by itself. */
    suspend fun picks(says: String, word: String, to: Goes, most: Int = 1, not: String? = null, are: (Card) -> Boolean = { true }): List<Card> {
        val at = realm.current.inHand(are).ifEmpty { return emptyList() }
        if (not == null && realm.current.areAlike(at)) {
            beat()
            return move(me, at.take(1), to)
        }
        val answer = ask(me, says, listOfNotNull(not?.let { Option.Word(it) }, Option.FromHand(at, to, word, minOf(most, at.size))))

        return if (answer.option is Option.Word) emptyList() else move(me, answer.at, to)
    }

    /** Each of [seats] throws away cards of their choice, all at once, until they have only so many. */
    suspend fun discardDownTo(many: Int, seats: List<Seat>) {
        fun over(seat: Seat) = realm[seat].hand.size - many
        val forced = seats.filter { over(it) > 0 && (many == 0 || realm[it].run { areAlike(inHand()) }) }
        if (forced.isNotEmpty()) beat()
        forced.forEach { move(it, realm[it].inHand().take(over(it)), Goes.DISCARD) }

        askEach(
            seats,
            ask = { seat -> over(seat).takeIf { it > 0 }?.let { Ask("Discard ${Count(it, "card", "cards")}", listOf(Option.FromHand(realm[seat].inHand(), Goes.DISCARD, "Discard", it))) } },
            does = { move(it.by, it.at, Goes.DISCARD) },
        )
    }

    /** The others, in turn, but for those who show a Moat before anything else happens. */
    suspend fun attacked(): List<Seat> {
        val asked = mutableListOf<Seat>()
        val safe = mutableListOf<Seat>()
        askEach(
            realm.others.filter { Card.MOAT in realm[it].hand },
            ask = { seat -> if (seat in asked) null else Ask("Reveal your Moat?", listOf(LET_IT, SHOWS_MOAT)) },
        ) {
            asked += it.by
            if (it.option == SHOWS_MOAT) {
                safe += it.by
                change(it.by) { copy(shown = listOf(Card.MOAT)) }
                tell("reveals Moat", it.by)
            }
        }
        if (safe.isNotEmpty()) beat(isToRead = true)
        safe.forEach { change(it) { copy(shown = emptyList()) } }

        return realm.others - safe.toSet()
    }

    private companion object {
        val LET_IT = Option.Word("Don't reveal", isPassing = true)
        val SHOWS_MOAT = Option.Word("Reveal Moat")
    }
}
