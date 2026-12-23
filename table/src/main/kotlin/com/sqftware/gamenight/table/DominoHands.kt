package com.sqftware.gamenight.table

val List<Domino>.dots: Int get() = sumOf { it.dots }

/** What is said as the last tile is played. */
val List<Domino>.goingOut: String? get() = "Domino!".takeIf { size == 1 }

/** So many hands of [each] from the first of these, sorted. */
fun List<Domino>.hands(count: Int, each: Int): List<List<Domino>> = take(count * each).chunked(each) { hand -> hand.sortedWith(compareBy({ it.first }, { it.second })) }

fun dominoPile(id: PileId, label: String, layout: PileLayout, tiles: List<Domino?>, place: PilePlace = PilePlace.AtSeat) = PileView(id, label, layout, tiles, place, kind = PieceKind.DOMINO)

/** Each seat's hand, as [seat] sees it: its own, and once they are [over][isOver], all the others turned up. */
fun Map<Seat, List<Piece>>.views(kind: PieceKind, seat: Seat, isOver: Boolean): List<PileView> = map { (owner, tiles) ->
    val isTurnedUp = isOver && owner != seat

    PileView(PileId("hand", owner), "Hand", if (isTurnedUp) PileLayout.ROW else PileLayout.SPREAD, tiles.map { tile -> tile.takeIf { isOver || owner == seat } }, kind = kind)
}

/** How much each seat still holds. */
fun Map<Seat, List<Domino>>.facts(): List<Fact> = map { (owner, tiles) -> Fact("Dots", "${tiles.dots}", setOf(owner)) }
