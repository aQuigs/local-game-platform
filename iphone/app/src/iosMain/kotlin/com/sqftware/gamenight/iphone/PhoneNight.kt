package com.sqftware.gamenight.iphone

import com.sqftware.gamenight.LINK_SCHEME
import com.sqftware.gamenight.gameNight
import com.sqftware.gamenight.games.catalog.GamePictures
import com.sqftware.gamenight.platform.JournalFolder
import com.sqftware.gamenight.platform.Updates
import com.sqftware.gamenight.transport.lan.Browsers
import com.sqftware.gamenight.transport.lan.LanNeighborhood
import kotlinx.io.files.Path
import platform.Foundation.NSHomeDirectory
import platform.UIKit.UIDevice

/** The composition root on an iPhone: the one place that knows what the app is made of there, and gives the model what it depends on. */
internal object PhoneNight {
    private val kept = Path(NSHomeDirectory(), "Library/Application Support")

    private val speaker = Speaker()

    val cues = PhoneCues(speaker)
    val music = phoneMusic(speaker, own = cues.playsMusic)
    val scanner = NoScanner
    val gravity = PhoneGravity()

    val model = gameNight(
        LanNeighborhood(BonjourDirectory(), PhoneNetwork(), browsers = Browsers(GamePictures.withPieces, AppMedia, "com.sqftware.gamenight", LINK_SCHEME)),
        NoInternet,
        phoneName = UIDevice.currentDevice.name,
        PhonePresence(),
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
