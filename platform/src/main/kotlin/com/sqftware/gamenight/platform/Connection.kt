package com.sqftware.gamenight.platform

import kotlinx.coroutines.flow.Flow

/**
 * A line to one other device, carrying whole messages in order. The adapter that opens a line closes it when the code it
 * handed the line to returns.
 */
interface Connection {
    /** Ends when the line goes down, whichever end that was. */
    val incoming: Flow<String>

    /** Does nothing on a line that is down. A send that is cancelled part way delivers the whole message or none of it. */
    suspend fun send(message: String)

    /**
     * Closes the line once what was sent before has gone out, without waiting long on an other end that may have gone
     * silent. [incoming] ends soon after. Closing a line that is already down does nothing.
     */
    suspend fun close()
}
