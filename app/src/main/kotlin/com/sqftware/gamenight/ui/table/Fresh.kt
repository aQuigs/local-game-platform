package com.sqftware.gamenight.ui.table

import com.sqftware.gamenight.table.Deed
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.isHand
import com.sqftware.gamenight.table.without

/** How long what has come to a hand is marked while its player sees it. The page has the same. */
internal const val FRESH_MILLIS = 4_000L

/** What is fresh in the hand of each seat played here. On a phone that is passed around, that is all since its seat last had it. */
class FreshHands {
    private val hands = mutableMapOf<Seat, Fresh>()
    private val versions = mutableMapOf<Seat, Int>()

    /**
     * What is fresh in the hand of [seat], now that it is [shown] this. Each game counts its versions anew, and none of its deal is fresh. What
     * is shown ahead of the host is no news, so that a hand that the host gives back what was played is as before. Nor is a last move that is
     * played again, but what it brings is fresh once more.
     */
    fun see(seat: Seat, shown: Snapshot): List<Piece> {
        if (shown.isReplay) hands[seat]?.let { hands[seat] = it.again(shown.view, seat) }
        if (shown.isAhead || shown.isReplay) return hands[seat]?.pieces.orEmpty()

        val before = hands[seat]?.takeIf { versions.getValue(seat) <= shown.version } ?: Fresh()
        versions[seat] = shown.version

        return before.seeing(shown.view, seat).also { hands[seat] = it }.pieces
    }

    fun moved(seat: Seat) {
        hands[seat]?.let { hands[seat] = it.copy(hasMoved = true) }
    }

    fun fade(seat: Seat) {
        hands[seat]?.let { hands[seat] = it.fading() }
    }
}

/**
 * The [pieces] that have come to a hand since its seat's last move and have yet to fade, and those that have [faded], where it [held] these when
 * last shown [view], with others [away] that were laid down for now, and whether it has moved since that. The page works out the same in
 * `fresh.js`: a change to one is a change to both.
 */
internal data class Fresh(
    val view: TableView? = null, val held: List<Piece?> = emptyList(), val away: List<Piece?> = emptyList(), val pieces: List<Piece> = emptyList(), val faded: List<Piece> = emptyList(), val hasMoved: Boolean = false,
) {
    fun seeing(now: TableView, seat: Seat): Fresh {
        if (now == view) return this
        // A try that was refused is no move
        if (now.isRefused(view)) return copy(view = now, hasMoved = false)

        val pile = now.handOf(seat)
        val hand = pile?.pieces.orEmpty()
        // A deed is the same one once it is mortgaged
        val gained = hand.without(held).filterNot { it is Deed && held.any { old -> old is Deed && old.property == it.property } }
        // What was laid down for now is taken back by itself, and never as others are drawn
        val came = if (gained.without(away).isEmpty()) emptyList() else gained
        val isDealt = came.size * 2 > hand.size

        // It leaves gaps until then
        val nowAway = if (pile?.gaps.isNullOrEmpty()) emptyList() else (held + away).without(hand)

        val before = if (isDealt || hasMoved) Fresh() else this

        return Fresh(now, hand, nowAway, before.pieces + if (isDealt) emptyList() else came.filterNotNull(), before.faded)
    }

    fun fading(): Fresh = copy(pieces = emptyList(), faded = faded + pieces)

    /** As a last move is played again, for what had yet to come to the hand of [seat] [then] not to have faded. */
    fun again(then: TableView, seat: Seat): Fresh {
        val yetToCome = held.without(then.handOf(seat)?.pieces.orEmpty())
        val coming = faded.filter { it in yetToCome }

        return copy(pieces = pieces + coming, faded = faded.without(coming))
    }
}

/** With those of [seat]'s hand that are [fresh] marked, but for any that lie face down here. A device with no seat has no hand. */
internal fun TableView.marking(fresh: List<Piece>, seat: Seat?): TableView {
    val hand = seat?.let(::handOf) ?: return this
    val left = fresh.toMutableList()
    val marked = hand.pieces.indices.reversed().filter { left.remove(hand.pieces[it]) }

    return copy(piles = piles.map { if (it === hand) it.copy(glow = it.glow + marked.associateWith { Glow.MOVED }) else it })
}

/** Dice in a hand are rolled, and never new. */
private fun TableView.handOf(seat: Seat): PileView? = piles.firstOrNull { it.id.seat == seat && it.isHand && it.kind != PieceKind.DIE }
