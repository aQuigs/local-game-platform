package com.sqftware.gamenight.tools.recorder

import com.sqftware.gamenight.platform.seen
import com.sqftware.gamenight.table.Die
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.TableView

// More would bury the few that matter
private const val MOST_MOVES = 60

// What a piece hasn't got only hides what it has
private val NOTHING = Regex("(, )?\\w+=(false|null|\\[]|\\{\\})(?=[,)])")

internal fun List<Piece?>.shown() = joinToString(" ") { (it as? Die)?.face?.toString() ?: it?.toString()?.replace(NOTHING, "") ?: "?" }

/** What each notice from [before] on told seat 0, in turn. */
internal fun List<Match<*>>.said(before: Match<*>): List<String> =
    (listOf(before) + this).map { it.seen.notice }.zipWithNext { last, now -> now?.takeIf { it != last }?.let { "\"${it.seat?.index ?: ""} ${it.text}\"" } }.filterNotNull().distinct()

private fun List<PileView>.told() = joinToString("; ") { "${it.id.name}${it.id.seat?.index ?: ""}: ${it.pieces.shown()}" }

/** The piles that changed from [before] to this, or every one where nothing was before. */
private fun TableView.changedSince(before: TableView?): List<PileView> = piles.filter { before?.pile(it.id)?.pieces.orEmpty() != it.pieces }

/** What seat 0 sees of this. */
internal fun Match<*>.open(): String = seen.changedSince(null).told()

/** What it moves, by the pieces in the [view] of its seat. */
private fun Move.pieces(view: TableView): String = when (this) {
    is Move.Play -> positions.map { view.pile(from)?.pieces?.getOrNull(it) }
    is Move.Roll -> kept.map { view.pile(pile)?.pieces?.getOrNull(it) }
    is Move.Flip -> view.pile(from)?.pieces?.takeLast(1).orEmpty()
    else -> emptyList()
}.takeIf { it.isNotEmpty() }?.let { " (${it.shown()})" }.orEmpty()

/** What this move did, for whoever writes a line about it: what it moved, what changed, and what was said of it. */
internal fun Played.told(): String {
    val by = recorded.move?.let { move -> before.shownTo(recorded.seat).run { move.pieces(view) + if (moves.size == 1) " its only move" else "" } }.orEmpty().trim()
    val steps = if (after.size > 1) "in ${after.size} steps" else ""

    return listOf(by, steps, after.last().seen.changedSince(before.seen).told(), after.said(before).joinToString(" ")).filter { it.isNotEmpty() }.joinToString(" | ")
}

/** Every pile with anything to see in it, by whichever seat sees the most of it. */
internal fun Match<*>.dealt(): String = seats.flatMap { snapshot(it).view.piles }.groupBy { it.id }.values
    .mapNotNull { seen -> seen.maxBy { pile -> pile.pieces.count { it != null } }.takeIf { pile -> pile.pieces.any { it != null } } }.told()

/** All that this leaves on the table, what each seat alone sees of it, and the moves it is offered, or only those that [wanted] is in. */
internal fun Match<*>.told(wanted: String?): String = buildString {
    val open = seen

    appendLine("The table, as seat 0 sees it: ${open()}")
    open.notice?.let { appendLine("Notice: ${it.seat?.index ?: ""} ${it.text}") }
    if (open.facts.isNotEmpty()) appendLine("Facts: ${open.facts.joinToString("; ") { "${it.words}${it.seats.map { seat -> seat.index }.ifEmpty { "" }}" }}")
    if (open.scores.isNotEmpty()) appendLine("Scores: ${open.scores}")
    timer?.let { appendLine("Time runs out in $it") }
    outcome?.let { appendLine("Over: ${it.places.map { place -> place.map { seat -> seat.index } }}") }

    for (seat in seats) {
        val (view, moves) = shownTo(seat).run { view to moves }
        val own = view.changedSince(open).filter { pile -> pile.pieces.any { it != null } }

        if (seat.index > 0 && own.isNotEmpty()) appendLine("Only seat ${seat.index} sees: ${own.told()}")
        if (moves.isEmpty()) continue

        val numbered = moves.withIndex().filter { (_, move) -> wanted == null || wanted in move.written }
        appendLine("Seat ${seat.index} may make ${moves.size} moves${view.notice?.takeIf { it != open.notice }?.let { ", told \"${it.text}\"" }.orEmpty()}:")
        for ((index, move) in if (wanted == null) numbered.take(MOST_MOVES) else numbered) {
            appendLine("  #${index + 1} ${move.written}${move.pieces(view)}")
        }
        if (wanted == null && numbered.size > MOST_MOVES) appendLine("  and ${numbered.size - MOST_MOVES} more: say what is to be in them after the script's name to see those alone")
    }
}
