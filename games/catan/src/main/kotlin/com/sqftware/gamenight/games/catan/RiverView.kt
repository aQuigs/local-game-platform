package com.sqftware.gamenight.games.catan

import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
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
private val wealthiestToken = token(WEALTHIEST, "Wealthiest Settler, 1 point")
private val poorToken = token(POOR, "Poor Settler, 2 points less")

private val CatanState.row get() = GoldRow(frame.printed)

/** The bank's gold, of which there is always more, and what the mover asks for of it. */
internal fun CatanState.bankGold(): List<PileView> = if (!scenario.hasGold) emptyList() else listOf(
    pile(Piles.stack(Resource.GOLD), Resource.GOLD.word, coinToken, row.bank),
    counted(Piles.goldAsked, coinToken, trade.asked.count(Resource.GOLD::equals), PileLayout.STACK, row.asked),
)

/** Its coins, which everyone else is told the number of, and those it has set out. */
internal fun CatanState.goldPiles(seat: Seat, isOwn: Boolean): List<PileView> = if (!scenario.hasGold) emptyList() else listOfNotNull(
    counted(Piles.gold(seat), coinToken, hand(seat).count(Resource.GOLD::equals), PileLayout.STACK, row.own).takeIf { isOwn },
    counted(Piles.goldOut(seat), coinToken, setOutBy(seat).count(Resource.GOLD::equals), PileLayout.STACK, if (isOwn) row.out else PilePlace.InMiddle),
)

/** The tile before [seat], if it has the most gold or the least. */
internal fun CatanState.settler(seat: Seat): Token? = (own as Rivers).let { if (it.isWealthiest(this, seat)) wealthiestToken else poorToken.takeIf { _ -> it.isPoor(this, seat) } }

internal fun CatanState.settlerPiles(seat: Seat, isOwn: Boolean): List<PileView> = listOfNotNull(
    settler(seat)?.let { pile(Piles.won(seat), "", it, row.settler) }?.let { if (isOwn) it else it.copy(layout = PileLayout.ROW, place = PilePlace.AtSeat) },
)
