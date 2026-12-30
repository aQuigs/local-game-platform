package com.sqftware.gamenight.platform


/** The sounds that a device keeps going, each with the [V] that it plays it by. One that it cannot [start] yet is tried again as it is kept going. */
class KeptSounds<V : Any>(
    private val start: (Heard, volume: Float, pace: Float) -> V?,
    private val change: (V, volume: Float, pace: Float) -> Unit,
    private val stop: (V) -> Unit,
) {
    private val kept = mutableMapOf<Heard, V>()

    val all: Collection<V> get() = kept.values

    /** As [Cues.keep], but for one that is not to be heard now, whose [volume] is 0. */
    fun keep(heard: Heard, volume: Float, pace: Float) {
        val voice = kept[heard]

        if (volume == 0f) {
            voice?.let(stop)
            kept -= heard
        } else if (voice == null) {
            start(heard, volume, pace)?.let { kept[heard] = it }
        } else {
            change(voice, volume, pace)
        }
    }

    /** Out of sight, whatever keeps a sound of play going may wait on a frame that is never drawn, so it is stopped here. */
    fun hide() = kept.keys.filter { it.isSoundOfPlay }.forEach { keep(it, 0f, 1f) }
}
