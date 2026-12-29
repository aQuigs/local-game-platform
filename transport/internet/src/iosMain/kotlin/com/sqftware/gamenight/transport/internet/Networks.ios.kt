package com.sqftware.gamenight.transport.internet

import com.sqftware.gamenight.transport.socket.ipv4
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.CPointerVar
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.convert
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.pointed
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.sizeOf
import kotlinx.cinterop.toKString
import kotlinx.cinterop.value
import kotlinx.io.IOException
import platform.posix.AF_INET
import platform.posix.AF_UNSPEC
import platform.posix.NI_MAXHOST
import platform.posix.NI_NUMERICHOST
import platform.posix.SOCK_DGRAM
import platform.posix.addrinfo
import platform.posix.close
import platform.posix.connect
import platform.posix.freeaddrinfo
import platform.posix.getaddrinfo
import platform.posix.getnameinfo
import platform.posix.getsockname
import platform.posix.sockaddr
import platform.posix.sockaddr_storage
import platform.posix.socket
import platform.posix.socklen_tVar

@OptIn(ExperimentalForeignApi::class)
internal actual fun ownAddressTo(host: String): String = reaching(host, "1900", AF_UNSPEC) { way ->
    val socket = socket(way.ai_family, SOCK_DGRAM, 0)

    try {
        memScoped {
            val own = alloc<sockaddr_storage>().ptr.reinterpret<sockaddr>()
            val size = alloc<socklen_tVar>().apply { value = sizeOf<sockaddr_storage>().convert() }
            val written = allocArray<ByteVar>(NI_MAXHOST)
            if (connect(socket, way.ai_addr, way.ai_addrlen) != 0 || getsockname(socket, own, size.ptr) != 0) throw IOException("No way to $host")
            getnameinfo(own, size.value, written, NI_MAXHOST.convert(), null, 0u, NI_NUMERICHOST)

            written.toKString()
        }
    } finally {
        close(socket)
    }
}

@OptIn(ExperimentalForeignApi::class)
internal actual fun addressOf(name: String): String? = reaching(name, null, AF_INET) { it.ai_addr?.pointed?.ipv4() }

/** What [act] makes of the first way to [host] of a [family], of which there is always one. Of any, an address by IPv4 is found on a mobile network with IPv6 alone too. */
@OptIn(ExperimentalForeignApi::class)
private fun <T> reaching(host: String, port: String?, family: Int, act: (addrinfo) -> T): T = memScoped {
    val asked = alloc<addrinfo>().apply {
        ai_family = family
        ai_socktype = SOCK_DGRAM
    }
    val first = alloc<CPointerVar<addrinfo>>()
    if (getaddrinfo(host, port, asked.ptr, first.ptr) != 0) throw IOException("$host is not known")

    try {
        act(checkNotNull(first.value).pointed)
    } finally {
        freeaddrinfo(first.value)
    }
}
