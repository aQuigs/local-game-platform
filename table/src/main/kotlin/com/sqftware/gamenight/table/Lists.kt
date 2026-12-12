package com.sqftware.gamenight.table

/** These but for one of each of [others]. */
fun <T> List<T>.without(others: List<T>): List<T> = others.toMutableList().let { left -> filterNot(left::remove) }
