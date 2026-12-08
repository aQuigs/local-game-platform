package com.sqftware.gamenight.transport.lan

import com.sqftware.gamenight.platform.Connection
import com.sqftware.gamenight.platform.PROTOCOL
import com.sqftware.gamenight.platform.Wire
import com.sqftware.gamenight.transport.socket.hostOverSocket
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.server.response.header
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.get

private val FILES = mapOf(
    "index.html" to ContentType.Text.Html,
    "style.css" to ContentType.Text.CSS,
    "main.js" to ContentType.Text.JavaScript,
    "line.js" to ContentType.Text.JavaScript,
    "offer.js" to ContentType.Text.JavaScript,
    "dom.js" to ContentType.Text.JavaScript,
    "draw.js" to ContentType.Text.JavaScript,
    "table.js" to ContentType.Text.JavaScript,
)

/** As [hostOverSocket]. Where there is a wire for [browsers] to speak, which is that of card games, they are served a page to play on. */
suspend fun <T> hostOverLan(serve: suspend (Connection) -> Unit, port: Int, browsers: Wire<*, *>? = null, whileOpen: suspend (port: Int) -> T): T =
    hostOverSocket(serve, port, alongside = { browsers?.let { page(it) } }, whileOpen = whileOpen)

/** The page a browser plays on, as a guest like any other. It is told what to speak by the host it got the page from. */
private fun Route.page(wire: Wire<*, *>) {
    fun serve(path: String, type: ContentType, text: () -> String) = get(path) {
        // Another host, with another version of the page, may have this address tomorrow
        call.response.header(HttpHeaders.CacheControl, "no-store")
        call.respondText(text(), type)
    }

    for ((file, type) in FILES) {
        serve(if (file == "index.html") "/" else "/$file", type) { resource("browser/$file") }
    }
    serve("/versions.js", ContentType.Text.JavaScript) { "export const versions = { protocol: $PROTOCOL, wire: ${wire.version} };\n" }
}

// By its whole path, since a minified app has renamed the packages that a path from a class would start at
private fun resource(path: String) = checkNotNull(Wire::class.java.classLoader?.getResource(path)) { "$path is not in the app" }.readText()
