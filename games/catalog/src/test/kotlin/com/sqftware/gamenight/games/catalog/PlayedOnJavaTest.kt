package com.sqftware.gamenight.games.catalog

import java.io.File
import org.junit.Assume.assumeNotNull
import org.junit.Test

/** Writes down what every game comes to here, for `PlayedAlikeTest` to hold Kotlin/Native to, which an iPhone runs. */
class PlayedOnJavaTest {
    @Test
    fun whatEveryGameComesToIsWrittenDown() {
        val path = System.getProperty("played")
        assumeNotNull(path)

        File(path).writeText(Catalog.joinToString("\n") { (listOf(it.name) + it.played()).joinToString("\t") })
    }
}
