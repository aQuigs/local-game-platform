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
            is LetterTile -> letter != null
            is OddDie -> face.isNotEmpty()
            is Portrait -> isUp && person != null
            is Soldier -> role != null
            is Card, is ColorCard, is PrintedCard, is PictureCard, is Deed, is Badge, is Phrase, is Headshot, is WordCard, is ScannedCard -> true
            is Die, is LetterDie, is Pig, is Domino, is NumberTile, is MahjongTile, is Triomino -> true
            is Checker, is Chessman, is Block, is Mark, is Token, is Coin, is CasinoChip, is Spoon, is Car, is Peg, is Spinner, is Arrow -> true
            is Written, is Gallows, is Sketch, is Pen, is Line, is Initial, is Pond, is Tube, is Stick, is SpringTray, is Disc, is Desk, is Yard, is Ring, is Maze, is Alley, is IceTray, is IceBlock, is Mat, is Monkeys, is BlockTower, is Lenses, is Hoops, is Lane, is Panel, is Prop, is Tiling, is Quilting, is Form, is Contraption, is ChainReaction, is TissueHoop, is Tweezers, is Filings, is FingerSpots, is Dartboard, is PoolTable, is PocketBoard, is PoolCue -> true
        }
}

/**
 * What every piece of a pile is, which can be told even from those whose faces are not seen. One that [isRolled] is so where it lies,
 * one that [isHinged] is flipped where it stands, and others move from pile to pile. One that [isCard] may be held, drawn and played, even beside a board.
 */
enum class PieceKind(val isRolled: Boolean = false, val isHinged: Boolean = false, val isCard: Boolean = false) {
    CARD(isCard = true),

    /** A [CARD] turned a quarter, as one lies that is printed so. */
    WIDE_CARD(isCard = true),

    DEED(isCard = true),
    DIE(isRolled = true),
    DOMINO,
    NUMBER_TILE,
    MAHJONG_TILE,
    TRIOMINO,
    CHECKER,
    FLAP(isHinged = true),
    PIG(isRolled = true),
    MARK,
    CHESSMAN,
    BLOCK,
    PORTRAIT(isHinged = true),

    /** All the portraits of one tray, seen from behind. */
    TRAY(isHinged = true),

    HEADSHOT(isCard = true),
    PHRASE(isCard = true),

    /** A phrase, or a printed card, that is wider than it is tall. */
    SLIP(isCard = true),

    /** A phrase on a strip of paper as wide as there is room for, one under another, to read or to pick from. */
    STRIP,

    TOKEN,

    /** Goes to become a part of what it is put on: a [Token] that is heard as it is put there, and not as it comes up or is part of that. */
    PART,

    /** Molded, and as large as its place on a board whatever the shape of that, as a ship: a [Token] whose picture fills that place, and which clicks into holes there. */
    MODEL,

    PICTURE_CARD(isCard = true),
    BADGE(isCard = true),
    COIN,
    SPOON,

    /** A little stone of glass. */
    GEM,

    /** A peg with a round head, by its color. */
    PIN,

    /** In a board with tracks of holes for them. */
    PEG,

    /** Put down on a sheet of paper. */
    PAPER,

    /** To draw on. */
    PAD,

    /** A [WordCard] lying on its own, as wide as there is room for, to read from. */
    WORD_CARD,

    /** Drawn in pen on a sheet of paper that is the board, where it lies, which it is never seen to fly to, and the pen, which goes from seat to seat without a sound. */
    INK,

    /** In a square tray, under a lid until their faces are seen. */
    LETTER_DIE(isRolled = true),

    STONE,

    /** To mark a space with, by its color. */
    CHIP,

    /** To bet with, by what it is worth. */
    CASINO_CHIP,

    SOLDIER,
    MARBLE,

    /** A marble of glass that light does not pass, glossy and one color all through. */
    OPAQUE_MARBLE,

    /** Of wood, on a rack or a board. */
    LETTER_TILE,

    /** Of ivory plastic, with a letter and no points. */
    IVORY_TILE,

    /** Unseen in a cloth bag, to be drawn from it. */
    BAG,

    /** Unseen in a zipped pouch that looks like a banana, to be drawn from it. */
    POUCH,

    /** With all that is in it. */
    POND,
    TUBE,
    SPRING_TRAY,

    /** Of painted wood, as those of a spring tray are. */
    DISC,

    /** Drawn by itself, as a pond is. */
    DESK,

    /** A court of its own, as a desk is. */
    RING,
    /** A board that is tilted to roll a ball along it, drawn by itself. */
    MAZE,

    /** A board of its own with two alleys, as a desk is. */
    ALLEY,

    /** A frame of ice with all that is in it and under it, drawn by itself, as a pond is. */
    ICE_TRAY,

    /** A toy of its own, drawn by itself: a heap of monkeys to pick up in a chain. */
    MONKEYS,

    /** A toy of its own, drawn by itself: wooden blocks laid across each other. */
    BLOCK_TOWER,

    /** A toy of its own with two courts and two hoops, as a yard is. */
    HOOPS,

    /** A long table or court to slide disks down, drawn by itself, as a desk is. */
    LANE,

    /** A toy of its own, drawn by itself: a face to give hair, with a magnet for each player. */
    FILINGS,

    /** Of plastic, with holes for pegs in its roof. */
    CAR,

    /** A numbered wheel, or an arrow, that is part of its board. */
    SPINNER(isRolled = true),

    /** Part of the set of a game show. */
    PANEL(isHinged = true),

    /** Of prizes, with its wedges in view. */
    WHEEL(isRolled = true),

    /** Part of it in which something moves. */
    PROP(isRolled = true),

    /** Drawn by itself, with all that is in it, as a pond is. */
    YARD,

    /** Drawn by itself, with the fingers on it, beside its spinner, whose arrow is rolled at each spin. */
    MAT(isRolled = true),

    /** A key of a machine, seen while that is set to what it is for: a [Token] as large as its place, which makes no sound of its own, since the machine is heard as it is pressed. */
    KEY,

    /** Of cardboard, held as a card is, and laid on a square of a board as large as that is: a [Token] turned as it says. */
    SQUARE_TILE(isCard = true),

    /** Thick and six-sided, laid edge to edge and on each other, with a corner at the top: a [Token]. */
    HEX_TILE,

    /** A section of a board, laid beside those already down as play goes on: a [Token] as large as its place, turned as it says, under all that lies on it. */
    SECTION,

    /** Drawn by itself, as a pond is. */
    LENSES,

    /** A board of squares with all that is laid on it and yet to be, drawn by itself. */
    TILING,

    /** Quilts sewn from patches out of a ring, and the board that says whose turn it is, drawn by itself. */
    QUILTING,

    /** A sheet to fill in with a keyboard, drawn by itself. */
    FORM,

    /** A machine that is set by hand and then goes off, drawn by itself, or in a cell of a board, as it is seen from above. */
    CONTRAPTION,

    /** A toy of its own, drawn by itself: a tissue in a hoop over a channel of marbles, and the tweezers that put them on it. */
    TISSUE_HOOP,

    /** Spots to keep a finger on, drawn by themselves with what they are on. */
    FINGER_SPOTS,

    /** A table with its balls and the cue that they are shot with, drawn by itself. */
    POOL_TABLE,

    /** A board with a pocket in each corner, its rings and the cue that they are shot with, drawn by itself. */
    POCKET_BOARD,

    /** A ball, a [Token] by the side of it that is up, which rolls where it lies to show another. */
    BALL,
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
 * is a [Rank] by its symbol, shown as on a poker die. One of any shape may have a picture on it, in its ink, as the numbers of a [DieShape.ROUNDED] one are.
 */
@Serializable
@SerialName("oddDie")
data class OddDie(val shape: DieShape, val color: Dye, val face: String = "", val ink: Dye? = null) : Piece {
    init {
        require(face.isEmpty() || face in pictures || if (shape.isSpotted || shape == DieShape.ROUNDED) Die.faces.any { "$it" == face } else face.length <= COLORS.length) { "A die cannot show $face" }
    }

    companion object {
        /** What a die of colors can show. */
        val colors = listOf(Dye.RED, Dye.YELLOW, Dye.GREEN, Dye.BLUE, Dye.WHITE, Dye.BLACK)

        /** The face of one that shows all of its [colors], as it does where it lies to be picked. */
        const val COLORS = "colors"

        /** Those of one with pictures on it: the longship of raiders, and in its ink the gate of a city, an eel and the steps of an escalator. */
        const val SHIP = "ship"
        const val GATE = "gate"
        const val EEL = "eel"
        const val STAIRS = "stairs"
        val pictures = setOf(SHIP, GATE, EEL, STAIRS)
    }

    val isPictured get() = face in pictures || shape == DieShape.ROUNDED && face.isNotEmpty()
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

    /** A wooden cube with round corners and a number painted on each side in its ink. */
    ROUNDED,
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

/** A tile with a [number] on it, or with none a joker. */
@Serializable
@SerialName("numberTile")
data class NumberTile(val color: TileColor, val number: Int? = null) : Piece {
    init {
        require(number == null || number in numbers) { "There is no $this" }
    }

    val isJoker: Boolean get() = number == null

    override fun toString() = "${color.name.lowercase()} ${number ?: "joker"}"

    companion object {
        val numbers = 1..13
    }
}

enum class TileColor { BLACK, RED, BLUE, ORANGE }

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

/** A three-sided tile with a number in each corner, clockwise from the one it points up with, or where it points down from the left of the two on top. */
@Serializable
@SerialName("triomino")
data class Triomino(val first: Int, val second: Int, val third: Int, val isUp: Boolean = true) : Piece {
    init {
        require(numbers.all { it in values }) { "There is no $this" }
    }

    val numbers: List<Int> get() = listOf(first, second, third)

    val points: Int get() = numbers.sum()

    val isTriple: Boolean get() = first == second && second == third

    /** The ways it can be turned. */
    val turns: List<Triomino> get() = listOf(this, copy(first = second, second = third, third = first), copy(first = third, second = first, third = second))

    override fun toString() = numbers.joinToString("-")

    companion object {
        val values = 0..5
    }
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

/** A soldier of a toy army, or whatever else is in it. One whose [role] is not known is seen from behind. The [lowIsBest] in an old set, whose marshal is a 1. */
@Serializable
@SerialName("soldier")
data class Soldier(val color: Dye, val role: SoldierRole? = null, val lowIsBest: Boolean = false) : Piece {
    val mark: String get() = role?.mark(lowIsBest).orEmpty()

    override fun seenAlsoAs(other: Piece?): Soldier = copy(role = role.takeIf { it == (other as? Soldier)?.role })
}

/** From the lowest up, with what has no number at either end. */
enum class SoldierRole {
    FLAG,
    SPY,
    SCOUT,
    MINER,
    SERGEANT,
    LIEUTENANT,
    CAPTAIN,
    MAJOR,
    COLONEL,
    GENERAL,
    MARSHAL,
    BOMB,
    CANNON,
    ;

    /** As a player says it. */
    val word = capitalized(name)

    /** As it is marked with its rank, if it has any: from a scout's 2 to the marshal's 10, or if the [lowIsBest], from 9 to 1. */
    fun mark(lowIsBest: Boolean): String = when (this) {
        FLAG, BOMB, CANNON -> ""
        SPY -> "S"
        else -> "${if (lowIsBest) BOMB.ordinal - ordinal else ordinal}"
    }
}

/** A die to stack into towers, or one as high as two, which is blank but for any [number] on its sides. */
@Serializable
@SerialName("block")
data class Block(val color: PieceColor, val isTall: Boolean = false, val number: Int? = null) : Piece

/** A card with a [person] on it. One that is in a [frame] can be flipped down, and then no longer [isUp]. One with nobody on it is seen from behind, as anyone may see it. */
@Serializable
@SerialName("portrait")
data class Portrait(val person: Person?, val frame: Frame? = null, val isUp: Boolean = true) : Piece {
    override fun seenAlsoAs(other: Piece?): Portrait? = takeIf { person == null || other != null }
}

/** A card with nothing on it but [words], and what may [lead] up to them in smaller print. On a strip that [isCrossed], they have a line through them. */
@Serializable
@SerialName("phrase")
data class Phrase(val words: String, val lead: String = "", val paper: Paper = Paper.POSTER, val isCrossed: Boolean = false) : Piece

/**
 * What words are printed on: in fat letters on white, as on a [POSTER], or in plain ones on a color. On one that [isPage] they are set from the left,
 * in white on [BLACK], under what leads up to them, whose last line is a heading over a rule. One that [isFramed] is the front of a small card, with what leads up to
 * them at its foot instead.
 */
enum class Paper(val isPage: Boolean = false, val isFramed: Boolean = false) {
    POSTER,
    ORANGE,
    YELLOW,
    GREEN,
    BLUE,
    RED,
    WHITE,
    CREAM(isPage = true),
    BLACK(isPage = true),

    /** An index card with lines on it, and one inked black, each written on with a marker. */
    RULED,
    INKED,

    /** In a pale frame with a flower in each corner, in one of orange scales, and in a purple one with leaves. */
    FLOWERED(isFramed = true),
    SCALES(isFramed = true),
    KELP(isFramed = true),
}

/**
 * The [picture] of somebody, by its place among those there are, over their [name]. A card of it has what is true of them printed
 * on it as their [traits], but a space on a board does not. Either may have an [aside] on how they answer.
 */
@Serializable
@SerialName("headshot")
data class Headshot(val picture: Int, val name: String, val aside: String = "", val traits: String? = null) : Piece

/**
 * The files of the pictures of [Token]s, each called as its sheet is, with so many pictures across and down. The first has what games
 * share, and any other is one game's own, so that its look is easy to replace. Each piece is so much of the [breadth] of its picture, which is how far apart those side by side on a board stand.
 * Pieces lie on a card of a sheet at its [spots]. The file of one that [isDrawn] is an SVG. The pictures of [solid] pieces,
 * as of wood, are always over those of what lies flat on the same board, those of one that [hangs] sway from the top of their picture, and swing as it becomes another, and those that show another side as they are turned have pictures of [sides].
 */
enum class TokenSheet(
    val columns: Int, val rows: Int = 1, val breadth: Float = 1f, val spots: Spots? = null, val isDrawn: Boolean = false, val hangs: Boolean = false, solid: Iterable<Int> = emptyList(), sides: List<Sides> = emptyList(),
) {
    TOKENS(6, 15),
    CHUTESPAWNS(4),
    CANDYPAWNS(4),

    /** What says whether a point is on, and then that it is off. */
    PUCK(2),

    /** Each in the hole that it stands in, as those of a [PrintedBoard.POPPER] are. */
    POPPEGS(4),

    /** Ships, each lying across and then down, from nearly straight above and then from the side, then pegs and the cross over a ship that is sunk. */
    FLEET(5, 5),

    /** A pawn and then a flag for each kingdom, the three keys, Pegasus and the Dragon. The base of a pawn is two thirds as wide as its picture. */
    DARKTOWERPAWNS(5, 3, breadth = 0.66f),

    /** The keys of a [PrintedBoard.TOWERPAD], each lit. */
    TOWERKEYS(3, 4),

    /** A pawn in each color of a [PrintedBoard.BALDERDASH], and in four more for the players that its box has none for. */
    BALDERDASHPAWNS(10),

    /** The sections of the island in Quest for Makuta, each around its middle with room to turn, Makuta's own and the start last. */
    MAKUTASECTIONS(5, 4),

    /** Its tokens, each kind's faces and then their back, the locks and theirs, and the temple seen from above. */
    MAKUTATOKENS(8, 7),

    /** A Toa on each of its pawns, whose stand is three fifths as wide as its picture. */
    MAKUTAPAWNS(6, breadth = 0.6f),

    /** Each Toa's card on its side, its name down the right: spaces for four Kanohi along its top, two Turaga in the middle and three keys along its foot, and more below its name. */
    MAKUTACARDS(
        6,
        spots = Spots(
            tall = 0.58f,
            spaces = listOf(0.17f, 0.33f, 0.5f, 0.67f).map { it to 0.19f } + listOf(0.17f, 0.33f).map { it to 0.5f } + listOf(0.17f, 0.33f, 0.5f).map { it to 0.81f },
            space = 0.137f,
            aside = 0.86f to 0.78f,
        ),
    ),

    /** The hexes of the island of Catan: forest, pasture, fields, hills, mountains and desert. */
    CATANTILES(6),

    /**
     * Its number tokens from 2 to 12, the robber, the harbors for any 3:1 and then 2:1 of brick, lumber, wool, grain and ore, each as the frame draws
     * most of them and then the other way round, a road, a settlement and a city in red, blue, white, orange, green and brown, and the stones that mark
     * paired players 1 and 2. Then each road as it lies on the other sides of a hex, and what has fallen over.
     */
    CATANTOKENS(7, 13, isDrawn = true, solid = (23..40) + 10, sides = listOf(Sides(49, 23..38 step 3, 30..150 step 30), Sides(79, (24..40).filter { it % 3 != 2 }, listOf(90)))),

    /** A round wooden pawn in each color of a [PrintedBoard.PARCHEESI], seen from above, with room around it for its shadow. */
    PARCHEESIPAWNS(4, breadth = 0.84f),

    /** The hexes of the maps of Catan's Seafarers, with a side at the top: the same six, gold, sea and one yet to be found. */
    SEAFARERTILES(9),

    /**
     * Its ships in red, blue, white, orange, green and brown, the pirate, the piers of a harbor, a chit worth a point, and what marks a corner of a map: a
     * purple and a brown square, a warning, and a circle in each color, and then those ships on their sides, as warships. Then both along the other sides of a hex.
     */
    SEAFARERTOKENS(9, 10, isDrawn = true, solid = (0..6) + (18..23), sides = listOf(Sides(27, (0..5) + (18..23), listOf(-60, -30, 30, 60, 90)))),

    /** The cards of its wonders: the cathedral, the great bridge and wall, the monument and the theater. */
    WONDERCARDS(5),

    /** What the squares of a [SlideBoard] show: cash, Whammies, what moves the light and prizes, and last the bulbs around a lit one. */
    SHOWSLIDES(10, 8),

    /** The name of the show as it is lit up in the middle of its board. */
    PRESSYOURLUCK(1),

    /**
     * The pieces of Catan's Cities & Knights: in red, blue, white, orange, green and brown, a basic, a strong and a mighty knight, each inactive and then
     * active, and a city wall, and then the metropolis, the merchant and the barbarians' ship.
     */
    KNIGHTTOKENS(9, 5, isDrawn = true, solid = 0..44),

    /** What each of the five levels costs of trade, of politics and of science there. */
    IMPROVEMENTS(5, 3),

    /** The hexes that only Catan's Traders & Barbarians has: the lake, and the one that comes with 5 and 6 players. */
    TRADERTILES(2),

    /**
     * Its pieces: a fishing ground, as it lies above its corner, the numbers of those, 4, 5, 6, 8, 9 and 10, the tokens of 1, 2 and 3 fish and what those look
     * like from behind, and the old boot.
     */
    TRADERTOKENS(9, 2),

    /** What 2, 3, 4, 5 and 7 fish are good for there. */
    FISHCARDS(5),

    /** The hexes with a river there, as its tile has them from its mouth on: one through four of them, one through three, and the one that comes with 5 and 6 players. */
    RIVERTILES(5, 2),

    /** A bridge in red, blue, white, orange, green and brown, a coin, and the tiles of the Wealthiest and the Poor Settler, and then each bridge along the other sides of a hex. */
    RIVERTOKENS(9, 5, isDrawn = true, solid = 0..5, sides = listOf(Sides(9, 0..5, 30..150 step 30))),

    /** The hexes there that knights ride out from, the second of which comes with 5 and 6 players. */
    CASTLES(2),

    /** A knight in red, blue, white, orange, green and brown, a barbarian, and a number that is turned over. */
    INVASIONTOKENS(8, breadth = 0.65f, isDrawn = true, solid = 0..6),

    /** The hexes there that wagons go to: a castle, a quarry and a glassworks on the coast, and those with a path to every corner, that come with 5 and 6 players. */
    TRADEHEXES(3, rows = 2),

    /** A wagon in red, blue, white, orange, green and brown, what they carry, which is tools, sand, marble and glass, and any of that once it is delivered. */
    WAGONTOKENS(11, breadth = 0.65f, isDrawn = true, solid = 0..5),

    /** What a craps dealer covers each number with that All Small or All Tall is on, once it came up: 2 to 6 and then 8 to 12. */
    LAMMERS(10),

    /** The hex there that caravans come from, with arrows to its upper corners and its lowest. */
    OASIS(1),

    /** A camel there that faces right, and one that faces left. */
    CAMELS(2, isDrawn = true, solid = 0..1),

    /** The number of a horse on its color, as on the cloth under its saddle. */
    SADDLECLOTHS(8),

    /** The hexes that only Catan's Explorers & Pirates has, with a side at the top: one yet to be found in the north, one in the south, a gold field, the
     * fish shoals 1 to 6, the villages of Swift Voyage, of Fast Gold and of Pirate Bonus by a 5 and by a 4, and the Council of Catan. */
    EXPLORERTILES(7, 2),

    /**
     * Its pieces, each in red, blue, white, orange, green and brown: a ship and then a harbor settlement, each empty, with a settler, with a crew and with two,
     * a settler, a crew, a pirate ship and what marks how far a seat has come, and then the lair of pirates, the cards of whoever has done the most of each mission, a fish haul and a spice sack,
     * and in each color again a ship and then a harbor settlement with a haul, with a sack, with two and with a crew and a sack.
     */
    EXPLORERTOKENS(12, 11, isDrawn = true, solid = (0..71) + (76..125)),

    /** The cards of the missions there, with the start and the steps of each in two rows: those of the pirates, of the fish and of the spices. */
    MISSIONS(3),

    /** The keys on the deck of a [PrintedBoard.OCEAN_MAGIC]: what can be bet, and each of those lit, the same with Bubble Boost, and the bar that spins or stops the reels. */
    OCEANBETS(5, 2, isDrawn = true),
    OCEANBOOSTS(5, 2, isDrawn = true),
    OCEANBARS(1, 2, isDrawn = true),

    /** The same on that of a [PrintedBoard.CASH_MACHINE] and a [PrintedBoard.GREEN_MACHINE]: what can be bet, each of those lit, and what spins or stops the reels. */
    CASHKEYS(3, 2, isDrawn = true),
    CASHBARS(1, 2, isDrawn = true),
    GREENKEYS(5, 2, isDrawn = true),
    GREENBARS(1, 2),

    /** The same on that of a [PrintedBoard.TRIPLE_RED_HOT], whose bar also starts its free games, and goes on to the next of those. */
    REDHOTKEYS(5, 2, isDrawn = true),
    REDHOTBARS(1, 4, isDrawn = true),

    /** A mouse in each color of a [PrintedBoard.MOUSETRAP], seen from above, and then a cheese. */
    MOUSETRAPMICE(5, breadth = 0.8f),

    /** The parts of its [Contraption] as they come out of the box, by their numbers. */
    MOUSETRAPPARTS(6, 4),

    /** The tokens of Hanabi: for a clue still to be given and for one that has been, and for a storm that holds off and one that has broken. */
    HANABITOKENS(4),

    /** The 36 racers of Magical Athlete, each standing in the middle of the foot of its picture, which is as tall as the tallest of them. */
    MAGICALATHLETES(6, 6, breadth = 0.5f),

    /** What they win there: gold for 3, 4 and 5 points, and silver for 1, 2 and 3. */
    MAGICALCHIPS(3, 2),

    /** A poker chip with a star, which lies in front of whoever goes first. */
    FIRSTCHIP(1),

    /** Who leads each kind of civilization in We're Doomed!, on a card on its side, with a corner for the coin of whoever goes first. */
    CIVILIZATIONS(5, spots = Spots(tall = 0.584f, spaces = listOf(0.88f to 0.8f), space = 0.21f, aside = 0.88f to 0.8f), isDrawn = true),

    /** Its tokens, a Resource and Influence, the coin of whoever goes first and the bags that both are in, and then its hourglass, from when it has run out to when it is turned, and the button of some of its cards, up and pressed. */
    DOOMEDTOKENS(5, 6, isDrawn = true),

    /** The rows of its action cards, and the same as whoever is best at each has it. */
    DOOMEDACTIONS(1, 10, isDrawn = true),

    /** Its open box, from above, for what goes into the Project. */
    DOOMEDBOX(1, isDrawn = true),

    /** What the two teams of CharDee MacDennis have on its [PrintedBoard.PLANK]: each standing, in a kennel, cracked and smashed. */
    CHARDEEDOLLS(4, 2, breadth = 0.5f),

    /** What goes into a cake: flour, sugar, butter, raw eggs, oil and frosting. */
    CAKEINGREDIENTS(3, 2),

    /** The heads and the tails of a coin. */
    FLIPPEDCOIN(2),

    /** A globe that turns 15 degrees to the east from each to the next, the first with the meridian of Greenwich in front. */
    GLOBE(6, 4),

    /** What a [PrintedBoard.BROKEN_BOTTLE] is in, each as large as its picture. */
    BOTTLESHARDS(3, 2),

    /** The path tiles of Tsuro, their back and the dragon tile. */
    TSUROTILES(8, 5),

    /** Its stones, each a dragon carved in another color, standing in the middle of the foot of its picture. */
    TSUROSTONES(8, breadth = 0.7f, solid = 0..7),

    /** Ten puppets of a [PrintedBoard.THEATER], each hanging by two strings, then by one, and then as a ghost with none. */
    PUPPETS(10, 3, hangs = true),

    /** Props of a stage, from a candle to a pocket watch. */
    STAGEPROPS(8, 2),

    /** Four ropes in a tangle, with a sandbag at the end of one. */
    ROPETANGLES(3, 4),

    /** The Answer Box of Whosit?, closed and open, and then what lies in one side of it, with one chip to five. */
    ANSWERBOX(4, 2, isDrawn = true),

    /** A chip for it, and the same as it stands in the slot for yes and in the one for no. */
    ANSWERCHIPS(3, isDrawn = true),

    /** The tiles of Hive: a queen bee, a spider, a beetle, a grasshopper, an ant, a mosquito, a ladybug and a pillbug, on white and then on black. */
    HIVETILES(8, 2, isDrawn = true),

    /** A golf tee in blue, white, yellow and orange: as it stands in a hole, as it is pulled out of that, and as it lies with its head to the right and to the left. */
    GOLFTEES(4, 4, isDrawn = true),

    /** The balls of Rolit with each of their colors up, as those go around its board. */
    ROLIT(4, isDrawn = true),

    /** The flags of four armies, each to stand on a soldier that has it. */
    ARMYFLAGS(4, isDrawn = true),

    /** What lies on a [PrintedBoard.EELS], each around the middle of its picture with room to turn, from its low end at the left: an escalator seen from above, an eel, the one that says that you lose, and the long one. */
    EELSANDESCALATORS(4, isDrawn = true),

    /** Its pawns, each a little cardboard sailor on a clear stand. */
    SAILORPAWNS(10, breadth = 0.62f, isDrawn = true, solid = 0..9),
    ;

    /** The [Token.picture] of each of its pieces as it is turned so many degrees clockwise, for those that have one. */
    val turned: Map<Pair<Int, Int>, Int> = buildMap {
        for (each in sides) for ((at, side) in each.pieces.flatMap { piece -> each.turns.map { picture(piece) to it } }.withIndex()) put(side, picture(each.first + at))
    }

    /** The [Token.picture] of each of its solid pieces. */
    val solids: Set<Int> = solid.mapTo(mutableSetOf(), ::picture)

    /** How many pictures wide so many are, side by side. */
    fun wide(count: Int) = 1 + (count - 1) * breadth

    /** The [Token.picture] at [index] of this sheet. */
    fun picture(index: Int) = ordinal * ROOM + index

    companion object {
        /** How many numbers each sheet has for its pictures. */
        const val ROOM = 1000
    }
}

/** The pictures from [first] on of a sheet: of each of its solid [pieces] at every one of these [turns], in degrees, since such a one looks different from each side. */
class Sides(val first: Int, val pieces: Iterable<Int>, val turns: Iterable<Int>)

/**
 * Where pieces lie on a card [tall] times as tall as it is wide: on [spaces] printed for them, each the middle of one across and down it,
 * in parts of its width and height, each a [space] of its width wide. Any more lie [aside] from them, each a little below the one before.
 */
class Spots(val tall: Float, val spaces: List<Pair<Float, Float>>, val space: Float, private val aside: Pair<Float, Float>) {
    /** The middle of a piece at [place]: on a space printed for it, or past them, as one held over before it is given up. */
    fun at(place: Int) = spaces.getOrElse(place) { aside.first to aside.second + (place - spaces.size) * space / tall / 3 }

    /** With the card turned a quarter counterclockwise, which stands one upright that is printed on its side. */
    val upright: Spots get() = Spots(1 / tall, spaces.map { it.upright }, space / tall, aside.upright)

    private val Pair<Float, Float>.upright get() = second to 1 - first
}

/**
 * A small thing that stands on a board, as its [picture] by its place among those there are, turned so many degrees clockwise. One that
 * was thrown down there, or put in a slot, has another picture for while it is [held], as by the hand that moves it. One that only some may look at is the [back] it shows the rest.
 */
@Serializable
@SerialName("token")
data class Token(val picture: Int, val name: String, val turn: Int = 0, val held: Int? = null, val back: Token? = null) : Piece {
    /** Unless it is one that this device does not know of. */
    val sheet: TokenSheet? get() = TokenSheet.entries.getOrNull(picture / TokenSheet.ROOM)

    val isSolid: Boolean get() = sheet?.solids?.contains(picture) == true

    /** As the picture of it that is to be shown and how far that is turned, which is not at all where its sheet has it from that side. */
    val asSeen: Token get() = sheet?.turned?.get(picture to turn)?.let { copy(picture = it, turn = 0) } ?: this

    override fun seenAlsoAs(other: Piece?): Piece? = if (other == this) this else back ?: super.seenAlsoAs(other)
}

/** As it is seen while its player has picked it, or moves it on a board. */
val Piece.inHand: Piece get() = if (this is Token && held != null) copy(picture = held, held = null) else this

/** As it lies once its player has turned it so many degrees clockwise, if at all. */
fun Piece.turned(by: Int?): Piece = if (this is Token && by != null) copy(turn = (turn + by) % 360) else this

/** A car with its [riders], the driver first, which heads so many degrees clockwise from straight up. */
@Serializable
@SerialName("car")
data class Car(val color: Dye, val riders: List<Rider> = emptyList(), val heading: Int = 0) : Piece

/** A person, as a peg of one color or the other. */
enum class Rider { PINK, BLUE }

/** A wheel of numbers that has come to rest at [number]. */
@Serializable
@SerialName("spinner")
data class Spinner(val number: Int) : Piece {
    init {
        require(number in numbers) { "A spinner has no $number" }
    }

    companion object {
        val numbers = 1..10
    }
}

/** The arrow of a spinner, which has come to rest so many [degrees] clockwise from straight up, where it points at what is printed there [on] its card. */
@Serializable
@SerialName("arrow")
data class Arrow(val degrees: Int, val on: String) : Piece

/** A card with a [picture] on it, by its place among those there are, under its [name]. */
@Serializable
@SerialName("pictureCard")
data class PictureCard(val picture: Int, val name: String) : Piece

/** A card with a [word] on it that stands for an [agent], which only some may know. */
@Serializable
@SerialName("badge")
data class Badge(val word: String, val agent: Agent? = null) : Piece

enum class Agent { RED, BLUE, BYSTANDER, ASSASSIN }

/** One of many alike. */
@Serializable
@SerialName("coin")
data object Coin : Piece

/** One of many that are [worth] as much, in a casino's colors. */
@Serializable
@SerialName("casinoChip")
data class CasinoChip(val worth: Int) : Piece

/** Of steel, for tea. */
@Serializable
@SerialName("spoon")
data object Spoon : Piece

/** A stand for a card, by the color of the card, in a [tray] of the same. */
enum class Frame(val tray: Shade) {
    RED(Shade.RED_TRAY),
    BLUE(Shade.BLUE_TRAY),
}

/** Whoever there is a portrait of, as [BoardPictures.portraits] has it: the 24 whom Guess Who is sold with, then those drawn for the app. */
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

    ABBY,
    AISHA,
    AMARA,
    AMIR,
    ANGUS,
    ARCHIE,
    ARJUN,
    BARRY,
    BASIL,
    BELLA,
    BORIS,
    BRENDA,
    BRUNO,
    CARLOS,
    CARMEN,
    CHESTER,
    CHLOE,
    CLYDE,
    COCO,
    CORA,
    DAISY,
    DAMIEN,
    DEXTER,
    DIANA,
    DIEGO,
    DUNCAN,
    EARL,
    EDNA,
    ELVIS,
    ERNIE,
    FARAH,
    FELIX,
    FINN,
    FIONA,
    FLORA,
    FLOYD,
    FRANCO,
    GINA,
    GRACE,
    GUS,
    HANA,
    HAZEL,
    HUGO,
    IGOR,
    INGRID,
    IRIS,
    IVAN,
    JACK,
    JADE,
    JAMAL,
    JANET,
    JENNY,
    JINX,
    KATE,
    KENT,
    KEVIN,
    KIRA,
    KITTY,
    KOFI,
    LAYLA,
    LENA,
    LEO,
    LILY,
    LOLA,
    LOUIS,
    LUCY,
    MABEL,
    MARCUS,
    MAYA,
    MEI,
    MERLIN,
    MILO,
    MONA,
    NADIA,
    NICK,
    NORA,
    OLIVE,
    OSCAR,
    PEARL,
    PENNY,
    RAJ,
    ROCKY,
    ROSA,
    RUBY,
    RUSTY,
    SHADOW,
    SOFIA,
    STAN,
    STELLA,
    TESS,
    THEO,
    TOBY,
    TUT,
    VERA,
    VICTOR,
    WANDA,
    WINSTON,
    ZACK,
    ZIGGY,
    ZOE,
    ;

    /** As a player says it. */
    val word = capitalized(name)
}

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

/** A sheet of a pad that is bound in a [color], by its [number] among all that the game has used. It is drawn on with [pens] to choose from, of which the first is in hand to begin with, or else with a pencil. What is on it is a [Drawing], which is sent apart from the view. */
@Serializable
@SerialName("sketch")
data class Sketch(override val number: Int, val color: PieceColor? = null, val pens: List<Dye> = emptyList()) : Piece, DrawnOn

/**
 * Iron filings under the clear lid of a card with a bald man's face, by its [number] among all that the game has used, which everyone draws on at once with
 * a magnet of their own. What the magnets do is a [Drawing], which is sent apart from the view, and [Grooming] works out where it leaves the filings.
 */
@Serializable
@SerialName("filings")
data class Filings(override val number: Int) : Piece, DrawnOn {
    override val isByAll: Boolean get() = true
}

/** What a [Drawing] is on, by its [number]: the only one there is that seats draw on alone, or one that [isByAll] of them at once. */
interface DrawnOn {
    val number: Int

    val isByAll: Boolean get() = false
}

/** A card of words to choose from, each on a line of its own, of which the one to use is [at] that place, if any is yet. */
@Serializable
@SerialName("wordCard")
data class WordCard(val lines: List<WordLine>, val at: Int) : Piece

/** A [word] on a band of [color], after a [mark] for what kind it is. */
@Serializable
data class WordLine(val mark: String, val color: Dye, val word: String)

/** A die with a letter on top, or two, so many quarter [turns] around. */
@Serializable
@SerialName("letterDie")
data class LetterDie(val letters: String, val turns: Int) : Piece {
    init {
        require(letters.length in 1..2 && letters.all { it in Move.Write.LETTERS } && turns in 0..3) { "No die shows $letters turned $turns times" }
    }
}

/**
 * A round pond in a square board, whose [heads] reach in from the middles of its sides, clockwise from the bottom, for the [marbles] that
 * roll in it or lie on the board around it. Each is always in the same place in the list. [strikes] counts how often two marbles have been
 * heard to hit each other, and [eaten] how many the heads have got. It has the [look] of what its game is played with.
 */
@Serializable
@SerialName("pond")
data class Pond(val marbles: List<Marble>, val heads: List<Head>, val strikes: Int = 0, val eaten: Int = 0, val look: PondLook = PondLook.HIPPOS) : Piece {
    /** In thousandths of the board from its middle. */
    @Serializable
    data class Marble(val x: Int, val y: Int, val isGold: Boolean = false)

    /** Whose it is, if anyone's, how far out it is, in thousandths too, and whether it is over the marbles. */
    @Serializable
    data class Head(val seat: Seat? = null, val reach: Int = 0, val isUp: Boolean = false)
}

/** What eats in a [Pond] and what it eats: hippos and marbles, or people and grapes out of a bowl. */
enum class PondLook { HIPPOS, GRAPES }

/** A tile that is worth so many [points], with a [letter] on it unless it is blank. A blank one that stands for a letter is worth none. */
@Serializable
@SerialName("letterTile")
data class LetterTile(val letter: Char?, val points: Int) : Piece {
    init {
        require((letter == null || letter in Move.Write.LETTERS) && points in 0..10) { "No tile has $letter for $points" }
    }

    companion object {
        val BLANK = LetterTile(null, points = 0)
    }
}

/** So many tiles of each letter, as in "A9 B2", worth [points]. */
fun letterTiles(counts: String, points: Int = 0): List<LetterTile> = counts.split(' ').flatMap { each -> List(each.drop(1).toInt()) { LetterTile(each.first(), points) } }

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
