package com.sqftware.gamenight.table

/**
 * What the picture of a [ScannedCard] lacks where it is printed on the same paper as others. The [papers], each a picture as large as the card, lie on the card's
 * own, which is as see-through there as it has ink. In its [patches] its own is seen in place of them, as where the art reaches over the paper. The [ink] is 0xRRGGBB,
 * and shows through wherever a card's own picture is see-through.
 */
class SharedPaper private constructor(private val picture: String, val papers: List<String>, val patches: List<Patch>, val ink: Int) {
    /** A part of the card, in [SQUARE]s from its top left. */
    class Patch(val left: Int, val top: Int, val right: Int, val bottom: Int)

    companion object {
        /** So many pixels across, as in tools/sharedpaper.py, which writes all that is read here. */
        const val SQUARE = 16

        /** The color of the ink where a set doesn't say its own, as a line of its `paper.txt` before all others: `#3e0600`. */
        private const val BLACK = 0x070707

        /** By the picture of each card that has any, and of each of its copies that are the same print, which have one file between them. */
        val all: Map<String, SharedPaper> by lazy { CardSet.entries.flatMap { read("cards/${it.name.lowercase()}") }.toMap() }

        /** The file with the [picture] of a card. */
        fun file(picture: String): String = all[picture]?.picture ?: picture

        private fun read(folder: String): List<Pair<String, SharedPaper>> {
            val (inks, cards) = SharedPaper::class.java.getResourceAsStream("/$folder/paper.txt")?.bufferedReader()?.use { it.readLines() }.orEmpty().partition { it.startsWith('#') }
            val ink = inks.singleOrNull()?.drop(1)?.toInt(16) ?: BLACK

            return cards.flatMap { line ->
                val words = line.split(' ')
                val pictures = words[0].split('=').map { "cards/$it.webp" }
                val shared = SharedPaper(pictures.first(), words[1].split(',').map { "$folder/paper/$it.webp" }, words.drop(2).map(::patch), ink)

                pictures.map { it to shared }
            }
        }

        private fun patch(word: String) = word.split(',').map { it.toInt() }.let { (left, top, right, bottom) -> Patch(left, top, right, bottom) }
    }
}
