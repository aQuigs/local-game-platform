package com.sqftware.gamenight.table

import com.sqftware.gamenight.exact.hypot
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonIgnoreUnknownKeys

@Serializable
data class PileId(val name: String, val seat: Seat? = null)

enum class PileLayout {
    /** Squared up, so only the top piece and how many lie under it matter. */
    STACK,

    /** Thrown one on another, so that the last few show. */
    HEAP,

    /** A handful, of which the last several show. */
    LOOSE,

    /** Side by side, with every piece showing. */
    ROW,

    /** Side by side and touching, as a set that tiles are added to. Those that no seat owns have the middle of the table. */
    JOINED,

    /** Side by side and apart, so that any one piece can be picked out: a hand, or pieces laid out to choose from. */
    SPREAD,

    /** Side by side on a board, one of each that there are always more of, or as many as its counts say. The one picked stays so, however often it is played, until its player touches it again or picks another, unless they are counted. */
    SUPPLY,

    /**
     * End to end, as dominoes lie. To the left or right of a domino, which lies across if it is a double, it turns back at the table's edge, as it does up
     * or down from one with others on both sides. Otherwise it is the only one its owner has, but for any [branches][PilePlace.Branch] of it, and lies straight in a row with them, where what shows is how it ends.
     */
    CHAIN,

    /** One past another from the nearer edge of a board, in a [PilePlace.Cell] long enough for a few. */
    COLUMN,

    /**
     * Each on the one before, so that its rank shows, down a [PilePlace.Cell] of the table itself, or along one that is wider than it is long.
     * One that is moved takes those that lie on it along.
     */
    FAN,

    /** Out of the way: pieces that have left play, where all that matters is how many. Only for a pile no seat owns, so far. */
    ASIDE,
}

/** These as the table tells them to [seat]: what it shares with its [partners] is said once, of the seat. [TableView.factsWithPartners] undoes that. */
fun List<Fact>.saidOnce(seat: Seat, partners: Set<Seat>): List<Fact> = map { if (seat in it.seats) it.copy(seats = it.seats - partners) else it }

/** Which way one pile lies from another: so far to the right and so far down. */
enum class Direction(val x: Int, val y: Int) {
    UP(0, -1),
    UP_RIGHT(1, -1),
    RIGHT(1, 0),
    DOWN_RIGHT(1, 1),
    DOWN(0, 1),
    DOWN_LEFT(-1, 1),
    LEFT(-1, 0),
    UP_LEFT(-1, -1);

    /** Straight up or down. */
    val isUpright: Boolean get() = x == 0
}

/** Where a seat's pile lies. One nobody owns lies in the middle of the table, whether or not this says so. */
@Serializable
sealed interface PilePlace {
    @Serializable
    @SerialName("seat")
    data object AtSeat : PilePlace

    /** In the middle of the table, in front of its seat. Where every seat has one, they are kept in view rather than in a row that scrolls, so a game has them there from start to end or not at all. */
    @Serializable
    @SerialName("middle")
    data object InMiddle : PilePlace

    /** For a pile everyone plays to, so one whose id has no seat: in the middle of the table, over the name of the [seat] whose it is. */
    @Serializable
    @SerialName("owned")
    data class Owned(val seat: Seat) : PilePlace

    /** On [pile], which is the same seat's, place for place: its first piece on that pile's first, and so on. */
    @Serializable
    @SerialName("over")
    data class Over(val pile: PileId) : PilePlace

    /** Out from [pile], which has the same owner, with its pieces turned along the line between the two: sideways beside it, and aslant off its corners. */
    @Serializable
    @SerialName("around")
    data class Around(val pile: PileId, val direction: Direction) : PilePlace

    /** On from the end of [pile], a [PileLayout.CHAIN] with the same owner, as one of those that it parts into there. That end stays in sight until each has a piece. */
    @Serializable
    @SerialName("branch")
    data class Branch(val pile: PileId) : PilePlace

    /**
     * On the table's board, which is as large as its cells make it: so many across and so many down, as it lies in front of the
     * seat whose view it is. One that takes up several [columns] or [rows] of those is at the first of each, and a [PileLayout.ROW]
     * has all of its row, as dice thrown onto the board. A [PileLayout.SPREAD] has its pieces side by side in rows. A heavy line parts it from those in another [part] of the board.
     * A [turn] is so many degrees clockwise about its middle, as of what was thrown down. Such a pile lies over all that have none, and over those like it before it.
     */
    // A game paused by the full app has more of it, which says nothing in any game here
    @OptIn(ExperimentalSerializationApi::class)
    @JsonIgnoreUnknownKeys
    @Serializable
    @SerialName("cell")
    data class Cell(val column: Int, val row: Int, val shade: Shade = Shade.PLAIN, val columns: Int = 1, val rows: Int = 1, val part: Int = 0, val turn: Int = 0) : PilePlace {
        val isUpright: Boolean get() = shade == Shade.HOLES
        val isTriangle: Boolean get() = shade == Shade.TRIANGLE_UP || shade == Shade.TRIANGLE_DOWN

        /** Its middle, so many cells across and down the board. */
        val middle: Pair<Double, Double> get() = column + columns / 2.0 to row + rows / 2.0
    }
}

/** How a cell of a board is marked out from those beside it. One that is [PLAIN] is no part of the pattern, as the bar and the tray of a backgammon board. */
enum class Shade {
    PLAIN,
    LIGHT,
    DARK,

    /** All alike, with lines between them, and a dot two squares in from each corner of a board of eight. */
    FELT,

    /** On a board that stands upright, with a hole in each of its rows through which to see what was dropped into it. */
    HOLES,

    /** With nothing of its own to see, as a space of a [PrintedBoard] is. Where all are, there is no board, and what lies there is laid out on the table. */
    BARE,

    /** As a [BARE] one, but on a [PrintedBoard] whose outlines are known: a space is lit and touched as it is printed, in place of a ring around anything there. */
    OUTLINED,

    /** Where cards to choose from are laid out, in place of the board and all that is on it. */
    CHOICE,

    /** A square of a sheet of paper between four dots, two cells each way. The sheet has a dot at every other corner of its cells, from one cell in. */
    DOTTED,

    /**
     * On the same sheet, two cells each way around the middle of the line between two dots, cut to a diamond with those dots at two of its corners.
     * So it takes half of each square on either side, and a touch there comes to the line nearest it.
     */
    BETWEEN_DOTS,

    /** Hollows carved in wood, for a heap in each. */
    PIT,

    /** On a wooden board, where two lines cross. */
    CROSSING,

    /** On a wooden board, a hollow for one marble. */
    DIMPLE,

    /** A triangle on the table itself, two columns wide, over half of those beside it. */
    TRIANGLE_UP,
    TRIANGLE_DOWN,
}

/**
 * A board with a picture printed on all of it, so many cells across and down, of which only those in use need be piles. Where that has bare table in it too,
 * it is not [isFramed]. The pieces that are moved about it are at most as wide as leaves room for so many [abreast]. A hand under one that [isSteady] keeps one height, for the board to stay where
 * it is: it is wide enough to leave some to spare on a phone held upright, or its game's hands grow and shrink all the time. The file of one that [isDrawn]
 * is an SVG. One that [repeats] another has the print of that, so many rows [lower], and more bare table or some print of its own over it. It may be
 * [without] some of the rows of that, which those above and under them close up on, and as much narrower on either side. It has as many [sides] for a seat to look at it
 * from, each a turn on from the one before.
 */
enum class PrintedBoard(val columns: Int, val rows: Int, val isFramed: Boolean = true, val abreast: Int = 12, val isSteady: Boolean = columns > rows, val isDrawn: Boolean = false, val repeats: PrintedBoard? = null, val lower: Int = 0, val without: IntRange = IntRange.EMPTY, val sides: Int = 4) {
    /** Three clear shelves over one another, seen from in front and above, each with nine hollows for marbles. */
    SHELVES(200, 290, isFramed = false, abreast = 8, isDrawn = true),

    /** Three such sets side by side, seen from higher up, with a stud in the hollow in the very middle. */
    SHELF_SETS(300, 282, isFramed = false, abreast = 15, isDrawn = true),

    /** A stage with its manager at the back of it, over the front of that for what is hung there to read, and the same lit in red. */
    THEATER(120, 137, isFramed = false, isSteady = true),
    THEATER_RED(120, 137, isFramed = false, isSteady = true),

    /** Likewise with its lamp out, and with the way out at the end of ten numbered boards. */
    THEATER_DARK(120, 137, isFramed = false, isSteady = true),
    THEATER_DOOR(120, 137, isFramed = false, isSteady = true),

    /** Three halves of a chessboard joined into a hexagon, with bare table over and under it. */
    CHESS_FOR_THREE(200, 200, isFramed = false, abreast = 17, isDrawn = true, sides = 3),

    /** A chessboard with three more rows on each side of it. */
    CHESS_FOR_FOUR(200, 200, isFramed = false, abreast = 15, isDrawn = true),
}

/** Where something lies on a picture of a board, which shows through. */
fun bare(column: Int, row: Int, columns: Int, rows: Int) = PilePlace.Cell(column, row, Shade.BARE, columns, rows)

/** In how many rows [count] places stand where they are too many for one: in two, or in more where those would be too narrow to read. */
fun rowsFor(count: Int): Int = maxOf(2, (count - 1) / 10 + 1)

/** In those rows, the place of one in this one, [at] so many from the first of [count], as large as leaves room for all. */
fun PilePlace.Cell.standing(at: Int, count: Int): PilePlace.Cell {
    val abreast = (count - 1) / rowsFor(count) + 1
    val (wide, high) = columns / abreast to rows / rowsFor(count)
    val left = column + (columns - wide * abreast) / 2

    return bare(left + at % abreast * wide, row + at / abreast * high, wide, high)
}

/** Why a place in a pile is to be looked at. */
enum class Glow {
    /** The last move went from there or to there, for a player who looked away. */
    MOVED,

    /** What lies there is under attack, and has to be seen to. */
    THREATENED,

    /** What lies there is part of what won, be it the game or a part of it. */
    WON,
}

/**
 * A pile of one [kind] of piece as one seat sees it: a piece it may not see is null, so a view holds no more than its seat
 * should know. [gaps] are the places along a row, counted from 0, that pieces have left empty. [chips] are
 * what marks it, by what each is worth, from the bottom. [faded] are the positions of those to look past, as dice that
 * are no part of what was bid. [rolls] are how often each of its dice has been rolled, which tells one just rolled from one
 * that was kept, whatever they show. [counts] are how many alike lie at each of its positions, which is told where that is not one, and always on a board. [tally] is what it comes to so far, which is shown large beside it, or the word that is shown among letter dice. [glow] is why to look at any
 * of its positions, where an empty cell of a board has the first. [secret] is what its seat sees in place of [pieces] while it
 * peeks, where there is more to see: on the device's screen those lie as anyone nearby may see them. [deck] is what its cards are of, where
 * that is not the table's. [turned] is how pieces of the seat's hand would lie on it, by their positions there, where that is not as they are held.
 * Where it [playsAtTouch], a touch on a piece that can go only one way, alone, sends it there, or one of those alike there, with no button to press.
 * [via] are the cells of a board that its piece has just come by, in order, on its way here: it is seen to [glide] along them, as a marble that hops.
 * [picked] are the positions that start out picked for whoever can play them, who may put back any but the last.
 * [sideways] are the positions of the cards that lie turned a quarter in their places, as those that have been used, and [counters] how many counters lie on those that have any.
 * [sources] are the piles that what comes to it is seen to come from, though they keep what they have: a piece like its own, or what they say, as "+1", which goes on to its die and turns that into another. Off a board, it is [cameFrom].
 * [tags] are what has been told of those at these positions, whoever sees them. A phone that is passed around shows the others only what everyone has been told.
 * One that [tellsSize] says how many there are to whoever holds it too, as a hand that has to come to so many.
 * Where it [isNumbered], each place along its row says which it is, from 1st on, and an empty one is outlined for what is yet to come there.
 * Where it [isHandled], it is a hand of cards that lies as its holder puts it, which everyone sees them do, as [Snapshot.handled] says.
 * Everyone is then kept in view, so a game says it from start to end, of an empty hand too.
 */
@Serializable
data class PileView(
    val id: PileId,
    val label: String,
    val layout: PileLayout,
    val pieces: List<Piece?>,
    val place: PilePlace = PilePlace.AtSeat,
    val gaps: Set<Int> = emptySet(),
    val chips: List<Int> = emptyList(),
    val kind: PieceKind = PieceKind.CARD,
    val faded: Set<Int> = emptySet(),
    val rolls: List<Int> = emptyList(),
    val counts: List<Int> = emptyList(),
    val tally: String = "",
    val glow: Map<Int, Glow> = emptyMap(),
    val secret: List<Piece?> = emptyList(),
    val deck: Deck? = null,
    val turned: Map<Int, Piece> = emptyMap(),
    val playsAtTouch: Boolean = false,
    val via: List<PilePlace.Cell> = emptyList(),
    val picked: Set<Int> = emptySet(),
    val sideways: Set<Int> = emptySet(),
    val counters: Map<Int, Int> = emptyMap(),
    val sources: List<PileId> = emptyList(),
    val isHandled: Boolean = false,
    val tags: Map<Int, Tag> = emptyMap(),
    val isNumbered: Boolean = false,
    val tellsSize: Boolean = false,
) {
    /** The pile that all of it came from, as a hand that has changed seats. */
    val cameFrom: PileId? get() = sources.singleOrNull()?.takeIf { place !is PilePlace.Cell }

    /** Whose it is, also while it is held out for another to choose from. */
    val holder: Seat? get() = id.seat ?: (place as? PilePlace.Owned)?.seat

    /** The place along a row of each piece in turn. */
    val places: List<Int> get() = filledPlaces(pieces.size, gaps)

    /** How many places along a row it takes. */
    val breadth: Int get() = maxOf(pieces.size + gaps.size, places.maxOrNull()?.plus(1) ?: 0)

    /** These [positions] with all that goes along: in a fan, whatever lies on them. */
    fun carried(positions: Collection<Int>): List<Int> = if (layout == PileLayout.FAN && positions.isNotEmpty()) pieces.indices.drop(positions.min()) else positions.toList()

    /** Whether it can only be a place for markers, with neither a name nor pieces. */
    val isForChips: Boolean get() = layout == PileLayout.STACK && label.isEmpty() && pieces.isEmpty()

}

/** A few letters on a card, or a word at its foot, on the color of a [dye] where that is part of what they say. */
@Serializable
data class Tag(val text: String, val dye: Dye? = null) {
    /** Whether it is as wide as its card, and so hangs below it. The page has the same in `table.js`. */
    val isWord: Boolean get() = text.length > FEW_LETTERS

    private companion object {
        const val FEW_LETTERS = 3
    }
}

/** How long a piece takes on each of its cell's heights that it glides, as in the page's `fly.js`. */
private val GLIDE = 200.milliseconds

/** How long a piece takes to glide on a board [from] one cell by way of others [via] [to] the last, by how far that is from middle to middle. */
fun glide(from: PilePlace.Cell, via: List<PilePlace.Cell>, to: PilePlace.Cell): Duration =
    GLIDE * (listOf(from) + via + to).map { it.middle }.zipWithNext { (x, y), (toX, toY) -> hypot(toX - x, toY - y) }.sum() / to.rows.toDouble()

/** Each in a place of its own to choose from, so many [across], from [top] on down. */
fun List<PileView>.laid(across: Int, top: Int = 0) = mapIndexed { index, pile -> pile.copy(place = PilePlace.Cell(index % across, top + index / across, Shade.CHOICE)) }

internal fun filledPlaces(pieces: Int, gaps: Set<Int>): List<Int> = (0 until pieces + gaps.size) - gaps
/** A line of table talk about where the game stands, such as who won the round; [seat] is whom it is about, if anyone. [sound] is heard with it. One that [isPassing], as a count still on its way up, is not kept once more is said. */
@Serializable
data class Notice(val text: String, val seat: Seat? = null, val sound: Sound? = null, val isPassing: Boolean = false)

/** What is told until the second or tick numbered [until], when a game's clock drops it. */
@Serializable
data class Said(val notice: Notice, val until: Int)

/** What is heard at a table besides its pieces. */
enum class Sound {
    /** Of knuckles on the table. */
    KNOCK,

    /** Of a chance taken once too often. */
    BUST,

    /** Of one that came off. What is said with it is said large. */
    CHEER,

    /** Of time running out: a desk bell struck once, which also rings a round to its end. */
    TIME_UP,

    /** Of a spring let go. */
    TWANG,

    /** Of a finger that flicks something light, of a pawn that slides, and of where what is light comes down. */
    FLICK,
    LAND,

    /** Of a thumb that shoots a marble. */
    SHOT,

    NIGHTFALL,
    DAWN,
}

/**
 * Something a table keeps that no pile shows: a score, a bid, the tricks a side has taken, the trump suit. [seats] is
 * whose it is: one seat, partners, or with none the whole table's. A [value] may be empty where the [label] says it all,
 * as for the dealer. One that [isSecret] is for nobody else who looks at the same screen, and with no seats it is told
 * in place of what its seat is to do. The first of a seat's that is an amount is what it came to, for the result of the
 * game to say.
 */
@Serializable
data class Fact(val label: String, val value: String = "", val seats: Set<Seat> = emptySet(), val isSecret: Boolean = false) {
    val words: String get() = "$label $value".trim()
}

private val Amount = Regex("^[−-]?\\d")

/** What the last hand brought, which a score may say after what it came to. */
private val Gain = Regex(" \\([+−-]?[\\d,]+\\)$")

/** The [points] of one [side] of two, kept as is customary in Euchre: by how many marks show of two fives, one lying on the other. */
@Serializable
data class SideScore(val side: Set<Seat>, val points: Int)

/** A line of a [Sheet]: what is written on it in each seat's column in turn, where a [sum] is worked out from other lines. */
@Serializable
data class SheetLine(val label: String, val marks: List<String>, val sum: Boolean = false)

/** What is kept in writing, such as the scores of a table, where a seat chooses which line to score on. No two lines have the same label, and whoever looks at it has the first column. */
@Serializable
data class Sheet(val lines: List<SheetLine>)

/** [partners] are the other seats on the side of the one whose view it is. While it [holdsTaps], a new move cannot be touched for a moment, since a tap meant for what was there before may be on its way. [ask] is what that seat is to decide, where more needs saying than that it is its turn. The [notebook] is its seat's own, with what it has seen for itself of each other, or everyone's, and where it has nothing its player makes marks that no other device is told of. A hand is sorted with its [acesLow], or by its ranks from [highToLow] where those are told, and [bySuit] until its player would rather it were not. A table that [hasKeyboard] has it even while there is nothing to type, with keys for letters and the [signs]. Its seat [draws] on the [Sketch] of that number, if any. Where it [hidesMoves], what is offered may not be legal, and nothing marks what can be picked or where it can go. Its timer [ticks] every so many milliseconds, for all to hear and none to see the end of. What is printed on its board, with the outlines of that, is [turned] so many of its [sides][PrintedBoard.sides] clockwise about the middle of the square at its foot, for the cells to lie as they are told. Of that board, the part that is looked at [closely] fills all of its place for as long as it is the same, unless its player would rather see the whole. In a game where saying nothing may be an answer, [silence] is the word of the one it comes to, and is told all along, but for a question that has to be answered. The other seats it [confides] in alone hear what its player says in a private chat, which there is while there are any: each of them confides in all the rest. */
@Serializable
data class TableView(
    val piles: List<PileView>,
    val notice: Notice? = null,
    val facts: List<Fact> = emptyList(),
    val partners: Set<Seat> = emptySet(),
    val scores: List<SideScore> = emptyList(),
    // Phones yet to be updated, and the browser, know it by this name
    @SerialName("hasChoices") val holdsTaps: Boolean = true,
    val sheet: Sheet? = null,
    val acesLow: Boolean = false,
    val bySuit: Boolean = false,
    val deck: Deck = Deck.PLAYING,
    val board: PrintedBoard? = null,
    val notebook: Sheet? = null,
    val ask: String = "",
    val hasKeyboard: Boolean = false,
    val signs: String = "",
    val draws: Int? = null,
    val hidesMoves: Boolean = false,
    val ticks: Int? = null,
    val turned: Int = 0,
    val closely: PilePlace.Cell? = null,
    val silence: String = "",
    val confides: Set<Seat> = emptySet(),
    val highToLow: List<Rank> = emptyList(),
) {
    internal val sortedPiles by lazy { SortedPiles(piles) }

    /** The piles in which there is more to see by peeking. */
    val secrets: List<PileId> get() = piles.filter { it.secret.isNotEmpty() }.map { it.id }

    val hasSecrets: Boolean get() = secrets.isNotEmpty()

    /** The numbers of the sketches that its seat sees. */
    val sketches: Set<Int> get() = piles.flatMap { it.pieces }.filterIsInstance<Sketch>().mapTo(mutableSetOf()) { it.number }

    /** What the cards of [pile] are of. */
    fun deckOf(pile: PileView): Deck = pile.deck ?: deck

    /** As its seat sees it while it peeks, when what is secret takes the place of what everyone knows of the same seat. */
    val peeked: TableView get() = if (!hasSecrets) this else copy(
        piles = piles.map { if (it.secret.isEmpty()) it else it.copy(pieces = it.secret) },
        facts = facts.filter { fact -> fact.isSecret || facts.none { it.isSecret && it.seats.any(fact.seats::contains) } },
    )

    /** As its seat sees it without a peek, which tells nothing of what is secret. */
    val unpeeked: TableView get() = copy(piles = piles.map { it.copy(secret = emptyList()) }, facts = facts.filterNot { it.isSecret })

    /** Its [facts] as told to [seat], with those said of [seat] said of its partners too, as a seat that looks alone knows who they are. */
    fun factsWithPartners(seat: Seat): List<Fact> = facts.map { if (seat in it.seats) it.copy(seats = it.seats + partners) else it }

    /** What [seats] that share a place came to, if that is the same for them all. */
    fun scoreOf(seats: Set<Seat>): String? {
        val total = sheet?.lines?.lastOrNull()?.takeIf { it.sum }?.run { marks.mapIndexed { index, mark -> Fact(label, mark, setOf(Seat(index))) } }.orEmpty()
        val kept = scores.associate { it.side to it.points }.facts() + facts.filterNot { it.isSecret } + total

        // What partners share is said of the one who looks alone
        return (seats - partners).map { seat -> kept.firstOrNull { seat in it.seats && Amount.containsMatchIn(it.value.ifEmpty { it.label }) }?.words?.replace(Gain, "") }.distinct().singleOrNull()
    }

    /** Whether [move] is made with pieces that are only seen by peeking, so that what can be made would tell of them. */
    fun isSecret(move: Move): Boolean = ((move as? Move.Play)?.from ?: (move as? Move.PointAt)?.pile) in secrets

    fun pile(id: PileId): PileView? = piles.firstOrNull { it.id == id }

    /** The hand that [seat] handles where everyone can see, if it has one now. */
    fun handledBy(seat: Seat): PileView? = piles.firstOrNull { it.isHandled && it.holder == seat }

    operator fun get(place: PiecePlace): Piece? = pile(place.pile)?.pieces?.getOrNull(place.position)
}

/** With how many there are said on the top one, where they are squared up. */
fun PileView.counted(): PileView = copy(counters = if (pieces.isEmpty()) emptyMap() else mapOf(pieces.lastIndex to pieces.size))
