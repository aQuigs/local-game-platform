package com.sqftware.gamenight.transport.lan

import com.sqftware.gamenight.platform.Connection
import com.sqftware.gamenight.platform.LensTone
import com.sqftware.gamenight.platform.MoneyCue
import com.sqftware.gamenight.platform.OceanCue
import com.sqftware.gamenight.platform.PROTOCOL
import com.sqftware.gamenight.platform.TABLE_WIRE
import com.sqftware.gamenight.platform.WEB_ADDRESS
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.IceTray
import com.sqftware.gamenight.table.IceView
import com.sqftware.gamenight.table.Lane
import com.sqftware.gamenight.table.Laid
import com.sqftware.gamenight.table.MarbleLook
import com.sqftware.gamenight.table.Outline
import com.sqftware.gamenight.table.LitSum
import com.sqftware.gamenight.table.Polyomino
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Property
import com.sqftware.gamenight.table.Ring
import com.sqftware.gamenight.table.Spots
import com.sqftware.gamenight.table.StandingTower
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.Tower
import com.sqftware.gamenight.table.TowerPicture
import com.sqftware.gamenight.table.TowerTune
import com.sqftware.gamenight.table.Tube
import com.sqftware.gamenight.table.outlines
import com.sqftware.gamenight.transport.socket.hostOverSocket
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.encodeURLParameter
import io.ktor.server.application.ApplicationCall
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytes
import io.ktor.server.response.respondOutputStream
import io.ktor.server.response.respondRedirect
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPOutputStream
import kotlinx.serialization.json.Json

private val FILES = mapOf(
    "index.html" to ContentType.Text.Html,
    "still.html" to ContentType.Text.Html,
    "style.css" to ContentType.Text.CSS,
    "main.js" to ContentType.Text.JavaScript,
    "example.js" to ContentType.Text.JavaScript,
    "lessons.js" to ContentType.Text.JavaScript,
    "keyboard.js" to ContentType.Text.JavaScript,
    "letters.js" to ContentType.Text.JavaScript,
    "line.js" to ContentType.Text.JavaScript,
    "pacing.js" to ContentType.Text.JavaScript,
    "launch.js" to ContentType.Text.JavaScript,
    "move.js" to ContentType.Text.JavaScript,
    "back.js" to ContentType.Text.JavaScript,
    "seal.js" to ContentType.Text.JavaScript,
    "sjcl.js" to ContentType.Text.JavaScript,
    "offer.js" to ContentType.Text.JavaScript,
    "opened.js" to ContentType.Text.JavaScript,
    "outlined.js" to ContentType.Text.JavaScript,
    "atonce.js" to ContentType.Text.JavaScript,
    "chain.js" to ContentType.Text.JavaScript,
    "chips.js" to ContentType.Text.JavaScript,
    "chat.js" to ContentType.Text.JavaScript,
    "closeup.js" to ContentType.Text.JavaScript,
    "dom.js" to ContentType.Text.JavaScript,
    "drag.js" to ContentType.Text.JavaScript,
    "draw.js" to ContentType.Text.JavaScript,
    "fit.js" to ContentType.Text.JavaScript,
    "fly.js" to ContentType.Text.JavaScript,
    "fresh.js" to ContentType.Text.JavaScript,
    "live.js" to ContentType.Text.JavaScript,
    "marbles.js" to ContentType.Text.JavaScript,
    "shader.js" to ContentType.Text.JavaScript,
    "spin.js" to ContentType.Text.JavaScript,
    "heard.js" to ContentType.Text.JavaScript,
    "paper.js" to ContentType.Text.JavaScript,
    "told.js" to ContentType.Text.JavaScript,
    "tray.js" to ContentType.Text.JavaScript,
    "tiling.js" to ContentType.Text.JavaScript,
    "form.js" to ContentType.Text.JavaScript,
    "draft.js" to ContentType.Text.JavaScript,
    "tube.js" to ContentType.Text.JavaScript,
    "springtray.js" to ContentType.Text.JavaScript,
    "desk.js" to ContentType.Text.JavaScript,
    "icetray.js" to ContentType.Text.JavaScript,
    "ring.js" to ContentType.Text.JavaScript,
    "yard.js" to ContentType.Text.JavaScript,
    "laid.js" to ContentType.Text.JavaScript,
    "lenses.js" to ContentType.Text.JavaScript,
    "alley.js" to ContentType.Text.JavaScript,
    "lane.js" to ContentType.Text.JavaScript,
    "traced.js" to ContentType.Text.JavaScript,
    "mat.js" to ContentType.Text.JavaScript,
    "hoops.js" to ContentType.Text.JavaScript,
    "panels.js" to ContentType.Text.JavaScript,
    "prizewheel.js" to ContentType.Text.JavaScript,
    "props.js" to ContentType.Text.JavaScript,
    "racing.js" to ContentType.Text.JavaScript,
    "reels.js" to ContentType.Text.JavaScript,
    "screens.js" to ContentType.Text.JavaScript,
    "slots.js" to ContentType.Text.JavaScript,
    "track.js" to ContentType.Text.JavaScript,
    "loom.js" to ContentType.Text.JavaScript,
    "maze.js" to ContentType.Text.JavaScript,
    "money.js" to ContentType.Text.JavaScript,
    "moneyface.js" to ContentType.Text.JavaScript,
    "cashface.js" to ContentType.Text.JavaScript,
    "greenface.js" to ContentType.Text.JavaScript,
    "monkeys.js" to ContentType.Text.JavaScript,
    "blocktower.js" to ContentType.Text.JavaScript,
    "stacking.js" to ContentType.Text.JavaScript,
    "timber.js" to ContentType.Text.JavaScript,
    "feel.js" to ContentType.Text.JavaScript,
    "wood.js" to ContentType.Text.JavaScript,
    "swing.js" to ContentType.Text.JavaScript,
    "pond.js" to ContentType.Text.JavaScript,
    "pegs.js" to ContentType.Text.JavaScript,
    "pieces.js" to ContentType.Text.JavaScript,
    "rack.js" to ContentType.Text.JavaScript,
    "rise.js" to ContentType.Text.JavaScript,
    "zoom.js" to ContentType.Text.JavaScript,
    "sets.js" to ContentType.Text.JavaScript,
    "seatrow.js" to ContentType.Text.JavaScript,
    "roll.js" to ContentType.Text.JavaScript,
    "sketch.js" to ContentType.Text.JavaScript,
    "slant.js" to ContentType.Text.JavaScript,
    "slides.js" to ContentType.Text.JavaScript,
    "slideboard.js" to ContentType.Text.JavaScript,
    "start.js" to ContentType.Text.JavaScript,
    "night.js" to ContentType.Text.JavaScript,
    "stats.js" to ContentType.Text.JavaScript,
    "strips.js" to ContentType.Text.JavaScript,
    "sound.js" to ContentType.Text.JavaScript,
    "table.js" to ContentType.Text.JavaScript,
    "still.js" to ContentType.Text.JavaScript,
    "replay.js" to ContentType.Text.JavaScript,
)

private val PICTURES = listOf("agents", "alley", "alleyparts", "arrow", "baccaratadded", "balderdashlogo", "barrel", "bigboard", "blocks", "boobytrap", "cars", "cashdigits", "cashframes", "cashframesred", "cashmeters", "cashnumbers", "cliff", "climber", "crapsadded", "crossings13", "crossings19", "crossings9", "desk", "deskfinger", "deskgoal", "deskhands", "dial", "dimples", "field", "goldballs", "greenbills", "greencell", "greenscreen", "headshots", "hippos", "hoopsfar", "hoopsfront", "hoopsnear", "hoopsparts", "jenga", "kerplunk", "mahjong", "maze", "mazeballs", "monkey", "orbs", "pegholes", "picturecardback", "picturecards", "pigs", "pits", "plinko", "plinkochip", "pond", "popdie", "popdome", "pouch", "racedirt", "racehorses", "racepark", "racestand", "roulettebowl", "roulettewheel", "roulettewheelsingle", "simon", "simonlit", "sleeper", "sleeperbutton", "sleeperup", "slotbadge", "slotbigbubble", "slotgrandreels", "slotgrandreelsfree", "slotgrandsea", "slotmermaids", "slotreels", "slotreelsfree", "slotsea", "slotsymbols", "soldiers", "springbar", "springcoil", "springdiscs", "springtray", "tallblocks", "thumbprint", "tiling", "towerbase", "towerdrum", "towerout", "towerrise", "towertop", "tubebase", "tubeblue", "tubepurple", "tuberim", "tubeyellow", "twisterarrow", "twisterhands", "twisterlogo", "twisterspinner", "whammybill", "wheel", "yard", "yardparts") + (PrintedBoard.entries - PrintedBoard.STUDIO + Print.sheets.keys + TokenSheet.entries).map { it.name.lowercase() }

private val FONTS = listOf("jost.ttf", "chonburi.ttf")

private val RECORDINGS = listOf("chips", "clack", "balls").flatMap { name -> (1..6).map { "${name}_$it.ogg" } } + listOf("tile", "chomp").flatMap { name -> (1..4).map { "${name}_$it.ogg" } } +
    listOf("checker", "flap", "pen", "pigs", "taken", "turned", "dropped", "ball", "rattle", "flapper", "die", "dice", "hooves").flatMap { name -> (1..3).map { "${name}_$it.ogg" } } + listOf("paper_slide_1.ogg", "coin_1.ogg", "tray_1.ogg", "wheel_1.ogg", "claves_1.ogg", "bag_1.ogg", "bag_2.ogg", "time_up_1.ogg", "buzzer_1.ogg", "click_1.ogg", "twang_1.ogg", "gem_1.ogg", "marble_1.ogg", "rolling_1.ogg", "pull_1.ogg", "drop_1.ogg", "pour_1.ogg", "loose_1.ogg", "held_1.ogg", "sprung_1.ogg", "press_1.ogg", "flip_1.ogg", "flick_1.ogg", "slide_1.ogg", "land_1.ogg", "shot_1.ogg", "roll_1.ogg", "glass_1.ogg", "border_1.ogg", "pickup_1.ogg", "pin_1.ogg", "pop_1.ogg", "stone_1.ogg", "blast_1.ogg", "handful_1.ogg", "knock_1.ogg", "bust_1.ogg", "cheer_1.ogg", "nightfall_1.ogg", "dawn_1.ogg", "tick_1.ogg", "clockwork_1.ogg", "steel_roll_1.ogg", "puck_roll_1.ogg", "weight_slide_1.ogg", "weights_1.ogg", "gutter_1.ogg", "disc_slide_1.ogg", "disc_hit_1.ogg", "alley_drop_1.ogg", "wall_tick_1.ogg", "hole_drop_1.ogg", "hook_1.ogg", "clatter_1.ogg", "spill_1.ogg", "razz_1.ogg", "tap_1.ogg", "block_1.ogg", "block_slide_1.ogg", "stuck_1.ogg", "cube_1.ogg", "crash_1.ogg", "snap_1.ogg", "rim_1.ogg", "rim_2.ogg", "cage_1.ogg", "bounce_1.ogg", "bounce_soft_1.ogg", "chute_roll_1.ogg", "bugle_1.ogg", "bell_1.ogg", "hooves_slowed_1.ogg", "crowd_1.ogg", "game_over.ogg") + LensTone.entries.map { "lens_${it.name.lowercase()}_1.ogg" } +
    (1..3).map { "tower_motor_$it.ogg" } + listOf("tower_motor_stopped_1.ogg", "tower_motor_stopped_soon_1.ogg") + TowerTune.entries.map { "tower_${it.name.lowercase()}_1.ogg" } +
    OceanCue.entries.map { "slot_${it.name.lowercase()}_1.ogg" } + MoneyCue.entries.flatMap { cue -> (1..cue.takes).map { "${cue.name.lowercase()}_$it.ogg" } }

/** The pictures, fonts and recordings that the page has in common with the app, by the name of their file. */
fun interface Media {
    fun read(file: String): ByteArray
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

        answer(path) {
            response.header(HttpHeaders.ContentEncoding, "gzip")
            respondBytes(zipped, type)
        }
    }

    fun sendMedia(file: String, type: ContentType) = send("/$file", type) { browsers.media.read(file) }

    FILES.forEach { (file, type) -> send(if (file == "index.html") "/" else "/$file", type) { resource("browser/$file").readBytes() } }
    send("/recordings", ContentType.Application.OctetStream) { recordings(browsers.media) }
    PICTURES.forEach { sendMedia("$it.webp", ContentType.Image.WEBP) }
    FONTS.forEach { sendMedia(it, ContentType.Font.Ttf) }
    send("/pictures.svg", ContentType.Image.SVG) { browsers.pictures.toByteArray() }
    WRITTEN.forEach { (file, text) -> send("/$file", ContentType.Text.JavaScript) { text.encodeToByteArray() } }
    send("/scripts", ContentType.Application.Json, ::scripts)
    get("/cards/{set}/{card...}") {
        val path = "${call.parameters["set"]}/${call.parameters.getAll("card").orEmpty().joinToString("/")}"
        val picture = SCANNED.matchEntire(path)?.let { Browsers::class.java.classLoader?.getResource("cards/$path") } ?: return@get call.respond(HttpStatusCode.NotFound)

        // Hundreds of them, each the same in every version that has it
        call.response.header(HttpHeaders.CacheControl, "max-age=86400")
        call.respondOutputStream(ContentType.Image.WEBP) { picture.openStream().use { it.copyTo(this) } }
    }
    serve("/app.js", ContentType.Text.JavaScript) {
        """
        export const appLink = '${linkToApp(browsers).orEmpty()}';
        export const inviteIntent = '${if (isAndroid) intentTo(browsers) else ""}';
        export const opensAppsUnasked = $opensAppsUnasked;
        """.trimIndent()
    }

    answer(JOIN) { respondRedirect(linkToApp(browsers)?.takeIf { opensAppsUnasked } ?: "/") }
}

// As CardSet.picture has them
private val SCANNED = Regex("[a-z0-9_]+(/[a-z0-9_-]+){1,2}\\.webp")

/** The page's modules that are written out here, the same for every browser, by name. */
internal val WRITTEN = mapOf(
    "versions.js" to "export const versions = { protocol: $PROTOCOL, wire: $TABLE_WIRE };\n",
    "links.js" to "export const WEB_ADDRESS = /(${WEB_ADDRESS.pattern})/gi;\n",
    "outlines.js" to PrintedBoard.entries.filter { it.outlines.isNotEmpty() }.joinToString(prefix = "export const OUTLINES = { ", postfix = " };\n") { "$it: { ${it.outlines.written} }" },
    "boards.js" to PrintedBoard.entries.joinToString(prefix = "export const PRINTED = { ", postfix = " };\n") { "$it: { columns: ${it.columns}, abreast: ${it.abreast}, chipsAbreast: ${it.chipsAbreast}, rows: ${it.rows}, isFramed: ${it.isFramed}, isSteady: ${it.isSteady} }" },
    "deeds.js" to deeds,
    "glass.js" to "export const SHADER = ${Json.encodeToString(MarbleLook.shader)};\nexport const RING_LOOKS = ${Ring.LOOKS.written};\nexport const TUBE_LOOKS = ${Tube.LOOKS.written};\n",
    "ice.js" to with(IceView) {
        "export const SHADER = ${Json.encodeToString(IceTray.shader)};\nexport const [BLOCK, ACROSS, SWING] = [${IceTray.BLOCK}, ${IceTray.ACROSS}, ${IceTray.SWING}];\n" +
            "export const [WIDE, HIGH, MIDDLE_X, MIDDLE_Y, FOCAL, SIN, COS] = [$WIDE, $HIGH, $MIDDLE_X, $MIDDLE_Y, $FOCAL, $SIN, $COS];\nexport const EYE = $EYE;\n"
    },
    "lanes.js" to Lane.Bed.entries.joinToString(prefix = "export const [DISKS, FINE] = [${Lane.DISKS}, ${Lane.FINE}];\nexport const BEDS = { ", postfix = " };\n") { bed ->
        with(bed) {
            "$name: { shader: ${Json.encodeToString(shader)}, long: $long, half: $half, gutter: $gutter, radius: $radius, tall: $tall, limit: $limit, start: $start, aside: $aside, clear: $clear, sight: ${Json.encodeToString(sight)} }"
        }
    },
    "polyominoes.js" to Polyomino.entries.joinToString(prefix = "export const SHAPES = { ", postfix = " };\n") { shape ->
        "$shape: { wide: ${shape.wide.toList()}, tall: ${shape.tall.toList()}, lies: ${List(Laid.LIES) { lie -> shape.squares(lie).map { listOf(it.column, it.row) } }} }"
    },
    "prints.js" to prints,
    "bulbs.js" to "export const BULBS = ${Json.encodeToString(LitSum.BULBS)};\n",
    "tower.js" to "export const TOWER = ${StandingTower.written};\nexport const LIT = { ${TowerPicture.entries.joinToString { "$it: '${it.word}'" }} };\nexport const TUNES = [${TowerTune.entries.joinToString { "'$it'" }}];\nexport const GETS_UP = ${Tower.GETS_UP};\nexport const LIES_DOWN = ${Tower.LIES_DOWN};\nexport const AWAY = ${Tower.AWAY};\n",
)

private val List<MarbleLook>.written get() = joinToString(prefix = "[", postfix = "]") { "{ glass: ${it.glass}, inks: ${it.inks}, isClear: ${it.isClear} }" }

// Run as they are: start.js makes modules of the rest
private val CLASSIC = setOf("sjcl.js", "start.js")

/**
 * Every module of the page that is the same for every browser, by name, in one answer: one at a time, they would take a round trip
 * to the host for every few of them, and the host may be far away. All but app.js, which is written for whoever asks.
 */
private fun scripts(): ByteArray {
    val modules = FILES.keys.filter { it.endsWith(".js") && it !in CLASSIC }.associateWith { resource("browser/$it").readBytes().decodeToString() } + WRITTEN

    return Json.encodeToString(modules.mapValues { (_, source) -> source.replace(NEARBY, "$1 '$2'") }).encodeToByteArray()
}

// An import beside the module, which one made of a blob cannot find: by its name alone, start.js's import map finds it
private val NEARBY = Regex("""(from|import) '\./([\w-]+\.js)'""")

/**
 * Every recording in one answer: a line of how long each is, by name, then each in turn. One at a time, they would take up every
 * line a browser opens to a slow host for many seconds, and the pictures of what is dealt meanwhile would wait behind them.
 */
private fun recordings(media: Media): ByteArray {
    val each = RECORDINGS.associateWith(media::read)
    val lengths = each.entries.joinToString(prefix = "{", postfix = "}\n") { (name, bytes) -> "\"$name\": ${bytes.size}" }

    return ByteArrayOutputStream().apply {
        write(lengths.encodeToByteArray())
        each.values.forEach(::write)
    }.toByteArray()
}

/** What each picture on a card is called, in the order they are on their deck's sheet, how many that has across and down, the decks with nothing in the corners of their cards, the backs that are scanned, and how many pictures of tokens each sheet of them has room for, across and down. */
private val prints get() = """
    export const PRINTS = { ${Print.sheets.entries.joinToString { (deck, prints) -> "$deck: { ${prints.joinToString { "$it: \"${it.word}\"" }} }" }} };
    export const SHEETS = { ${Print.sheets.keys.joinToString { deck -> Print.sheet(deck).let { (across, down) -> "$deck: [$across, $down]" } }} };
    export const ALL_FACE = [${Deck.entries.filter { it.isAllFace }.joinToString { "'$it'" }}];
    export const BACKS = { ${Deck.entries.mapNotNull { deck -> deck.back?.let { "$deck: { set: '${it.set}', card: '${it.card}', isWide: ${it.isWide} }" } }.joinToString()} };
    export const TOKENS = { room: ${TokenSheet.ROOM}, sheets: [${TokenSheet.entries.joinToString { "['${it.name.lowercase()}', ${it.columns}, ${it.rows}, ${it.breadth}, ${it.spots?.written}]" }}] };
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

    return "intent://${here.typed}#${intentTo(browsers)};S.browser_fallback_url=${here.page.encodeURLParameter()};end"
}

private fun intentTo(browsers: Browsers) = "Intent;scheme=${browsers.scheme};package=${browsers.appId}"

// Chrome and those built on it. A page another app shows inside itself says it is Chrome too, and fails at such a link.
private val ApplicationCall.opensAppsUnasked get() = "Chrome/" in userAgent && "; wv)" !in userAgent

private val ApplicationCall.isAndroid get() = "Android" in userAgent

private val ApplicationCall.userAgent get() = request.headers[HttpHeaders.UserAgent].orEmpty()

private fun ByteArray.zipped() = ByteArrayOutputStream().also { zipped -> GZIPOutputStream(zipped).use { it.write(this) } }.toByteArray()

// By its whole path, since a minified app has renamed the packages that a path from a class would start at
private fun resource(path: String) = checkNotNull(Browsers::class.java.classLoader?.getResource(path)) { "$path is not in the app" }
