package com.sqftware.gamenight.device

import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

internal const val SAMPLE_RATE = 44_100

// Of the loudest a sample can be: a sound at the table is to be noticed, and not to startle
private const val VOLUME = 0.25

// A note that starts at full volume clicks
private const val RISE_SECONDS = 0.004

internal class Note(val hertz: Double, val seconds: Double)

/** [notes] one after another as 16-bit samples, each rising quickly and dying away. */
internal fun tune(vararg notes: Note): ShortArray = notes.flatMap { note ->
    val length = (note.seconds * SAMPLE_RATE).roundToInt()

    List(length) { sample ->
        val time = sample.toDouble() / SAMPLE_RATE
        val fall = 1 - sample.toDouble() / (length - 1)

        (sin(2 * PI * note.hertz * time) * minOf(time / RISE_SECONDS, 1.0) * fall * fall * VOLUME * Short.MAX_VALUE).roundToInt().toShort()
    }
}.toShortArray()
