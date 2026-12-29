package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.MOST_SEATED
import com.sqftware.gamenight.table.Results
import kotlin.time.Duration.Companion.days

/** Far more than any game has. */
private const val MOST_LINES = 30

/** As much of these as a screen can show, whatever a host says. */
internal fun Results.shown() = Results(
    totals.take(MOST_LINES).map { it.copy(one = it.one.shown(), many = it.many.shown()) },
    seconds.coerceIn(0, 7.days.inWholeSeconds),
    lines.take(MOST_LINES).map { it.copy(label = it.label.shown(Results.LONGEST_LABEL)) },
    chart?.takeIf { it.isWhole && it.courses.size <= MOST_SEATED }?.let { it.copy(label = it.label.shown(Results.LONGEST_LABEL)) },
)
