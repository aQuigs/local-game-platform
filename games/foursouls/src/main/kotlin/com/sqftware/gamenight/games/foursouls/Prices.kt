package com.sqftware.gamenight.games.foursouls

// What an ability may cost

/** Less, for what someone has, by whatever has them pay less. */
fun cents(many: Int): Price {
    fun Scope.cost() = (many - if (self?.at is Spot.With) table.sum(Stat.USE_DISCOUNT, me.target) else 0).coerceAtLeast(0)

    return Price({ cents(me) >= cost() }) { lose(cost(), isPrice = true) }
}

/** So many of the counters on it, or as many as its player likes, which its effect then goes by. */
fun removing(many: Int) = Price({ counters(self) >= many }) { addCounters(self, -many) }
val removingAny = Price({ counters(self) > 0 }) {
    val many = chooseNumber(1..counters(self), says = "Remove how many counters?")
    addCounters(self, -many)
    paid = many
}

fun discarding(many: Int) = Price({ hand(me).size >= many }) { discard(many, isPrice = true) }

/** So many of their own items. */
fun destroying(many: Int) = Price({ every(myItem.nonEternal).size >= many }) { repeat(many) { destroy(choose(every(myItem.nonEternal), says = "Destroy which item?")) } }
val destroyingThis = Price({ self?.isEternal == false }) { destroy(self) }

/** Another of their items, to another player. */
val givingAnItem = Price({ every(myOtherItem.nonEternal).isNotEmpty() && others.isNotEmpty() }) {
    val item = choose(every(myOtherItem.nonEternal), says = "Give which item?")
    pass(item, to = checkNotNull(choosePlayer(others, says = "Give it to whom?")))
}
