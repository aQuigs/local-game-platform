package com.sqftware.gamenight.games.fs

import com.sqftware.gamenight.cards.standardDeck
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Deed
import com.sqftware.gamenight.table.Group
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.Rules

/** What FS is played with, and all that turns on it. */
internal interface Pack {
    val cards: List<Piece>
    val kind: PieceKind

    fun handSize(players: Int): Int

    fun setSize(group: Group): Int

    /** How many of the cards the others could glimpse as they are drawn. */
    val slippery: Int

    /** How many cards are left out of play at random, where some are. */
    val outOfPlay: Int

    /** For someone who has never played: what is asked for, what makes a set, and when a draw could be glimpsed. */
    val group: String
    val set: String
    val glimpse: String
}

private val playingCards = Fs.setOption.choices.associateWith(::PlayingCards)

internal val Rules.pack: Pack get() = if (this[Fs.properties]) Properties else playingCards.getValue(this[Fs.setOption])

internal val Piece.group: Group get() = if (this is Deed) group else (this as Card).rank

private class PlayingCards(private val setSize: Int) : Pack {
    override val cards = standardDeck()
    override val kind = PieceKind.CARD

    override fun handSize(players: Int) = if (players <= 3) 7 else 5

    override fun setSize(group: Group) = setSize

    // Few enough to be a rare chance
    override val slippery = 5

    // Enough that the last of a rank is often in neither hand
    override val outOfPlay = 5

    override val group = "rank"
    override val set = "${if (setSize == 4) "all four" else "two"} cards of one rank"
    override val glimpse = "Now and then, the others could glimpse a card as you draw it. When they could"
}

private object Properties : Pack {
    override val cards = Deed.all
    override val kind = PieceKind.DEED

    override fun handSize(players: Int) = if (players <= 3) 5 else 4

    override fun setSize(group: Group) = cards.count { it.group == group }

    override val slippery = cards.size

    // Fewer, as most of its sets are of two or three
    override val outOfPlay = 3

    override val group = "color"
    override val set = "every property of one color, all four railroads or both utilities"
    override val glimpse = "A property's name is on its back too, so whenever you draw one"
}
