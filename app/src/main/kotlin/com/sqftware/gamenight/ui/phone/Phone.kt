package com.sqftware.gamenight.ui.phone

import kotlin.time.Instant

/** What a screen asks of the phone that it is on, which each kind of phone answers with its phone(). */
interface Phone {
    /** The version of the app that runs. */
    val appVersion: String

    /** Whether its player has not turned animations off. */
    val animates: Boolean

    /** The day of that [moment], as told today: yesterday, or Dec 3, with its year if that is another. */
    fun dayOf(moment: Instant): String

    fun copy(text: String)

    fun copiedText(): String

    /** Lets the player send [text] by whatever other app they pick. */
    fun share(text: String)

    /** As a text file called [name], for what is too long to send as a message. It fails with an [IOException][kotlinx.io.IOException] on a phone that is full. */
    suspend fun share(name: String, lines: Sequence<String>)

    /** Shows [words] for a few seconds, over whatever screen comes. */
    fun say(words: String)

    /** Opens what the player lets the app do. */
    fun openAppSettings()
}
