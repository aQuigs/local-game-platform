package com.sqftware.gamenight.games.reversi

import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Square
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.after

/** What is Rolit's own, by Goliath's rules of 2019: its balls, which show one of four colors, where a disc has only two. */
internal object Rolit {
    /** Clockwise around the board from its near side, which is also the order of play. */
    val colors = listOf("Red", "Yellow", "Green", "Blue")

    /** Where a ball of each color starts, whoever plays. */
    private val middle = listOf(Square(4, 3), Square(3, 3), Square(3, 4), Square(4, 4))

    /** With whoever goes [first] as red. Where three play, the last color is that of a seat after theirs, which nobody has. */
    fun start(first: Seat, players: Int): ReversiState {
        val owners = colors.indices.map { if (it < players) first.after(players, steps = it) else Seat(it) }

        return ReversiState(first, middle.zip(owners).toMap(), players = players)
    }

    /** Where [square] lies in front of whoever has [color], whose side of the board is nearest to them. */
    fun seen(square: Square, color: Int): Square = generateSequence(square) { Square(it.row, 7 - it.column) }.elementAt((-color).mod(colors.size))

    fun ball(color: Int): Token = Token(TokenSheet.ROLIT.picture(color), colors[color].lowercase())
}
