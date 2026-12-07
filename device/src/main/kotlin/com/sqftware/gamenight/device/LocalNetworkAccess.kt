package com.sqftware.gamenight.device

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

/** The device's say in whether this app may reach others on the local network, which hosting and joining both need. */
interface LocalNetworkAccess {
    /** The permission the player has yet to grant, or null when there is none. */
    val missing: String?
}

/** Android 17 put the local network behind a permission the player grants. Before that there is nothing to ask. */
class DeviceLocalNetworkAccess(private val context: Context) : LocalNetworkAccess {
    override val missing: String?
        get() = if (
            Build.VERSION.SDK_INT < Build.VERSION_CODES.CINNAMON_BUN ||
            context.checkSelfPermission(Manifest.permission.ACCESS_LOCAL_NETWORK) == PackageManager.PERMISSION_GRANTED
        ) {
            null
        } else {
            Manifest.permission.ACCESS_LOCAL_NETWORK
        }
}
