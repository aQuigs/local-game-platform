package com.sqftware.gamenight.ui

import kotlin.time.TimeSource

private val started = TimeSource.Monotonic.markNow()

/** How long the app has run, in nanoseconds, to tell how far apart two moments are. */
internal fun nanos(): Long = started.elapsedNow().inWholeNanoseconds

/** As much in milliseconds. */
internal fun now(): Long = nanos() / 1_000_000
