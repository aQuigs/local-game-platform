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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import com.sqftware.gamenight.R
import com.sqftware.gamenight.platform.shown
import com.sqftware.gamenight.table.PictureCard
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Shade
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
private val craps = PictureSheet(R.drawable.craps)
private val roulette = PictureSheet(R.drawable.roulette)
private val rouletteSingle = PictureSheet(R.drawable.roulette_single)
private val casinoWar = PictureSheet(R.drawable.casino_war)
private val baccarat = PictureSheet(R.drawable.baccarat)
private val popper = PictureSheet(R.drawable.popper)
private val battleship = PictureSheet(R.drawable.battleship)
private val oceanGrid = PictureSheet(R.drawable.ocean_grid)
private val darktower = PictureSheet(R.drawable.darktower)

/** What only some houses print on a board. */
private val extras = mapOf(PrintedBoard.CRAPS to PictureSheet(R.drawable.crapsadded), PrintedBoard.BACCARAT to PictureSheet(R.drawable.baccaratadded))

private val pouch = PictureSheet(R.drawable.pouch)

private val Paper = Color(0xFFFAF9F5)

internal object TokenLook : PieceLook(aspect = 1f, corner = 0.5f, R.plurals.pieces_described) {
    override val isCounted get() = false
    override val pick get() = R.string.table_pick_piece

    @Composable
    override fun Face(piece: Piece?, width: Dp, modifier: Modifier, speaks: Boolean, dimmed: Boolean, step: Int) {
        val token = piece as? Token ?: return

        TokenFace(token, modifier.size(width).rotate(token.turn.toFloat()), speaks)
    }
}

/** A token stretched to whatever shape its place is. */
internal object ModelLook : PieceLook(aspect = 1f, corner = 0f, R.plurals.pieces_described) {
    override val isFilling get() = true
    override val isCounted get() = false

    @Composable
    override fun Face(piece: Piece?, width: Dp, modifier: Modifier, speaks: Boolean, dimmed: Boolean, step: Int) {
        (piece as? Token)?.let { TokenFace(it, modifier.size(width), speaks) }
    }
}

/** The picture of [token], over all of [modifier]'s box. */
@Composable
internal fun TokenFace(token: Token, modifier: Modifier, speaks: Boolean = true) {
    val sheet = tokens.getOrNull(token.picture / TokenSheet.ROOM) ?: return
    val said = token.name.shown().takeIf { speaks }

    Box(modifier.clearAndSetSemantics { if (said != null) contentDescription = said }.pictured(sheet, token.picture % TokenSheet.ROOM))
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
    PrintedBoard.CRAPS -> pictured(craps)
    PrintedBoard.ROULETTE -> pictured(roulette)
    PrintedBoard.ROULETTE_SINGLE -> pictured(rouletteSingle)
    PrintedBoard.CASINO_WAR -> pictured(casinoWar)
    PrintedBoard.BACCARAT -> pictured(baccarat)
    PrintedBoard.POPPER -> pictured(popper)
    PrintedBoard.DARKTOWER -> pictured(darktower)
    PrintedBoard.STUDIO -> studio()
    PrintedBoard.BATTLESHIP -> pictured(battleship)
    PrintedBoard.OCEAN_GRID -> pictured(oceanGrid)
}
