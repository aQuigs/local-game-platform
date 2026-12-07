package com.sqftware.gamenight.platform

import kotlinx.coroutines.flow.Flow

/**
 * A line to one other device, carrying whole messages of text in the order they were sent. How they travel is an
 * adapter's business: local Wi-Fi first. The adapter that opens a line closes it when the code it handed the line to
 * returns.
 */
interface Connection {
    /** Each message from the other end. It ends when the line goes down, whichever end that was. */
    val incoming: Flow<String>

    /**
     * Sends [message]. On a line that is down it does nothing: a sender learns of that from [incoming] ending. A send that
     * is cancelled part way delivers the whole message or none of it.
     */
    suspend fun send(message: String)

    /**
     * Closes the line from this end, once what was sent before has gone out. It does not wait long on the other end, which
     * may have gone silent, and [incoming] ends soon after. Closing a line that is already down does nothing.
     */
    suspend fun close()
}
