package com.sqftware.gamenight.table

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Something that lies on a table. */
@Serializable
sealed interface Piece {
    /** As it is seen by everyone, where someone else sees it as [other], or not at all. */
    fun seenAlsoAs(other: Piece?): Piece? = takeIf { other != null }

    /** Whether a side of it is seen with something on it to make out, and not only its back. Every kind says so itself, for a new one not to be shown unasked. `FACE_UP` on the page is the same. */
    val isFaceSeen: Boolean
        get() = when (this) {
            is Orb -> false
            is Flap -> isUp
            is OddDie -> face.isNotEmpty()
            is Card, is PrintedCard, is Phrase -> true
            is Die, is Domino, is MahjongTile -> true
            is Checker, is Chessman, is Mark, is Token, is Spoon, is Peg -> true
            is Written, is Gallows, is Sketch, is Pen, is Line, is Initial, is Desk, is Ring, is Lane, is Panel, is PoolTable, is PocketBoard, is PoolCue -> true
        }
}

/**
 * What every piece of a pile is, which can be told even from those whose faces are not seen. One that [isRolled] is so where it lies,
 * one that [isHinged] is flipped where it stands, and others move from pile to pile. One that [isCard] may be held, drawn and played, even beside a board.
 */
enum class PieceKind(val isRolled: Boolean = false, val isHinged: Boolean = false, val isCard: Boolean = false) {
    CARD(isCard = true),

    DIE(isRolled = true),
    DOMINO,
    MAHJONG_TILE,
    CHECKER,
    FLAP(isHinged = true),
    MARK,
    CHESSMAN,
    BLOCK,

    PHRASE(isCard = true),

    /** A phrase on a strip of paper as wide as there is room for, one under another, to read or to pick from. */
    STRIP,

    TOKEN,

    /** Molded, and as large as its place on a board whatever the shape of that, as a ship: a [Token] whose picture fills that place, and which clicks into holes there. */
    MODEL,

    SPOON,

    /** A little stone of glass. */
    GEM,

    /** In a board with tracks of holes for them. */
    PEG,

    /** Put down on a sheet of paper. */
    PAPER,

    /** To draw on. */
    PAD,

    /** Drawn in pen on a sheet of paper that is the board, where it lies, which it is never seen to fly to, and the pen, which goes from seat to seat without a sound. */
    INK,

    STONE,

    MARBLE,

    /** Drawn by itself. */
    DESK,

    /** A court of its own, as a desk is. */
    RING,

    /** A long table or court to slide disks down, drawn by itself, as a desk is. */
    LANE,

    /** Part of the set of a show. */
    PANEL(isHinged = true),

    /** A table with its balls and the cue that they are shot with, drawn by itself. */
    POOL_TABLE,

    /** A board with a pocket in each corner, its rings and the cue that they are shot with, drawn by itself. */
    POCKET_BOARD,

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

/**
 * A die of any make, as those of board games are, which is blank until it is rolled. A cube with spots has as many as its [face] says. Any other
 * has its face written on it, unless that is the word for a [Dye], which shows as a spot of it, or [COLORS], or it has an [ink]: then its face
 * is a [Rank] by its symbol, shown as on a poker die.
 */
@Serializable
@SerialName("oddDie")
data class OddDie(val shape: DieShape, val color: Dye, val face: String = "", val ink: Dye? = null) : Piece {
    init {
        require(face.isEmpty() || if (shape.isSpotted) Die.faces.any { "$it" == face } else face.length <= COLORS.length) { "A die cannot show $face" }
    }

    companion object {
        /** What a die of colors can show. */
        val colors = listOf(Dye.RED, Dye.YELLOW, Dye.GREEN, Dye.BLUE, Dye.WHITE, Dye.BLACK)

        /** The face of one that shows all of its [colors], as it does where it lies to be picked. */
        const val COLORS = "colors"
    }
}

/** What a die looks like from above. The first three are cubes with spots. */
enum class DieShape {
    SMALL,
    MEDIUM,
    LARGE,
    CUBE,
    FOUR,
    EIGHT,
    TEN,
    TWELVE,
    TWENTY,

    ;

    val isSpotted get() = this <= LARGE
}

/** What something molded is colored. */
enum class Dye {
    RED,
    ORANGE,
    YELLOW,
    GREEN,
    BLUE,
    PURPLE,
    WHITE,
    BLACK,
    IVORY,
    BROWN,
    PINK,
    ;

    /** As a die's face names it, and a player says it. */
    val word = name.lowercase()

    val title = capitalized(name)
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

    /** End to end. */
    val turned: Domino get() = Domino(second, first)

    /** As it lies with [half] first, if it has one. */
    fun from(half: Int): Domino? = when (half) {
        first -> this
        second -> turned
        else -> null
    }

    override fun toString() = "$first-$second"

    companion object {
        val halves = 0..12

        /** One of each with no half higher than [highest], the higher half first. */
        fun set(highest: Int): List<Domino> = (0..highest).flatMap { high -> (0..high).map { Domino(high, it) } }
    }
}

/** A tile of Mahjong, by its place in its [suit], counted from 1. */
@Serializable
@SerialName("mahjongTile")
data class MahjongTile(val suit: MahjongSuit, val number: Int) : Piece {
    init {
        require(number in 1..suit.size) { "There is no $number of $suit" }
    }

    override fun toString() = suit.names.getOrElse(number - 1) { "$number of ${suit.name.lowercase()}" }
}

/** Nine in a row, or each with a name of its own. The flowers are of the seats in turn from east, twice. */
enum class MahjongSuit(vararg val names: String) {
    CHARACTERS,
    BAMBOO,
    CIRCLES,
    WINDS("east wind", "south wind", "west wind", "north wind"),
    DRAGONS("red dragon", "green dragon", "white dragon"),
    FLOWERS("plum flower", "orchid", "chrysanthemum", "bamboo plant", "spring", "summer", "autumn", "winter"),
    ;

    val isNumbered: Boolean get() = names.isEmpty()
    val size: Int get() = if (isNumbered) 9 else names.size
}

/** A round piece of a board game. One that is [crowned] lies with its other side up, and one with another color [under] it is a flat disc. */
@Serializable
@SerialName("checker")
data class Checker(val color: PieceColor, val crowned: Boolean = false, val under: PieceColor? = null) : Piece

/** A round piece with a domed top. The [PieceKind] of its pile says what it is made of. A small one that [isMark] only says whose a place is. */
@Serializable
@SerialName("orb")
data class Orb(val color: Dye, val isMark: Boolean = false) : Piece

/** A numbered tile that is hinged in its place, where it stands up or has been shut. */
@Serializable
@SerialName("flap")
data class Flap(val number: Int, val isUp: Boolean) : Piece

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

/** A card with nothing on it but [words], and what may [lead] up to them in smaller print. On a strip that [isCrossed], they have a line through them. */
@Serializable
@SerialName("phrase")
data class Phrase(val words: String, val lead: String = "", val paper: Paper = Paper.WHITE, val isCrossed: Boolean = false) : Piece

/** What words are printed on. */
enum class Paper {
    WHITE,
    YELLOW,
    GREEN,
    RED,
}

/**
 * The files of the pictures of [Token]s, each called as its sheet is, with so many pictures across and down. Those of one that [hangs] sway from the top of their picture, and swing as it becomes another.
 * Its [number] is its place among those of every app, some of which have more of them.
 */
enum class TokenSheet(val number: Int, val columns: Int, val rows: Int = 1, val hangs: Boolean = false) {
    /** A round chip with a star, which lies in front of whoever goes first. */
    FIRSTCHIP(53, 1),

    /** Ten puppets of a [PrintedBoard.THEATER], each hanging by two strings, then by one, and then as a ghost with none. */
    PUPPETS(65, 10, 3, hangs = true),

    /** Props of a stage, from a candle to a pocket watch. */
    STAGEPROPS(66, 8, 2),

    /** Four ropes in a tangle, with a sandbag at the end of one. */
    ROPETANGLES(67, 3, 4),
    ;

    /** The [Token.picture] at [index] of this sheet. */
    fun picture(index: Int) = number * ROOM + index

    companion object {
        /** How many numbers each sheet has for its pictures. */
        const val ROOM = 1000
    }
}

/**
 * A small thing that stands on a board, as its [picture] by its place among those there are, turned so many degrees clockwise. One that
 * was thrown down there, or put in a slot, has another picture for while it is [held], as by the hand that moves it. One that only some may look at is the [back] it shows the rest.
 */
@Serializable
@SerialName("token")
data class Token(val picture: Int, val name: String, val turn: Int = 0, val held: Int? = null, val back: Token? = null) : Piece {
    /** Unless it is one that this device does not know of. */
    val sheet: TokenSheet? get() = TokenSheet.entries.find { it.number == picture / TokenSheet.ROOM }

    override fun seenAlsoAs(other: Piece?): Piece? = if (other == this) this else back ?: super.seenAlsoAs(other)
}

/** As it is seen while its player has picked it, or moves it on a board. */
val Piece.inHand: Piece get() = if (this is Token && held != null) copy(picture = held, held = null) else this

/** As it lies once its player has turned it so many degrees clockwise, if at all. */
fun Piece.turned(by: Int?): Piece = if (this is Token && by != null) copy(turn = (turn + by) % 360) else this

/** Of steel, for tea. */
@Serializable
@SerialName("spoon")
data object Spoon : Piece

/** In a hole of one of the three tracks of a board: 0 and -1 are where it starts, and [LAST] ends every track. */
@Serializable
@SerialName("peg")
data class Peg(val track: Int, val hole: Int) : Piece {
    companion object {
        const val LAST = 121
    }
}

/** A line of handwriting, in which each `_` is a blank to fill in. One that [isCrossed] has a line through it. */
@Serializable
@SerialName("written")
data class Written(val text: String, val isCrossed: Boolean = false) : Piece {
    init {
        require(text.length <= Move.Write.LONGEST) { "Too long for a line: $text" }
    }
}

/** A drawing of a gallows and whoever hangs from it, by how many of its [strokes] are there yet. */
@Serializable
@SerialName("gallows")
data class Gallows(val strokes: Int) : Piece {
    init {
        require(strokes in 0..STROKES) { "A gallows has no $strokes strokes" }
    }

    companion object {
        /** All there are: the ground, the post, the beam and the rope, then a head, a body, two arms and two legs. */
        const val STROKES = 10
    }
}

/** What a player draws with on a sheet of paper that is the board. */
@Serializable
@SerialName("pen")
data object Pen : Piece

/** A line in pen from one dot to the next of a dotted sheet, across it or else up it. */
@Serializable
@SerialName("line")
data class Line(val isAcross: Boolean) : Piece

/** The initial of a [seat]'s player, in what they have taken: a table writes the first letter of their name, or as many as tell it from the others' there. */
@Serializable
@SerialName("initial")
data class Initial(val seat: Seat) : Piece

/** A sheet of a pad, by its [number] among all that the game has used. It is drawn on with [pens] to choose from, of which the first is in hand to begin with, or else with a pencil. What is on it is a [Drawing], which is sent apart from the view. */
@Serializable
@SerialName("sketch")
data class Sketch(val number: Int, val pens: List<Dye> = emptyList()) : Piece

enum class PieceColor {
    WHITE,
    BLACK,
    RED,
    YELLOW,
    GRAY,
    BLUE,
    GREEN,
    ;

    /** As a player says it. */
    val word = capitalized(name)
}

/** The [name] of one of an enum as a word. */
fun capitalized(name: String) = name.lowercase().replaceFirstChar(Char::titlecase)

/** Shares out all of these among [hands], one at a time and in turn, so that the first few may get one more than the rest. */
fun <T> List<T>.dealtOut(hands: Int): List<List<T>> = List(hands) { hand -> filterIndexed { position, _ -> position % hands == hand } }
