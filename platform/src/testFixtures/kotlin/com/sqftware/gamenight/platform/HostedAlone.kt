package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Outcome

/** Runs this match on this device alone, kept nowhere, and answers with a link to each of its seats. [onOver] is told once how it ends. */
fun Match<*>.hosted(pace: Pace = Pace.UNHURRIED, onOver: (Outcome) -> Unit = {}): List<SeatLink> = HostedMatch(onOnePhone(), pace = pace, onOver = { outcome, _ -> onOver(outcome) }).links
