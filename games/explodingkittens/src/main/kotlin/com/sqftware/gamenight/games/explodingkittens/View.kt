package com.sqftware.gamenight.games.explodingkittens

import com.sqftware.gamenight.table.Count
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Glow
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
 * The middle of the table is so many cells across and down, each as wide for its height as a card. The deck and the discards have its far corners,
 * and between them lies a kitten that was drawn, or the card that someone asks for. What is played lies along the near edge.
 */
private const val ACROSS = 48
private const val DOWN = 26
private const val CARD = 12
private const val KITTEN = 14

/** The room for a word at the foot of a card. */
private const val FOOT = 2

internal const val HAND = "hand"
internal fun handPile(seat: Seat) = PileId(HAND, seat)
private fun lostPile(seat: Seat) = PileId("lost", seat)
internal val deckPile = PileId("deck")
private val discardPile = PileId("discard")
internal val playedPile = PileId("played")

/** Of the seat it is for, or someone who watches would be shown it. */
internal fun laidPile(index: Int, by: Seat) = PileId("laid out $index", by)

/** What three alike may ask for. */
internal val nameable = Card.entries - Card.EXPLODING_KITTEN

/** What [by] is shown. */
internal fun KittensState.seen(by: Seat): TableView = TableView(
    inMiddle() + laidOut(by) + contenders.seats.flatMap { inFrontOf(it, by) },
    notice = notice,
    facts = facts(),
    ask = when {
        by in waitsFor -> asking()
        // Whoever has said OK, or played what is to be stopped
        stage is Stage.Pending && by in contenders.stillIn && this[by].any { it.card == Card.NOPE } -> "You can still Nope it"
        else -> ""
    },
    deck = Deck.KITTENS,
    silence = if (stage is Stage.Pending) OKAY else "",
)

private fun lying(id: PileId, pieces: List<ScannedCard?>, cell: PilePlace.Cell, label: String = "") = PileView(id, label, PileLayout.STACK, pieces, cell, deck = Deck.KITTENS)

private fun KittensState.inMiddle(): List<PileView> {
    val kitten = when (stage) {
        is Stage.Drawn -> stage.kitten
        is Stage.Hiding -> stage.kitten
        else -> null
    }
    val wanted = ((stage as? Stage.Pending)?.deed as? Deed.Ask)?.card

    return listOfNotNull(
        lying(deckPile, deck.map { null }, bare(0, 0, CARD, CARD), "Deck"),
        lying(discardPile, discards.map { it.piece }, bare(ACROSS - CARD, 0, CARD, CARD), "Discards"),
        kitten?.let { lying(PileId("kitten"), listOf(it.piece), bare((ACROSS - KITTEN) / 2, 0, KITTEN, KITTEN)).copy(glow = if (stage is Stage.Drawn) mapOf(0 to Glow.THREATENED) else emptyMap()) },
        wanted?.let { lying(PileId("wanted"), listOf(it.pieces.first()), bare((ACROSS - CARD) / 2, 0, CARD, CARD)).copy(tags = mapOf(0 to Tag("wanted"))) },
        lying(playedPile, played.map { it.piece }, bare(0, DOWN - CARD, ACROSS, CARD)).copy(layout = PileLayout.SPREAD),
    )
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
        Stage.Peeking -> deck.asReversed().take(SEEN).zip(listOf("first", "second", "third")) { copy, place -> copy.piece to Tag(place) }
        else -> emptyList()
    }
    if (by != turn || cards.isEmpty()) return emptyList()

    return cards.zip(inRows(listOf(cards.size), ACROSS, DOWN, apart = if (stage is Stage.Peeking) FOOT else 0)).mapIndexed { index, (card, cell) -> lying(laidPile(index, by), listOf(card.first), cell.over()).copy(tags = card.second?.let { mapOf(0 to it) }.orEmpty()) } +
        cover(ACROSS, DOWN).copy(id = PileId("laid out", by))
}

private fun KittensState.facts(): List<Fact> = listOfNotNull(
    Fact("${Count(deck.count { it.card == Card.EXPLODING_KITTEN }, "kitten", "kittens")} in ${Count(deck.size, "card", "cards")}"),
    if (attacked > 0) Fact("${Count(attacked, "turn", "turns")} to take", seats = setOf(turn)) else null,
    stage.wish?.let { (of, what) -> Fact(what, seats = setOf(of)) },
)

/** Whose cards someone is after, and how that is said over them. */
private val Stage.wish: Pair<Seat, String>? get() = when (this) {
    is Stage.Naming -> of to ASKED
    is Stage.Pending -> when (deed) {
        is Deed.Favor -> deed.of to FAVORED
        is Deed.Steal -> deed.of to ROBBED
        is Deed.Ask -> deed.of to ASKED
        is Deed.Alone, Deed.Retrieve -> null
    }
    is Stage.Giving -> of to FAVORED
    is Stage.Stealing -> of to ROBBED
    else -> null
}

private const val ASKED = "asked for a card"
private const val FAVORED = "asked a favor"
private const val ROBBED = "being robbed"

private fun KittensState.asking(): String = when (stage) {
    Stage.Playing -> "Play a card, or draw to end your turn"
    is Stage.Naming -> "Which card do you want?"
    is Stage.Pending -> "Nope it?"
    Stage.Peeking -> "The next cards of the deck"
    is Stage.Giving -> "Give ${turn.named} a card"
    is Stage.Stealing -> "Take a card from ${stage.of.named}"
    Stage.Retrieving -> "Take a card"
    is Stage.Drawn -> "Defuse it!"
    is Stage.Hiding -> "Hide it where?"
}
