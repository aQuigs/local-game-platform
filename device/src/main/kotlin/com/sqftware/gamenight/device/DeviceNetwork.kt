package com.sqftware.gamenight.device

import android.content.Context
import android.net.ConnectivityManager
import android.net.InetAddresses
import android.net.Network
import android.net.NetworkCapabilities
import android.util.Log
import com.sqftware.gamenight.transport.lan.Link
import com.sqftware.gamenight.transport.lan.LocalNetwork
import com.sqftware.gamenight.transport.lan.linksUp
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** This phone's networks, as Android knows them. */
class DeviceNetwork(context: Context) : LocalNetwork {
    private val connectivity = context.getSystemService(ConnectivityManager::class.java)

    // Holding the app to a network is one setting for the whole app: one connection letting go while another is still
    // being made would leave that one's socket to be made on whichever network Android prefers
    private val holding = Mutex()

    override fun links(): List<Link> =
        linksUp(networks().associate { connectivity.getLinkProperties(it)?.interfaceName to if (isShared(it)) Link.Kind.SHARED else Link.Kind.ELSEWHERE })

    /**
     * A Wi-Fi with no internet, as a hotspot or a router on its own has none, is not the network Android sends by while the
     * phone has mobile data. The WebSocket library offers no say over its socket, so the whole app is held to the right
     * network while [connect] runs, and no longer: a socket keeps the network it was made on.
     */
    override suspend fun reaching(address: String, connect: suspend () -> Unit) = holding.withLock {
        val network = networkOf(address)
        Log.i("DeviceNetwork", "Reaching $address over ${network ?: "whichever network Android prefers"}")

        try {
            network?.let(connectivity::bindProcessToNetwork)
            connect()
        } finally {
            connectivity.bindProcessToNetwork(null)
        }
    }

    /** None for an address on no Wi-Fi of this phone's: Android knows the way to the guests of a hotspot the phone runs. */
    private fun networkOf(address: String): Network? {
        val there = InetAddresses.parseNumericAddress(address)

        return networks().firstOrNull { network ->
            isShared(network) && connectivity.getLinkProperties(network)?.routes.orEmpty().any { !it.hasGateway() && it.matches(there) }
        }
    }

    // Asked for, though Android calls that way out of date: its replacement watches networks come and go, and would
    // still say nothing of a hotspot
    @Suppress("DEPRECATION")
    private fun networks(): List<Network> = connectivity.allNetworks.toList()

    // A VPN counts as carried by the Wi-Fi under it too, and reaches no device nearby
    private fun isShared(network: Network): Boolean = connectivity.getNetworkCapabilities(network)?.let {
        (it.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || it.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) &&
            !it.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
    } == true
}
