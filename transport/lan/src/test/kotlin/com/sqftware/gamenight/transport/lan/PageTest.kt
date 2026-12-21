package com.sqftware.gamenight.transport.lan

import com.sqftware.gamenight.platform.PROTOCOL
import com.sqftware.gamenight.platform.Room
import com.sqftware.gamenight.platform.TABLE_WIRE
import com.sqftware.gamenight.platform.hardDeadline
import com.sqftware.gamenight.table.Countdown
import com.sqftware.gamenight.table.TowerTune
import com.sqftware.gamenight.transport.socket.freePort
import java.net.HttpURLConnection
import java.net.Socket
import java.net.URI
import java.util.zip.GZIPInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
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

    private val browsers = Browsers(pictures = "<svg/>", appId = "com.example.cards", scheme = "cards")

    private fun hosting(browsers: Browsers?, test: (address: String) -> Unit) = runBlocking(Dispatchers.Default) {
        hostOverLan(Room(Countdown, host = "Ann")::serve, freePort(), browsers) { port -> test(LanAddress("127.0.0.1", port).page) }
    }

    private fun get(address: String) = URI(address).toURL().openConnection() as HttpURLConnection

    private fun HttpURLConnection.bytes() = (if (contentEncoding == "gzip") GZIPInputStream(inputStream) else inputStream).use { it.readBytes() }

    private fun HttpURLConnection.text() = String(bytes())

    /** The scripts that are written out here, as any name in them could break. */
    @Test
    fun whatTheScriptsAreToldCanBeRead() = hosting(browsers) { address ->
        val files = (WRITTEN.keys + "app.js").map { name -> name.replace(".js", ".mjs").also { folder.newFile(it).writeText(get("$address/$name").text()) } }

        assertEquals(0, folder.node(emptyMap(), "--input-type=module", "--eval", files.joinToString(";") { "import './$it'" }).waitFor())
    }

    @Test
    fun aBrowserIsServedThePageAndEverythingItAsksFor() = hosting(browsers) { address ->
        val types = mutableMapOf<String, String>()

        fun follow(file: String) {
            val answer = get("$address/$file")
            types[file] = answer.contentType.substringBefore(";")
            assertEquals("$file is fetched afresh", "no-store", answer.getHeaderField("Cache-Control"))

            Regex("""(?:src="|href="|from './)([a-z]+\.[a-z]+)["']""").findAll(answer.text()).map { it.groupValues[1] }.filter { it !in types }.forEach(::follow)
        }
        follow("")
        follow("still.html")
        // Which start.js fetches one at a time where a browser has no import maps
        follow("main.js")

        assertEquals("text/html", types[""])
        assertEquals("text/html", types["still.html"])
        assertEquals("text/css", types["style.css"])
        assertTrue("$types", types.keys.containsAll(listOf("line.js", "offer.js", "versions.js", "deeds.js", "prints.js", "app.js", "seal.js", "sjcl.js", "still.js")))
        assertEquals(setOf("text/javascript"), types.filterKeys { it.endsWith(".js") }.values.toSet())
    }

    @Test
    fun aBrowserIsSentAtOnceEveryModuleThePageImports() = hosting(browsers) { address ->
        val modules = Json.decodeFromString<Map<String, String>>(get("$address/scripts").text())
        val imported = modules.values.flatMap { source -> Regex("""\b(?:from|import)\s*(['"])(.*?)\1""").findAll(source).map { it.groupValues[2] } }.toSet()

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
    fun aBrowserIsServedEverySound() = hosting(browsers) { address ->
        val scripts = listOf("main.js", "roll.js").map { get("$address/$it").text() }
        val named = scripts.flatMap { Regex("""sound\('(\w+)'(?:, (\d))?""").findAll(it) }.map { it.destructured }
        val kept = scripts.flatMap { Regex("""kept(?:At|Going)?\('(\w+)'""").findAll(it) }.map { "${it.groupValues[1]}_1" }
        val files = named.flatMap { (name, takes) -> if (takes.isEmpty()) listOf(name) else (1..takes.toInt()).map { "${name}_$it" } } + kept + TowerTune.entries.map { "tower_${it.name.lowercase()}_1" }
        assertTrue("$files", files.containsAll(listOf("dice_3", "game_over", "puck_roll_1", "paper_slide_1")))

        val all = get("$address/recordings").bytes()
        val line = all.indexOf('\n'.code.toByte())
        var at = line + 1
        val recordings = Regex(""""([\w.]+)": (\d+)""").findAll(String(all, 0, line)).associate { match ->
            val (name, length) = match.destructured

            name to all.copyOfRange(at, at + length.toInt()).also { at += length.toInt() }
        }
        assertEquals("every byte is in a recording", all.size, at)

        for (file in files) {
            assertEquals(file, "OggS", recordings["$file.ogg"]?.decodeToString(0, 4))
        }
    }

    @Test
    fun thePageIsToldTheVersionsItsHostSpeaks() = hosting(browsers) { address ->
        assertEquals("export const versions = { protocol: $PROTOCOL, wire: $TABLE_WIRE };", get("$address/versions.js").text().trim())
    }

    @Test
    fun aHostWithNothingForBrowsersHasNoPage() {
        hosting(browsers = null) { address -> assertEquals(404, get(address).responseCode) }

        assertNull(thisMachine().pageAt("192.168.1.20"))
    }

    @Test
    fun aBrowserIsGivenTheSameTableThatAPhoneTypes() {
        val neighborhood = LanNeighborhood(TestDirectory(), TestNetwork(), browsers = browsers)

        assertEquals("http://192.168.1.20:29452", neighborhood.pageAt("192.168.1.20"))
        assertEquals("http://192.168.1.20:4000", neighborhood.pageAt("192.168.1.20.4000"))
    }

    /** What a browser that calls itself [userAgent] is answered, having reached the host at [host]. */
    private fun ask(address: String, path: String, userAgent: String, host: String = "192.168.1.20:4000") = Socket("127.0.0.1", URI(address).port).use { line ->
        line.getOutputStream().write("GET $path HTTP/1.1\r\nHost: $host\r\nUser-Agent: $userAgent\r\nConnection: close\r\n\r\n".toByteArray())
        line.getInputStream().reader().readText()
    }

    private fun sentOnTo(answer: String) = answer.lines().also { assertTrue(answer, " 302 " in it.first()) }.single { it.startsWith("Location: ") }.substringAfter(": ")

    @Test
    fun aScannedCodeOpensTheAppFromChromeOnAndroidWithThePageToFallBackOn() = hosting(browsers) { address ->
        val link = "intent://192.168.1.20.4000#Intent;scheme=cards;package=com.example.cards;S.browser_fallback_url=http%3A%2F%2F192.168.1.20%3A4000;end"

        assertEquals(link, sentOnTo(ask(address, "/join", ANDROID_CHROME)))
        assertTrue("and by a tap on the page", link in ask(address, "/app.js", ANDROID_CHROME))
    }

    @Test
    fun aScannedCodeOpensThePageInAnyOtherBrowser() = hosting(browsers) { address ->
        listOf(IPHONE, DESKTOP_CHROME, ANDROID_FIREFOX, ANDROID_WEBVIEW, "").forEach { assertEquals(it, "/", sentOnTo(ask(address, "/join", it))) }

        assertEquals("where the app could not be told to go", "/", sentOnTo(ask(address, "/join", ANDROID_CHROME, host = "ann.example")))
    }

    @Test
    fun thePageOffersTheAppOnAndroidAlone() = hosting(browsers) { address ->
        assertTrue("intent://192.168.1.20.4000#" in ask(address, "/app.js", ANDROID_FIREFOX))

        listOf(IPHONE, DESKTOP_CHROME).forEach { assertTrue(it, "appLink = '';" in ask(address, "/app.js", it)) }
    }

    @Test
    fun aPageOpenedByInviteOffersTheAppOnAndroidAlone() = hosting(browsers) { address ->
        fun intent(userAgent: String) = ask(address, "/app.js", userAgent, host = "203.0.113.7:29453").substringAfter("inviteIntent = '").substringBefore("'")

        assertEquals("Intent;scheme=cards;package=com.example.cards", intent(ANDROID_FIREFOX))
        listOf(IPHONE, DESKTOP_CHROME).forEach { assertEquals("", intent(it)) }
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
