package com.sqftware.gamenight

import com.sqftware.gamenight.platform.Cue
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val PACKET_MILLIS = 20

/** What Opus makes of a packet of silence. */
private const val SILENT_BYTES = 3

/**
 * How many milliseconds of silence the recordings of a cue may start with, by what they are called, where it waits: for its piece, still
 * seen to fall or turn over, to be about to land, or for the move that brought it about to be heard first.
 */
internal val WAITS = mapOf(
    Cue.FLAP_MOVED to ("flap" to 80),
    Cue.PIECE_TURNED to ("turned" to 200),
    Cue.PIECE_DROPPED to ("dropped" to 280),
    Cue.PIECE_TAKEN to ("taken" to 140),
    Cue.YOUR_TURN to ("your_turn" to 240),
    Cue.GAME_OVER to ("game_over" to 240),
)

class RecordingsTest {
    @Test
    fun aMoveIsHeardAsItIsMade() {
        val waits = WAITS.values.toMap()
        val silences = listOf("../sounds/raw", "../games/quickhands/skin/sounds/raw").flatMap { folder -> File(folder).listFiles { file -> !file.name.startsWith("music") }.orEmpty().toList().also { assertTrue(folder, it.isNotEmpty()) } }.associate { it.nameWithoutExtension to silence(it) }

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
