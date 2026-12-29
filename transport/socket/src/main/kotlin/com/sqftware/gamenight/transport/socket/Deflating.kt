package com.sqftware.gamenight.transport.socket

import io.ktor.websocket.WebSocketExtensionsConfig

/**
 * A view says much the same again and again, and as the one before it, so each end deflates what it sends to one that can take
 * it, as every browser can: to a table of 40, a move of the largest games is some 100 KB in all rather than over 1 MB. What comes
 * in may be no larger than [largest] once it is inflated either, or a stranger could fill the host's memory with a few letters.
 */
internal expect fun WebSocketExtensionsConfig.deflated(largest: Long)
