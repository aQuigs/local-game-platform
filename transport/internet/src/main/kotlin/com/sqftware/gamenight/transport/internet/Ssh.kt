package com.sqftware.gamenight.transport.internet

import io.ktor.network.selector.SelectorManager
import io.ktor.network.sockets.Socket
import io.ktor.network.sockets.aSocket
import io.ktor.network.sockets.openReadChannel
import io.ktor.network.sockets.openWriteChannel
import io.ktor.utils.io.readAvailable
import io.ktor.utils.io.writeFully
import kotlin.concurrent.Volatile
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.io.Buffer
import kotlinx.io.IOException
import kotlinx.io.readUInt

private const val HERE = "127.0.0.1"

// Of RFC 4252
private const val SERVICE = 5
private const val SERVICE_ACCEPTED = 6
private const val LOG_IN = 50
private const val LOGGED_IN = 52
private const val BANNER = 53

// Of RFC 4254
private const val REQUEST = 80
private const val GRANTED = 81
private const val REFUSED = 82
private const val OPEN = 90
private const val OPENED = 91
private const val NOT_OPENED = 92
private const val ROOM = 93
private const val DATA = 94
private const val MORE_DATA = 95
private const val ALL_SAID = 96
private const val CLOSE = 97
private const val ASK = 98
private const val ASK_REFUSED = 100

private const val UNKNOWN_KIND = 3

/** How much the server may send down a line before any of it is taken from there. */
private const val WINDOW = 1024 * 1024
private const val AT_ONCE = 32 * 1024

// Patient, as guests cannot be told of a new address once the old one is gone, and a phone on mobile data is at times silent and has gone nowhere
private val ASK_EVERY = 15.seconds
private const val UNANSWERED = 4

// After so many bytes to a guest, the server is asked whether it has them. With more than so many of those on their way, all
// guests would wait for seconds on a slow line, and with fewer, a fast one would be slow
private const val ASK_AFTER = 32 * 1024
private const val ON_THEIR_WAY = 8

private const val MOST_SHOWN = 4096

/**
 * As much of an SSH client as has a server hand on to this device's [port] whatever comes to a port there. What it does meanwhile
 * goes on in [scope], and ends with it.
 */
internal class Ssh(private val line: SshLine, private val selector: SelectorManager, private val port: Int, private val scope: CoroutineScope) {
    private val lines = MutableStateFlow(emptyMap<Int, Line>())
    private val granted = CompletableDeferred<Boolean>()

    private val shown = MutableStateFlow("")

    /** The start of what the server shows its user. */
    val said: StateFlow<String> = shown

    /** Logs in as [user], who has no password. */
    suspend fun logIn(user: String) {
        line.greet()
        line.send(Message(SERVICE) { put("ssh-userauth") })
        answer(SERVICE_ACCEPTED)

        line.send(Message(LOG_IN) {
            listOf(user, "ssh-connection", "password").forEach(::put)
            writeByte(0)
            put("")
        })
        answer(LOGGED_IN)
    }

    private suspend fun answer(type: Int) {
        while (true) {
            when (line.hear().type) {
                type -> return
                BANNER -> continue
                else -> throw IOException("Let nobody in")
            }
        }
    }

    /** Asks for the port, and for what the server then shows, while it [listen]s. */
    suspend fun ask() {
        line.send(Message(REQUEST) {
            put("tcpip-forward")
            writeByte(1)
            put("localhost")
            // Any that is free
            writeInt(0)
        })
        if (!granted.await()) throw IOException("Gives no port")

        line.send(Message(OPEN) {
            put("session")
            listOf(SHELL, WINDOW, AT_ONCE).forEach(::writeInt)
        })
    }

    private suspend fun Line.show() {
        line.send(Message(ASK) {
            writeInt(theirs)
            put("shell")
            writeByte(0)
        })

        for (bytes in inbox) {
            shown.update { (it + bytes.decodeToString()).take(MOST_SHOWN) }
            taken(bytes.size)
        }
    }

    /** Sees to whatever the server says, until it hangs up or falls silent, which it fails by. */
    suspend fun listen(): Unit = coroutineScope {
        launch {
            while (true) {
                delay(ASK_EVERY)
                askIfThere()
            }
        }

        launch {
            var silent = 0

            // By the rounds, as the clock goes on while a phone sleeps, and what came meanwhile is still to be heard
            while (silent < UNANSWERED) {
                val before = heard
                delay(ASK_EVERY)
                silent = if (heard == before) silent + 1 else 0
            }
            line.hangUp(IOException("Fell silent"))
        }

        while (true) {
            val message = line.hear()
            heard++
            message.rest.see(message.type)
        }
    }

    @Volatile
    private var heard = 0

    private val unanswered = MutableStateFlow(0)

    /** Once it is answered, the server has everything that was sent before it too. */
    private suspend fun askIfThere() {
        unanswered.update { it + 1 }
        line.send(Message(REQUEST) {
            put("keepalive@openssh.com")
            writeByte(1)
        })
    }

    private suspend fun Buffer.see(type: Int) {
        when (type) {
            // The first is for the port. Any later is for whether it is still there
            GRANTED, REFUSED -> if (!granted.complete(type == GRANTED)) unanswered.update { it - 1 }

            REQUEST -> {
                take()
                if (readByte() != 0.toByte()) line.send(Message(REFUSED))
            }

            OPEN -> if (take().decodeToString() == "forwarded-tcpip") handOn(++last) else refuse(theirs = readInt())

            // This end asks for no line but the shell's
            OPENED -> openLine(mine = readInt()).let { shell -> scope.launch { shell.show() } }

            NOT_OPENED -> throw IOException("Shows nothing")
            in ROOM..ASK -> lines.value[readInt()]?.let { see(type, it) }
        }
    }

    private fun Buffer.openLine(mine: Int) = Line(theirs = readInt(), room = readUInt(), atOnce = readUInt()).also { opened -> lines.update { it + (mine to opened) } }

    private suspend fun Buffer.see(type: Int, about: Line) {
        when (type) {
            ROOM -> {
                // Read first, as an update may run more than once
                val more = readUInt().toLong()
                about.room.update { it + more }
            }

            DATA -> about.inbox.trySend(take())

            MORE_DATA -> {
                // Of which kind
                readInt()
                about.inbox.trySend(take())
            }

            ALL_SAID -> about.inbox.close()

            CLOSE -> {
                about.inbox.close()
                about.closed.complete()
            }

            ASK -> {
                take()
                if (readByte() != 0.toByte()) line.send(Message(ASK_REFUSED) { writeInt(about.theirs) })
            }
        }
    }

    private suspend fun refuse(theirs: Int) = line.send(Message(NOT_OPENED) {
        writeInt(theirs)
        writeInt(UNKNOWN_KIND)
        put("")
        put("")
    })

    private var last = SHELL

    private suspend fun Buffer.handOn(mine: Int) {
        val guest = openLine(mine)

        line.send(Message(OPENED) { listOf(guest.theirs, mine, WINDOW, AT_ONCE).forEach(::writeInt) })

        scope.launch {
            try {
                aSocket(selector).tcp().connect(HERE, port).use { guest.joinTo(it) }
            } catch (gone: Exception) {
                // Either end may go at any time, which the library says in ways of its own
                currentCoroutineContext().ensureActive()
            }

            lines.update { it - mine }
            line.send(Message(CLOSE) { writeInt(guest.theirs) })
        }
    }

    /** Has each end hear the other, until this device's own hangs up, or the other has and all of it is heard. */
    private suspend fun Line.joinTo(own: Socket) = coroutineScope {
        val speaking = launch {
            val said = own.openReadChannel()
            val bytes = ByteArray(atOnce)
            var unasked = 0

            while (true) {
                unanswered.first { it < ON_THEIR_WAY }
                val count = said.readAvailable(bytes, 0, minOf(room.first { it > 0 }, bytes.size.toLong()).toInt())
                if (count < 0) break

                room.update { it - count }
                line.send(Message(DATA) {
                    writeInt(theirs)
                    put(bytes, count)
                })

                unasked += count
                if (unasked >= ASK_AFTER) {
                    askIfThere()
                    unasked = 0
                }
            }
        }
        val hearing = launch {
            val heard = own.openWriteChannel()

            for (bytes in inbox) {
                heard.writeFully(bytes)
                heard.flush()
                taken(bytes.size)
            }
            heard.flushAndClose()
            closed.join()
            speaking.cancel()
        }

        speaking.join()
        hearing.cancel()
    }

    /** Gives the room back half a window at a time, rather than with a message for each one that is heard. */
    private suspend fun Line.taken(count: Int) {
        owed += count
        if (owed < WINDOW / 2) return

        line.send(Message(ROOM) {
            writeInt(theirs)
            writeInt(owed)
        })
        owed = 0
    }
}

/** The number of the line that the server shows things on. */
private const val SHELL = 0

/** One of the lines within the line, as a guest's, which the server knows as [theirs] and which takes [room] bytes for now, though only so many [atOnce]. */
private class Line(val theirs: Int, room: UInt, atOnce: UInt) {
    val atOnce = minOf(atOnce, AT_ONCE.toUInt()).toInt()
    val room = MutableStateFlow(room.toLong())

    /** Never more than the window it has. */
    val inbox = Channel<ByteArray>(Channel.UNLIMITED)
    val closed = Job()

    /** How much was taken from there that the server has not been told of. */
    var owed = 0
}
