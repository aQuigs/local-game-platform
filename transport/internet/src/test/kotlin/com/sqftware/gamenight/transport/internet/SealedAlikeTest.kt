package com.sqftware.gamenight.transport.internet

import com.sqftware.gamenight.platform.Connection
import com.sqftware.gamenight.platform.Sign
import com.sqftware.gamenight.platform.hardDeadline
import com.sqftware.gamenight.transport.lan.node
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** A line is sealed by `Seal` for the app and by `seal.js` for the page, which must do it alike. */
class SealedAlikeTest {
    @get:Rule
    val deadline = hardDeadline()

    @get:Rule
    val folder = TemporaryFolder()

    private class Piped(page: Process) : Connection {
        private val input = page.outputWriter()

        private val output = page.inputReader().apply {
            // Node can take longer to start on a busy machine than a hello is waited for
            mark(1)
            read()
            reset()
        }

        override val incoming: Flow<String> = output.lineSequence().asFlow().flowOn(Dispatchers.IO)

        override suspend fun send(message: String) {
            input.write("$message\n")
            input.flush()
        }

        override suspend fun close() = input.close()
    }

    @Test
    fun thePageHearsAndIsHeard() = runBlocking<Unit> {
        val invite = Invite(Door("203.0.113.7", 29453), Invite.newSecret(), Sign("Ann", "War"))
        val page = folder.node(mapOf("seal.mjs" to "/browser/seal.js", "opened.js" to "/browser/opened.js", "sjcl.cjs" to "/browser/sjcl.js", "sealed.mjs" to "/sealed.mjs"), "sealed.mjs", invite.code)

        Piped(page).sealed(invite.secret, End.HOST) { line ->
            try {
                for (message in listOf("the ace of spades", "♠ 🂡", "x".repeat(20_000))) {
                    line.send(message)
                    assertEquals(message, line.incoming.first())
                }
            } finally {
                // A line still being read keeps the seal from ending. Killing the page would fail whatever read comes next
                line.close()
            }
        }
    }
}
