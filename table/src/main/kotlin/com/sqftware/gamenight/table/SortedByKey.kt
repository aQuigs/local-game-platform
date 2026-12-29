package com.sqftware.gamenight.table

/** The same, read through in the order of its keys. */
fun <K : Comparable<K>, V> Map<K, V>.sortedByKey(): Map<K, V> = entries.sortedBy { it.key }.associate { it.toPair() }
