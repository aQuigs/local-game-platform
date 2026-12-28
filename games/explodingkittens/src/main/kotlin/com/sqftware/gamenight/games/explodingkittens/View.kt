package com.sqftware.gamenight.games.explodingkittens

import com.sqftware.gamenight.table.Count
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.ORDINALS
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.ScannedCard
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Tag
import com.sqftware.gamenight.table.bare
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
internal val deckPile = PileId("deck")
private val discardPile = PileId("discard")
internal val playedPile = PileId("played")

internal fun laidPile(index: Int) = PileId("laid out $index")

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

private fun lying(id: PileId, pieces: List<ScannedCard?>, place: PilePlace = PilePlace.AtSeat, label: String = "") = PileView(id, label, PileLayout.STACK, pieces, place)

private fun KittensState.inMiddle(): List<PileView> {
    val wanted = ((stage as? Stage.Pending)?.deed as? Deed.Ask)?.card

    return listOfNotNull(
        lying(deckPile, deck.map { null }, bare(0, 0, CARD, CARD), "Deck"),
        lying(discardPile, discards.map { it.piece }, bare(ACROSS - CARD, 0, CARD, CARD), "Discards"),
        stage.kitten?.let { lying(PileId("kitten"), listOf(it.piece), bare((ACROSS - KITTEN) / 2, 0, KITTEN, KITTEN)).copy(glow = if (stage is Stage.Drawn) mapOf(0 to Glow.THREATENED) else emptyMap()) },
        wanted?.let { lying(PileId("wanted"), listOf(it.pieces.first()), bare((ACROSS - CARD) / 2, 0, CARD, CARD)).copy(tags = mapOf(0 to Tag("wanted"))) },
        lying(playedPile, played.map { it.piece }, bare(0, DOWN - CARD, ACROSS, CARD)).copy(layout = PileLayout.SPREAD),
    )
}

private fun KittensState.inFrontOf(seat: Seat, by: Seat): List<PileView> = listOfNotNull(
    lost[seat]?.let { lying(PileId("lost", seat), listOf(it.piece)) },
    PileView(handPile(seat), "", PileLayout.SPREAD, this[seat].map { if (seat == by) it.piece else null }, playsAtTouch = seat == by && stage is Stage.Pending),
)

/** What only [by] is shown, laid out over the middle. */
private fun KittensState.laidOut(by: Seat): List<PileView> {
    val cards = when {
        by != turn -> null
        stage is Stage.Naming -> nameable.map { it.pieces.first() }
        stage is Stage.Retrieving -> retrievable.map { it.piece }
        stage is Stage.Peeking -> deck.asReversed().take(SEEN).map { it.piece }
        else -> null
    } ?: return emptyList()
    val isInOrder = stage is Stage.Peeking

    return cards.mapIndexed { index, card -> lying(laidPile(index), listOf(card)).copy(tags = if (isInOrder) mapOf(0 to Tag(ORDINALS[index])) else emptyMap()) }
        .over(ACROSS, DOWN, apart = if (isInOrder) FOOT else 0)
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
    is Stage.Drawn -> if (this[turn].any { it.card == Card.DEFUSE }) "Defuse it!" else ""
    is Stage.Hiding -> "Hide it where?"
}
