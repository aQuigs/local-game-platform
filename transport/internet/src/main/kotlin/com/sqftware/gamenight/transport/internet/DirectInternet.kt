package com.sqftware.gamenight.transport.internet

import com.sqftware.gamenight.platform.Connection
import com.sqftware.gamenight.platform.Internet
import com.sqftware.gamenight.platform.Invitation
import com.sqftware.gamenight.platform.OldInviteException
import com.sqftware.gamenight.platform.OpenTable
import com.sqftware.gamenight.platform.PublicAddress
import com.sqftware.gamenight.platform.Sign
import com.sqftware.gamenight.transport.socket.hostOverSocket
import com.sqftware.gamenight.transport.socket.visitOverSocket
import io.ktor.server.routing.Route
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.io.IOException

// One that stays the same, for a router's owner to have it sent on once and for all. Beside the one for guests nearby
private const val PORT = 29453

// Longer than on a local network: a phone on mobile data is at times silent for seconds and has gone nowhere
private val ASK_EVERY = 5.seconds

/**
 * Guests anywhere come straight to the host's [router], and through it to the host, over a line only the invited can use. An
 * invite is a link to the [page] that a guest without the app plays on. [networks] says which network this device is on, each time that changes.
 */
class DirectInternet(
    private val router: Router,
    private val port: Int = PORT,
    private val networks: Flow<String> = networksJoined(),
    private val page: Route.() -> Unit = {},
) : Internet {
    override suspend fun <T> open(host: String, address: PublicAddress?, serve: suspend (Connection) -> Unit, onMoved: (Invitation) -> Unit, last: String?, whileOpen: suspend (invite: String) -> T): T {
        val before = last?.let(Invite::read)
        val secret = before?.secret ?: Invite.newSecret()
        // The network whose router its owner has seen to, or none while offline
        var home = ""
        val ways = networks.map { network ->
            home = home.ifEmpty { network }
            address?.takeIf { network == home }?.let { OpenedByHand(it.text) } ?: router
        }

        // Anyone at all can reach a port open to the internet, and the table never hears of those who were not invited
        val serveInvited: suspend (Connection) -> Unit = { line ->
            try {
                line.sealed(secret, End.HOST, serve)
            } catch (stranger: StrangerException) {
                line.close()
            }
        }

        return hostOverSocket(serveInvited, port, ASK_EVERY, page) { opened ->
            if (address != null && opened != port) throw IOException("The port the router was told to send on is taken")

            fun inviteTo(door: Door) = (before?.takeIf { it.door == door } ?: Invite(door, secret, host)).link

            ways.keepingOpen(opened, { onMoved(Invitation.Open(inviteTo(it))) }, onShut = onMoved) { whileOpen(inviteTo(it)) }
        }
    }

    override fun tableAt(typed: String): OpenTable? = Invite.read(typed)?.let { OpenTable(it.code, Sign(it.host), far = true, at = it.secret.contentToString(), pass = passIn(typed)) }

    override fun inviteBack(invite: String, player: String, pass: String): String = invite.withPass(player, pass)

    override suspend fun <T> visit(table: OpenTable, visit: suspend (Connection) -> T): T {
        val invite = Invite.read(table.id) ?: throw IOException("No invite leads to ${table.id}")

        try {
            return visitOverSocket(invite.door.host, invite.door.port, ASK_EVERY) { line -> line.sealed(invite.secret, End.GUEST, visit) }
        } catch (reopened: OtherSecretException) {
            throw OldInviteException()
        }
    }
}
