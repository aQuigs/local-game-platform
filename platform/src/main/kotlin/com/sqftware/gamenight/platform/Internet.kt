package com.sqftware.gamenight.platform

import kotlinx.io.IOException

private val IPV4 = Regex("""([0-9]{1,3})\.([0-9]{1,3})\.([0-9]{1,3})\.([0-9]{1,3})""")

/** Whether an IPv4 address of these [numbers] is of the kind that a router gives out at home. */
fun isLocal(numbers: List<Int>): Boolean = when (numbers[0]) {
    10 -> true
    172 -> numbers[1] in 16..31
    192 -> numbers[1] == 168
    else -> false
}

/** An address that devices anywhere on the internet can reach. */
class PublicAddress private constructor(val text: String) {
    companion object {
        /** The address [typed] is, or null when it is not one, or is one that only means something on a network of its own. */
        fun read(typed: String): PublicAddress? {
            val numbers = IPV4.matchEntire(typed.trim())?.groupValues?.drop(1)?.map(String::toInt)?.takeIf { all -> all.all { it <= 255 } } ?: return null
            // What an internet provider gives homes that share one public address between them, a mobile one the second
            val shared = numbers[0] == 100 && numbers[1] in 64..127 || numbers.take(3) == listOf(192, 0, 0)
            val private = isLocal(numbers) || numbers[0] == 127 || numbers.take(2) == listOf(169, 254)

            return PublicAddress(numbers.joinToString(".")).takeUnless { shared || private || numbers[0] == 0 || numbers[0] >= 224 }
        }
    }
}

/** How far a host has got with letting in friends who are not nearby. */
sealed interface Invitation {
    data object Opening : Invitation

    /** Whoever has [code] can join from anywhere. */
    data class Open(val code: String) : Invitation

    /**
     * The router would not let friends in by itself. Its owner can have it, by sending [port] on to this device, at
     * [device], unless the home has no public address, as it may not when the router does not know of one: [noAddress].
     * [relayDown] is why no relay could be used instead, in words for whoever can make something of them.
     */
    data class RouterShut(val port: Int, val device: String, val noAddress: Boolean = false, val relayDown: String? = null) : Invitation

    data object Failed : Invitation
}

/** Friends who are not nearby cannot be let in. */
class NoWayInException(val why: Invitation) : IOException("$why")

/** What a host is told where this keeps friends out. */
val IOException.invitation: Invitation get() = (this as? NoWayInException)?.why ?: Invitation.Failed

/** Where an invite leads there is now another table, which it lets nobody in at. */
class OldInviteException : IOException("The table is not the one invited to")

/** How a table is opened to devices anywhere. */
interface Internet : Route {
    /** The [invite] for [player] alone, whom it brings back to the seat that [pass] opens. */
    fun inviteBack(invite: String, player: String, pass: String): String

    /**
     * Opens [host]'s table for as long as [whileOpen] runs, handing [serve] a line to each device that comes with the invite
     * [whileOpen] is given. The router is asked to let them in, or failing that a relay, unless its owner has seen to that and says its [address].
     * The table may move: [onMoved] is given the invite that is good from then on, and those who came by the last have a while to follow.
     * It is also told while there is none, as when this device has just changed networks, which is then put right as soon as it can be.
     * One that is opened again is given the [last] invite to it, which is good again if the table is still reached at the same address.
     */
    suspend fun <T> open(host: String, address: PublicAddress?, serve: suspend (Connection) -> Unit, onMoved: (Invitation) -> Unit = {}, last: String? = null, whileOpen: suspend (invite: String) -> T): T
}
