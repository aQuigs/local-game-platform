package com.sqftware.gamenight.games.netrunner

import com.sqftware.gamenight.table.ById
import com.sqftware.gamenight.table.stock
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

enum class Side { CORP, RUNNER }

enum class Faction(val side: Side?) {
    HAAS_BIOROID(Side.CORP), JINTEKI(Side.CORP), NBN(Side.CORP), WEYLAND(Side.CORP),
    ANARCH(Side.RUNNER), CRIMINAL(Side.RUNNER), SHAPER(Side.RUNNER),

    /** Both sides have cards of no faction. */
    NEUTRAL(null),
}

/** What a card is one of. Only an identity may be of either [side]. */
enum class Kind(val side: Side?) {
    IDENTITY(null),
    AGENDA(Side.CORP), ASSET(Side.CORP), UPGRADE(Side.CORP), OPERATION(Side.CORP), ICE(Side.CORP),
    EVENT(Side.RUNNER), HARDWARE(Side.RUNNER), PROGRAM(Side.RUNNER), RESOURCE(Side.RUNNER),
}

/** A card as it was printed in 2012. */
@Serializable(with = CardById::class)
class Card(
    val id: String,
    val name: String,
    val kind: Kind,
    val faction: Faction,
    /** How many of it are in the box. */
    val copies: Int,
    private val numbers: Map<String, String>,
    /** What is printed after its kind, such as "code gate". */
    val words: Set<String>,
    val text: String,
) {
    val side: Side get() = checkNotNull(kind.side ?: faction.side)

    /** What it costs to play, install or rez, or null for one that has no price, or whose player says how much. */
    val cost: Int? get() = number("cost")

    /** Null for a program that is no icebreaker, whose strength is printed as a dash. */
    val strength: Int? get() = number("strength")
    val memory: Int get() = number("memory") ?: 0

    /** What the Runner pays to trash it, or null where they cannot. */
    val trash: Int? get() = number("trash")

    /** How many advancement tokens an agenda is scored with. */
    val advance: Int get() = number("advance") ?: 0
    val points: Int get() = number("points") ?: 0
    val link: Int get() = number("link") ?: 0

    /** The fewest cards an identity's deck may have. */
    val deck: Int get() = number("deck") ?: 0
    val isUnique: Boolean get() = "unique" in numbers
    val isVirus: Boolean get() = "virus" in words

    /** What a piece of ice does to a Runner who does not break it, line by line. */
    @Transient
    val subroutines: List<String> = text.split(" / ").filter { it.startsWith(SUBROUTINE) }.map { it.removePrefix(SUBROUTINE) }

    val does: Does by lazy { Does().apply { deeds[id]?.invoke(this) } }

    private fun number(name: String): Int? = numbers[name]?.toIntOrNull()

    /** For a saved game to be known by its state's text. */
    override fun toString() = id

    private companion object {
        const val SUBROUTINE = "[sub] "
    }
}

private val cards: Map<String, Card> by lazy {
    stock("cards/netrunner.txt").filterNot { it.startsWith("#") }.map { line ->
        val (kind, faction, id, name, copies) = line.split('\t')
        val (numbers, words, text) = line.split('\t').drop(5)

        Card(
            id, name, Kind.valueOf(kind), Faction.valueOf(faction), copies.toInt(),
            numbers = numbers.split(' ').associate { it.substringBefore(':') to it.substringAfter(':', "") },
            words = words.split(',').filter { it.isNotEmpty() }.toSet(), text = text,
        )
    }.associateBy { it.id }
}

val allCards: Collection<Card> get() = cards.values

fun card(id: String): Card = cards.getValue(id)

internal object CardById : ById<Card>("netrunner.Card", Card::id, ::allCards)

/** Those that [side] picks from, each of which comes with a deck. */
fun identities(side: Side): List<Card> = allCards.filter { it.kind == Kind.IDENTITY && it.side == side }
