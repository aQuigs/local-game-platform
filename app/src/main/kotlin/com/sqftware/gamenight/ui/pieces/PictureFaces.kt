package com.sqftware.gamenight.ui.pieces

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.width
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.table.PictureCard
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Shade
import com.sqftware.gamenight.table.StandingTower
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

private val tokens = TokenSheet.entries.map { sheet ->
    val file = when (sheet) {
        TokenSheet.TOKENS -> R.drawable.tokens
        TokenSheet.CHUTESPAWNS -> R.drawable.chutespawns
        TokenSheet.CANDYPAWNS -> R.drawable.candypawns
        TokenSheet.PUCK -> R.drawable.puck
        TokenSheet.POPPEGS -> R.drawable.poppegs
        TokenSheet.FLEET -> R.drawable.fleet
        TokenSheet.DARKTOWERPAWNS -> R.drawable.darktowerpawns
        TokenSheet.TOWERKEYS -> R.drawable.towerkeys
        TokenSheet.BALDERDASHPAWNS -> R.drawable.balderdashpawns
        TokenSheet.MAKUTASECTIONS -> R.drawable.makutasections
        TokenSheet.MAKUTATOKENS -> R.drawable.makutatokens
        TokenSheet.MAKUTAPAWNS -> R.drawable.makutapawns
        TokenSheet.MAKUTACARDS -> R.drawable.makutacards
        TokenSheet.CATANTILES -> R.drawable.catantiles
        TokenSheet.CATANTOKENS -> R.raw.catantokens
        TokenSheet.PARCHEESIPAWNS -> R.drawable.parcheesipawns
        TokenSheet.SEAFARERTILES -> R.drawable.seafarertiles
        TokenSheet.SEAFARERTOKENS -> R.raw.seafarertokens
        TokenSheet.WONDERCARDS -> R.drawable.wondercards
        TokenSheet.SHOWSLIDES -> R.drawable.showslides
        TokenSheet.PRESSYOURLUCK -> R.drawable.pressyourluck
        TokenSheet.KNIGHTTOKENS -> R.raw.knighttokens
        TokenSheet.IMPROVEMENTS -> R.drawable.improvements
        TokenSheet.TRADERTILES -> R.drawable.tradertiles
        TokenSheet.TRADERTOKENS -> R.drawable.tradertokens
        TokenSheet.FISHCARDS -> R.drawable.fishcards
        TokenSheet.RIVERTILES -> R.drawable.rivertiles
        TokenSheet.RIVERTOKENS -> R.raw.rivertokens
        TokenSheet.CASTLES -> R.drawable.castles
        TokenSheet.INVASIONTOKENS -> R.raw.invasiontokens
        TokenSheet.TRADEHEXES -> R.drawable.tradehexes
        TokenSheet.WAGONTOKENS -> R.raw.wagontokens
        TokenSheet.LAMMERS -> R.drawable.lammers
        TokenSheet.OASIS -> R.drawable.oasis
        TokenSheet.CAMELS -> R.raw.camels
        TokenSheet.SADDLECLOTHS -> R.drawable.saddlecloths
        TokenSheet.EXPLORERTILES -> R.drawable.explorertiles
        TokenSheet.EXPLORERTOKENS -> R.raw.explorertokens
        TokenSheet.MISSIONS -> R.drawable.missions
        TokenSheet.OCEANBETS -> R.raw.oceanbets
        TokenSheet.OCEANBOOSTS -> R.raw.oceanboosts
        TokenSheet.OCEANBARS -> R.raw.oceanbars
        TokenSheet.CASHKEYS -> R.raw.cashkeys
        TokenSheet.CASHBARS -> R.raw.cashbars
        TokenSheet.GREENKEYS -> R.raw.greenkeys
        TokenSheet.GREENBARS -> R.drawable.greenbars
        TokenSheet.REDHOTKEYS -> R.raw.redhotkeys
        TokenSheet.REDHOTBARS -> R.raw.redhotbars
        TokenSheet.MOUSETRAPMICE -> R.drawable.mousetrapmice
        TokenSheet.MOUSETRAPPARTS -> R.drawable.mousetrapparts
        TokenSheet.HANABITOKENS -> R.drawable.hanabitokens
        TokenSheet.MAGICALATHLETES -> R.drawable.magicalathletes
        TokenSheet.MAGICALCHIPS -> R.drawable.magicalchips
        TokenSheet.FIRSTCHIP -> R.drawable.firstchip
        TokenSheet.CIVILIZATIONS -> R.raw.civilizations
        TokenSheet.DOOMEDTOKENS -> R.raw.doomedtokens
        TokenSheet.DOOMEDACTIONS -> R.raw.doomedactions
        TokenSheet.DOOMEDBOX -> R.raw.doomedbox
        TokenSheet.CHARDEEDOLLS -> R.drawable.chardeedolls
        TokenSheet.CAKEINGREDIENTS -> R.drawable.cakeingredients
        TokenSheet.FLIPPEDCOIN -> R.drawable.flippedcoin
        TokenSheet.GLOBE -> R.drawable.globe
        TokenSheet.BOTTLESHARDS -> R.drawable.bottleshards
        TokenSheet.TSUROTILES -> R.drawable.tsurotiles
        TokenSheet.TSUROSTONES -> R.drawable.tsurostones
        TokenSheet.PUPPETS -> R.drawable.puppets
        TokenSheet.STAGEPROPS -> R.drawable.stageprops
        TokenSheet.ROPETANGLES -> R.drawable.ropetangles
        TokenSheet.ANSWERBOX -> R.raw.answerbox
        TokenSheet.ANSWERCHIPS -> R.raw.answerchips
        TokenSheet.HIVETILES -> R.raw.hivetiles
        TokenSheet.GOLFTEES -> R.raw.golftees
        TokenSheet.ROLIT -> R.raw.rolit
        TokenSheet.ARMYFLAGS -> R.raw.armyflags
        TokenSheet.EELSANDESCALATORS -> R.raw.eelsandescalators
        TokenSheet.SAILORPAWNS -> R.raw.sailorpawns
    }

    PictureSheet(file, sheet.columns, sheet.rows)
}
private val cards = PictureSheet(R.drawable.picturecards, columns = 7, rows = 4)
private val back = PictureSheet(R.drawable.picturecardback)

/** The picture of each board, but for the one that is [drawn][studio] and those that repeat another. */
private val boards = PrintedBoard.entries.associateWith { board ->
    val file = when (board) {
        PrintedBoard.MANSION -> R.drawable.mansion
        PrintedBoard.STREETS -> R.drawable.streets
        PrintedBoard.WORLD -> R.drawable.world
        PrintedBoard.ROAD -> R.drawable.road
        PrintedBoard.CARDMAT -> R.drawable.cardmat
        PrintedBoard.HORSESHOE -> R.drawable.horseshoe
        PrintedBoard.DISC -> R.drawable.disc
        PrintedBoard.BEDROOM -> R.drawable.bedroom
        PrintedBoard.PERFECTION -> R.drawable.perfection
        PrintedBoard.SLIDES -> R.drawable.slides
        PrintedBoard.CHUTES -> R.drawable.chutes
        PrintedBoard.CANDYLAND -> R.drawable.candyland
        PrintedBoard.BALDERDASH -> R.drawable.balderdash
        PrintedBoard.CATAN -> R.drawable.catan
        PrintedBoard.CATAN_LARGE -> R.drawable.catan_large
        PrintedBoard.CATAN_LARGEST_TALL -> R.drawable.catan_largest_tall
        PrintedBoard.SEA_9 -> R.drawable.sea_9
        PrintedBoard.SEA_11 -> R.drawable.sea_11
        PrintedBoard.SEA_12 -> R.drawable.sea_12
        PrintedBoard.OCEAN_13 -> R.drawable.ocean_13
        PrintedBoard.CRAPS -> R.raw.craps
        PrintedBoard.ROULETTE -> R.raw.roulette
        PrintedBoard.ROULETTE_SINGLE -> R.raw.roulette_single
        PrintedBoard.CASINO_WAR -> R.raw.casino_war
        PrintedBoard.BACCARAT -> R.raw.baccarat
        PrintedBoard.THREE_CARD_POKER -> R.raw.three_card_poker
        PrintedBoard.HORSE_RACING -> R.raw.horse_racing
        PrintedBoard.OCEAN_MAGIC -> R.drawable.ocean_magic
        PrintedBoard.OCEAN_MAGIC_GRAND -> R.drawable.ocean_magic_grand
        PrintedBoard.CASH_MACHINE -> R.drawable.cash_machine
        PrintedBoard.GREEN_MACHINE -> R.drawable.green_machine
        PrintedBoard.TRIPLE_RED_HOT -> R.drawable.triple_red_hot
        PrintedBoard.MOUSETRAP -> R.drawable.mousetrap
        PrintedBoard.MILDMILE -> R.drawable.mildmile
        PrintedBoard.WILDWILDS -> R.drawable.wildwilds
        PrintedBoard.PLANK -> R.drawable.plank
        PrintedBoard.BROKEN_BOTTLE -> R.drawable.broken_bottle
        PrintedBoard.POPPER -> R.drawable.popper
        PrintedBoard.DARKTOWER -> R.drawable.darktower
        PrintedBoard.TOWERPAD -> R.drawable.towerpad
        PrintedBoard.STUDIO -> null
        PrintedBoard.KNIGHTS, PrintedBoard.KNIGHTS_LARGE, PrintedBoard.CATAN_TALL, PrintedBoard.CATAN_LARGE_TALL -> null
        PrintedBoard.SEA_7, PrintedBoard.SEA_8, PrintedBoard.SEA_10, PrintedBoard.OCEAN_11, PrintedBoard.OCEAN_12, PrintedBoard.SEA_9_CARDS, PrintedBoard.SEA_11_CARDS -> null
        PrintedBoard.REICHSTAG -> R.drawable.reichstag
        PrintedBoard.REICHSTAG_7, PrintedBoard.REICHSTAG_9 -> null
        PrintedBoard.BATTLESHIP -> R.drawable.battleship
        PrintedBoard.OCEAN_GRID -> R.drawable.ocean_grid
        PrintedBoard.ABALONE -> R.drawable.abalone
        PrintedBoard.SHELVES -> R.raw.shelves
        PrintedBoard.SHELF_SETS -> R.raw.shelf_sets
        PrintedBoard.PARCHEESI -> R.drawable.parcheesi
        PrintedBoard.TSURO -> R.drawable.tsuro
        PrintedBoard.THEATER -> R.drawable.theater
        PrintedBoard.THEATER_RED -> R.drawable.theater_red
        PrintedBoard.THEATER_DARK -> R.drawable.theater_dark
        PrintedBoard.THEATER_DOOR -> R.drawable.theater_door
        PrintedBoard.PEGGAME -> R.raw.peggame
        PrintedBoard.CHESS_FOR_THREE -> R.raw.chess_for_three
        PrintedBoard.CHESS_FOR_FOUR -> R.raw.chess_for_four
        PrintedBoard.STRATEGO_FOR_THREE -> R.raw.stratego_for_three
        PrintedBoard.STRATEGO_FOR_FOUR -> R.raw.stratego_for_four
        PrintedBoard.STRATEGO_LAKE_FOR_THREE -> R.raw.stratego_lake_for_three
        PrintedBoard.STRATEGO_LAKE_FOR_FOUR -> R.raw.stratego_lake_for_four
        PrintedBoard.EELS -> R.drawable.eels
    }

    file?.let { PictureSheet(it) }
}

/** What only some houses print on a board. */
private val extras = mapOf(PrintedBoard.CRAPS to PictureSheet(R.raw.crapsadded), PrintedBoard.BACCARAT to PictureSheet(R.raw.baccaratadded))

/** What lies over the print that a board repeats, and where in cells: the way of the barbarians' ship, and what is printed otherwise for more players. */
private val overlays = (PictureSheet(R.drawable.voyage) to Rect(1f, 1f, 39f, 43f)).let { voyage -> mapOf(PrintedBoard.KNIGHTS to voyage, PrintedBoard.KNIGHTS_LARGE to voyage) } +
    mapOf(PrintedBoard.REICHSTAG_7 to R.drawable.reichstag_7, PrintedBoard.REICHSTAG_9 to R.drawable.reichstag_9).mapValues { (_, id) -> PictureSheet(id) to Rect(8f, 101f, 232f, 158f) }

/** What a board is let into. */
private val settings = mapOf(PrintedBoard.TOWERPAD to StandingTower.measured.base.run { Surroundings(PictureSheet(R.drawable.towerbase), Size(width.toFloat(), height.toFloat()), keypad.rect) })

private val pouch = PictureSheet(R.drawable.pouch)

private val Paper = Color(0xFFFAF9F5)

internal open class RoundLook : PieceLook(aspect = 1f, corner = 0.5f, R.plurals.pieces_described) {
    override val isCounted get() = false
    override val pick get() = R.string.table_pick_piece

    @Composable
    override fun Face(piece: Piece?, width: Dp, modifier: Modifier, speaks: Boolean, dimmed: Boolean, step: Int) {
        val token = piece as? Token ?: return

        TokenFace(token, modifier.size(width).alpha(if (dimmed) 0.7f else 1f), speaks)
    }
}

internal object TokenLook : RoundLook()

internal object BallLook : RoundLook() {
    override val turn get() = R.string.table_turn_ball
    override val rolls get() = true
}

internal object SquareTileLook : PieceLook(aspect = 1f, corner = 0.04f, R.plurals.tiles_described) {
    override val isAllFace get() = true
    override val pick get() = R.string.table_pick_tile

    // For what is on each to go on to the next
    override val inCell get() = 0.985f

    @Composable
    override fun Face(piece: Piece?, width: Dp, modifier: Modifier, speaks: Boolean, dimmed: Boolean, step: Int) = TokenLook.Face(piece, width, modifier, speaks, dimmed, step)
}

/** How far down a tile with six sides its upright ones start, for its height. */
internal const val SIDE_FROM = 0.235f

/** Seen from a little to this side of it, as `hivetiles.svg` has it, for one that lies on another to show that. */
internal object HexTileLook : PieceLook(aspect = 256 / 208f, corner = 0.07f, R.plurals.tiles_described) {
    override val isAllFace get() = true
    override val pick get() = R.string.table_pick_tile
    override val rise get() = 16 / 208f
    override val inCell get() = 0.98f

    // As half a tile wide and a quarter of one tall, for a row of them to reach between those of the next
    override val cell get() = aspect / 2

    override val isMeshed get() = true

    override fun cut(isTurned: Boolean): Shape = GenericShape { (wide, high), _ ->
        val side = high * SIDE_FROM

        addPath(outline(listOf(Offset(wide / 2, 0f), Offset(wide, side), Offset(wide, high - side), Offset(wide / 2, high), Offset(0f, high - side), Offset(0f, side)), round = wide * corner))
    }

    @Composable
    override fun Face(piece: Piece?, width: Dp, modifier: Modifier, speaks: Boolean, dimmed: Boolean, step: Int) {
        (piece as? Token)?.let { TokenFace(it, modifier.size(width, width * aspect).alpha(if (dimmed) 0.4f else 1f), speaks) }
    }
}

/** A token stretched to whatever shape its place is, under all that lies there where it [isBuiltIn], as a section of a board. */
internal open class FillingLook(override val isBuiltIn: Boolean = false) : PieceLook(aspect = 1f, corner = 0f, R.plurals.pieces_described) {
    override val isFilling get() = true
    override val isCounted get() = false

    @Composable
    override fun Face(piece: Piece?, width: Dp, modifier: Modifier, speaks: Boolean, dimmed: Boolean, step: Int) {
        (piece as? Token)?.let { TokenFace(it, modifier.size(width), speaks) }
    }
}

internal object ModelLook : FillingLook() {
    override val pick = R.string.table_pick_piece
}

internal object SectionLook : FillingLook(isBuiltIn = true)

/**
 * Swaying from its top, no two pictures alike, and swinging for a moment once another [picture] has taken the place of the one before, as when a string is cut.
 * On the page, that is `sway` in style.css and `jolt` in roll.js.
 */
@Composable
internal fun Modifier.hanging(picture: Int): Modifier {
    if (isStillWanted) return this

    // In steps too small to see, or a table that nobody touches would be drawn as often as its screen can
    val step by produceState(0L) { while (true) withInfiniteAnimationFrameMillis { value = it / SWAY_STEP } }
    val jolt = remember { Animatable(0f) }
    val first = remember { picture }

    LaunchedEffect(picture) {
        if (picture != first) {
            jolt.snapTo(1f)
            jolt.animateTo(0f, spring(dampingRatio = 0.16f, stiffness = 90f))
        }
    }

    return graphicsLayer {
        transformOrigin = TransformOrigin(0.5f, 0f)
        rotationZ = sin(PI * (step * SWAY_STEP + picture * 370) / SWAY_MILLIS).toFloat() * SWAY + jolt.value * JOLT
        translationY = abs(jolt.value) * size.height * 0.05f
    }
}

/** How long it sways from one side to the other, and each step of that. */
private const val SWAY_MILLIS = 1900
private const val SWAY_STEP = 33

/** How many degrees to either side. */
private const val SWAY = 1.6f
private const val JOLT = 11f

/** The picture of [token], over all of [modifier]'s box, turned as it says. */
@Composable
internal fun TokenFace(token: Token, modifier: Modifier, speaks: Boolean = true) {
    val sheet = token.sheet?.let { tokens[it.ordinal] } ?: return
    val said = token.name.shown().takeIf { speaks }
    val (picture, _, turn) = token.asSeen

    Box(modifier.rotate(turn.toFloat()).clearAndSetSemantics { if (said != null) contentDescription = said }.pictured(sheet, picture % TokenSheet.ROOM))
}

internal object PouchLook : PieceLook(aspect = 0.4875f, corner = 0.2f, R.plurals.tiles_described) {
    @Composable
    override fun Face(piece: Piece?, width: Dp, modifier: Modifier, speaks: Boolean, dimmed: Boolean, step: Int) = Box(modifier.size(width, width * aspect).pictured(pouch))
}

internal object PictureCardLook : PieceLook(aspect = 1.5f, corner = 0.06f, R.plurals.pile_described) {
    override val pick get() = R.string.table_pick_card

    @Composable
    override fun Face(piece: Piece?, width: Dp, modifier: Modifier, speaks: Boolean, dimmed: Boolean, step: Int) {
        val card = piece as? PictureCard
        val name = card?.name?.shown()

        CardFrame(isBack = false, width, modifier, (name ?: "Face-down card").takeIf { speaks }, dimmed, aspect, corner) {
            if (card == null || name == null) {
                Box(Modifier.fillMaxSize().pictured(back))
            } else {
                Column(Modifier.fillMaxSize().background(Paper), Arrangement.SpaceEvenly, Alignment.CenterHorizontally) {
                    // A word to a line, to be read in a hand
                    val words = name.split(' ', limit = 2)
                    val size = width * minOf(0.19f, 1.65f / words.maxOf { it.length })

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        for (word in words) PrintedLine(word, size, TextStyle(Ink, fontWeight = FontWeight.Bold, fontFamily = Lettering))
                    }
                    Box(Modifier.size(width).pictured(cards, card.picture))
                }
            }
        }
    }
}

/** [board], with the print of its own that each of these [spaces] has. */
@Composable
internal fun Modifier.pictured(board: PrintedBoard, spaces: Set<PilePlace.Cell>): Modifier {
    val added = spaces.filter { it.shade == Shade.ADDED }.ifEmpty { return pictured(board) }
    val sheet = extras[board] ?: return pictured(board)
    val print = sheet.read(LocalResources.current)

    return pictured(board).drawBehind {
        val (across, down) = size.width / board.columns to size.height / board.rows

        for (space in added) {
            clipRect(space.column * across, space.row * down, (space.column + space.columns) * across, (space.row + space.rows) * down) { with(sheet) { draw(print, 0) } }
        }
    }
}

/** What a board is let into, as a picture of so many pixels with a [hollow] where the board lies. */
internal class Surroundings(private val sheet: PictureSheet, private val size: Size, private val hollow: Rect) {
    /** Where the board lies in a [room] that this fills from top to bottom, or as much of it as leaves the board no wider than the room, with the board in the middle. */
    fun hollowIn(room: DpRect): DpRect {
        val pixel = min(room.height / size.height, room.width / hollow.width)
        val (left, top) = room.left + (room.width - pixel * hollow.width) / 2 to room.top + (room.height - pixel * size.height) / 2 + pixel * hollow.top

        return DpRect(left, top, left + pixel * hollow.width, top + pixel * hollow.height)
    }

    /** Where the board lies with all of this [around] it. */
    fun hollowOf(around: DpRect): DpRect = (around.width / size.width).let { pixel ->
        DpRect(around.left + pixel * hollow.left, around.top + pixel * hollow.top, around.left + pixel * hollow.right, around.top + pixel * hollow.bottom)
    }

    /** Where all of it lies around a board that [lies] in its hollow. */
    fun around(lies: Rect): Rect = (lies.width / hollow.width).let { pixel -> Rect(lies.topLeft - hollow.topLeft * pixel, size * pixel) }

    /** Drawn around a board that [lies] in its hollow. */
    @Composable
    fun Modifier.around(lies: DpRect): Modifier {
        val picture = sheet.read(LocalResources.current)

        return drawBehind { put(sheet, picture, around(lies.toRect())) }
    }
}

/** What [this] is let into, if anything. */
internal val PrintedBoard.surroundings: Surroundings? get() = settings[this]

@Composable
private fun Modifier.pictured(board: PrintedBoard): Modifier {
    val print = board.repeats ?: board
    val sheet = boards[print] ?: return studio()
    val picture = sheet.read(LocalResources.current)
    val overlay = overlays[board]
    val over = overlay?.first?.read(LocalResources.current)

    return drawBehind {
        val (across, down) = size.width / board.columns to size.height / board.rows
        val wider = (print.columns - board.columns) / 2f * across
        fun lay(lower: Int) = put(sheet, picture, Rect(-wider, lower * down, size.width + wider, (lower + print.rows) * down))

        if (board.without.isEmpty()) lay(board.lower)
        else {
            val seam = (board.lower + board.without.first) * down

            // A row more, for no gap to show between them
            clipRect(bottom = seam + down) { lay(board.lower) }
            clipRect(top = seam) { lay(board.lower - board.without.count()) }
        }
        overlay?.let { (sheet, rect) -> put(sheet, over!!, rect.run { Rect(left * across, top * down, right * across, bottom * down) }) }
    }
}
