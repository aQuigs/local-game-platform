package com.sqftware.gamenight.games.explodingkittens

import com.sqftware.gamenight.table.Count
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.ScannedCard
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Tag
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.cover
import com.sqftware.gamenight.table.inRows
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.over

/**
 * The middle of the table is so many cells across and down, each as wide for its height as a card, with the deck and the discards at its sides so wide.
 * Nothing lies in the last row, since cards that are fanned there would have the table take all the height that others need.
 */
private const val ACROSS = 48
private const val DOWN = 25
private const val SIDE = 13

/** What is played lies between those, and as high as the card that is asked for. */
private const val BETWEEN = ACROSS - 2 * SIDE - 2
private const val HALF = (DOWN - 1) / 2

internal const val HAND = "hand"
internal fun handPile(seat: Seat) = PileId(HAND, seat)
private fun lostPile(seat: Seat) = PileId("lost", seat)
internal val deckPile = PileId("deck")
private val discardPile = PileId("discard")
internal val playedPile = PileId("played")
internal val kittenPile = PileId("kitten")

/** Of the seat it is for, or someone who watches would be shown it. */
internal fun laidPile(index: Int, by: Seat) = PileId("laid out $index", by)

/** What three alike may ask for. */
internal val nameable = Card.entries - Card.EXPLODING_KITTEN

/** What [by] is shown. */
internal fun KittensState.seen(by: Seat): TableView = TableView(
    inMiddle() + laidOut(by) + contenders.seats.flatMap { inFrontOf(it, by) },
    notice = notice,
    facts = facts(),
    ask = if (by in waitsFor) asking() else "",
    deck = Deck.KITTENS,
    silence = if (stage is Stage.Pending) OKAY else "",
)

private fun lying(id: PileId, pieces: List<ScannedCard?>, cell: PilePlace.Cell, label: String = "", layout: PileLayout = PileLayout.STACK, tags: Map<Int, Tag> = emptyMap()) =
    PileView(id, label, layout, pieces, cell, deck = Deck.KITTENS, tags = tags)

private fun KittensState.inMiddle(): List<PileView> {
    val kitten = when (stage) {
        is Stage.Drawn -> stage.kitten
        is Stage.Hiding -> stage.kitten
        else -> null
    }
    val wanted = ((stage as? Stage.Pending)?.deed as? Deed.Ask)?.card
    val between = SIDE + 1

    return listOf(
        lying(deckPile, deck.map { null }, bare(0, (DOWN - 1 - SIDE) / 2, SIDE, SIDE), "Deck"),
        lying(discardPile, discards.map { it.piece }, bare(ACROSS - SIDE, (DOWN - 1 - SIDE) / 2, SIDE, SIDE), "Discards"),
    ) + if (kitten != null) {
        lying(kittenPile, listOf(kitten.piece) + played.map { it.piece }, bare(between, 1, BETWEEN, DOWN - 3), layout = PileLayout.FAN)
    } else {
        lying(playedPile, played.map { it.piece }, if (wanted == null) bare(between, HALF / 2, BETWEEN, HALF) else bare(between, 0, BETWEEN, HALF), layout = PileLayout.FAN)
    } + listOfNotNull(wanted?.let { lying(PileId("wanted"), listOf(it.pieces.first()), bare((ACROSS - HALF) / 2, HALF, HALF, HALF - 1), tags = mapOf(0 to Tag("wanted"))) })
}

private fun KittensState.inFrontOf(seat: Seat, by: Seat): List<PileView> = listOfNotNull(
    lost[seat]?.let { PileView(lostPile(seat), "", PileLayout.STACK, listOf(it.piece), deck = Deck.KITTENS) },
    PileView(
        handPile(seat), "", PileLayout.SPREAD, this[seat].map { if (seat == by) it.piece else null }, deck = Deck.KITTENS,
        playsAtTouch = seat == by && stage is Stage.Pending && seat in waitsFor,
    ),
)

/** What only [by] is shown, laid out over the middle. */
private fun KittensState.laidOut(by: Seat): List<PileView> {
    val cards = when (stage) {
        is Stage.Naming -> nameable.map { it.pieces.first() to null }
        Stage.Retrieving -> retrievable.map { it.piece to null }
        Stage.Peeking -> deck.asReversed().take(SEEN).zip(listOf("1st", "2nd", "3rd")) { copy, place -> copy.piece to Tag(place) }
        else -> emptyList()
    }
    if (by != turn || cards.isEmpty()) return emptyList()

    return cards.zip(inRows(listOf(cards.size), ACROSS, DOWN)).mapIndexed { index, (card, cell) -> lying(laidPile(index, by), listOf(card.first), cell.over(), tags = card.second?.let { mapOf(0 to it) }.orEmpty()) } +
        cover(ACROSS, DOWN).copy(id = PileId("laid out", by))
}

private fun KittensState.facts(): List<Fact> = listOfNotNull(
    Fact("Kittens in the deck", "${deck.count { it.card == Card.EXPLODING_KITTEN }}"),
    if (attacked > 0) Fact("${Count(attacked, "turn", "turns")} to take", seats = setOf(turn)) else null,
)

private fun KittensState.asking(): String = when (stage) {
    Stage.Playing -> "Play a card, or draw to end your turn"
    is Stage.Naming -> "Which card do you want?"
    is Stage.Pending -> "Nope it?"
    Stage.Peeking -> "The next cards of the deck"
    is Stage.Giving -> "Give ${turn.named} a card"
    is Stage.Stealing -> "Take a card from ${stage.of.named}"
    Stage.Retrieving -> "Take a card"
    is Stage.Drawn -> "Defuse it!"
    is Stage.Hiding -> "Hide the kitten in the deck"
}
