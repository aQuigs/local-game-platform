package com.sqftware.gamenight.transport.lan

import com.sqftware.gamenight.platform.ANYWHERE
import com.sqftware.gamenight.platform.Connection
import com.sqftware.gamenight.platform.Heard
import com.sqftware.gamenight.platform.PROTOCOL
import com.sqftware.gamenight.platform.TABLE_WIRE
import com.sqftware.gamenight.platform.WEB_ADDRESS
import com.sqftware.gamenight.platform.sounds
import com.sqftware.gamenight.table.CueView
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Lane
import com.sqftware.gamenight.table.MarbleLook
import com.sqftware.gamenight.table.MarbleMake
import com.sqftware.gamenight.table.Outline
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PocketBoard
import com.sqftware.gamenight.table.PocketMake
import com.sqftware.gamenight.table.PocketView
import com.sqftware.gamenight.table.PoolCue
import com.sqftware.gamenight.table.PoolMake
import com.sqftware.gamenight.table.PoolTable
import com.sqftware.gamenight.table.PoolView
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Ring
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.table.outlines
import com.sqftware.gamenight.table.resource
import com.sqftware.gamenight.table.turns
import com.sqftware.gamenight.transport.socket.hostOverSocket
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.encodeURLParameter
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.header
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytes
import io.ktor.server.response.respondRedirect
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.json.Json

/** All that the page asks for but its modules, which come in [one answer][scripts]. */
private val FILES = mapOf(
    "still.html" to ContentType.Text.Html,
    "style.css" to ContentType.Text.CSS,
    "old.js" to ContentType.Text.JavaScript,
    "sjcl.js" to ContentType.Text.JavaScript,
)

/** The pictures, fonts and recordings that the page has in common with the app, by the name of their file, or null where the app has none of that name. */
fun interface Media {
    fun read(file: String): ByteArray?
}

/**
 * What the browsers at a table are given: the [pictures] on cards and of games, as SVG, the [media], and the Android app they could have
 * instead, its [appId] and the [scheme] of links to it.
 */
class Browsers(val pictures: String, val media: Media, val appId: String, val scheme: String)

/** As [hostOverSocket]. Where it takes [browsers], they are served a page to play on. */
suspend fun <T> hostOverLan(serve: suspend (Connection) -> Unit, port: Int, browsers: Browsers? = null, whileOpen: suspend (port: Int) -> T): T =
    hostOverSocket(serve, port, alongside = { browsers?.let { page(it) } }, whileOpen = whileOpen)

/** The page a browser plays on, as a guest like any other. It is told what to speak by the host it got the page from. */
fun Route.page(browsers: Browsers) {
    fun answer(path: String, respond: suspend ApplicationCall.() -> Unit) = get(path) {
        // Another host, with another version of the page, may have this address tomorrow
        call.response.header(HttpHeaders.CacheControl, "no-store")
        call.respond()
    }

    fun serve(path: String, type: ContentType, text: ApplicationCall.() -> String) = answer(path) { respondText(text(), type) }

    // Zipped, as it may go up a home's slow line, and stays in memory until whoever asked has read it: over the internet, anyone can ask
    fun send(path: String, type: ContentType, read: () -> ByteArray) {
        val zipped by lazy { read().zipped() }

        get(path) { call.respondKept(zipped, type) }
    }

    FILES.forEach { (file, type) -> send("/$file", type) { resource("browser/$file") } }
    val whole by lazy { resource("browser/index.html").zipped() }
    val ask by lazy { resource("browser/ask.html").decodeToString() }
    // Chrome opens an app unasked only within 15 s of the tap on a link, and over a slow line the whole page takes longer than that
    answer("/") {
        if (opensAppsUnasked && "stayed" !in request.queryParameters) respondText(ask.replace("INTENT", intentTo(browsers)), ContentType.Text.Html)
        else respondZipped(whole, ContentType.Text.Html)
    }
    // Only files that there are, or anyone could fill the memory by asking for others
    val zippedMedia = MutableStateFlow(emptyMap<String, ByteArray>())
    get("/{file}") {
        val file = call.parameters["file"].orEmpty()
        val type = MEDIA.matchEntire(file)?.let { TYPES.getValue(it.groupValues[1]) }
        val zipped = type?.let { zippedMedia.value[file] ?: browsers.media.read(file)?.zipped()?.also { made -> zippedMedia.update { it + (file to made) } } }

        if (zipped == null) call.respond(HttpStatusCode.NotFound) else call.respondKept(zipped, type)
    }
    send("/pictures.svg", ContentType.Image.SVG) { browsers.pictures.encodeToByteArray() }
    send("/scripts", ContentType.Application.Json, ::scripts)
    serve("/app.js", ContentType.Text.JavaScript) {
        """
        export const appLink = '${linkToApp(browsers).orEmpty()}';
        export const inviteIntent = '${if (isAndroid) intentTo(browsers) else ""}';
        """.trimIndent()
    }

    answer(JOIN) { respondRedirect(linkToApp(browsers)?.takeIf { opensAppsUnasked } ?: "/") }
}

/** For a browser to keep, but ask about at every use, since another host may have this address tomorrow: one that has the same already is sent nothing. */
private suspend fun ApplicationCall.respondKept(zipped: ByteArray, type: ContentType) {
    // How gzip ends: with a checksum of what is in it, and its length
    val edition = zipped.copyOfRange(zipped.size - 2 * Int.SIZE_BYTES, zipped.size).toHexString()
    response.header(HttpHeaders.CacheControl, "no-cache")
    response.header(HttpHeaders.ETag, "\"$edition\"")
    // For the page to tell how far it is, as a browser counts only what it has unzipped
    response.header("Unzipped-Length", zipped.unzippedLength)

    if (edition in request.header(HttpHeaders.IfNoneMatch).orEmpty()) respond(HttpStatusCode.NotModified) else respondZipped(zipped, type)
}

private suspend fun ApplicationCall.respondZipped(zipped: ByteArray, type: ContentType) {
    response.header(HttpHeaders.ContentEncoding, "gzip")
    respondBytes(zipped, type)
}

private val TYPES = mapOf("webp" to ContentType.Image.WEBP, "svg" to ContentType.Image.SVG, "ttf" to ContentType.Font.Ttf, "ogg" to ContentType.Audio.OGG)
private val MEDIA = Regex("[a-z0-9_]+\\.(${TYPES.keys.joinToString("|")})")

/** The file of a board among the [Media]. */
internal val PrintedBoard.picture: String get() = repeats?.picture ?: pictureOf(name, isDrawn)
private val PrintedBoard.print get() = repeats ?: this

/** How many rows of its picture are above those that it is without, and how many under them, out of how many. */
private val PrintedBoard.seam get() = if (without.isEmpty()) null else "{ above: ${without.first}, under: ${print.rows - 1 - without.last}, columns: ${print.columns}, rows: ${print.rows} }"
internal val Deck.picture: String get() = pictureOf(name, isDrawn)
internal val TokenSheet.picture: String get() = pictureOf(name, isDrawn = false)

private fun pictureOf(name: String, isDrawn: Boolean) = "${name.lowercase()}.${if (isDrawn) "svg" else "webp"}"

/** The page's modules that are written out here, the same for every browser, by name. Not before a browser comes, as it takes long enough for a host to notice. */
internal val WRITTEN by lazy {
    mapOf(
        "versions.js" to "export const versions = { protocol: $PROTOCOL, wire: $TABLE_WIRE };\n",
        "links.js" to "export const WEB_ADDRESS = /(${WEB_ADDRESS.pattern})/gi;\n",
        "outlines.js" to PrintedBoard.entries.filter { it.outlines.isNotEmpty() }.joinToString(prefix = "export const OUTLINES = { ", postfix = " };\n") { "$it: { ${it.outlines.written} }" } +
            PrintedBoard.entries.filter { it.turns.isNotEmpty() }.joinToString(prefix = "export const TURNS = { ", postfix = " };\n") { "$it: { ${it.turns.entries.joinToString { (way, seen) -> "'$way': { ${seen.entries.joinToString { (from, to) -> "$from: '$to'" }} }" }} }" },
        "boards.js" to PrintedBoard.entries.joinToString(prefix = "export const PRINTED = { ", postfix = " };\n") { "$it: { columns: ${it.columns}, abreast: ${it.abreast}, rows: ${it.rows}, sides: ${it.sides}, isFramed: ${it.isFramed}, isSteady: ${it.isSteady}, picture: '${it.picture}', lower: ${it.lower}, bare: ${it.rows - it.print.rows + it.without.count()}, seam: ${it.seam} }" },
        "glass.js" to "export const SHADER = ${Json.encodeToString(MarbleLook.shader)};\nexport const RING_LOOKS = ${Ring.LOOKS.ofEveryMake};\n",
        "lanes.js" to Lane.Bed.entries.joinToString(prefix = "export const [DISKS, FINE] = [${Lane.DISKS}, ${Lane.FINE}];\nexport const BEDS = { ", postfix = " };\n") { bed ->
            with(bed) {
                "$name: { shader: ${Json.encodeToString(shader)}, long: $long, half: $half, gutter: $gutter, radius: $radius, tall: $tall, limit: $limit, start: $start, aside: $aside, clear: $clear, sight: ${Json.encodeToString(sight)} }"
            }
        },
        "cueplan.js" to with(PoolCue) { "export const [FINE, HALF_TURN, ALL, FARTHEST, SLOWEST, FASTEST] = [${PoolTable.FINE}, $HALF_TURN, $ALL, $FARTHEST, $SLOWEST, $FASTEST];\n" } + with(CueView) {
            "export const CUE = { TURNS: $TURNS, FAST: $FAST, FINELY: $FINELY, ARM: $ARM, DRAWS: $DRAWS, LEAVES: $LEAVES, LEAVING: $LEAVING, TRAVELS: $TRAVELS, BY_FINGER: $BY_FINGER, ASTRAY: $ASTRAY, BACKSWING: $BACKSWING };\n"
        },
        "poolplan.js" to with(PoolTable) {
            "export const SHADERS = ${Json.encodeToString(PoolMake.entries.associate { it.name to it.shader })};\nexport const [BALLS, BALL, WIDE, LONG] = [$BALLS, $BALL, $WIDE, $LONG];\n" +
                "export const REACH = { ${PoolTable.Reach.entries.joinToString { "$it: ${it.up}" }} };\n" +
                "export const POCKETS = [${PoolTable.Pocket.entries.joinToString { "{ at: ${it.at.written}, radius: ${it.radius}, mouth: ${it.mouth.written} }" }}];\n"
        } + with(PoolView) {
            "export const FACE = $FACE;\nexport const VIEW = { aiming: ${Json.encodeToString(AIMING)}, watching: ${Json.encodeToString(WATCHING)}, " +
                "ABOVE: $ABOVE, HALF_WIDE: $HALF_WIDE, HALF_LONG: $HALF_LONG, GAP: $GAP, SLOPE: $SLOPE, STEEPEST: $STEEPEST, CLEARS: $CLEARS, BESIDE: $BESIDE, REACHES: $REACHES, SLIDES: $SLIDES };\n"
        },
        "pocketplan.js" to "export const MAKES = { ${PocketMake.entries.joinToString { "$it: { shader: ${Json.encodeToString(it.shader)}, cue: '${it.cueColor.hex}', teams: ['${it.colorOf(0).hex}', '${it.colorOf(1).hex}'] }" }} };\n" + with(PocketBoard) {
            "export const [RINGS, RING, CUE_RING, CLEAR, LIP] = [$RINGS, $RING, $CUE_RING, $CLEAR, ${PoolTable.fine(LIP)}];\nexport const [INNER, LINE, ASIDE, HOLE, QUARTER, WIDEST] = [$INNER, $LINE, $ASIDE, $HOLE, $QUARTER, $WIDEST];\nexport const POCKETS = [${POCKETS.joinToString { it.written }}];\n"
        } + with(PocketView) {
            "export const VIEW = { aiming: ${Json.encodeToString(AIMING)}, watching: ${Json.encodeToString(WATCHING)}, ABOVE: $ABOVE, HALF: $HALF, TIP: $TIP, GAP: $GAP, SLOPE: $SLOPE, STEEPEST: $STEEPEST, THICK: $THICK, OVER_FRAME: $OVER_FRAME, OVER_RINGS: $OVER_RINGS };\n"
        },
        "prints.js" to prints,
        "soundings.js" to "export const SOUNDINGS = ${Json.encodeToString(PieceKind.entries.associate { it.name to it.sounds.named })};\nexport const ANYWHERE = ${Json.encodeToString(ANYWHERE.named)};\n",
    )
}

private val List<Heard>.named get() = map { "$it" }

private val Vector.written get() = "[$x, $y]"

/** A color that is 0xRRGGBB, as a style has it. */
private val Int.hex get() = "#${toHexString().drop(2)}"

private val List<MarbleLook>.ofEveryMake
    get() = MarbleMake.entries.joinToString(prefix = "{ ", postfix = " }") { make ->
        val looks = joinToString { with(it.made(make)) { "{ glass: $glass, inks: $inks, isClear: $isClear }" } }

        "$make: [$looks]"
    }

/**
 * Every module that the page or a picture of a table imports, by name, in one answer: one at a time, they would take a round trip
 * to the host for every few of them, and the host may be far away. All but app.js, which is written for whoever asks.
 */
private fun scripts(): ByteArray {
    val modules = mutableMapOf<String, String>()

    fun add(name: String) {
        if (name == "app.js" || name in modules) return
        val source = WRITTEN[name] ?: resource("browser/$name").decodeToString()

        // There already as those it imports are added, which may import it too
        modules[name] = source
        modules[name] = source.replace(NEARBY) { nearby -> nearby.groupValues.let { (_, import, other) -> "$import '$other'".also { add(other) } } }
    }
    add("main.js")
    add("still.js")

    return Json.encodeToString<Map<String, String>>(modules).encodeToByteArray()
}

// An import beside the module, which one made of a blob cannot find: by its name alone, index.html's import map finds it
internal val NEARBY = Regex("""(from|import) '\./([\w-]+\.js)'""")

/** What each picture on a card is called, in the order they are on their deck's sheet, how many that has across and down, the decks with nothing in the corners of their cards, how much of a card is its name, and how many pictures of tokens each sheet of them has room for, across and down, and whether they hang. */
private val prints get() = """
    export const PRINTS = { ${Print.sheets.entries.joinToString { (deck, prints) -> "$deck: { ${prints.joinToString { "$it: \"${it.word}\"" }} }" }} };
    export const SHEETS = { ${Print.sheets.keys.joinToString { deck -> Print.sheet(deck).let { (across, down) -> "$deck: ['${deck.picture}', $across, $down]" } }} };
    export const ALL_FACE = [${Deck.entries.filter { it.isAllFace }.joinToString { "'$it'" }}];
    export const HEADS = { ${Deck.entries.filter { it.head > 0 }.joinToString { "$it: ${it.head}" }} };
    export const TOKENS = { room: ${TokenSheet.ROOM}, sheets: { ${TokenSheet.entries.joinToString { "${it.number}: ['${it.picture}', ${it.columns}, ${it.rows}, ${it.hangs}]" }} } };
""".trimIndent()

private val Map<String, Outline>.written get() = entries.joinToString { (name, outline) -> "'$name': [${outline.corners.joinToString { (x, y) -> "[$x, $y]" }}]" }

/** Opens the app at this table, on an Android phone that has it, and the page on one that does not. */
private fun ApplicationCall.linkToApp(browsers: Browsers): String? {
    val here = request.headers[HttpHeaders.Host]?.let(LanAddress::read)?.takeIf { isAndroid } ?: return null

    return "intent://${here.typed}#${intentTo(browsers)};S.browser_fallback_url=${"${here.page}/?stayed".encodeURLParameter()};end"
}

// Without the app, Firefox takes one that names it to the Play Store rather than to the page
private fun ApplicationCall.intentTo(browsers: Browsers) = "Intent;scheme=${browsers.scheme}" + if ("Firefox/" in userAgent) "" else ";package=${browsers.appId}"

// A page another app shows inside itself fails at such a link
private val ApplicationCall.opensAppsUnasked get() = isAndroid && "; wv)" !in userAgent

private val ApplicationCall.isAndroid get() = "Android" in userAgent

private val ApplicationCall.userAgent get() = request.headers[HttpHeaders.UserAgent].orEmpty()

// Which gzip ends with, the least of its bytes first
private val ByteArray.unzippedLength get() = takeLast(Int.SIZE_BYTES).foldRight(0) { byte, sum -> sum shl 8 or (byte.toInt() and 0xff) }

/** As gzip has it. */
internal expect fun ByteArray.zipped(): ByteArray
