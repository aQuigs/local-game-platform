package com.sqftware.gamenight.table

private const val ACCENTED = "ÀÁÂÃÄÅÇÈÉÊËÌÍÎÏÑÒÓÔÕÖÙÚÛÜÝàáâãäåçèéêëìíîïñòóôõöùúûüýÿ"
private const val PLAIN = "AAAAAACEEEEIIIINOOOOOUUUUYaaaaaaceeeeiiiinooooouuuuyy"

/** Without the accents rather than with each apart, and only those of Western Europe, since Linux has none of this and only runs tests. */
internal actual fun String.decomposed(): String = map { letter -> ACCENTED.indexOf(letter).let { if (it < 0) letter else PLAIN[it] } }.joinToString("")
