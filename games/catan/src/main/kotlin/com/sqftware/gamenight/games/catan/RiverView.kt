package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet

// Where each kind is on the sheet of what Rivers has, after a bridge in each color
private const val COIN = 6
private const val WEALTHIEST = 7
private const val POOR = 8

private fun token(picture: Int, name: String, turn: Int = 0) = Token(TokenSheet.RIVERTOKENS.picture(picture), name, turn)

internal fun riverToken(tile: Int, turn: Int) = Token(TokenSheet.RIVERTILES.picture(tile), "River", turn)

internal fun bridgeToken(color: Color, turn: Int = 0) = token(color.ordinal, "${color.title} bridge", turn)

internal val coinToken = token(COIN, "Gold")

internal val Settler.token get() = when (this) {
    Settler.WEALTHIEST -> token(WEALTHIEST, "Wealthiest Settler, 1 point")
    Settler.POOR -> token(POOR, "Poor Settler, 2 points less")
}

/** The tile before [seat], if it has the most gold or the least. */
internal fun CatanState.settlerPiles(seat: Seat, isOwn: Boolean): List<PileView> = listOfNotNull(settler(seat)?.let { pile(Piles.won(seat), "", it.token, GoldRow(frame.printed).won).before(isOwn) })
