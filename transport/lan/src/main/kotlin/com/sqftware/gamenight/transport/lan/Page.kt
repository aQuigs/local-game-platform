package com.sqftware.gamenight.transport.lan

import com.sqftware.gamenight.platform.ANYWHERE
import com.sqftware.gamenight.platform.Connection
import com.sqftware.gamenight.platform.Heard
import com.sqftware.gamenight.platform.MoneyCue
import com.sqftware.gamenight.platform.OceanCue
import com.sqftware.gamenight.platform.PROTOCOL
import com.sqftware.gamenight.platform.TABLE_WIRE
import com.sqftware.gamenight.platform.WEB_ADDRESS
import com.sqftware.gamenight.platform.sounds
import com.sqftware.gamenight.table.ChainReaction
import com.sqftware.gamenight.table.Contraption
import com.sqftware.gamenight.table.ContraptionPlan
import com.sqftware.gamenight.table.CueView
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Fireworks
import com.sqftware.gamenight.table.IceTray
import com.sqftware.gamenight.table.IceView
import com.sqftware.gamenight.table.Laid
import com.sqftware.gamenight.table.Lane
import com.sqftware.gamenight.table.LitSum
import com.sqftware.gamenight.table.MarbleLook
import com.sqftware.gamenight.table.MarbleMake
import com.sqftware.gamenight.table.Outline
import com.sqftware.gamenight.table.OddDie
import com.sqftware.gamenight.table.Paper
import com.sqftware.gamenight.table.Patch
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.Placement
import com.sqftware.gamenight.table.PocketBoard
import com.sqftware.gamenight.table.PocketMake
import com.sqftware.gamenight.table.PocketView
import com.sqftware.gamenight.table.Polyomino
import com.sqftware.gamenight.table.PoolCue
import com.sqftware.gamenight.table.PoolMake
import com.sqftware.gamenight.table.PoolTable
import com.sqftware.gamenight.table.PoolView
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Property
import com.sqftware.gamenight.table.Quilt
import com.sqftware.gamenight.table.Quilting
import com.sqftware.gamenight.table.Ring
import com.sqftware.gamenight.table.SharedPaper
import com.sqftware.gamenight.table.Spots
import com.sqftware.gamenight.table.StandingTower
import com.sqftware.gamenight.table.TimeBoard
import com.sqftware.gamenight.table.TissueHoop
import com.sqftware.gamenight.table.TissueView
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.Tower
import com.sqftware.gamenight.table.TowerPicture
import com.sqftware.gamenight.table.TowerTune
import com.sqftware.gamenight.table.Tube
import com.sqftware.gamenight.table.Tweezers
import com.sqftware.gamenight.table.Vector
import com.sqftware.gamenight.table.fileAt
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
    // Half as large as all scripts together, so only for a page that shows it
    send("/contraption.bin", ContentType.Application.OctetStream) { ContraptionPlan.shapes }
    get("/cards/{set}/{card...}") {
        val path = "${call.parameters["set"]}/${call.parameters.getAll("card").orEmpty().joinToString("/")}"
        val picture = SCANNED.matchEntire(path)?.let { fileAt(SharedPaper.file("cards/$path")) } ?: return@get call.respond(HttpStatusCode.NotFound)

        // Hundreds of them, each the same in every version that has it, but for those that papers.js has an edition of
        call.response.header(HttpHeaders.CacheControl, "max-age=86400")
        call.respondBytes(picture, ContentType.Image.WEBP)
    }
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

// As CardSet.picture has them
private val SCANNED = Regex("[a-z0-9_]+(/[a-z0-9_-]+){1,2}\\.webp")

/** The file of a board among the [Media]. */
internal val PrintedBoard.picture: String get() = repeats?.picture ?: pictureOf(name, isDrawn)
private val PrintedBoard.print get() = repeats ?: this

/** How many rows of its picture are above those that it is without, and how many under them, out of how many. */
private val PrintedBoard.seam get() = if (without.isEmpty()) null else "{ above: ${without.first}, under: ${print.rows - 1 - without.last}, columns: ${print.columns}, rows: ${print.rows} }"
internal val Deck.picture: String get() = pictureOf(name, isDrawn)
internal val TokenSheet.picture: String get() = pictureOf(name, isDrawn)

private fun pictureOf(name: String, isDrawn: Boolean) = "${name.lowercase()}.${if (isDrawn) "svg" else "webp"}"

/** The page's modules that are written out here, the same for every browser, by name. Not before a browser comes, as it takes long enough for a host to notice. */
internal val WRITTEN by lazy {
    mapOf(
        "versions.js" to "export const versions = { protocol: $PROTOCOL, wire: $TABLE_WIRE };\n",
        "links.js" to "export const WEB_ADDRESS = /(${WEB_ADDRESS.pattern})/gi;\n",
        "outlines.js" to PrintedBoard.entries.filter { it.outlines.isNotEmpty() }.joinToString(prefix = "export const OUTLINES = { ", postfix = " };\n") { "$it: { ${it.outlines.written} }" } +
            PrintedBoard.entries.filter { it.turns.isNotEmpty() }.joinToString(prefix = "export const TURNS = { ", postfix = " };\n") { "$it: { ${it.turns.entries.joinToString { (way, seen) -> "'$way': { ${seen.entries.joinToString { (from, to) -> "$from: '$to'" }} }" }} }" },
        "boards.js" to PrintedBoard.entries.joinToString(prefix = "export const PRINTED = { ", postfix = " };\n") { "$it: { columns: ${it.columns}, abreast: ${it.abreast}, chipsAbreast: ${it.chipsAbreast}, rows: ${it.rows}, sides: ${it.sides}, isFramed: ${it.isFramed}, isSteady: ${it.isSteady}, picture: '${it.picture}', lower: ${it.lower}, bare: ${it.rows - it.print.rows + it.without.count()}, seam: ${it.seam}, fold: ${it.fold} }" },
        "deeds.js" to deeds,
        "glass.js" to "export const SHADER = ${Json.encodeToString(MarbleLook.shader)};\nexport const RING_LOOKS = ${Ring.LOOKS.ofEveryMake};\nexport const TUBE_LOOKS = ${Tube.LOOKS.ofEveryMake};\nexport const PLASTICS = { ${Tube.PLASTICS.entries.joinToString { (dye, plastic) -> "$dye: $plastic" }} };\n",
        "fireworks.js" to Fireworks.all.entries.joinToString(prefix = "export const FIREWORKS = { ", postfix = " };\n") { (card, front) ->
            "$card: { at: ${front.at}, ink: '${front.ink}', bursts: ${front.bursts.map { listOf(it.left, it.top, it.wide) }}, symbols: ${Json.encodeToString(front.symbols)} }"
        },
        "papers.js" to papers,
        "ice.js" to with(IceView) {
            "export const SHADER = ${Json.encodeToString(IceTray.shader)};\nexport const [BLOCK, ACROSS, SWING] = [${IceTray.BLOCK}, ${IceTray.ACROSS}, ${IceTray.SWING}];\n" +
                "export const [WIDE, HIGH, MIDDLE_X, MIDDLE_Y, FOCAL, SIN, COS] = [$WIDE, $HIGH, $MIDDLE_X, $MIDDLE_Y, $FOCAL, $SIN, $COS];\nexport const EYE = $EYE;\n"
        },
        "tissue.js" to with(TissueView) { "export const [WIDE, HIGH, MIDDLE_X, MIDDLE_Y, FOCAL, PITCH, DISTANT, AIM] = [$WIDE, $HIGH, $MIDDLE_X, $MIDDLE_Y, $FOCAL, $PITCH, $DISTANT, $AIM];\n" } +
            with(TissueHoop) { "export const [FINE, ALL, ACROSS, FINER, HOOP, RIM, HELD, MARBLE, CHANNEL, ON_TISSUE] = [$FINE, $ALL, $ACROSS, $FINER, $HOOP, $RIM, $HELD, $MARBLE, $CHANNEL, $ON_TISSUE];\nexport const [DIGITS, COLORS] = ['$DIGITS', '$COLORS'];\n" } +
            "export const HARD = ${Tweezers.HARD};\n",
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
        "polyominoes.js" to Polyomino.entries.joinToString(prefix = "export const SHAPES = { ", postfix = " };\n") { shape ->
            "$shape: { wide: ${shape.wide.toList()}, tall: ${shape.tall.toList()}, lies: ${List(Laid.LIES) { lie -> shape.squares(lie).map { listOf(it.column, it.row) } }} }"
        },
        "patches.js" to Patch.entries.joinToString(prefix = "export const PATCHES = [", postfix = "];\nexport const SPOTS = ${TimeBoard.spots.map { it.toList() }};\nexport const LEATHER = ${Patch.LEATHER.ordinal};\nexport const LEATHERS = ${TimeBoard.leathers};\nexport const [SIZE, OFFERED, END, STEP] = [${Quilt.SIZE}, ${Quilting.OFFERED}, ${TimeBoard.END}, ${TimeBoard.STEP}];\n") { patch ->
            with(patch) { "{ name: '$name', shape: '$shape', price: $price, time: $time, buttons: $buttons, at: ${at.toList()} }" }
        },
        "prints.js" to prints,
        "contraptionplan.js" to "export const PLAN = ${ContraptionPlan.written};\nexport const SHADER = ${Json.encodeToString(ContraptionPlan.shader)};\n" +
            "export const [PARTS, SNAPS, WORST, FINE, FRAMES] = [${Contraption.PARTS}, ${Contraption.SNAPS}, ${Contraption.WORST}, ${Placement.FINE}, ${ChainReaction.FRAMES}];\n",
        "soundings.js" to "export const SOUNDINGS = ${Json.encodeToString(PieceKind.entries.associate { it.name to it.sounds.named })};\nexport const ANYWHERE = ${Json.encodeToString(ANYWHERE.named)};\n" +
            "export const OCEAN = ${Json.encodeToString(OceanCue.entries.named)};\nexport const MONEY = ${Json.encodeToString(MoneyCue.entries.named)};\n",
        "bulbs.js" to "export const BULBS = ${Json.encodeToString(LitSum.BULBS)};\n",
        "tower.js" to "export const TOWER = ${StandingTower.written};\nexport const LIT = { ${TowerPicture.entries.joinToString { "$it: '${it.word}'" }} };\nexport const TUNES = [${TowerTune.entries.joinToString { "'$it'" }}];\nexport const GETS_UP = ${Tower.GETS_UP};\nexport const LIES_DOWN = ${Tower.LIES_DOWN};\nexport const AWAY = ${Tower.AWAY};\n",
    )
}

private val List<Heard>.named get() = map { "$it" }

/** With an edition that is another once any card is on other paper, as a browser keeps what it was sent at an address before. */
private val papers: String
    get() {
        val all = SharedPaper.all.entries.joinToString { (picture, shared) ->
            "'$picture': { papers: ${Json.encodeToString(shared.papers)}, patches: ${shared.patches.map { listOf(it.left, it.top, it.right, it.bottom) }}, ink: '${shared.ink.hex}' }"
        }

        return "export const SQUARE = ${SharedPaper.SQUARE};\nexport const EDITION = '${all.hashCode().toUInt()}';\nexport const PAPERS = { $all };\n"
    }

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

/** What each picture on a card is called, in the order they are on their deck's sheet, how many that has across and down, the decks with nothing in the corners of their cards, how much of a card is its name, those a hand can be shuffled of, the backs that are scanned, and how many pictures of tokens each sheet of them has room for, across and down, which of all those are solid, and which show another as it is turned so far. */
private val prints get() = """
    export const PRINTS = { ${Print.sheets.entries.joinToString { (deck, prints) -> "$deck: { ${prints.joinToString { "$it: \"${it.word}\"" }} }" }} };
    export const SHEETS = { ${Print.sheets.keys.joinToString { deck -> Print.sheet(deck).let { (across, down) -> "$deck: ['${deck.picture}', $across, $down]" } }} };
    export const ALL_FACE = [${Deck.entries.filter { it.isAllFace }.joinToString { "'$it'" }}];
    export const HEADS = { ${Deck.entries.filter { it.head > 0 }.joinToString { "$it: ${it.head}" }} };
    export const PAGES = [${Paper.entries.filter { it.isPage }.joinToString { "'$it'" }}];
    export const FRAMED = [${Paper.entries.filter { it.isFramed }.joinToString { "'$it'" }}];
    export const PICTURED_DICE = [${OddDie.pictures.joinToString { "'$it'" }}];
    export const SHUFFLED = [${Deck.entries.filter { it.isShuffled }.joinToString { "'$it'" }}];
    export const BACKS = { ${Deck.entries.mapNotNull { deck -> deck.back?.let { "$deck: { set: '${it.set}', card: '${it.card}', isWide: ${it.isWide} }" } }.joinToString()} };
    export const TOKENS = { room: ${TokenSheet.ROOM}, sheets: [${TokenSheet.entries.joinToString { "['${it.picture}', ${it.columns}, ${it.rows}, ${it.breadth}, ${it.spots?.written}, ${it.hangs}]" }}], solid: ${TokenSheet.entries.flatMap { it.solids }}, turned: { ${TokenSheet.entries.flatMap { it.turned.entries }.joinToString { (side, picture) -> "'${side.first} ${side.second}': $picture" }} } };
""".trimIndent()

// Its spots as far as a few past its spaces, the last of which stands for any further
private val Spots.written get() = "{ tall: $tall, space: $space, middles: [${(0..spaces.size + 2).joinToString { at(it).let { (x, y) -> "[$x, $y]" } }}] }"

private val Map<String, Outline>.written get() = entries.joinToString { (name, outline) -> "'$name': [${outline.corners.joinToString { (x, y) -> "[$x, $y]" }}]" }

/** Every property, in the order a hand is sorted by, and what is on its deed. */
private val deeds get() = Property.entries.joinToString("\n", "export const DEEDS = {\n", "\n};\n") { property ->
    val terms = property.terms.joinToString { "'$it'" }

    "    ${property.name}: { title: '${property.title}', heading: '${property.heading}', group: '${property.group}', picture: '${property.picture.orEmpty()}', terms: [$terms], note: '${property.note}', mortgage: ${property.mortgage} },"
}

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
