package com.sqftware.gamenight.cards

/** Where each of [these] lies in this pile, each at a place of its own, lowest first. */
fun <C> List<C>.positionsOf(these: List<C>): List<Int> = positionsInOrder(these).sorted()

/** As [positionsOf], but in the order of [these]. */
fun <C> List<C>.positionsInOrder(these: List<C>): List<Int> {
    val left = toMutableList<C?>()

    return these.map { piece -> left.indexOf(piece).also { check(it >= 0) { "$piece is not there" }; left[it] = null } }
}
