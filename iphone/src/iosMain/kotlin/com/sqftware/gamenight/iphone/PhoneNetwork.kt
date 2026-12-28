package com.sqftware.gamenight.iphone

import com.sqftware.gamenight.transport.lan.Link
import com.sqftware.gamenight.transport.lan.LocalNetwork
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.CPointerVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.pointed
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.toKString
import kotlinx.cinterop.value
import kotlinx.io.IOException
import platform.darwin.freeifaddrs
import platform.darwin.getifaddrs
import platform.darwin.ifaddrs
import platform.posix.AF_INET
import platform.posix.IFF_LOOPBACK
import platform.posix.IFF_UP
import platform.posix.sockaddr
import platform.posix.sockaddr_in

/** This iPhone's networks, by the names that iOS has always given them. */
@OptIn(ExperimentalForeignApi::class)
class PhoneNetwork : LocalNetwork {
    /** Only those with an IPv4 address: the Wi-Fi is always up, even while the phone is on none. */
    override fun links(): List<Link> = memScoped {
        val first = alloc<CPointerVar<ifaddrs>>()
        if (getifaddrs(first.ptr) != 0) throw IOException("The networks could not be read")

        try {
            generateSequence(first.value) { it.pointed.ifa_next }.map { it.pointed }
                .filter { it.ifa_flags.toInt() and IFF_UP != 0 && it.ifa_flags.toInt() and IFF_LOOPBACK == 0 }
                .mapNotNull { up -> up.ifa_addr?.pointed?.ipv4()?.let { checkNotNull(up.ifa_name).toKString() to it } }
                .groupBy({ (name) -> name }, { (_, address) -> address })
                .map { (name, addresses) -> Link(kindOf(name), addresses) }
        } finally {
            freeifaddrs(first.value)
        }
    }

    /** iOS knows the way to whatever is on its Wi-Fi, even to one with no internet. */
    override suspend fun reaching(address: String, connect: suspend () -> Unit) = connect()
}

private fun kindOf(name: String) = when (name.trimEnd { it.isDigit() }) {
    "en" -> Link.Kind.SHARED
    // Mobile data and VPNs
    "pdp_ip", "utun", "ipsec", "ppp" -> Link.Kind.ELSEWHERE
    // As bridge100, its hotspot
    else -> Link.Kind.UNNAMED
}

/** As it is written, or null where it is of another kind. */
@OptIn(ExperimentalForeignApi::class)
internal fun sockaddr.ipv4(): String? {
    if (sa_family.toInt() != AF_INET) return null

    // Its first number comes first in memory, which is the lowest here
    val address = ptr.reinterpret<sockaddr_in>().pointed.sin_addr.s_addr

    return (0..3).joinToString(".") { "${address shr 8 * it and 0xffu}" }
}
