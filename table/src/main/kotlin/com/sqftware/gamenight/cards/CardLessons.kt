package com.sqftware.gamenight.cards

import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Glow
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.TableView

/** For a [Scene]: these [piles] of [cards], each spread as a hand is held. */
fun fan(vararg piles: String): TableView = fan(*piles.map(::cards).toTypedArray())

fun fan(vararg piles: List<Card>) = TableView(piles.mapIndexed { index, cards -> PileView(PileId("pile$index"), "Pile", PileLayout.FAN, cards) })

/** For a [Scene]: a trick of these [cards] in the order they were [played], with the one that wins it lit. */
fun CardOrder.trick(played: String): TableView {
    val cards = cards(played)
    val best = cards.indices.reduce { best, at -> if (beats(cards[at], cards[best])) at else best }

    return TableView(listOf(PileView(PileId("trick"), "Trick", PileLayout.ROW, cards, glow = mapOf(best to Glow.WON))))
}
