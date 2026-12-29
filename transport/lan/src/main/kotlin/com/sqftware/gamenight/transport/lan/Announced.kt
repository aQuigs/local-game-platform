package com.sqftware.gamenight.transport.lan

import com.sqftware.gamenight.platform.Sign

/** What tables are announced as on a network, alike by every kind of phone. */
const val SERVICE_TYPE = "_gamenight._tcp"

private const val HOST = "host"
private const val GAME = "game"

// Said where no game is picked yet: an older app lists no table without one, and Android may read an empty one as none
private const val NO_GAME = " "

/** What a table with this sign is announced with. */
fun Sign.announced(): Map<String, String> = mapOf(HOST to host, GAME to (game ?: NO_GAME))

/** The sign that was [announced] with these [words], or null where they are none. */
fun signIn(words: Map<String, String>): Sign? = words[HOST]?.ifEmpty { null }?.let { Sign(it, words[GAME]?.ifBlank { null }) }
