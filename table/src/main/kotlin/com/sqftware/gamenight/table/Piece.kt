package com.sqftware.gamenight.table

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Something that lies on a table. */
@Serializable
sealed interface Piece

/**
 * What every piece of a pile is, which can be told even from those whose faces are not seen. One that [isRolled] is so where it lies,
 * one that [isHinged] is flipped where it stands, and others move from pile to pile.
 */
enum class PieceKind(val isRolled: Boolean = false, val isHinged: Boolean = false) {
    CARD,
    DEED,
    DIE(isRolled = true),
    DOMINO,
    CHECKER,
    FLAP(isHinged = true),
    PIG(isRolled = true),
    MARK,
    CHESSMAN,
    BLOCK,
    PORTRAIT(isHinged = true),
    HEADSHOT,
    PHRASE,
}

@Serializable
@SerialName("die")
data class Die(val face: Int) : Piece {
    init {
        require(face in faces) { "A die has no $face" }
    }

    companion object {
        val faces = 1..6
    }
}

/** A domino as it lies: [first] is its upper half in a hand, and in a line the half nearer to where that starts. */
@Serializable
@SerialName("domino")
data class Domino(val first: Int, val second: Int) : Piece {
    init {
        require(first in halves && second in halves) { "There is no $this domino" }
    }

    val isDouble: Boolean get() = first == second
    val dots: Int get() = first + second

    /** As it lies with [half] first, if it has one. */
    fun from(half: Int): Domino? = when (half) {
        first -> this
        second -> Domino(second, first)
        else -> null
    }

    override fun toString() = "$first-$second"

    companion object {
        val halves = 0..12

        /** One of each with no half higher than [highest], the higher half first. */
        fun set(highest: Int): List<Domino> = (0..highest).flatMap { high -> (0..high).map { Domino(high, it) } }
    }
}

/** A round piece of a board game. One that is [crowned] lies with its other side up, and one with another color [under] it is a flat disc. */
@Serializable
@SerialName("checker")
data class Checker(val color: PieceColor, val crowned: Boolean = false, val under: PieceColor? = null) : Piece

/** A numbered tile that is hinged in its place, where it stands up or has been shut. */
@Serializable
@SerialName("flap")
data class Flap(val number: Int, val isUp: Boolean) : Piece

/** A little pig that is rolled like a die, as it came to lie. One that [isTurned] heads the other way, and if it [isTouching], it lies against another that does. */
@Serializable
@SerialName("pig")
data class Pig(val pose: PigPose, val isTurned: Boolean = false, val isTouching: Boolean = false) : Piece

/** On one side or the other, of which one has a dot, on its back, on its feet, on its snout and front feet, or on its snout, an ear and a foot. */
enum class PigPose(val word: String) {
    DOT("Dot up"),
    PLAIN("Dot down"),
    RAZORBACK("Razorback"),
    TROTTER("Trotter"),
    SNOUTER("Snouter"),
    JOWLER("Leaning Jowler"),
}

/** What a player leaves in a square to have it, as in tic-tac-toe. */
@Serializable
@SerialName("mark")
data class Mark(val sign: Sign) : Piece

enum class Sign {
    X,
    O,
}

@Serializable
@SerialName("chessman")
data class Chessman(val role: ChessRole, val color: PieceColor) : Piece

enum class ChessRole {
    PAWN,
    KNIGHT,
    BISHOP,
    ROOK,
    QUEEN,
    KING,
    ;

    /** As a player says it. */
    val word = capitalized(name)
}

/** A blank die, to stack into towers. */
@Serializable
@SerialName("block")
data class Block(val color: PieceColor) : Piece

/** A card with a [person] on it. One that is in a [frame] can be flipped down, and then no longer [isUp]. */
@Serializable
@SerialName("portrait")
data class Portrait(val person: Person, val frame: Frame? = null, val isUp: Boolean = true) : Piece

/** A card with nothing on it but [words], and what may [lead] up to them in smaller print. */
@Serializable
@SerialName("phrase")
data class Phrase(val words: String, val lead: String = "") : Piece

/**
 * A picture of someone in a [role], with its name. A card of it has what is true of them printed on it as their [traits], but
 * a space on a board does not. Either may have an [aside] on how they answer.
 */
@Serializable
@SerialName("headshot")
data class Headshot(val role: Role, val aside: String = "", val traits: String? = null) : Piece

/** In the order of their pictures. */
enum class Role {
    GANGSTER,
    DANCER,
    COWBOY,
    STARLET,
    JUDGE,
    CENSOR,
    DETECTIVE,
    SINGER,
    GENIUS,
    VAMPIRE,
    DIRECTOR,
    STUNT_MAN,
    FOOTBALL_PLAYER,
    MUSICAL_STAR,
    WAITER,
    SPY,
    HERO,
    GEISHA_GIRL,
    ROCK_STAR,
    SUPER_WOMAN,
    ;

    val word = capitalized(name)
}

/** A stand for a card, by the color of the card. */
enum class Frame {
    RED,
    BLUE,
}

/** Whoever there is a portrait of, as [BoardPictures.portraits] has it. */
enum class Person {
    ALEX,
    ALFRED,
    ANITA,
    ANNE,
    BERNARD,
    BILL,
    CHARLES,
    CLAIRE,
    DAVID,
    ERIC,
    FRANS,
    GEORGE,
    HERMAN,
    JOE,
    MARIA,
    MAX,
    PAUL,
    PETER,
    PHILIP,
    RICHARD,
    ROBERT,
    SAM,
    SUSAN,
    TOM,
    ;

    /** As a player says it. */
    val word = capitalized(name)
}

enum class PieceColor {
    WHITE,
    BLACK,
    RED,
    YELLOW,
    ;

    /** As a player says it. */
    val word = capitalized(name)
}

private fun capitalized(name: String) = name.lowercase().split('_').joinToString(" ") { it.replaceFirstChar(Char::titlecase) }
