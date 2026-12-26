package com.sqftware.gamenight.table

/** How much a push off its line sends a shot with a cue astray, in hundredths, as a player may have it in any game with one. */
const val STRAYS_HIGH = 100
const val STRAYS_LOW = 35
const val STRAYS_OFF = 0

fun straying(key: String): RuleOption.Pick =
    RuleOption.Pick(key, "Shot inaccuracy", listOf(STRAYS_HIGH, STRAYS_LOW, STRAYS_OFF), STRAYS_HIGH, words = mapOf(STRAYS_HIGH to "High", STRAYS_LOW to "Low", STRAYS_OFF to "Off"))
