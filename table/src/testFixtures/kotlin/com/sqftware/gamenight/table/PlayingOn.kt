package com.sqftware.gamenight.table

import kotlin.random.Random

/** Any move, though most games left to chance would end in a few turns by someone resigning, so one that is said only once in so many. */
fun Snapshot.playingOn(random: Random, oneIn: Int = 20): Move = (moves.filterNot { it is Move.Say }.takeIf { it.isNotEmpty() && random.nextInt(oneIn) > 0 } ?: moves).random(random)
