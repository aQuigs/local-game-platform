package com.sqftware.gamenight.table

/**
 * What someone at the table without a seat is shown, made from what each seat is shown, in [views], and what it was shown [before]: of
 * every pile, fact and word, the last that every seat alike was shown. Nothing goes blank or missing as seats come to see it differently,
 * which would tell what one of them did, until they are all shown something else alike or none of them has it. A piece lies face down
 * wherever some seat sees it so. Built with constructors and never `copy`, for a field added later to be left out until this names it, but
 * for a pile that every seat is shown just alike, as it is.
 */
fun watched(views: List<TableView>, before: TableView?): TableView {
    fun <T> kept(of: (TableView) -> T): T = views.agreed(before ?: TableView(emptyList()), of)

    // Said of all of them, what partners share is alike for everyone
    val facts = views.mapIndexed { seat, view -> view.factsWithPartners(Seat(seat)) }
    val heldFacts = before?.facts.orEmpty()
    val told = facts.map { it.toHashSet() }
    val shownFacts = (heldFacts + facts.first()).distinct().filter { fact ->
        !fact.isSecret && told.all { fact in it } || fact in heldFacts && told.any { fact in it }
    }

    val notices = views.map { it.notice?.unheard }
    val notice = when {
        notices.distinct().size == 1 -> notices.first()?.run { Notice(text, seat, views.map { it.notice?.sound }.distinct().singleOrNull(), isPassing) }
        before?.notice?.unheard in notices -> before?.notice
        else -> null
    }

    return TableView(
        piles(views.seated(), before), notice, shownFacts, scores = kept { it.scores }, sheet = kept { it.sheet }, acesLow = kept { it.acesLow }, bySuit = kept { it.bySuit }, highToLow = kept { it.highToLow },
        deck = kept { it.deck }, board = kept { it.board }, signs = kept { it.signs }, cash = kept { it.cash }, inPennies = kept { it.inPennies }, hidesMoves = kept { it.hidesMoves },
        ticks = kept { it.ticks }, bankrolls = kept { it.bankrolls },
        // The piles on a board lie as the first seat sees them
        turned = views.first().turned,
    )
}

/**
 * With each hand at its seat, where only the others have it on the board, before them in the order of their own turns, which are not a watcher's. What lies
 * under those moves up in their place. On a printed board, where each has a place of its own, all of it stays.
 */
private fun List<TableView>.seated(): List<TableView> {
    fun PileView.isAcross(from: Int) = place is PilePlace.Cell && layout == PileLayout.SPREAD && id.seat?.let { holder -> holder != Seat(from) && this@seated[holder.index].pile(id)?.place == PilePlace.AtSeat } == true
    if (first().board != null || first().piles.none { it.isAcross(from = 0) }) return this

    val top = first().piles.filter { pile -> !pile.isAcross(from = 0) && all { it.pile(pile.id) != null } }.mapNotNull { (it.place as? PilePlace.Cell)?.row }.minOrNull() ?: 0

    return mapIndexed { seat, view ->
        view.copy(piles = view.piles.map { pile -> if (pile.isAcross(seat)) pile.copy(place = PilePlace.AtSeat) else (pile.place as? PilePlace.Cell)?.let { pile.copy(place = it.copy(row = it.row - top)) } ?: pile })
    }
}

/** Of every pile, the last that every seat alike was shown, in the order they were shown in, as one seat's would tell what changed for it alone. */
private fun piles(views: List<TableView>, before: TableView?): List<PileView> {
    val held = before?.piles.orEmpty()

    // As nearly always, every seat is shown the same piles as before in the same order, which a table that ticks has no time to look up
    if (held.isNotEmpty() && views.all { view -> view.piles.size == held.size && view.piles.indices.all { view.piles[it].id == held[it].id } }) {
        return held.indices.map { at -> alike(views.map { it.piles[at] }) ?: held[at] }
    }

    val heldPiles = held.associateBy { it.id }
    val handled = views.flatMap { view -> view.piles.filter { it.isHandled && it.id.seat != null } }.associateBy { it.holder }
    val piles = views.map { view -> view.piles.map { handled[it.holder]?.takeIf { _ -> it.isHandled }?.run { it.copy(id = id, layout = layout, place = place) } ?: it }.associateBy { it.id } }

    val seen = (heldPiles.keys + piles.flatMap { it.keys }).associateWith { id -> piles.map { it[id] } }
        // But for what its owner alone sees, as an empty place to fill
        .filterNot { (id, each) -> each.withIndex().all { (seat, it) -> it == null || it.isBare && id.seat == Seat(seat) } }
    val now = seen.mapValues { (_, each) -> if (null in each) null else alike(each.filterNotNull()) }
    val taken = now.values.mapNotNull { it?.place }.filterTo(mutableSetOf()) { it is PilePlace.Cell }

    // What is left from before makes way for what every seat now sees in its place
    return now.mapNotNull { (id, pile) -> pile ?: heldPiles[id]?.takeIf { it.place !in taken } }.uncovered()
}

private val PileView.isBare get() = pieces.isEmpty() && chips.isEmpty() && theirs.isEmpty()

/** Without what covers the board for each seat, where all that lies on that is its own business. */
private fun List<PileView>.uncovered(): List<PileView> {
    val covering = filter { (it.place as? PilePlace.Cell)?.shade == Shade.CHOICE }

    return if (covering.all { it.pieces.isEmpty() }) this - covering.toSet() else this
}

/** As every seat sees the same pile, if they see it alike, which they do not where any spot shows two faces, or a face and none. */
private fun alike(each: List<PileView>): PileView? {
    // As most are, such as every square of a board, with nothing that is the business of one seat alone, nor anything below left out
    each.first().let { first -> if (first.secret.isEmpty() && first.paid == 0 && !first.isToBetOn && each.all { it == first }) return first }

    // Laid out as a seat that does not own it sees it, as a watcher owns nothing, and on the table where only some have it loom over theirs
    val unowned = each.filterIndexed { seat, it -> it.id.seat != Seat(seat) }
    val pile = unowned.firstOrNull { it.place != PilePlace.Looming } ?: unowned.firstOrNull() ?: each.first()
    // But on a board that is turned toward each seat, all as the first sees it, for no two to lie in one place
    val place = if (each.all { it.place is PilePlace.Cell }) each.first().place else pile.place
    val pieces = spots(each.map { it.pieces }) ?: return null
    val bet = each.map { it.chips.sum() + it.theirs.sum() }.distinct().singleOrNull()
    if (each.any { it.kind != pile.kind || it.deck != pile.deck } || pile.isToBetOn && bet == null) return null

    val none = PileView(pile.id, "", pile.layout, emptyList())
    fun <T> same(of: (PileView) -> T): T = each.agreed(none, of)

    // Each sees its own bet apart from the others', which come to the same for everyone
    val (chips, theirs) = if (pile.isToBetOn) emptyList<Int>() to chips(checkNotNull(bet)) else same { it.chips } to emptyList()

    return PileView(
        pile.id, same { it.label }, pile.layout, pieces, place, same { it.gaps }, chips, pile.kind, same { it.faded }, same { it.rolls },
        same { it.counts }, same { it.tally }, same { it.glow }, deck = pile.deck, turned = same { it.turned }, theirs = theirs, spaces = same { it.spaces }, on = same { it.on },
        sideways = same { it.sideways }, counters = same { it.counters }, sources = same { it.sources }, isHandled = same { it.isHandled }, tags = same { it.tags }, isNumbered = same { it.isNumbered }, tellsSize = same { it.tellsSize }, heading = same { it.heading },
    )
}

/**
 * As many as the longest has, each face down where some seat sees it so, and else in the form that every seat sees it in alike. Null where
 * there is a spot they do not, or that some see a face at and others nothing.
 */
private fun spots(each: List<List<Piece?>>): List<Piece?>? = List(each.maxOf { it.size }) { position ->
    if (each.any { position in it.indices && it[position] == null }) return@List null

    each.map { it.getOrNull(position) ?: return null }.reduce { one, other -> one.seenAlsoAs(other)?.takeIf { it == other.seenAlsoAs(one) } ?: return null }
}

private val Notice.unheard: Notice get() = Notice(text, seat, isPassing = isPassing)

/** What [of] gives for every one of these alike, or else for [otherwise]. */
private inline fun <A, T> List<A>.agreed(otherwise: A, of: (A) -> T): T {
    val first = of(first())

    return if (all { of(it) == first }) first else of(otherwise)
}
