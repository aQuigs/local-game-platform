package com.sqftware.gamenight.table

import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized

/** What [make] comes to for each that is asked for, worked out once, however many threads ask, and kept for the last [most] of them. */
class Memo<K, V>(private val most: Int = Int.MAX_VALUE, private val make: (K) -> V) {
    private val lock = SynchronizedObject()
    private val made = Recent<K, Lazy<V>>(most)

    // Made outside of the lock, for others not to wait where that takes long
    operator fun get(key: K): V = synchronized(lock) { made[key] ?: lazy { make(key) }.also { made[key] = it } }.value
}

/** The last that were put in or asked for, [most] of them or as many as come to that by [size], for one thread at a time. */
class Recent<K, V : Any>(private val most: Int, private val size: (V) -> Int = { 1 }) {
    private val kept = mutableMapOf<K, V>()
    private var full = 0

    val all: Map<K, V> get() = kept

    operator fun get(key: K): V? = kept.remove(key)?.also { kept[key] = it }

    operator fun set(key: K, value: V) {
        kept.remove(key)?.let { full -= size(it) }
        kept[key] = value
        full += size(value)
        while (full > most) full -= size(kept.remove(kept.keys.first())!!)
    }
}
