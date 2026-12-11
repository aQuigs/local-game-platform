package com.sqftware.gamenight

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val PACKET_MILLIS = 20

/** What Opus makes of a packet of silence. */
private const val SILENT_BYTES = 3

class RecordingsTest {
    /**
     * How many milliseconds of silence a recording may start with that waits: for its piece, still seen to fall or turn over, to be
     * about to land, or for the move that brought it about to be heard first.
     */
    private val waits = mapOf("flap" to 80, "turned" to 200, "dropped" to 280, "taken" to 140, "your_turn" to 240, "game_over" to 240)

    @Test
    fun aMoveIsHeardAsItIsMade() {
        val silences = File("../sounds/raw").listFiles { file -> !file.name.startsWith("music") }.orEmpty().associate { it.nameWithoutExtension to silence(it) }

        assertTrue(silences.isNotEmpty())
        assertEquals("starts late", emptyMap<String, Int>(), silences.filter { (name, silence) -> silence > (waits[name.replace(Regex("_\\d+$"), "")] ?: PACKET_MILLIS) })
    }

    private fun silence(recording: File): Int {
        val ogg = recording.readBytes()
        assertTrue("$recording is not in Opus", "OpusHead" in ogg.decodeToString())

        // The first two are about the rest
        return packets(ogg).drop(2).takeWhile { it <= SILENT_BYTES }.size * PACKET_MILLIS
    }

    /** The size of each packet in an Ogg file. */
    private fun packets(ogg: ByteArray): List<Int> = buildList {
        var page = 0
        var size = 0

        while (page < ogg.size) {
            val segments = ogg.drop(page + 27).take(ogg[page + 26].toUByte().toInt()).map { it.toUByte().toInt() }

            for (segment in segments) {
                size += segment
                // A packet that fills a segment goes on in the next
                if (segment < 255) {
                    add(size)
                    size = 0
                }
            }
            page += 27 + segments.size + segments.sum()
        }
    }
}
