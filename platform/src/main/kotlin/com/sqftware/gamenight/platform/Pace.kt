package com.sqftware.gamenight.platform

import kotlin.time.Duration
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** When what happens by itself in a game happens. */
fun interface Pace {
    fun after(pause: Duration, next: () -> Unit)

    companion object {
        /** Once players have had long enough to see what came before. */
        @OptIn(DelicateCoroutinesApi::class)
        val UNHURRIED = Pace { pause, next ->
            // A moment is all it can outlast its game by
            GlobalScope.launch {
                delay(pause)
                next()
            }
        }
    }
}
