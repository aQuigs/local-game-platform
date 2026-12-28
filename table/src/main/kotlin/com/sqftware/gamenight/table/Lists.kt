package com.sqftware.gamenight.table

/** These but for one of each of [others]. */
fun <T> List<T>.without(others: List<T>): List<T> = others.toMutableList().let { left -> filterNot(left::remove) }

/** The positions of every choice of these, of one or more. */
fun List<*>.choices(): List<List<Int>> = (1 until (1 shl size)).map { choice -> indices.filter { choice shr it and 1 == 1 } }

/** The most of these in a row that are true. */
fun List<Boolean>.longestRun(): Int = runningFold(0) { run, isOne -> if (isOne) run + 1 else 0 }.max()

/** As they are said: "a, b and c". */
fun List<String>.listed(): String = if (size < 2) joinToString() else "${dropLast(1).joinToString()} and ${last()}"

/** The same, with [each] in place of the one [at] that index. */
fun <T> List<T>.with(at: Int, each: T): List<T> = mapIndexed { index, it -> if (index == at) each else it }

/** Without [item] if it is among these, and otherwise with it. */
fun <T> Set<T>.toggled(item: T): Set<T> = if (item in this) this - item else this + item
