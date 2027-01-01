package com.sqftware.gamenight.transport.lan

import com.sqftware.gamenight.platform.MoneyCue
import com.sqftware.gamenight.platform.OceanCue
import com.sqftware.gamenight.platform.Room
import com.sqftware.gamenight.platform.hardDeadline
import com.sqftware.gamenight.table.Countdown
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.TokenSheet
import com.sqftware.gamenight.table.TowerTune
import com.sqftware.gamenight.transport.socket.freePort
import java.io.File
import java.net.HttpURLConnection
import java.net.Socket
import java.net.URI
import java.util.zip.GZIPInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** What a browser gets from a host. How the page then plays is for scripts/browser-night.py to say. */
class PageTest {
    @get:Rule
    val deadline = hardDeadline()

    @get:Rule
    val folder = TemporaryFolder()

    private val browsers = Browsers(pictures = "<svg/>", packedMedia, appId = "com.example.cards", scheme = "cards")

    private fun hosting(browsers: Browsers?, test: (address: String) -> Unit) = runBlocking(Dispatchers.Default) {
        hostOverLan(Room(Countdown, host = "Ann")::serve, freePort(), browsers) { port -> test(LanAddress("127.0.0.1", port).page) }
    }

    private fun get(address: String) = URI(address).toURL().openConnection() as HttpURLConnection

    private fun HttpURLConnection.bytes() = (if (contentEncoding == "gzip") GZIPInputStream(inputStream) else inputStream).use { it.readBytes() }

    private fun HttpURLConnection.text() = String(bytes())

    private val style get() = checkNotNull(javaClass.getResource("/browser/style.css")).readText()

    private fun modules(address: String) = Json.decodeFromString<Map<String, String>>(get("$address/scripts").text())

    /** The scripts that are written out here, as any name in them could break. */
    @Test
    fun whatTheScriptsAreToldCanBeRead() = hosting(browsers) { address ->
        val files = (WRITTEN + ("app.js" to get("$address/app.js").text())).map { (name, source) -> name.replace(".js", ".mjs").also { folder.newFile(it).writeText(source) } }

        assertEquals(0, folder.node(emptyMap(), "--input-type=module", "--eval", files.joinToString(";") { "import './$it'" }).waitFor())
    }

    /** One name declared twice in any of them, and the page never opens. */
    @Test
    fun everyScriptCanBeRead() = hosting(browsers) { address ->
        modules(address).forEach { (name, source) -> folder.newFile(name).writeText(source) }
        val read = "import fs from 'fs'; import vm from 'vm'; for (const name of fs.readdirSync('.')) if (name.endsWith('.js')) new vm.SourceTextModule(String(fs.readFileSync(name)), { identifier: name })"

        assertEquals(0, folder.node(emptyMap(), "--experimental-vm-modules", "--no-warnings", "--input-type=module", "--eval", read).waitFor())
    }

    /** Such as an iPad's that goes no further than iPadOS 15: what the page has that is newer, old.js has to lend it. */
    @Test
    fun anOldBrowserIsLentAllThatItLacks() = hosting(browsers) { address ->
        for (file in listOf("scripts", "app.js")) folder.newFile(file).writeBytes(get("$address/$file").bytes())
        val files = listOf("old.js", "style.css", "still.html").associateWith { "/browser/$it" } + ("lent.mjs" to "/lent.mjs")

        assertEquals(0, folder.node(files, "--experimental-vm-modules", "--no-warnings", "lent.mjs").waitFor())
    }

    @Test
    fun aBrowserIsServedThePageAndEverythingItStartsWith() = hosting(browsers) { address ->
        val page = get("$address/")
        val files = Regex("""'([a-z]+\.[a-z]+)'""").findAll(page.text()).map { it.groupValues[1] }.toSet() - "main.js"
        val answers = files.associateWith { get("$address/$it") } + ("" to page)

        answers.forEach { (file, answer) -> assertEquals("$file is asked for at every use", if (file in setOf("", "app.js")) "no-store" else "no-cache", answer.getHeaderField("Cache-Control")) }
        val types = mapOf("" to "text/html", "style.css" to "text/css", "app.js" to "text/javascript", "pictures.svg" to "image/svg+xml", "sjcl.js" to "text/javascript", "still.html" to "text/html", "old.js" to "text/javascript")
        assertEquals(types, answers.mapValues { (_, answer) -> answer.contentType.substringBefore(";") })
    }

    @Test
    fun aBrowserIsSentNothingOfAFileThatItHasAlready() = hosting(browsers) { address ->
        fun again(file: String, edition: String) = get("$address/$file").apply { setRequestProperty("If-None-Match", edition) }

        for (file in listOf("scripts", "pictures.svg", "desk.webp", "tick_1.ogg")) {
            val edition = get("$address/$file").getHeaderField("ETag")

            assertEquals(file, 304, again(file, edition).responseCode)
            assertEquals("another host's $file", 200, again(file, get("$address/jost.ttf").getHeaderField("ETag")).responseCode)
        }
    }

    @Test
    fun aBrowserIsToldHowLongAFileIsOnceUnzipped() = hosting(browsers) { address ->
        for (file in listOf("scripts", "style.css", "pictures.svg", "sjcl.js", "still.html", "old.js")) {
            val answer = get("$address/$file")

            assertEquals(file, answer.bytes().size, answer.getHeaderFieldInt("Unzipped-Length", 0))
        }
    }

    @Test
    fun aBrowserIsSentAtOnceEveryModuleThePageImports() = hosting(browsers) { address ->
        val modules = modules(address)
        val imported = modules.values.flatMap { source -> Regex("""\b(?:from|import)\s*(['"])(.*?)\1""").findAll(source).map { it.groupValues[2] } }.toSet()

        assertTrue("${modules.keys}", modules.keys.containsAll(WRITTEN.keys + listOf("main.js", "still.js", "line.js", "seal.js")))
        assertEquals("each by its name in the answer, but app.js, which is written for whoever asks", setOf("app.js"), imported - modules.keys)
        assertEquals("a module made of a blob has no address to find others from", emptySet<String>(), modules.filterValues { "import(" in it || "import.meta" in it }.keys)
    }

    @Test
    fun aBrowserIsServedThePicturesOnTheCards() = hosting(browsers) { address ->
        val answer = get("$address/pictures.svg")

        assertEquals("image/svg+xml", answer.contentType.substringBefore(";"))
        assertEquals(browsers.pictures, answer.text())
    }

    @Test
    fun aBrowserIsServedEveryPictureAndFontByItsNameAndNoOtherFile() = hosting(browsers) { address ->
        for ((file, type) in mapOf("desk.webp" to "image/webp", "craps.svg" to "image/svg+xml", "jost.ttf" to "font/ttf", "music_lofi.ogg" to "audio/ogg")) {
            val answer = get("$address/$file")

            assertEquals(file, type, answer.contentType)
            assertArrayEquals(file, packedMedia.read(file), answer.bytes())
        }
        for (file in listOf("none.webp", "music_none.ogg", "main.js", "..%2Fmedia%2Fdesk.webp")) assertEquals(file, 404, get("$address/$file").responseCode)
    }

    @Test
    fun everyBoardDeckAndTokenHasAPictureButTheBoardThePageDraws() {
        val files = (PrintedBoard.entries - PrintedBoard.STUDIO).map { it.picture } + Print.sheets.keys.map { it.picture } + TokenSheet.entries.map { it.picture }

        for (file in files) assertNotNull(file, packedMedia.read(file))
    }

    @Test
    fun aBrowserIsServedEverySound() = hosting(browsers) { address ->
        val scripts = modules(address).values
        val named = scripts.flatMap { Regex("""sound\('(\w+)'(?:, (\d))?""").findAll(it) }.map { it.destructured }
        val kept = scripts.flatMap { Regex("""kept(?:At|Going)?\('(\w+)'""").findAll(it) }.map { "${it.groupValues[1]}_1" }
        val files = named.flatMap { (name, takes) -> if (takes.isEmpty()) listOf(name) else (1..takes.toInt()).map { "${name}_$it" } } + kept + TowerTune.entries.map { "tower_${it.name.lowercase()}_1" } +
            OceanCue.entries.map { "slot_${it.name.lowercase()}_1" } + MoneyCue.entries.map { "${it.name.lowercase()}_1" }
        assertTrue("$files", files.containsAll(listOf("dice_3", "game_over", "puck_roll_1", "paper_slide_1", "card_5", "your_turn")))

        for (file in files) assertEquals(file, "OggS", get("$address/$file.ogg").bytes().decodeToString(0, 4))
    }

    @Test
    fun aBrowserIsServedEveryPieceOfMusicByItself() = hosting(browsers) { address ->
        val pieces = Regex("'(\\w+)'").findAll(modules(address).getValue("music.js").substringAfter("const playlists = {").substringBefore("}")).map { "music_${it.groupValues[1]}.ogg" }.toList()

        assertEquals(File("../../sounds/raw").list { _, name -> name.startsWith("music_") }?.toSet(), pieces.toSet())
        for (piece in pieces) assertEquals(piece, 200, get("$address/$piece").responseCode)
    }

    @Test
    fun aHostWithNothingForBrowsersHasNoPage() {
        hosting(browsers = null) { address -> assertEquals(404, get(address).responseCode) }
    }

    /** What a browser that calls itself [userAgent] is answered, having reached the host at [host]. */
    private fun ask(address: String, path: String, userAgent: String, host: String = "192.168.1.20:4000") = Socket("127.0.0.1", URI(address).port).use { line ->
        line.getOutputStream().write("GET $path HTTP/1.1\r\nHost: $host\r\nUser-Agent: $userAgent\r\nConnection: close\r\n\r\n".toByteArray())
        line.getInputStream().reader().readText()
    }

    private fun sentOnTo(answer: String) = answer.lines().also { assertTrue(answer, " 302 " in it.first()) }.single { it.startsWith("Location: ") }.substringAfter(": ")

    @Test
    fun aScannedCodeOpensTheAppOnAndroidWithThePageToFallBackOn() = hosting(browsers) { address ->
        val link = "intent://192.168.1.20.4000#Intent;scheme=cards;package=com.example.cards;S.browser_fallback_url=http%3A%2F%2F192.168.1.20%3A4000%2F%3Fstayed;end"

        assertEquals(link, sentOnTo(ask(address, "/join", ANDROID_CHROME)))
        assertEquals("which Firefox would take to the Play Store, were it named", link.replace("package=com.example.cards;", ""), sentOnTo(ask(address, "/join", ANDROID_FIREFOX)))
        assertTrue("and by a tap on the page", link in ask(address, "/app.js", ANDROID_CHROME))
    }

    @Test
    fun aScannedCodeOpensThePageInAnyOtherBrowser() = hosting(browsers) { address ->
        listOf(IPHONE, DESKTOP_CHROME, ANDROID_WEBVIEW, "").forEach { assertEquals(it, "/", sentOnTo(ask(address, "/join", it))) }

        assertEquals("where the app could not be told to go", "/", sentOnTo(ask(address, "/join", ANDROID_CHROME, host = "ann.example")))
    }

    /** Or a browser drops the rule after one brace too many, which may be another game's, without a word. */
    @Test
    fun theStyleSheetClosesWhatItOpensAndNoMore() {
        val open = style.lineSequence().runningFold(0) { depth, line -> depth + line.count { it == '{' } - line.count { it == '}' } }.toList()

        assertEquals("closed once too often on line", -1, open.indexOfFirst { it < 0 })
        assertEquals("left open", 0, open.last())
    }

    /** Since iOS 26.5, Safari heeds `touch-action` on an svg only where something is drawn in it, so what holds the svg has to have it. Pictures lie all over the pond. */
    @Test
    fun noSvgIsToKeepAFingerFromScrolling() = hosting(browsers) { address ->
        val classes = modules(address).values.flatMap { Regex("""h\('svg', \{ class: ['`]([\w -]+)""").findAll(it) }.flatMap { it.groupValues[1].trim().split(' ') }.distinct()
        val svgs = classes.map { """\.$it""" } + """\bsvg"""
        val rules = style.replace(Regex("""/\*.*?\*/"""), "")

        assertTrue("$classes", "paper" in classes)
        assertEquals(listOf("""\.pond"""), svgs.filter { Regex("""$it(?![\w-])[^ {}]*(,[^{}]*)? \{[^{}]*touch-action: (none|pan)""").containsMatchIn(rules) })
    }

    @Test
    fun thePageOffersTheAppOnAndroidAlone() = hosting(browsers) { address ->
        assertTrue("intent://192.168.1.20.4000#" in ask(address, "/app.js", ANDROID_FIREFOX))

        listOf(IPHONE, DESKTOP_CHROME).forEach { assertTrue(it, "appLink = '';" in ask(address, "/app.js", it)) }
    }

    @Test
    fun aPageOpenedByInviteOffersTheAppOnAndroidAlone() = hosting(browsers) { address ->
        fun intent(userAgent: String) = ask(address, "/app.js", userAgent, host = "203.0.113.7:29453").substringAfter("inviteIntent = '").substringBefore("'")

        assertEquals("Intent;scheme=cards;package=com.example.cards", intent(ANDROID_CHROME))
        assertEquals("Intent;scheme=cards", intent(ANDROID_FIREFOX))
        listOf(IPHONE, DESKTOP_CHROME).forEach { assertEquals("", intent(it)) }
    }

    private fun page(at: String, userAgent: String) = get(at).apply { setRequestProperty("User-Agent", userAgent) }.text()

    private fun String.loadsMore() = Regex("""(?:src|href)="(?!data:)|fetch\(""").containsMatchIn(this)

    @Test
    fun aBrowserOnAndroidIsHadToAskForTheAppBeforeItLoadsThePage() = hosting(browsers) { address ->
        for (browser in listOf(ANDROID_CHROME, ANDROID_FIREFOX)) {
            val asking = page(address, browser)

            assertTrue(asking, "#Intent;scheme=cards;" in asking)
            assertFalse("$browser has nothing to wait for", asking.loadsMore())
            listOf("stayed", "stayed=1").forEach { assertTrue("$browser gets the page if its player stays", page("$address/?$it", browser).loadsMore()) }
        }
        listOf(IPHONE, DESKTOP_CHROME, ANDROID_WEBVIEW).forEach { assertTrue("$it gets the page at once", page(address, it).loadsMore()) }
    }

    @Test
    fun aPlayerWhoseTableMovesIsNotAskedForTheApp() = hosting(browsers) { address ->
        val moving = """
            for (const store of ['localStorage', 'sessionStorage']) Object.defineProperty(globalThis, store, { value: [] });
            globalThis.location = { href: 'http://203.0.113.7:1/', host: '203.0.113.7:1', replace: (to) => console.log(to) };
            (await import('./move.js')).moveTo('$address/#gamenight:abc');
        """.trimIndent()
        val there = folder.node(mapOf("move.js" to "/browser/move.js"), "--input-type=module", "--eval", moving).inputStream.reader().readText()

        assertTrue(there, there.substringAfter("#").startsWith("gamenight:abc&kept="))
        assertTrue(there, page(there.substringBefore("#"), ANDROID_CHROME).loadsMore())
    }

    @Test
    fun aCodeLeadsToTheSameTableThatAPhoneTypes() {
        assertEquals("http://192.168.1.20:4000/join", LanNeighborhood(TestDirectory(), TestNetwork(), browsers = browsers).codeAt("192.168.1.20.4000"))
        assertNull(thisMachine().codeAt("192.168.1.20"))
    }
}

private const val ANDROID_CHROME = "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/140.0.0.0 Mobile Safari/537.36"
private const val ANDROID_WEBVIEW = "Mozilla/5.0 (Linux; Android 16; Pixel 8; wv) AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/140.0.0.0 Mobile Safari/537.36"
private const val ANDROID_FIREFOX = "Mozilla/5.0 (Android 16; Mobile; rv:140.0) Gecko/140.0 Firefox/140.0"
private const val IPHONE = "Mozilla/5.0 (iPhone; CPU iPhone OS 18_6 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.6 Mobile/15E148 Safari/604.1"
private const val DESKTOP_CHROME = "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/140.0.0.0 Safari/537.36"
