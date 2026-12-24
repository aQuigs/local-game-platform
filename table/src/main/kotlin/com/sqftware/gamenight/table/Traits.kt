package com.sqftware.gamenight.table

import kotlinx.serialization.Serializable

/**
 * How long a game mostly takes by its usual rules: up to a quarter of an hour, up to three quarters of one, or longer. One with no end of its
 * own, which anyone leaves when they like, is short.
 */
@Serializable
enum class Length { SHORT, MEDIUM, LONG }

/**
 * How soon someone new has fun, however hard it is to win. With an easy one, whoever has heard the rules is not lost in their first game. A
 * moderate one takes a game or two to get, and a hard one some strategy.
 */
@Serializable
enum class Difficulty { EASY, MODERATE, HARD }

/** What a game is like to play, for whoever looks for one, as nothing else about it tells. */
data class Traits(val length: Length, val difficulty: Difficulty)
