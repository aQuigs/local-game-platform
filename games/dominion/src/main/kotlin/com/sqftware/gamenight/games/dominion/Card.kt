package com.sqftware.gamenight.games.dominion

import com.sqftware.gamenight.table.CardSet
import com.sqftware.gamenight.table.ScannedCard
import com.sqftware.gamenight.table.capitalized

enum class Type { ACTION, ATTACK, TREASURE, VICTORY }

/** A card of the base game's second edition, with what is printed on it but for what an Action does, which [Doing.does] has. */
enum class Card(val cost: Int, vararg val types: Type, /** What a Treasure is worth. */ val coins: Int = 0, val points: Int = 0) {
    COPPER(0, Type.TREASURE, coins = 1),
    SILVER(3, Type.TREASURE, coins = 2),
    GOLD(6, Type.TREASURE, coins = 3),
    ESTATE(2, Type.VICTORY, points = 1),
    DUCHY(5, Type.VICTORY, points = 3),
    PROVINCE(8, Type.VICTORY, points = 6),
    CURSE(0, points = -1),

    CELLAR(2, Type.ACTION),
    CHAPEL(2, Type.ACTION),
    MOAT(2, Type.ACTION),
    HARBINGER(3, Type.ACTION),
    MERCHANT(3, Type.ACTION),
    VASSAL(3, Type.ACTION),
    VILLAGE(3, Type.ACTION),
    WORKSHOP(3, Type.ACTION),
    BUREAUCRAT(4, Type.ACTION, Type.ATTACK),
    GARDENS(4, Type.VICTORY),
    MILITIA(4, Type.ACTION, Type.ATTACK),
    MONEYLENDER(4, Type.ACTION),
    POACHER(4, Type.ACTION),
    REMODEL(4, Type.ACTION),
    SMITHY(4, Type.ACTION),
    THRONE_ROOM(4, Type.ACTION),
    BANDIT(5, Type.ACTION, Type.ATTACK),
    COUNCIL_ROOM(5, Type.ACTION),
    FESTIVAL(5, Type.ACTION),
    LABORATORY(5, Type.ACTION),
    LIBRARY(5, Type.ACTION),
    MARKET(5, Type.ACTION),
    MINE(5, Type.ACTION),
    SENTRY(5, Type.ACTION),
    WITCH(5, Type.ACTION, Type.ATTACK),
    ARTISAN(6, Type.ACTION),
    ;

    val title: String = name.split('_').joinToString(" ", transform = ::capitalized)
    val piece: ScannedCard = ScannedCard(CardSet.DOMINION, name.lowercase(), title)

    /** Whether every game has it, whatever its [Kingdom]. */
    val isBasic: Boolean get() = this <= CURSE

    val isAction: Boolean get() = Type.ACTION in types
    val isAttack: Boolean get() = Type.ATTACK in types
    val isTreasure: Boolean get() = Type.TREASURE in types
    val isVictory: Boolean get() = Type.VICTORY in types

    /** How many of it the supply starts with. Past [PLAYERS_PER_COPY], the basic cards of a second copy of the game are added. */
    fun copies(players: Int): Int = when (this) {
        COPPER -> 60 * sets(players) - Player.COPPERS * players
        SILVER -> 40 * sets(players)
        GOLD -> 30 * sets(players)
        CURSE -> 10 * (players - 1)
        PROVINCE -> if (players > PLAYERS_PER_COPY) 3 * players else victories(players)
        else -> if (isVictory) victories(players) else 10
    }

    companion object {
        /** As a player holds them: what can be played first comes first. */
        val IN_HAND: Comparator<Card> = compareBy({ !it.isAction }, { it })

        const val PLAYERS_PER_COPY = 4

        private fun sets(players: Int) = if (players > PLAYERS_PER_COPY) 2 else 1
        private fun victories(players: Int) = if (players == 2) 8 else 12
    }
}

/** The sets of ten that the rulebook recommends for the game by itself. */
enum class Kingdom(val title: String, vararg val cards: Card) {
    FIRST_GAME("First Game", Card.CELLAR, Card.MARKET, Card.MERCHANT, Card.MILITIA, Card.MINE, Card.MOAT, Card.REMODEL, Card.SMITHY, Card.VILLAGE, Card.WORKSHOP),
    SIZE_DISTORTION("Size Distortion", Card.ARTISAN, Card.BANDIT, Card.BUREAUCRAT, Card.CHAPEL, Card.FESTIVAL, Card.GARDENS, Card.SENTRY, Card.THRONE_ROOM, Card.WITCH, Card.WORKSHOP),
    DECK_TOP("Deck Top", Card.ARTISAN, Card.BUREAUCRAT, Card.COUNCIL_ROOM, Card.FESTIVAL, Card.HARBINGER, Card.LABORATORY, Card.MONEYLENDER, Card.SENTRY, Card.VASSAL, Card.VILLAGE),
    SLEIGHT_OF_HAND("Sleight of Hand", Card.CELLAR, Card.COUNCIL_ROOM, Card.FESTIVAL, Card.GARDENS, Card.LIBRARY, Card.HARBINGER, Card.MILITIA, Card.POACHER, Card.SMITHY, Card.THRONE_ROOM),
    IMPROVEMENTS("Improvements", Card.ARTISAN, Card.CELLAR, Card.MARKET, Card.MERCHANT, Card.MINE, Card.MOAT, Card.MONEYLENDER, Card.POACHER, Card.REMODEL, Card.WITCH),
    SILVER_AND_GOLD("Silver & Gold", Card.BANDIT, Card.BUREAUCRAT, Card.CHAPEL, Card.HARBINGER, Card.LABORATORY, Card.MERCHANT, Card.MINE, Card.MONEYLENDER, Card.THRONE_ROOM, Card.VASSAL),
}
