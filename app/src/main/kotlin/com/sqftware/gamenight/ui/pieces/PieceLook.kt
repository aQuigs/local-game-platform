package com.sqftware.gamenight.ui.pieces

import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Checker
import com.sqftware.gamenight.table.Chessman
import com.sqftware.gamenight.table.ColorCard
import com.sqftware.gamenight.table.Deed
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Disc
import com.sqftware.gamenight.table.DiscSize
import com.sqftware.gamenight.table.Domino
import com.sqftware.gamenight.table.Mark
import com.sqftware.gamenight.table.OddDie
import com.sqftware.gamenight.table.Phrase
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PrintedCard
import com.sqftware.gamenight.table.ScannedCard
import com.sqftware.gamenight.ui.Picture

/** How narrow most may be in a hand before they are worth another row. */
internal val Enough = 34.dp

/**
 * How a kind of piece is shown: how tall it is and how round its [corner]s are, in its widths, and how a
 * pile of so many is [described].
 */
abstract class PieceLook(val aspect: Float, val corner: Float, @param:PluralsRes val described: Int) {
    /** How many times as tall as wide a cell of a board is that these lie on. */
    open val cell: Float get() = aspect

    /** Whether its face takes up all of it, so that no other piece can lie on it. */
    open val isAllFace: Boolean get() = false

    /** Whether a hand of them can be sorted one way or another. */
    open val isSorted: Boolean get() = false

    /** Whether a hand of them can be shuffled, for what it could spell to be seen. */
    open val isShuffled: Boolean get() = false

    /** The color of the rack they are held on, if they are. Then most can be played, so that a ring around each would say nothing. */
    open val rack: Color? get() = null

    /** How much farther up one lies that is on another, in its widths, where they are thick enough to tell. */
    open val rise: Float get() = 0f

    /** The colors that a hand of them is sorted by, if it is by those. */
    open val sortedBy: List<Color>? get() = null

    /** The rows that has, however few it holds. */
    open val tiers: Int get() = 1

    /** How many at least have their places in a row of one with several. */
    open val abreast: Int get() = 8

    /** Whether it is part of its board, and so as large as its place there. */
    open val isBuiltIn: Boolean get() = false

    /** Whether it marks what is printed under it, all of which lights up where one can go, up to the lines around that. */
    open val isMarker: Boolean get() = false

    /** Whether one takes up all of its place on a board, whatever the shape of that, as [FillingFace] draws it. */
    open val isFilling: Boolean get() = false

    /** Whether one stands in a square, which is seen alike on every board of them, printed or not: ringed where one can be picked or can go, and tinted by the last move. */
    open val isInSquare: Boolean get() = false

    /** How wide one is in a cell with nothing of its own to see, for the width of that. */
    open val inCell: Float get() = 0.94f

    /** Whether one is a ball, which rolls to show another side rather than turn over. */
    open val rolls: Boolean get() = false

    /** Whether a stack of them shows how many there are, which for what goes on a board the board shows. */
    open val isCounted: Boolean get() = true

    /** How wide [pieces] are in a hand where they do not overlap: as narrow as they get before they are worth another row, up to the widest. */
    open fun inRack(pieces: List<Piece?>): ClosedRange<Dp> = Enough..48.dp

    /** What it is cut to, unless that is a rectangle, or upside down where it [isTurned]. */
    open fun cut(isTurned: Boolean): Shape? = null

    /** Whether they lie between each other, so that the corners of a place for one are over the places beside it. */
    open val isMeshed: Boolean get() = false

    /** How a player is told to pick some. */
    @get:StringRes
    open val pick: Int get() = R.string.table_pick

    /** How a player is told to turn one of several, where that is not any pile. */
    @get:StringRes
    open val turn: Int? get() = null

    /** One [piece], or with none one that is not seen. It is read aloud if it [speaks]. One that is rolled is first seen at each [step] of its way to rest, the last of which is 0. */
    @Composable
    abstract fun Face(piece: Piece?, width: Dp, modifier: Modifier, speaks: Boolean, dimmed: Boolean, step: Int)
}

val PieceKind.look: PieceLook get() = when (this) {
    PieceKind.CARD -> CardLook
    PieceKind.WIDE_CARD -> WideCardLook
    PieceKind.DEED -> DeedLook
    PieceKind.DIE -> DieLook
    PieceKind.DOMINO -> DominoLook
    PieceKind.NUMBER_TILE -> NumberTileLook
    PieceKind.MAHJONG_TILE -> MahjongTileLook
    PieceKind.TRIOMINO -> TriominoLook
    PieceKind.CHECKER -> CheckerLook
    PieceKind.FLAP -> FlapLook
    PieceKind.PIG -> PigLook
    PieceKind.MARK -> MarkLook
    PieceKind.INK -> InkLook
    PieceKind.CHESSMAN -> ChessmanLook
    PieceKind.BLOCK -> BlockLook
    PieceKind.PORTRAIT -> PortraitLook
    PieceKind.HEADSHOT -> HeadshotLook
    PieceKind.PHRASE -> PosterLook
    PieceKind.SLIP -> SlipLook
    PieceKind.TOKEN, PieceKind.PART -> TokenLook
    PieceKind.BALL -> BallLook
    PieceKind.SQUARE_TILE -> SquareTileLook
    PieceKind.HEX_TILE -> HexTileLook
    PieceKind.MODEL -> ModelLook
    PieceKind.PICTURE_CARD -> PictureCardLook
    PieceKind.BADGE -> BadgeLook
    PieceKind.COIN -> CoinLook
    PieceKind.SPOON -> SpoonLook
    PieceKind.DISC -> DiscLook
    PieceKind.PEG, PieceKind.POND, PieceKind.TUBE, PieceKind.SPRING_TRAY, PieceKind.DESK, PieceKind.YARD, PieceKind.RING, PieceKind.MAZE, PieceKind.ALLEY, PieceKind.ICE_TRAY, PieceKind.MAT, PieceKind.MONKEYS, PieceKind.BLOCK_TOWER, PieceKind.LENSES, PieceKind.HOOPS, PieceKind.LANE, PieceKind.POOL_TABLE, PieceKind.POCKET_BOARD, PieceKind.TILING, PieceKind.QUILTING, PieceKind.TISSUE_HOOP, PieceKind.FINGER_SPOTS, PieceKind.FILINGS, PieceKind.FORM, PieceKind.TRAY, PieceKind.PAPER, PieceKind.PAD, PieceKind.WORD_CARD, PieceKind.STRIP, PieceKind.LETTER_DIE -> WholeLook
    PieceKind.GEM -> GemLook
    PieceKind.PIN -> PinLook
    PieceKind.STONE -> StoneLook
    PieceKind.MARBLE -> MarbleLook
    PieceKind.OPAQUE_MARBLE -> OpaqueMarbleLook
    PieceKind.CHIP -> ChipLook
    PieceKind.CASINO_CHIP -> CasinoChipLook
    PieceKind.SOLDIER -> SoldierLook
    PieceKind.LETTER_TILE -> LetterTileLook
    PieceKind.IVORY_TILE -> IvoryTileLook
    PieceKind.BAG -> BagLook
    PieceKind.POUCH -> PouchLook
    PieceKind.CAR -> CarLook
    PieceKind.SPINNER -> SpinnerLook
    PieceKind.PANEL, PieceKind.WHEEL -> ShowLook
    PieceKind.PROP -> PropLook
    PieceKind.CONTRAPTION -> ContraptionLook
    PieceKind.SECTION, PieceKind.KEY -> SectionLook
}

private val PosterLook = PhraseLook(aspect = 1.15f)
private val PageLook = PhraseLook(CARD_ASPECT)
private val SlipLook = PhraseLook(aspect = 0.6f)
private val GemLook = OrbLook(row = 0, "stone")
private val PinLook = OrbLook(row = 1, "peg")
private val StoneLook = OrbLook(row = 2, "stone")
private val MarbleLook = OrbLook(row = 0, "marble", isMarble = true)
private val OpaqueMarbleLook = OrbLook(row = 4, "marble", isMarble = true)
private val ChipLook = OrbLook(row = 3, "chip", isMarker = true)

private object CardLook : PieceLook(CARD_ASPECT, CARD_CORNER, R.plurals.pile_described) {
    override val isSorted get() = true

    @Composable
    override fun Face(piece: Piece?, width: Dp, modifier: Modifier, speaks: Boolean, dimmed: Boolean, step: Int) = when (piece) {
        is ColorCard -> PlayingCard(piece, width, modifier, "$piece".takeIf { speaks }, dimmed)
        is PrintedCard -> CardFrame(isBack = false, width, modifier, "$piece".takeIf { speaks }, dimmed) { PrintFace(piece.print.deck, piece.print) }
        is Phrase -> PageLook.Face(piece, width, modifier, speaks, dimmed, step)
        is ScannedCard -> if (piece.isWide) WideCardLook.Face(piece, width, modifier, speaks, dimmed, step) else CardFrame(isBack = false, width, modifier, piece.name.shown().takeIf { speaks }, dimmed) { ScannedFace(piece, width) }
        else -> (piece as? Card).let { PlayingCard(it, width, modifier, it.spoken().takeIf { speaks }, dimmed) }
    }
}

private object WideCardLook : PieceLook(1 / CARD_ASPECT, CARD_CORNER / CARD_ASPECT, R.plurals.pile_described) {
    override val cell get() = CARD_ASPECT

    @Composable
    override fun Face(piece: Piece?, width: Dp, modifier: Modifier, speaks: Boolean, dimmed: Boolean, step: Int) {
        val said = (piece as? ScannedCard)?.name?.shown() ?: (null as Card?).spoken()

        CardFrame(isBack = piece == null, width, modifier, said.takeIf { speaks }, dimmed, aspect, corner) { (piece as? ScannedCard)?.let { ScannedFace(it, width, isTurned = !it.isWide) } }
    }
}

private object DeedLook : PieceLook(aspect = 1.14f, corner = 0.03f, R.plurals.pile_described) {
    @Composable
    override fun Face(piece: Piece?, width: Dp, modifier: Modifier, speaks: Boolean, dimmed: Boolean, step: Int) {
        val deed = piece as? Deed

        CardFrame(isBack = false, width, modifier, deed.spoken().takeIf { speaks }, dimmed, aspect, corner) {
            if (deed == null) DeedBack(width) else if (deed.isMortgaged) MortgagedFace(deed.property, width) else DeedFace(deed.property, width)
        }
    }
}

private object DieLook : PieceLook(aspect = 1f, DIE_CORNER, R.plurals.dice_described) {
    override val isAllFace get() = true
    override val pick get() = R.string.table_pick_die

    @Composable
    override fun Face(piece: Piece?, width: Dp, modifier: Modifier, speaks: Boolean, dimmed: Boolean, step: Int) {
        // An odd one's face is not seen on its way
        if (piece is OddDie) return OddDieFace(if (step == 0) piece else piece.copy(face = ""), width, modifier, piece.spoken().takeIf { speaks }, dimmed)

        val die = piece as? Die
        // On its way it never shows the same face twice in a row, nor its own
        val shown = if (die == null || step == 0) die else (Die.faces - die.face).let { others -> Die(others[step * 2 % others.size]) }

        DieFace(shown, width, modifier, die.spoken().takeIf { speaks }, dimmed)
    }
}

private object DominoLook : PieceLook(aspect = 2f, corner = 0.14f, R.plurals.dominoes_described) {
    override val isAllFace get() = true
    override val rack get() = Color(0xFF8F5A2B)
    override val pick get() = R.string.table_pick_tile

    @Composable
    override fun Face(piece: Piece?, width: Dp, modifier: Modifier, speaks: Boolean, dimmed: Boolean, step: Int) =
        (piece as? Domino).let { DominoFace(it, width, modifier, it.spoken().takeIf { speaks }, dimmed) }
}

private object CheckerLook : PieceLook(aspect = 1f, corner = 0.5f, R.plurals.checkers_described) {
    override val isCounted get() = false
    override val pick get() = R.string.table_pick_checker
    override val turn get() = R.string.table_turn_checker

    // Every checker is seen
    @Composable
    override fun Face(piece: Piece?, width: Dp, modifier: Modifier, speaks: Boolean, dimmed: Boolean, step: Int) {
        (piece as? Checker)?.let { CheckerFace(it, width, modifier, it.spoken().takeIf { speaks }, dimmed) }
    }
}

private val CoinLook = PicturedLook("COIN", aspect = 1f, corner = 0.5f, R.plurals.coins_described)
private val SpoonLook = PicturedLook("SPOON", aspect = 1f, corner = 0.2f, R.plurals.spoons_described)
private val BagLook = PicturedLook("BAG", aspect = 1.1f, corner = 0.2f, R.plurals.tiles_described)

/** Of pieces that all look alike: one [picture]. */
private class PicturedLook(private val picture: String, aspect: Float, corner: Float, described: Int) : PieceLook(aspect, corner, described) {
    @Composable
    override fun Face(piece: Piece?, width: Dp, modifier: Modifier, speaks: Boolean, dimmed: Boolean, step: Int) = Picture(boardPictures.getValue(picture), modifier.size(width, width * aspect))
}

/** The pieces of a spring tray: a row of each size from the smallest, each in so many looks across, as large as the largest is wide. */
internal const val DISC_LOOKS = 6
internal val DiscSheet = PictureSheet(R.drawable.springdiscs, columns = DISC_LOOKS, rows = DiscSize.entries.size, room = 1.4f)

private object DiscLook : PieceLook(aspect = 1f, corner = 0.5f, R.plurals.pieces_described) {
    override val pick get() = R.string.table_pick_piece

    @Composable
    override fun Face(piece: Piece?, width: Dp, modifier: Modifier, speaks: Boolean, dimmed: Boolean, step: Int) {
        val disc = piece as? Disc ?: return
        val picture = DiscSheet.read(LocalResources.current)

        Box(
            modifier
                .size(width)
                // Not in a layer of its own, which would cut off its shadow
                .graphicsLayer(alpha = if (dimmed) 0.45f else 1f, compositingStrategy = CompositingStrategy.ModulateAlpha)
                .drawBehind { with(DiscSheet) { draw(picture, 0, disc.size.ordinal) } }
                .clearAndSetSemantics { if (speaks) contentDescription = "${disc.size.dye.title} piece" },
        )
    }
}

private val WholeLook = NoLook()
private val ShowLook = NoLook(R.plurals.panels_described, isFilling = true)
private val PropLook = NoLook(R.plurals.panels_described, isFilling = true, isBuiltIn = true)
private val ContraptionLook = NoLook(R.plurals.pieces_described, isFilling = true, isBuiltIn = true)

/** Of a pile that is drawn whole, or takes up all of its place on a board. */
private class NoLook(described: Int = R.plurals.pieces_described, override val isFilling: Boolean = false, override val isBuiltIn: Boolean = false) : PieceLook(aspect = 1f, corner = 0f, described) {
    override val pick get() = R.string.table_pick_one

    @Composable
    override fun Face(piece: Piece?, width: Dp, modifier: Modifier, speaks: Boolean, dimmed: Boolean, step: Int) = Unit
}

private object MarkLook : PieceLook(aspect = 1f, corner = 0.5f, R.plurals.pieces_described) {
    override val isCounted get() = false

    @Composable
    override fun Face(piece: Piece?, width: Dp, modifier: Modifier, speaks: Boolean, dimmed: Boolean, step: Int) {
        (piece as? Mark)?.let { MarkFace(it, width, modifier, it.sign.name.takeIf { speaks }, dimmed) }
    }
}

private object InkLook : PieceLook(aspect = 1f, corner = 0f, R.plurals.pieces_described) {
    override val isFilling get() = true
    override val isCounted get() = false

    @Composable
    override fun Face(piece: Piece?, width: Dp, modifier: Modifier, speaks: Boolean, dimmed: Boolean, step: Int) = InkFace(piece, { 0f }, modifier.size(width))
}

private object ChessmanLook : PieceLook(aspect = 1f, corner = 0.5f, R.plurals.pieces_described) {
    override val isCounted get() = false
    override val isInSquare get() = true
    override val pick get() = R.string.table_pick_piece

    @Composable
    override fun Face(piece: Piece?, width: Dp, modifier: Modifier, speaks: Boolean, dimmed: Boolean, step: Int) {
        (piece as? Chessman)?.let { ChessmanFace(it, width, modifier, it.spoken().takeIf { speaks }, dimmed) }
    }
}
