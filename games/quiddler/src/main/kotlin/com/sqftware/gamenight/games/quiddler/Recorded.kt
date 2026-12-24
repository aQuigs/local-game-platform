package com.sqftware.gamenight.games.quiddler

import com.sqftware.gamenight.games.quiddler.Quiddler.deck
import com.sqftware.gamenight.games.quiddler.Quiddler.discards
import com.sqftware.gamenight.games.quiddler.Quiddler.hand
import com.sqftware.gamenight.games.quiddler.Quiddler.places
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Recorded
import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.Seat

private val ann = Seat(0)
private val bea = Seat(1)

/** A first hand in which each lays a word, dealt what has one player throw away the letter that the other is waiting for. */
internal val recorded = Recording(seats = 2, seed = 9131, still = 10, "The first hand is of three cards. Ann has a QU and two Ts.", listOf(
    Recorded(ann, draw(ann, deck), "Ann draws the top card of the deck. It's an L, which spells nothing here."),
    Recorded(ann, discard(ann, 3), "So Ann discards it."),
    Recorded(bea, draw(bea, deck), "Bea draws a card too."),
    Recorded(bea, discard(bea, 0), "Bea discards an I, just what Ann needs."),
    Recorded(ann, draw(ann, discards), "Ann takes it. Now all of Ann's cards but one spell a word."),
    Recorded(ann, lay(ann, 2, 3, 0), "Ann lays QUIT. Bea can't see it yet."),
    Recorded(ann, discard(ann, 0), "Ann discards the last card and goes out. Bea has one more turn."),
    Recorded(bea, draw(bea, deck), "Bea draws a card."),
    Recorded(bea, lay(bea, 1, 2, 3), "Bea lays a word as well."),
    Recorded(bea, discard(bea, 0), "It's HOE, for 11 points. QUIT is worth 14, and 10 more as the longest word."),
))

internal fun draw(seat: Seat, from: PileId) = Move.Flip(from, hand(seat))

internal fun lay(seat: Seat, vararg positions: Int, word: Int = 0) = Move.Play(hand(seat), positions.toList(), places(seat)[word], word = "Lay", isSpelled = true)

internal fun discard(seat: Seat, position: Int) = Move.Play(hand(seat), listOf(position), discards, word = "Discard")
