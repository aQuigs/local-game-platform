package com.sqftware.gamenight.games.regicide

import com.sqftware.gamenight.cards.Faces
import com.sqftware.gamenight.cards.Table
import com.sqftware.gamenight.cards.choose
import com.sqftware.gamenight.games.regicide.Regicide.castle
import com.sqftware.gamenight.games.regicide.Regicide.discards
import com.sqftware.gamenight.games.regicide.Regicide.hand
import com.sqftware.gamenight.games.regicide.Regicide.jesters
import com.sqftware.gamenight.games.regicide.Regicide.played
import com.sqftware.gamenight.games.regicide.Regicide.tavern
import com.sqftware.gamenight.games.regicide.Regicide.used
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Count
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Suit
import com.sqftware.gamenight.table.after
import com.sqftware.gamenight.table.choices
import com.sqftware.gamenight.table.listed
import com.sqftware.gamenight.table.named
import kotlinx.serialization.Serializable

internal const val ENEMIES = 12

/** The most that cards of one number may come to for them to attack together. */
private const val MOST_TOGETHER = 10

internal val Card.isEnemy get() = rank in Rank.JACK..Rank.KING

/** What it deals as an attack and covers when discarded, which for an enemy is what it hits for too. */
internal val Card.value: Int get() = when (rank) {
    Rank.JACK -> 10
    Rank.QUEEN -> 15
    Rank.KING -> 20
    Rank.JOKER -> 0
    else -> rank.aceLow
}

/** How much damage it takes to defeat it. */
internal val Card.health get() = value * 2

/** Each way to attack from this hand: by any card alone, by an ace with any other, or by a few of one number that come to no more than [MOST_TOGETHER]. */
internal fun List<Card>.attacks(): List<List<Int>> {
    val withAnAce = indices.toList().choose(2).filter { pair -> pair.any { this[it].rank == Rank.ACE } && pair.none { this[it].isJoker } }
    val alike = indices.filter { this[it].rank <= Rank.FIVE }.groupBy { this[it].value }.flatMap { (value, positions) -> (2..MOST_TOGETHER / value).flatMap(positions::choose) }

    return indices.map(::listOf) + withAnAce + alike
}

/** Each way to cover a hit of [threat] from this hand. They are discarded one at a time only until they do, so without the highest of them they would not. */
internal fun List<Card>.covers(threat: Int): List<List<Int>> = choices().filter { positions ->
    val values = positions.map { this[it].value }

    values.sum() >= threat && values.sum() - values.max() < threat
}

/** Cards played together: what they come to, and the suits whose powers that is for. */
@Serializable
data class Attack(val value: Int, val suits: Set<Suit>) {
    /** With clubs doubled. */
    internal val damage: Int get() = if (Suit.CLUBS in suits) value * 2 else value

    companion object {
        internal fun of(cards: List<Card>) = Attack(cards.sumOf { it.value }, cards.map { it.suit }.toSet())
    }
}

enum class Stage {
    /** For whoever's turn it is to attack, or yield. */
    ATTACK,

    /** For what an attack does to happen by itself, a step at a time: what its hearts and its diamonds do, and its damage. */
    HEAL,
    DRAW,
    STRIKE,

    /** For everyone to see who fell. */
    DEFEATED,

    /** For whoever's turn it is to cover the enemy's hit. */
    DEFEND,

    /** For whoever played a Jester to name who goes next. */
    NAME,

    WON,
    LOST,
}

@Serializable
data class RegicideState(
    val table: Table,
    val seed: Long,
    val turn: Seat = Seat(0),
    val stage: Stage = Stage.ATTACK,
    val attack: Attack? = null,
    /** What the enemy has taken. */
    val damage: Int = 0,
    /** What all attacks on it with a spade came to, whether or not those count against it. */
    val spades: Int = 0,
    val isImmune: Boolean = true,
    /** Those who yielded on their last turn. */
    val yielders: Set<Seat> = emptySet(),
    val said: Notice? = null,
) {
    val seats: List<Seat> get() = table.ids.mapNotNull { it.seat }

    val isOver: Boolean get() = stage == Stage.WON || stage == Stage.LOST

    val foe: Card get() = table[Regicide.enemy].single()

    val health: Int get() = foe.health - damage

    /** What the enemy hits for, less all that spades take off. */
    val threat: Int get() = (foe.value - if (hasPower(Suit.SPADES)) spades else 0).coerceAtLeast(0)

    val hand: List<Card> get() = table[hand(turn)]

    val defeated: Int get() = ENEMIES - table[castle].size - if (stage == Stage.WON) 0 else 1

    /** Nobody may once everyone else has on their last turn, which goes for whoever plays alone. */
    val mayYield: Boolean get() = !yielders.containsAll(seats - turn)

    /** Whether a Jester that was set aside can still get its player a new hand. */
    val mayRefill: Boolean get() = jesters in table.ids && table[jesters].isNotEmpty() && table[tavern].isNotEmpty()

    val canCover: Boolean get() = hand.sumOf { it.value } >= threat

    /** Whether the enemy is not immune to it. */
    fun hasPower(suit: Suit): Boolean = !isImmune || suit != foe.suit

    fun damageOf(attack: Attack): Int = if (hasPower(Suit.CLUBS)) attack.damage else attack.value
}

internal fun RegicideState.attacking(positions: List<Int>, attack: Attack): RegicideState =
    copy(table = table.move(hand(turn), positions, played), attack = attack, yielders = yielders - turn, said = Notice("attacks for ${damageOf(attack)}", turn)).comingTo(Stage.HEAL)

/** On to [next], or past it where the attack has nothing for it. The discards are shuffled face down, for nobody to see which of them go under the Tavern. */
private fun RegicideState.comingTo(next: Stage): RegicideState = when {
    next == Stage.HEAL && !(attacksBy(Suit.HEARTS) && table[discards].isNotEmpty()) -> comingTo(Stage.DRAW)
    next == Stage.DRAW && !(attacksBy(Suit.DIAMONDS) && takers.isNotEmpty()) -> comingTo(Stage.STRIKE)
    else -> copy(stage = next, table = if (next == Stage.HEAL) table.turned(discards, Faces.DOWN) else table)
}

private fun RegicideState.attacksBy(suit: Suit) = suit in checkNotNull(attack).suits && hasPower(suit)

internal fun RegicideState.healed(): RegicideState {
    val (shuffled, next) = table.shuffled(discards, seed)
    val many = minOf(checkNotNull(attack).value, table[discards].size)

    return copy(table = shuffled.moveUnder(discards, (0 until many).toList(), tavern).turned(discards, Faces.TOP), seed = next, said = Notice("puts ${ofCards(many)} from the discards under the Tavern", turn)).comingTo(Stage.DRAW)
}

/** Who gets each card that an attack draws: from whoever's turn it is on around the table, past all who have as many as they may. */
private val RegicideState.takers: List<Seat> get() {
    val most = Regicide.held(seats.size)
    val around = seats.map { turn.after(seats.size, steps = it.index) }

    return (0 until most).flatMap { round -> around.filter { table[hand(it)].size + round < most } }.take(minOf(checkNotNull(attack).value, table[tavern].size))
}

internal fun RegicideState.drawn(): RegicideState {
    val takers = takers

    return copy(
        table = takers.fold(table) { table, seat -> table.moveTop(tavern, 1, hand(seat)) },
        said = Notice("${if (takers.all { it == turn }) "draws" else "deals out"} ${ofCards(takers.size)}", turn),
    ).comingTo(Stage.STRIKE)
}

private fun ofCards(many: Int) = Count(many, "card", "cards")

internal fun RegicideState.struck(): RegicideState {
    val attack = checkNotNull(attack)
    val hurt = copy(damage = damage + damageOf(attack), spades = spades + if (Suit.SPADES in attack.suits) attack.value else 0)

    return when {
        hurt.health > 0 -> hurt.hitBack()
        table[castle].isEmpty() -> hurt.won()
        else -> hurt.copy(stage = Stage.DEFEATED, said = Notice("defeats the $foe" + if (hurt.health == 0) " exactly, so it goes on top of the Tavern" else "", turn))
    }
}

/** With what was played against the enemy put away, and then the enemy too, and the next one turned up, for the same player to go on. */
internal fun RegicideState.swept(): RegicideState =
    if (table[played].isNotEmpty()) copy(table = table.moveAll(played, discards), attack = null)
    else copy(
        table = table.moveTop(Regicide.enemy, 1, if (health == 0) tavern else discards).moveTop(castle, 1, Regicide.enemy),
        damage = 0, spades = 0, isImmune = true, said = null,
    ).turnOf(turn)

/** The enemy hits whoever's turn it is, who may be out of ways to cover that. */
private fun RegicideState.hitBack(): RegicideState = when {
    threat == 0 -> copy(said = Notice("The $foe is held off")).turnOf(turn.after(seats.size))
    !canCover && !mayRefill -> lost("can't cover a hit of $threat")
    else -> copy(stage = Stage.DEFEND, said = Notice("The $foe hits ${turn.named} for $threat"))
}

private fun RegicideState.turnOf(seat: Seat): RegicideState =
    copy(turn = seat, stage = Stage.ATTACK).run { if (hand.isEmpty() && !mayYield && !mayRefill) lost("has no card to play, and can't yield") else this }

internal fun RegicideState.covering(positions: List<Int>): RegicideState {
    val cards = positions.map { hand[it] }.map { if (it.isJoker) "a Jester" else "$it" }

    return copy(table = table.move(hand(turn), positions, discards), attack = null, said = Notice("discards ${cards.listed()}", turn)).turnOf(turn.after(seats.size))
}

internal fun RegicideState.yielded(): RegicideState = copy(yielders = yielders + turn, attack = null).hitBack()

internal fun RegicideState.jesting(positions: List<Int>): RegicideState = copy(
    table = table.move(hand(turn), positions, played), attack = null, stage = Stage.NAME, isImmune = false, yielders = yielders - turn,
    said = Notice("plays the Jester, so the $foe loses its immunity", turn),
)

internal fun RegicideState.named(next: Seat): RegicideState = copy(said = if (next == turn) null else Notice("lets ${next.named} go next", turn)).turnOf(next)

/** A new hand for whoever plays alone, before they attack or cover a hit. */
internal fun RegicideState.refilled(): RegicideState {
    val aside = table.moveAll(hand(turn), discards).moveTop(jesters, 1, used)
    val refilled = copy(attack = null, table = aside.moveTop(tavern, minOf(Regicide.held(1), aside[tavern].size), hand(turn)))

    return if (stage == Stage.DEFEND) refilled.hitBack() else refilled
}

private fun RegicideState.won(): RegicideState = over(Stage.WON, Notice(if (seats.size > 1) "You defeated them all!" else medal, sound = Sound.CHEER))

private val RegicideState.medal get() = when (val spent = table[used].size) {
    0 -> "Gold victory, without a Jester!"
    1 -> "Silver victory, with 1 Jester!"
    else -> "Bronze victory, with $spent Jesters!"
}

private fun RegicideState.lost(why: String): RegicideState = over(Stage.LOST, Notice(if (seats.size > 1) "$why, so you all lose" else why, turn, Sound.BUST))

/** Nothing is left to hide. */
private fun RegicideState.over(stage: Stage, said: Notice) = copy(table = seats.fold(table) { table, seat -> table.turned(hand(seat), Faces.UP) }, stage = stage, said = said)
