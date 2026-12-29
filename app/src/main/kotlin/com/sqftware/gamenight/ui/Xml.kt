package com.sqftware.gamenight.ui

/** An element of one of the app's own drawings, called [tag], and what it says of itself. */
internal class Xml private constructor(val tag: String, private val said: Map<String, String>, private val above: Xml?) {
    /** What it is all in. */
    val whole: Xml = above?.whole ?: this

    private val within = mutableListOf<Xml>()

    val parts: List<Xml> get() = within

    /** What it says there, or nothing. */
    operator fun get(name: String): String = said[name].orEmpty()

    operator fun contains(name: String): Boolean = name in said

    /** All in it that are called [tag], however deep, in order. */
    fun all(tag: String): List<Xml> = within.flatMap { part -> listOf(part).filter { it.tag == tag } + part.all(tag) }

    companion object {
        private const val COMMENT = "<!--"

        /** Reads what those drawings have, which is no text, nor any sign that would have to be put another way. */
        fun of(text: String): Xml {
            var whole: Xml? = null
            var inside: Xml? = null
            var at = text.indexOf('<')

            while (at >= 0) {
                when (text[at + 1]) {
                    '!' -> at = if (text.startsWith(COMMENT, at)) text.indexOf("-->", at) else text.indexOf('>', at)
                    '?' -> at = text.indexOf('>', at)
                    '/' -> inside = inside?.above
                    else -> {
                        val name = text.word(at + 1)
                        val said = mutableMapOf<String, String>()
                        at += 1 + name.length

                        while (true) {
                            while (text[at].isWhitespace()) at++
                            if (text[at] == '/' || text[at] == '>') break

                            val key = text.word(at)
                            val from = text.indexOf('"', at) + 1
                            at = text.indexOf('"', from)
                            said[key] = text.substring(from, at++)
                        }

                        val read = Xml(name, said, inside)
                        inside?.within?.add(read)
                        if (whole == null) whole = read
                        if (text[at] == '>') inside = read
                    }
                }
                at = text.indexOf('<', at + 1)
            }

            return checkNotNull(whole) { "No drawing" }
        }

        private fun String.word(from: Int) = substring(from, (from until length).first { this[it].isWhitespace() || this[it] in "=/>" })
    }
}
