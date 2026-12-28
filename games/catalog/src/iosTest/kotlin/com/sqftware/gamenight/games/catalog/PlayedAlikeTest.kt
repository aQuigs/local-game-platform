package com.sqftware.gamenight.games.catalog

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSProcessInfo
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.stringWithContentsOfFile

/** A phone of either kind hosts the very same games, and one that works out for itself what physics comes to, as each does in Jenga, sees what the others see. */
class PlayedAlikeTest {
    @OptIn(ExperimentalForeignApi::class)
    private val onJava = checkNotNull(NSString.stringWithContentsOfFile(NSProcessInfo.processInfo.environment["PLAYED"] as String, NSUTF8StringEncoding, error = null)).lines()

    @Test
    fun everyGameComesToTheSameAsOnJava() {
        val apart = Catalog.mapNotNull { game ->
            val here = runCatching { game.played() }.getOrElse { listOf("${game.name} fails: $it") }

            here.firstOrNull { it !in onJava }
        }

        assertEquals(emptyList(), apart, "the first step of each game that differs")
    }
}
