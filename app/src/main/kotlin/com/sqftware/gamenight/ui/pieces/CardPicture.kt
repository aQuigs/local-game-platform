package com.sqftware.gamenight.ui.pieces

import com.sqftware.gamenight.cards.CardPictures
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.CardSign
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.ui.Picture
import com.sqftware.gamenight.ui.picturesIn

private val storybook by lazy { picturesIn(CardPictures.storybook) }
private val traditional by lazy { picturesIn(CardPictures.traditional) }
private val signs by lazy { picturesIn(CardPictures.signs) }

internal fun storybookPicture(rank: Rank): Picture? = storybook[rank.name]

/** A joker's picture, or half of a face card's: the other half is the same upside down. */
internal fun traditionalPicture(card: Card): Picture? = traditional[if (card.isJoker) "JESTER" else "${card.rank.name}_${card.suit.name}"]

internal fun signPicture(sign: CardSign): Picture? = signs[(if (sign == CardSign.WILD_DRAW) CardSign.WILD else sign).name]
