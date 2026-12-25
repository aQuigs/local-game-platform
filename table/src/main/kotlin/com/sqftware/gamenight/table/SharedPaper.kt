package com.sqftware.gamenight.table

/**
 * What the picture of a [ScannedCard] lacks where it is printed on the same paper as others. The [papers], each a picture as large as the card, lie on the card's
 * own, which is as see-through there as it has ink. In its [patches] its own lies on top again, as where the art reaches over the paper.
 */
class SharedPaper private constructor(private val picture: String, val papers: List<String>, val patches: List<Patch>) {
    /** A part of the card, in [SQUARE]s from its top left. */
    class Patch(val left: Int, val top: Int, val right: Int, val bottom: Int)

    companion object {
        /** So many pixels across, as in tools/sharedpaper.py, which writes all that is read here. */
        const val SQUARE = 16

        /** The color of all ink, which shows through where a card's own picture is see-through. */
        const val INK = 0x070707

        /** By the picture of each card that has any, and of each of its copies that are the same print, which have one file between them. */
        val all: Map<String, SharedPaper> by lazy { CardSet.entries.flatMap { read("cards/${it.name.lowercase()}") }.toMap() }

        /** The file with the [picture] of a card. */
        fun file(picture: String): String = all[picture]?.picture ?: picture

        private fun read(folder: String) = SharedPaper::class.java.getResourceAsStream("/$folder/paper.txt")?.bufferedReader()?.use { it.readLines() }.orEmpty().flatMap { line ->
            val words = line.split(' ')
            val pictures = words[0].split('=').map { "cards/$it.webp" }
            val shared = SharedPaper(pictures.first(), words[1].split(',').map { "$folder/paper/$it.webp" }, words.drop(2).map(::patch))

            pictures.map { it to shared }
        }

        private fun patch(word: String) = word.split(',').map { it.toInt() }.let { (left, top, right, bottom) -> Patch(left, top, right, bottom) }
    }
}
