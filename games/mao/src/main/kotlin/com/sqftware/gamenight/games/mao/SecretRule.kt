package com.sqftware.gamenight.games.mao

import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Rank
import com.sqftware.gamenight.table.Suit
import com.sqftware.gamenight.table.capitalized

/** What a card has to be, as it lies on the one [under] it, for a secret rule to apply once it is played. */
sealed interface When {
    fun matches(card: Card, under: Card?): Boolean

    data class OfRank(val rank: Rank) : When {
        override fun matches(card: Card, under: Card?) = card.rank == rank
    }

    data class OfSuit(val suit: Suit) : When {
        override fun matches(card: Card, under: Card?) = card.suit == suit
    }

    data class OfColor(val isRed: Boolean) : When {
        override fun matches(card: Card, under: Card?) = card.suit.isRed == isRed
    }

    data object FaceCard : When {
        override fun matches(card: Card, under: Card?) = card.rank in Rank.JACK..Rank.KING
    }

    data object SameRank : When {
        override fun matches(card: Card, under: Card?) = card.rank == under?.rank
    }

    companion object {
        /** Each kind of card there is to choose, as its maker words it, with which of that there are to choose from: one alone needs no choosing. */
        val kinds: Map<String, Map<String, When>> = mapOf(
            "A rank" to Rank.inSuit.associate { capitalized(it.name) to OfRank(it) },
            "A suit" to Suit.entries.associate { it.word to OfSuit(it) },
            "A color" to mapOf("Red" to OfColor(isRed = true), "Black" to OfColor(isRed = false)),
            "A face card" to mapOf("" to FaceCard),
            "The same rank as the card under it" to mapOf("" to SameRank),
        )
    }
}

/** What follows a card that a secret rule applies to, as its maker words it. */
enum class Then(val word: String) {
    SAY("Say something"),
    SKIP("Skip the next player"),
    REVERSE("Reverse"),
    AGAIN("Play again"),
    DRAW("Next player draws"),
    WILD("Anything may follow"),
}

/** A rule that the winner of a round made up and told nobody: [then] follows a card that [trigger] matches, and where that is to say something, it is [phrase]. */
data class SecretRule(val trigger: When, val then: Then, val phrase: String? = null)

/** A secret rule as far as its maker has got with it: the [kind] of card it is for, which card that is, and whether what then follows is that something [says] so. */
data class Draft(val kind: String? = null, val trigger: When? = null, val says: Boolean = false)
