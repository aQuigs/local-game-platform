package com.sqftware.gamenight.iphone

import platform.UIKit.NSTextAlignmentCenter
import platform.UIKit.UIApplication
import platform.UIKit.UIColor
import platform.UIKit.UIInterfaceOrientation
import platform.UIKit.UIInterfaceOrientationUnknown
import platform.UIKit.UILabel
import platform.UIKit.UIViewController
import platform.UIKit.UIWindow
import platform.UIKit.UIWindowScene
import platform.UIKit.setNeedsUpdateOfSupportedInterfaceOrientations

/** The app's, once it is open. */
fun window(): UIWindow? = UIApplication.sharedApplication.connectedScenes.filterIsInstance<UIWindowScene>().firstNotNullOfOrNull { it.keyWindow }

/** What is on top of all else in it. */
fun top(): UIViewController? = generateSequence(window()?.rootViewController) { it.presentedViewController }.lastOrNull()

/** [words] in white, on as many lines as they take. */
fun label(words: String) = UILabel().apply {
    text = words
    numberOfLines = 0
    textAlignment = NSTextAlignmentCenter
    textColor = UIColor.whiteColor
}

/** Whether anything wants the screen to stay turned as it is, for the main thread alone. */
object StayingTurned {
    private var wanting = 0

    /** Which way it is to stay, or null where it may turn. */
    var stays: UIInterfaceOrientation? = null
        private set

    fun begin() {
        if (wanting++ == 0) say(window()?.windowScene?.interfaceOrientation ?: UIInterfaceOrientationUnknown)
    }

    fun end() {
        if (--wanting == 0) say(null)
    }

    /** iOS asks the app about it only once it is told that the answer is another. */
    private fun say(turned: UIInterfaceOrientation?) {
        stays = turned
        window()?.rootViewController?.setNeedsUpdateOfSupportedInterfaceOrientations()
    }
}
