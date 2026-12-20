package com.sqftware.gamenight.games.foursouls

// What an ability may cost

fun cents(many: Int) = Price({ cents(me) >= many }) { lose(many) }

/** So many of the counters on it. */
fun removing(many: Int) = Price({ counters(self) >= many }) { addCounters(self, -many) }

fun discarding(many: Int) = Price({ hand(me).size >= many }) { discard(many) }
