package com.sqftware.gamenight.ui.phone

import android.content.pm.ActivityInfo
import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sqftware.gamenight.isOnPhone

@Composable
fun screenHeight(): Dp = LocalConfiguration.current.screenHeightDp.dp

/** The keyboard as it will be once it has come up or gone. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun restingKeyboard(): WindowInsets = WindowInsets.imeAnimationTarget

/** Whether the screen can lie between its players, as a phone's can and a car's cannot. */
@Composable
fun liesFlat(): Boolean = LocalContext.current.isOnPhone

/** Asks the player for a permission by its name, and hears whether they gave it. */
@Composable
fun askingThePlayer(onAnswer: (Boolean) -> Unit): (permission: String) -> Unit = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission(), onAnswer)::launch

/** Lets every touch through the window this is drawn in, to what is under it. */
@Composable
fun LetsTouchesThrough() {
    val window = LocalView.current.rootView

    DisposableEffect(window) {
        val params = window.layoutParams as WindowManager.LayoutParams

        params.flags = params.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        window.context.getSystemService(WindowManager::class.java).updateViewLayout(window, params)
        onDispose {}
    }
}

/** Keeps the screen turned as it is: lying flat, a bump would turn the mat out from under every finger. */
@Composable
fun StaysTurned() {
    val activity = LocalActivity.current

    DisposableEffect(activity) {
        val was = activity?.requestedOrientation
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LOCKED
        onDispose { if (was != null) activity.requestedOrientation = was }
    }
}
