package com.sqftware.gamenight.ui.pieces

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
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
        TokenSheet.CATANTOKENS -> R.drawable.catantokens
        TokenSheet.PARCHEESIPAWNS -> R.drawable.parcheesipawns
        TokenSheet.SEAFARERTILES -> R.drawable.seafarertiles
        TokenSheet.SEAFARERTOKENS -> R.drawable.seafarertokens
        TokenSheet.WONDERCARDS -> R.drawable.wondercards
        TokenSheet.SHOWSLIDES -> R.drawable.showslides
        TokenSheet.PRESSYOURLUCK -> R.drawable.pressyourluck
        TokenSheet.KNIGHTTOKENS -> R.drawable.knighttokens
        TokenSheet.IMPROVEMENTS -> R.drawable.improvements
        TokenSheet.TRADERTILES -> R.drawable.tradertiles
        TokenSheet.TRADERTOKENS -> R.drawable.tradertokens
        TokenSheet.FISHCARDS -> R.drawable.fishcards
        TokenSheet.RIVERTILES -> R.drawable.rivertiles
        TokenSheet.RIVERTOKENS -> R.drawable.rivertokens
        TokenSheet.CASTLES -> R.drawable.castles
        TokenSheet.INVASIONTOKENS -> R.drawable.invasiontokens
        TokenSheet.TRADEHEXES -> R.drawable.tradehexes
        TokenSheet.WAGONTOKENS -> R.drawable.wagontokens
        TokenSheet.LAMMERS -> R.drawable.lammers
        TokenSheet.OASIS -> R.drawable.oasis
        TokenSheet.CAMELS -> R.drawable.camels
        TokenSheet.SADDLECLOTHS -> R.drawable.saddlecloths
        TokenSheet.EXPLORERTILES -> R.drawable.explorertiles
        TokenSheet.EXPLORERTOKENS -> R.drawable.explorertokens
        TokenSheet.MISSIONS -> R.drawable.missions
        TokenSheet.OCEANBETS -> R.drawable.oceanbets
        TokenSheet.OCEANBOOSTS -> R.drawable.oceanboosts
        TokenSheet.OCEANBARS -> R.drawable.oceanbars
        TokenSheet.CASHKEYS -> R.drawable.cashkeys
        TokenSheet.CASHBARS -> R.drawable.cashbars
        TokenSheet.GREENKEYS -> R.drawable.greenkeys
        TokenSheet.GREENBARS -> R.drawable.greenbars
    }

    PictureSheet(file, sheet.columns, sheet.rows)
}
private val cards = PictureSheet(R.drawable.picturecards, columns = 7, rows = 4)
private val back = PictureSheet(R.drawable.picturecardback)
private val mansion = PictureSheet(R.drawable.mansion)
private val streets = PictureSheet(R.drawable.streets)
private val world = PictureSheet(R.drawable.world)
private val road = PictureSheet(R.drawable.road)
private val cardmat = PictureSheet(R.drawable.cardmat)
private val horseshoe = PictureSheet(R.drawable.horseshoe)
private val disc = PictureSheet(R.drawable.disc)
private val bedroom = PictureSheet(R.drawable.bedroom)
private val perfection = PictureSheet(R.drawable.perfection)
private val slides = PictureSheet(R.drawable.slides)
private val chutes = PictureSheet(R.drawable.chutes)
private val candyland = PictureSheet(R.drawable.candyland)
private val balderdash = PictureSheet(R.drawable.balderdash)
private val catan = PictureSheet(R.drawable.catan)
private val catanLarge = PictureSheet(R.drawable.catan_large)
private val knights = PictureSheet(R.drawable.knights)
private val knightsLarge = PictureSheet(R.drawable.knights_large)
private val catanTall = PictureSheet(R.drawable.catan_tall)
private val catanLargeTall = PictureSheet(R.drawable.catan_large_tall)
private val catanLargestTall = PictureSheet(R.drawable.catan_largest_tall)
private val sea7 = PictureSheet(R.drawable.sea_7)
private val sea8 = PictureSheet(R.drawable.sea_8)
private val sea9 = PictureSheet(R.drawable.sea_9)
private val sea10 = PictureSheet(R.drawable.sea_10)
private val sea11 = PictureSheet(R.drawable.sea_11)
private val sea12 = PictureSheet(R.drawable.sea_12)
private val ocean11 = PictureSheet(R.drawable.ocean_11)
private val ocean12 = PictureSheet(R.drawable.ocean_12)
private val ocean13 = PictureSheet(R.drawable.ocean_13)
private val sea9Cards = PictureSheet(R.drawable.sea_9_cards)
private val sea11Cards = PictureSheet(R.drawable.sea_11_cards)
private val craps = PictureSheet(R.drawable.craps)
private val roulette = PictureSheet(R.drawable.roulette)
private val rouletteSingle = PictureSheet(R.drawable.roulette_single)
private val casinoWar = PictureSheet(R.drawable.casino_war)
private val baccarat = PictureSheet(R.drawable.baccarat)
private val threeCardPoker = PictureSheet(R.drawable.three_card_poker)
private val horseRacing = PictureSheet(R.drawable.horse_racing)
private val oceanMagic = PictureSheet(R.drawable.ocean_magic)
private val oceanMagicGrand = PictureSheet(R.drawable.ocean_magic_grand)
private val cashMachine = PictureSheet(R.drawable.cash_machine)
private val greenMachine = PictureSheet(R.drawable.green_machine)
private val popper = PictureSheet(R.drawable.popper)
private val battleship = PictureSheet(R.drawable.battleship)
private val oceanGrid = PictureSheet(R.drawable.ocean_grid)
private val abalone = PictureSheet(R.drawable.abalone)
private val shelves = PictureSheet(R.drawable.shelves)
private val parcheesi = PictureSheet(R.drawable.parcheesi)
private val darktower = PictureSheet(R.drawable.darktower)
private val towerpad = PictureSheet(R.drawable.towerpad)

/** What only some houses print on a board. */
private val extras = mapOf(PrintedBoard.CRAPS to PictureSheet(R.drawable.crapsadded), PrintedBoard.BACCARAT to PictureSheet(R.drawable.baccaratadded))

/** What a board is let into. */
private val settings = mapOf(PrintedBoard.TOWERPAD to StandingTower.measured.base.run { Surroundings(PictureSheet(R.drawable.towerbase), Size(width.toFloat(), height.toFloat()), keypad.rect) })

private val pouch = PictureSheet(R.drawable.pouch)

private val Paper = Color(0xFFFAF9F5)

internal object TokenLook : PieceLook(aspect = 1f, corner = 0.5f, R.plurals.pieces_described) {
    override val isCounted get() = false
    override val pick get() = R.string.table_pick_piece

    @Composable
    override fun Face(piece: Piece?, width: Dp, modifier: Modifier, speaks: Boolean, dimmed: Boolean, step: Int) {
        val token = piece as? Token ?: return

        TokenFace(token, modifier.size(width).alpha(if (dimmed) 0.7f else 1f), speaks)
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

internal object ModelLook : FillingLook()

internal object SectionLook : FillingLook(isBuiltIn = true)

/** The picture of [token], over all of [modifier]'s box, turned as it says. */
@Composable
internal fun TokenFace(token: Token, modifier: Modifier, speaks: Boolean = true) {
    val sheet = token.sheet?.let { tokens[it.ordinal] } ?: return
    val said = token.name.shown().takeIf { speaks }

    Box(modifier.rotate(token.turn.toFloat()).clearAndSetSemantics { if (said != null) contentDescription = said }.pictured(sheet, token.picture % TokenSheet.ROOM))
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
private fun Modifier.pictured(board: PrintedBoard): Modifier = when (board) {
    PrintedBoard.MANSION -> pictured(mansion)
    PrintedBoard.STREETS -> pictured(streets)
    PrintedBoard.WORLD -> pictured(world)
    PrintedBoard.ROAD -> pictured(road)
    PrintedBoard.CARDMAT -> pictured(cardmat)
    PrintedBoard.HORSESHOE -> pictured(horseshoe)
    PrintedBoard.DISC -> pictured(disc)
    PrintedBoard.BEDROOM -> pictured(bedroom)
    PrintedBoard.PERFECTION -> pictured(perfection)
    PrintedBoard.SLIDES -> pictured(slides)
    PrintedBoard.CHUTES -> pictured(chutes)
    PrintedBoard.CANDYLAND -> pictured(candyland)
    PrintedBoard.BALDERDASH -> pictured(balderdash)
    PrintedBoard.CATAN -> pictured(catan)
    PrintedBoard.CATAN_LARGE -> pictured(catanLarge)
    PrintedBoard.KNIGHTS -> pictured(knights)
    PrintedBoard.KNIGHTS_LARGE -> pictured(knightsLarge)
    PrintedBoard.CATAN_TALL -> pictured(catanTall)
    PrintedBoard.CATAN_LARGE_TALL -> pictured(catanLargeTall)
    PrintedBoard.CATAN_LARGEST_TALL -> pictured(catanLargestTall)
    PrintedBoard.SEA_7 -> pictured(sea7)
    PrintedBoard.SEA_8 -> pictured(sea8)
    PrintedBoard.SEA_9 -> pictured(sea9)
    PrintedBoard.SEA_10 -> pictured(sea10)
    PrintedBoard.SEA_11 -> pictured(sea11)
    PrintedBoard.SEA_12 -> pictured(sea12)
    PrintedBoard.OCEAN_11 -> pictured(ocean11)
    PrintedBoard.OCEAN_12 -> pictured(ocean12)
    PrintedBoard.OCEAN_13 -> pictured(ocean13)
    PrintedBoard.SEA_9_CARDS -> pictured(sea9Cards)
    PrintedBoard.SEA_11_CARDS -> pictured(sea11Cards)
    PrintedBoard.CRAPS -> pictured(craps)
    PrintedBoard.ROULETTE -> pictured(roulette)
    PrintedBoard.ROULETTE_SINGLE -> pictured(rouletteSingle)
    PrintedBoard.CASINO_WAR -> pictured(casinoWar)
    PrintedBoard.BACCARAT -> pictured(baccarat)
    PrintedBoard.THREE_CARD_POKER -> pictured(threeCardPoker)
    PrintedBoard.HORSE_RACING -> pictured(horseRacing)
    PrintedBoard.OCEAN_MAGIC -> pictured(oceanMagic)
    PrintedBoard.OCEAN_MAGIC_GRAND -> pictured(oceanMagicGrand)
    PrintedBoard.CASH_MACHINE -> pictured(cashMachine)
    PrintedBoard.GREEN_MACHINE -> pictured(greenMachine)
    PrintedBoard.POPPER -> pictured(popper)
    PrintedBoard.DARKTOWER -> pictured(darktower)
    PrintedBoard.TOWERPAD -> pictured(towerpad)
    PrintedBoard.STUDIO -> studio()
    PrintedBoard.BATTLESHIP -> pictured(battleship)
    PrintedBoard.OCEAN_GRID -> pictured(oceanGrid)
    PrintedBoard.ABALONE -> pictured(abalone)
    PrintedBoard.SHELVES -> pictured(shelves)
    PrintedBoard.PARCHEESI -> pictured(parcheesi)
}
