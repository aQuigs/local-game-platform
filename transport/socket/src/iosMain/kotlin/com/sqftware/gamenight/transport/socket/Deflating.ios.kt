package com.sqftware.gamenight.transport.socket

import io.ktor.websocket.WebSocketExtensionsConfig

// The library deflates on Java alone. An iPhone does not say that it can, so what it sends and is sent goes as it is
internal actual fun WebSocketExtensionsConfig.deflated(largest: Long) = Unit
