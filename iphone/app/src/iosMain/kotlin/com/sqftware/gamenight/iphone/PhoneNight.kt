package com.sqftware.gamenight.iphone

import android.content.res.Resources
import com.sqftware.gamenight.LINK_SCHEME
import com.sqftware.gamenight.R
import com.sqftware.gamenight.gameNight
import com.sqftware.gamenight.games.catalog.GamePictures
import com.sqftware.gamenight.platform.JournalFolder
import com.sqftware.gamenight.platform.Updates
import com.sqftware.gamenight.transport.internet.DirectInternet
import com.sqftware.gamenight.transport.internet.Pinggy
import com.sqftware.gamenight.transport.lan.Browsers
import com.sqftware.gamenight.transport.lan.LanNeighborhood
import com.sqftware.gamenight.transport.lan.page
import com.sqftware.gamenight.wordsFor
import kotlinx.io.files.Path
import platform.Foundation.NSHomeDirectory
import platform.UIKit.UIDevice

/** The composition root on an iPhone: the one place that knows what the app is made of there, and gives the model what it depends on. */
internal object PhoneNight {
    private val kept = Path(NSHomeDirectory(), "Library/Application Support")

    private val speaker = Speaker()

    val cues = PhoneCues(speaker, yourTurn = Resources.getString(R.string.table_your_turn))
    val music = phoneMusic(speaker, own = cues.playsMusic)
    val scanner = CameraScanner
    val gravity = PhoneGravity()

    private val browsers = Browsers(GamePictures.withPieces, AppMedia, "com.sqftware.gamenight", LINK_SCHEME)

    val model = gameNight(
        LanNeighborhood(BonjourDirectory(), PhoneNetwork(), browsers = browsers),
        // Always by the relay: iOS lets only the apps that Apple allows it ask a router for a port
        DirectInternet(Pinggy(), page = { page(browsers) }),
        phoneName = UIDevice.currentDevice.name,
        PhonePresence(Resources::wordsFor),
        TestFlight,
        store = ::Preferences,
        journals = { JournalFolder(Path(kept, it)) },
    )
}

/** It updates the app by itself. */
private object TestFlight : Updates {
    override suspend fun isAvailable() = false

    override fun open() = Unit
}
