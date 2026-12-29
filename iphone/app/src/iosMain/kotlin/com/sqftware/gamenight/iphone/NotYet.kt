package com.sqftware.gamenight.iphone

import com.sqftware.gamenight.platform.CodeScanner
import com.sqftware.gamenight.platform.Connection
import com.sqftware.gamenight.platform.Cue
import com.sqftware.gamenight.platform.Cues
import com.sqftware.gamenight.platform.Heard
import com.sqftware.gamenight.platform.Internet
import com.sqftware.gamenight.platform.Invitation
import com.sqftware.gamenight.platform.Mood
import com.sqftware.gamenight.platform.Music
import com.sqftware.gamenight.platform.OpenTable
import com.sqftware.gamenight.platform.PublicAddress
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.io.IOException

// What the app has no iPhone's version of yet, each of which is to come in a change of its own

internal object Silence : Cues, Music {
    override fun ready(all: List<Heard>) = Unit

    override fun sound(heard: Heard, volume: Float) = Unit

    override fun keep(heard: Heard, volume: Float, pace: Float) = Unit

    override fun vibrate(cue: Cue, evenInSight: Boolean) = Unit

    override fun call() = Unit

    override fun callOff() = Unit

    override suspend fun standBy(): Nothing = awaitCancellation()

    override suspend fun stayAwake(wait: suspend () -> Unit) = wait()

    override suspend fun play(mood: Mood, volume: Flow<Float>) = Unit
}

internal object NoScanner : CodeScanner {
    override suspend fun scan(): String? = null
}

internal object NoInternet : Internet {
    override fun tableAt(typed: String): OpenTable? = null

    override fun inviteBack(invite: String, player: String, pass: String) = invite

    override suspend fun <T> visit(table: OpenTable, visit: suspend (Connection) -> T): T = throw IOException("Not on an iPhone yet")

    override suspend fun <T> open(host: String, address: PublicAddress?, serve: suspend (Connection) -> Unit, onMoved: (Invitation) -> Unit, last: String?, whileOpen: suspend (invite: String) -> T): T =
        throw IOException("Not on an iPhone yet")
}
