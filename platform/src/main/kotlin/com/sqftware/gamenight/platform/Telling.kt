package com.sqftware.gamenight.platform

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Keeps a host told of what is typed here: of the first key at once, since a game may go on once nobody writes, then of all that has come since every second, and
 * of each key once the time is nearly up. [send] sends whatever the host has yet to show, and answers whether there was any, so what went down with a line is
 * sent again. As the page's `telling` in `draft.js`: a change to one is a change to both.
 */
class Telling(private val scope: CoroutineScope, private val send: () -> Boolean) {
    private var resting: Job? = null

    /** To be called at each key, with how much time is [left] where any runs, and as the host shows something new. */
    fun tell(left: Duration = Duration.INFINITE) {
        if (resting != null && left > LAST) return

        resting?.cancel()
        resting = if (send()) scope.launch { rest() } else null
    }

    private suspend fun rest() {
        delay(EVERY)
        resting = null
        tell()
    }

    companion object {
        /** How long what is typed may wait to be sent, for a word to be a move or two and not one for every key, all of which are kept with the game. */
        val EVERY = 1.seconds

        /** How little time left has every key sent at once, for all of them to be on their way by the end of it. */
        private val LAST = 2.seconds
    }
}
