package com.sqftware.gamenight.games.catalog

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** What an iPhone lacks, though it compiles for Android, with what there is in its place. */
private val MISSING = mapOf(
    Regex("""\bjavax?\.\w|\bjava$|(?<!Clock\.)\bSystem\.\w|\bThread\b|\bMath\.\w""") to "nothing of Java: see kotlin.*, kotlinx.*, or an expect with an actual for each",
    Regex("""\bString\.format\(|"\.format\(""") to "no format: put the text together, as with padStart",
    Regex("""\b(sortedMapOf|sortedSetOf|toSortedMap|toSortedSet|toByteArray\(\)|byteInputStream)\b""") to "only on Java: see sortedBy and encodeToByteArray",
    Regex("""\bkotlin\.math\.(a?(sin|cos|tan)h?|atan2|pow|exp|expm1|ln|ln1p|log|log2|log10|hypot|cbrt)\b""") to "not alike to the last bit on every phone: take it from com.sqftware.gamenight.exact",
)

/** Only a Mac runs what is made for an iPhone, and one may be long in coming, so what it would fail on most often is looked for here too. */
class SharedCodeTest {
    @Test
    fun whatIPhonesRunTooAsksForNothingThatTheyLack() {
        val shared = listOf("table", "games", "platform", "transport/lan", "transport/socket").flatMap { File("../../$it").walk().onEnter { folder -> folder.name != "build" } }
            .filter { "/src/main/" in it.path && it.extension == "kt" }
        val lacking = shared.flatMap { file ->
            file.readLines().withIndex().filterNot { (_, line) -> line.trimStart().startsWith("//") || line.trimStart().startsWith("*") || line.trimStart().startsWith("/*") }
                .flatMap { (at, line) -> MISSING.filterKeys { it.containsMatchIn(line) }.values.map { "${file.name}:${at + 1} $it" } }
        }

        assertTrue(shared.size > 500)
        assertEquals("An iPhone cannot run this", emptyList<String>(), lacking)
    }
}
