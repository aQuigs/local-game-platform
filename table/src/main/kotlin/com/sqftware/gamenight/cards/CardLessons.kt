package com.sqftware.gamenight.cards

import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Suit
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.laid

/** For a [Scene]: these [piles] of [cards], each spread as a hand is held. */
fun fan(vararg piles: String): TableView = fan(*piles.map(::cards).toTypedArray())

fun fan(vararg piles: List<Card>) = TableView(piles.mapIndexed { index, cards -> PileView(PileId("pile$index"), "Pile", PileLayout.FAN, cards) })

/** For a [Scene]: so many cards face down, as a hand is held. */
fun fan(count: Int): TableView = laid(List(count) { null }, PileLayout.FAN)

/** For a [Scene]: a trick of these [cards] in the order they were [played], with the one that wins it lit. */
fun CardOrder.trick(played: String): TableView {
    val cards = cards(played)
    val best = cards.indices.reduce { best, at -> if (beats(cards[at], cards[best])) at else best }

    return TableView(listOf(PileView(PileId("trick"), "Trick", PileLayout.ROW, cards, glow = mapOf(best to Glow.WON))))
}

/** How tricks are played and won where the suit led has to be followed, after what says who leads the [first]. */
fun trickLesson(first: String = "") = Lesson(
    "${first}Each trick, everyone plays one card. Play the suit that was led if you have it, or any card if you don't. " +
        "The highest card of the trump suit wins the trick, or if there is none, the highest card of the suit led. Aces are high. The winner leads the next trick.",
    title = "Tricks",
    shows = trumpBeatsTheSuitLed,
)

private val trumpBeatsTheSuitLed: Illustration get() = CardOrder(Suit.HEARTS).run {
    Illustration(
        listOf(Scene(trick("10C AC 4C KD"), "Clubs were led, so the ace of clubs wins."), Scene(trick("10C AC 4H KD"), "But if hearts are trump, any heart beats it.")),
        "The 10 of clubs is led, and the ace of clubs beats it, the 4 of clubs and the king of diamonds. But when hearts are trump and the 4 of hearts is played in place of the 4 of clubs, it beats them all.",
    )
}
