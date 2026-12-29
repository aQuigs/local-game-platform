package com.sqftware.gamenight.transport.socket

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.pointed
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import platform.posix.AF_INET
import platform.posix.sockaddr
import platform.posix.sockaddr_in

/** As it is written, or null where it is of another kind. */
@OptIn(ExperimentalForeignApi::class)
fun sockaddr.ipv4(): String? {
    if (sa_family.toInt() != AF_INET) return null

    // Its first number comes first in memory, which is the lowest here
    val address = ptr.reinterpret<sockaddr_in>().pointed.sin_addr.s_addr

    return (0..3).joinToString(".") { "${address shr 8 * it and 0xffu}" }
}
