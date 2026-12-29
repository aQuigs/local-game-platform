package com.sqftware.gamenight.transport.socket

import io.ktor.websocket.WebSocketDeflateExtension
import io.ktor.websocket.WebSocketExtensionsConfig

// Of zlib's levels: a phone deflates each view for every seat, which takes it a quarter as long as by the usual one
private const val QUICK = 2

// In bytes, below which a message goes in one packet anyway
private const val WORTH_DEFLATING = 1_000

internal actual fun WebSocketExtensionsConfig.deflated(largest: Long) = install(WebSocketDeflateExtension) {
    maxInflatedFrameSize = largest.toInt()
    compressionLevel = QUICK
    compressIfBiggerThan(WORTH_DEFLATING)
}
