package com.sqftware.gamenight.games.makuta

import com.sqftware.gamenight.table.DieShape
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.OddDie
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.listed
import com.sqftware.gamenight.table.without
import kotlinx.serialization.Serializable

/** A cardboard token, whose back tells everyone what kind it is. */
@Serializable
sealed interface Disc {
    val title: String

    /** Its face and back on [TokenSheet.MAKUTATOKENS]. */
    val front: Int
    val behind: Int

    val face get() = Token(TokenSheet.MAKUTATOKENS.picture(front), title, back = back)
    val back get() = Token(TokenSheet.MAKUTATOKENS.picture(behind), kind)
    val kind: String
}

/** A token that a Toa may carry, which [bonus] adds to a roll of theirs in a challenge. */
@Serializable
sealed interface Held : Disc {
    fun bonus(toa: Toa): Int = 0
}

/** A mask, whose [power] is what it does for a Toa in as few words as say it. */
@Serializable
enum class Mask(override val title: String, val power: String, private val adds: Int = 0) : Held {
    AKAKU("Kanohi Akaku", "Take another Toa's token"),
    HAU("Kanohi Hau", "Adds 5 in a challenge", 5),
    KAKAMA("Kanohi Kakama", "Red die, up to 8"),
    KAUKAU("Kanohi Kaukau", "Green die, up to 12"),
    MIRU("Kanohi Miru", "Fly instead of rolling"),
    PAKARI("Kanohi Pakari", "Adds 10 in a challenge", 10),
    ;

    override val front get() = 35 + ordinal
    override val behind get() = 41
    override val kind get() = "Kanohi"

    override fun bonus(toa: Toa) = adds
}

/** Each is the elder of one Toa, which it helps the most. */
@Serializable
enum class Elder(override val title: String) : Held {
    NOKAMA("Turaga Nokama"),
    WHENUA("Turaga Whenua"),
    MATAU("Turaga Matau"),
    VAKAMA("Turaga Vakama"),
    ONEWA("Turaga Onewa"),
    NUJU("Turaga Nuju"),
    ;

    override val front get() = 28 + ordinal
    override val behind get() = 34
    override val kind get() = "Turaga"

    override fun bonus(toa: Toa) = if (toa.elder == this) 10 else 5
}

/** One with so many [spokes], or a yellow one that stands for any. */
@Serializable
enum class Key(val spokes: Int?) : Held {
    ONE(1),
    TWO(2),
    THREE(3),
    FOUR(4),
    FIVE(5),
    ANY(null),
    ;

    override val title get() = if (spokes == null) "Yellow key" else "Key of $spokes"
    override val front get() = 21 + ordinal
    override val behind get() = 27
    override val kind get() = "Key"
}

/** The wild creatures of the island, each kind with its [strengths], three of each but four of the last. */
enum class Beast(val title: String, val strengths: List<Int>) {
    MUAKA("Muaka", listOf(13, 14, 15, 17, 18, 20)),
    NUI_RAMA("Nui-Rama", listOf(1, 2, 3, 4, 5, 7)),
    NUI_JAGA("Nui-Jaga", listOf(7, 8, 10, 11, 12, 13)),
    ;

    /** Where its faces start on [TokenSheet.MAKUTATOKENS], each kind's followed by its back. */
    val first get() = ordinal * (strengths.size + 1)

    val all get() = strengths.flatMap { strength -> List(if (strength == strengths.last()) 4 else 3) { Rahi(this, strength) } }
}

@Serializable
data class Rahi(val beast: Beast, val strength: Int) : Disc {
    override val title get() = "${beast.title} $strength"
    override val front get() = beast.first + beast.strengths.indexOf(strength)
    override val behind get() = beast.first + beast.strengths.size
    override val kind get() = beast.title
}

/** What lies on a gate of Makuta's lair: the [spokes] of the three keys that open it. */
@Serializable
enum class Lock(val spokes: List<Int>) : Disc {
    A(listOf(2, 3, 5)),
    B(listOf(1, 3, 5)),
    C(listOf(1, 4, 5)),
    D(listOf(2, 3, 4)),
    E(listOf(3, 4, 5)),
    F(listOf(1, 4, 5)),
    G(listOf(1, 3, 5)),
    H(listOf(1, 2, 3)),
    I(listOf(2, 2, 4)),
    ;

    override val title get() = "Lock of ${spokes.map(Int::toString).listed()}"
    override val front get() = 42 + ordinal
    override val behind get() = 51
    override val kind get() = "Lock"

    /** Whether [keys] are three that match it, a yellow one any of its spokes. */
    fun opensTo(keys: List<Key>) = keys.size == spokes.size && spokes.without(keys.mapNotNull { it.spokes }).size == keys.count { it == Key.ANY }
}

/** Makuta's temple from above, with its six colors around it, the first facing down. */
val Temple = Token(TokenSheet.MAKUTATOKENS.picture(52), "Makuta's temple")

/** How strong Makuta is by each color, in the order they go clockwise around the temple: black, blue, orange, green, red and gray. */
val powers = listOf(28, 26, 24, 22, 20, 18)

/** A Toa of the island, whose [elder] helps them the most. */
enum class Toa(val title: String, val elder: Elder) {
    TAHU("Tahu", Elder.VAKAMA),
    GALI("Gali", Elder.NOKAMA),
    LEWA("Lewa", Elder.MATAU),
    POHATU("Pohatu", Elder.ONEWA),
    ONUA("Onua", Elder.WHENUA),
    KOPAKA("Kopaka", Elder.NUJU),
    ;

    val pawn get() = Token(TokenSheet.MAKUTAPAWNS.picture(ordinal), title)

    /** The card that what they carry lies on. */
    val card get() = Token(TokenSheet.MAKUTACARDS.picture(ordinal), "$title's card")
}

/** The white die that everyone starts with, and those that Kanohi Kakama and Kaukau give. */
enum class Dice(val shape: DieShape, val color: Dye, val sides: Int) {
    WHITE(DieShape.CUBE, Dye.WHITE, 6),
    RED(DieShape.EIGHT, Dye.RED, 8),
    GREEN(DieShape.TWELVE, Dye.GREEN, 12),
    ;

    val word get() = "${color.title} die"

    fun showing(face: Int?) = OddDie(shape, color, face?.toString().orEmpty())
}
