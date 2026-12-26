package com.sqftware.gamenight.games.scoundrel

import com.sqftware.gamenight.cards.standardDeck
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Suit
import com.sqftware.gamenight.table.with
import kotlinx.serialization.Serializable

internal const val ROOM = 4
internal const val TO_FACE = 3
internal const val FULL_HEALTH = 20

internal val Card.isMonster get() = !suit.isRed
internal val Card.isWeapon get() = suit == Suit.DIAMONDS
internal val Card.isPotion get() = suit == Suit.HEARTS

/** What a monster hits for, a weapon takes off that, or a potion heals. */
internal val Card.strength get() = rank.aceHigh

/** The pack without its red aces and red court cards. */
internal val dungeon: List<Card> get() = standardDeck().filterNot { it.suit.isRed && it.rank > Rank.TEN }

/** The last [card] faced, which lay at [slot] of the room: by how much it [changed] the health, after the weapon [blocked] some of it, or as a potion that [isWasted] on a room that had one. */
@Serializable
data class Faced(val slot: Int, val card: Card, val changed: Int = 0, val blocked: Int = 0, val isWasted: Boolean = false)

/**
 * One player's way through the dungeon. Under what is [unseen] of that lie the rooms they [avoided], and each is in the order that its cards come up.
 * On the [weapon] lie the monsters it slew. So many cards of this room have been [faced].
 */
@Serializable
data class Delve(
    val unseen: List<Card>,
    val avoided: List<Card> = emptyList(),
    val room: List<Card?> = List(ROOM) { null },
    val weapon: List<Card> = emptyList(),
    val discards: List<Card> = emptyList(),
    val health: Int = FULL_HEALTH,
    val faced: Int = 0,
    val hasHealed: Boolean = false,
    val hasAvoided: Boolean = false,
    val last: Faced? = null,
) {
    /** How many cards are yet to be turned up. */
    val left: Int get() = unseen.size + avoided.size

    val isDead: Boolean get() = health == 0

    val isOver: Boolean get() = isDead || left == 0 && room.all { it == null }

    /** Whether the next room is yet to be turned up. */
    val isToTurnUp: Boolean get() = faced == 0 && left > 0 && null in room

    val mayAvoid: Boolean get() = faced == 0 && null !in room && !hasAvoided

    /** How many cards of this room are still to be faced. */
    val toFace: Int get() = minOf(TO_FACE - faced, room.count { it != null })

    /** What the weapon slew, in turn. */
    val slain: List<Card> get() = weapon.drop(1)

    /** What it comes to once it [isOver]. */
    val score: Int get() = when {
        isDead -> -(unseen + avoided).filter { it.isMonster }.sumOf { it.strength }
        health == FULL_HEALTH && last?.card?.isPotion == true -> health + last.card.strength
        else -> health
    }

    /** Whether the weapon can slay [monster], with [slaysEqual] also one as strong as its last. */
    fun canSlay(monster: Card, slaysEqual: Boolean): Boolean =
        weapon.isNotEmpty() && slain.all { monster.strength < it.strength || slaysEqual && monster.strength == it.strength }

    fun turnedUp(): Delve {
        val coming = (unseen + avoided).take(room.count { it == null })
        val next = coming.iterator()

        return copy(
            unseen = unseen.drop(coming.size), avoided = avoided.drop((coming.size - unseen.size).coerceAtLeast(0)),
            room = room.map { it ?: if (next.hasNext()) next.next() else null }, last = null,
        )
    }

    fun avoiding(): Delve = copy(avoided = avoided + room.filterNotNull(), room = List(ROOM) { null }, hasAvoided = true, last = null)

    /** With the card at [slot] faced, by the weapon if that slays it. */
    fun facing(slot: Int, isSlain: Boolean = false): Delve {
        val card = checkNotNull(room[slot])
        val met = when {
            card.isWeapon -> copy(weapon = listOf(card), discards = discards + weapon, last = Faced(slot, card))
            card.isPotion -> drinking(slot, card)
            isSlain -> copy(weapon = weapon + card).hit(slot, card, blocked = weapon.first().strength)
            else -> copy(discards = discards + card).hit(slot, card)
        }.copy(room = room.with(slot, null), faced = faced + 1)

        return if (met.faced == TO_FACE) met.copy(faced = 0, hasHealed = false, hasAvoided = false) else met
    }

    private fun drinking(slot: Int, potion: Card): Delve {
        val healed = if (hasHealed) 0 else minOf(potion.strength, FULL_HEALTH - health)

        return copy(health = health + healed, discards = discards + potion, hasHealed = true, last = Faced(slot, potion, healed, isWasted = hasHealed))
    }

    private fun hit(slot: Int, monster: Card, blocked: Int = 0): Delve {
        val hit = (monster.strength - blocked).coerceAtLeast(0)

        return copy(health = (health - hit).coerceAtLeast(0), last = Faced(slot, monster, -hit, blocked))
    }
}
