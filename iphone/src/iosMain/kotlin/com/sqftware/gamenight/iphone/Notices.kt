package com.sqftware.gamenight.iphone

import com.sqftware.gamenight.platform.Access
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import platform.Foundation.NSUserDefaults
import platform.UserNotifications.UNAuthorizationOptionAlert
import platform.UserNotifications.UNAuthorizationOptionSound
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNNotificationSound
import platform.UserNotifications.UNUserNotificationCenter

private const val TURN = "turn"
private const val ASKED = "notices.asked"

/** What the app may say while it is out of sight, if its player allows. For the main thread alone. */
object Notices : Access {
    private val center = UNUserNotificationCenter.currentNotificationCenter()
    private val kept = NSUserDefaults.standardUserDefaults

    /** Whether one may be there: at first, one from before the app was closed. */
    private var isCalling = true

    /** Until its player has answered once, as iOS asks them only the first time ever. */
    override fun missing() = if (kept.boolForKey(ASKED)) null else "notifications"

    fun ask(onAnswer: (Boolean) -> Unit) = center.requestAuthorizationWithOptions(UNAuthorizationOptionAlert or UNAuthorizationOptionSound) { isAllowed, _ ->
        MainScope().launch {
            kept.setBool(true, ASKED)
            onAnswer(isAllowed)
        }
    }

    /** Tells the player that it is their turn, in these [words]. */
    fun call(words: String, isLoud: Boolean) {
        val content = UNMutableNotificationContent().apply {
            // The whole of it, as iOS heads every notice with the app's name
            setBody(words)
            if (isLoud) setSound(UNNotificationSound.defaultSound)
        }

        isCalling = true
        center.addNotificationRequest(UNNotificationRequest.requestWithIdentifier(TURN, content, trigger = null), withCompletionHandler = null)
    }

    fun callOff() {
        if (isCalling) center.removeDeliveredNotificationsWithIdentifiers(listOf(TURN))
        isCalling = false
    }
}
