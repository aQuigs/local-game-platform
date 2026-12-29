package com.sqftware.gamenight.iphone

import com.sqftware.gamenight.table.resource

/** How many samples a second has in Opus, whatever it was recorded at. */
internal const val RATE = 48_000

/** How many samples a packet makes, 20 ms of them. */
internal const val PACKET = 960

/** How many bytes of a page come before its segments' sizes, of which the last says how many those are. */
private const val PAGE = 27

/**
 * A recording in Opus, taken out of the Ogg file it is in, which Apple's own players don't open. The first so many samples are to be [skipped], and what is
 * left [lasts] so many.
 */
internal class OggOpus(ogg: ByteArray) {
    val packets: List<ByteArray>
    val channels: Int
    val skipped: Int
    val lasts: Int

    init {
        val all = mutableListOf<ByteArray>()
        var packet = ByteArray(0)
        var end = 0
        var page = 0

        while (page < ogg.size) {
            val segments = ogg[page + PAGE - 1].toUByte().toInt()
            var at = page + PAGE + segments

            for (segment in 0..<segments) {
                val size = ogg[page + PAGE + segment].toUByte().toInt()
                packet += ogg.copyOfRange(at, at + size)
                at += size
                // One that fills a segment goes on in the next
                if (size < 255) {
                    all += packet
                    packet = ByteArray(0)
                }
            }
            // A page in which no packet ends says that it ends at -1
            end = maxOf(end, ogg.number(page + 6, bytes = 4))
            page = at
        }

        // The first two are about the rest
        val head = all.first()
        packets = all.drop(2)
        channels = head[9].toInt()
        skipped = head.number(10, bytes = 2)
        // Some say that they end a little after their last packet does
        lasts = minOf(end, packets.size * PACKET) - skipped
    }
}

internal fun recording(name: String) = OggOpus(resource("res/raw/$name.ogg"))

/** The one written there with its lowest byte first. */
private fun ByteArray.number(at: Int, bytes: Int) = (0..<bytes).sumOf { this[at + it].toUByte().toInt() shl 8 * it }
