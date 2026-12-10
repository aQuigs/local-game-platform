package com.sqftware.gamenight.ui.pieces

import com.sqftware.gamenight.cards.CardPictures
import com.sqftware.gamenight.cards.symbolsOf
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.ColorCard
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.ui.Picture
import com.sqftware.gamenight.ui.picturesIn

private val storybook by lazy { picturesIn(CardPictures.storybook) }
private val traditional by lazy { picturesIn(CardPictures.traditional) }
private val decks by lazy { CardPictures.decks.mapValues { (_, svg) -> lazy { picturesIn(svg) } } }
private val deeds by lazy { picturesIn(CardPictures.deeds) }

internal fun storybookPicture(rank: Rank): Picture? = storybook[rank.name]

/** A joker's picture, or half of a face card's: the other half is the same upside down. */
internal fun traditionalPicture(card: Card): Picture? = traditional[if (card.isJoker) "JESTER" else "${card.rank.name}_${card.suit.name}"]

internal fun deckPictures(deck: Deck, card: ColorCard?): List<Picture> = decks[deck]?.value.orEmpty().let { pictures -> deck.symbolsOf(card).mapNotNull(pictures::get) }

internal fun deedPicture(name: String): Picture = deeds.getValue(name)
