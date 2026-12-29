package com.sqftware.gamenight.iphone

import androidx.compose.ui.window.ComposeUIViewController
import com.sqftware.gamenight.GameNightApp
import com.sqftware.gamenight.platform.Access
import com.sqftware.gamenight.ui.theme.GameNightTheme
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExportObjCClass
import kotlinx.cinterop.ObjCObjectBase.OverrideInit
import platform.Foundation.valueForKey
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationDelegateProtocol
import platform.UIKit.UIApplicationDelegateProtocolMeta
import platform.UIKit.UIColor
import platform.UIKit.UIInterfaceOrientationMask
import platform.UIKit.UIInterfaceOrientationMaskAll
import platform.UIKit.UIInterfaceOrientationMaskLandscapeLeft
import platform.UIKit.UIInterfaceOrientationMaskLandscapeRight
import platform.UIKit.UIInterfaceOrientationMaskPortrait
import platform.UIKit.UIInterfaceOrientationLandscapeLeft
import platform.UIKit.UIInterfaceOrientationLandscapeRight
import platform.UIKit.UIInterfaceOrientationMaskPortraitUpsideDown
import platform.UIKit.UIInterfaceOrientationPortraitUpsideDown
import platform.UIKit.UIOpenURLContext
import platform.UIKit.UIResponder
import platform.UIKit.UIResponderMeta
import platform.UIKit.UIScene
import platform.UIKit.UISceneConfiguration
import platform.UIKit.UISceneConnectionOptions
import platform.UIKit.UISceneSession
import platform.UIKit.UIWindow
import platform.UIKit.UIWindowScene
import platform.UIKit.UIWindowSceneDelegateProtocol
import platform.UIKit.UIWindowSceneDelegateProtocolMeta
import platform.UIKit.UIWindowSceneSessionRoleApplication

@OptIn(BetaInteropApi::class)
@ExportObjCClass
class AppDelegate @OverrideInit constructor() : UIResponder(), UIApplicationDelegateProtocol {
    companion object : UIResponderMeta(), UIApplicationDelegateProtocolMeta

    /** A window on the phone alone: a television that it is put on shows the same, unless it is given one of its own. */
    override fun application(application: UIApplication, configurationForConnectingSceneSession: UISceneSession, options: UISceneConnectionOptions): UISceneConfiguration {
        val role = configurationForConnectingSceneSession.role

        return UISceneConfiguration(name = null, sessionRole = role).apply { if (role == UIWindowSceneSessionRoleApplication) delegateClass = SceneDelegate }
    }

    /** All ways, but while a board needs the phone to stay turned as it is. */
    override fun application(application: UIApplication, supportedInterfaceOrientationsForWindow: UIWindow?): UIInterfaceOrientationMask =
        when (StayingTurned.stays) {
            null -> UIInterfaceOrientationMaskAll
            UIInterfaceOrientationLandscapeLeft -> UIInterfaceOrientationMaskLandscapeLeft
            UIInterfaceOrientationLandscapeRight -> UIInterfaceOrientationMaskLandscapeRight
            UIInterfaceOrientationPortraitUpsideDown -> UIInterfaceOrientationMaskPortraitUpsideDown
            else -> UIInterfaceOrientationMaskPortrait
        }
}

/** Has the app's one window. */
@OptIn(BetaInteropApi::class)
@ExportObjCClass
class SceneDelegate @OverrideInit constructor() : UIResponder(), UIWindowSceneDelegateProtocol {
    companion object : UIResponderMeta(), UIWindowSceneDelegateProtocolMeta

    private var shown: UIWindow? = null

    override fun window() = shown

    override fun setWindow(window: UIWindow?) {
        shown = window
    }

    override fun scene(scene: UIScene, willConnectToSession: UISceneSession, options: UISceneConnectionOptions) {
        shown = UIWindow(windowScene = scene as UIWindowScene).apply {
            // The table is dark in light and dark mode alike, and so is what shows before it
            backgroundColor = UIColor.blackColor
            rootViewController = ComposeUIViewController {
                GameNightTheme(PhoneNight.model.look, PhoneNight.model.wording) {
                    GameNightApp(PhoneNight.model, network = Access { null }, notices = Access { null }, PhoneNight.cues, PhoneNight.music, PhoneNight.scanner, PhoneNight.gravity)
                }
            }
            makeKeyAndVisible()
        }
        // By its name, since there is nothing at all where no link opened the app, though iOS says that there always is
        (options.valueForKey("URLContexts") as? Set<*>)?.let(::follow)
    }

    override fun scene(scene: UIScene, openURLContexts: Set<*>) = follow(openURLContexts)

    private fun follow(links: Set<*>) = links.filterIsInstance<UIOpenURLContext>().forEach { link -> link.URL.absoluteString?.let(PhoneNight.model::follow) }
}
