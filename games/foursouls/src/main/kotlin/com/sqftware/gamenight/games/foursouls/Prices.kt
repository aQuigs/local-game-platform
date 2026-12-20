package com.sqftware.gamenight.games.foursouls

// What an ability may cost

fun cents(many: Int) = Price({ cents(me) >= many }) { lose(many) }

/** So many of the counters on it. */
fun removing(many: Int) = Price({ counters(self) >= many }) { addCounters(self, -many) }

fun discarding(many: Int) = Price({ hand(me).size >= many }) { discard(many) }

/** So many of their own items. */
fun destroying(many: Int) = Price({ every(myItem.nonEternal).size >= many }) { repeat(many) { destroy(choose(every(myItem.nonEternal), says = "Destroy which item?")) } }

/** Another of their items, to another player. */
val givingAnItem = Price({ every(myOtherItem.nonEternal).isNotEmpty() && others.isNotEmpty() }) {
    val item = choose(every(myOtherItem.nonEternal), says = "Give which item?")
    pass(item, to = checkNotNull(choosePlayer(others, says = "Give it to whom?")))
}
