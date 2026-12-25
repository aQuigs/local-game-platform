package com.sqftware.gamenight.table

import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.intrinsics.COROUTINE_SUSPENDED
import kotlin.coroutines.intrinsics.startCoroutineUninterceptedOrReturn
import kotlin.coroutines.intrinsics.suspendCoroutineUninterceptedOrReturn

/**
 * What an effect that asks its players questions has been [told] since it began. It is never gone on with, since a game may be answered in more than one way from where it stands,
 * but begun again each time with one answer more, and it stops at the first question that has none.
 */
class Questions<Q : Any, A>(private val told: List<A>) {
    private var heard = 0

    /** What the effect has got to, and has yet to hear the answer of. */
    var open: Q? = null
        private set

    suspend fun ask(question: () -> Q): A = if (heard < told.size) told[heard++] else suspendCoroutineUninterceptedOrReturn {
        open = question()
        COROUTINE_SUSPENDED
    }
}

/** Whether [effect] comes to its end, rather than to a question of its [Questions]. */
fun <T> T.finishes(effect: suspend T.() -> Unit): Boolean = effect.startCoroutineUninterceptedOrReturn(this, NeverResumed) != COROUTINE_SUSPENDED

private object NeverResumed : Continuation<Unit> {
    override val context = EmptyCoroutineContext

    override fun resumeWith(result: Result<Unit>) = error("An effect was gone on with")
}
