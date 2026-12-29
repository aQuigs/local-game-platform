package com.sqftware.gamenight.device

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.sqftware.gamenight.platform.Access

/** To reach others on the local network, which hosting and joining both need. Before Android 17 there is nothing to ask. */
fun Context.localNetworkAccess() = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.CINNAMON_BUN) Access { null } else accessBy(Manifest.permission.ACCESS_LOCAL_NETWORK)

/** To show the notice of a table the app is kept at, which it is either way. */
fun Context.noticeAccess() = accessBy(Manifest.permission.POST_NOTIFICATIONS)

private fun Context.accessBy(permission: String) = Access { permission.takeIf { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED } }
