package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.io.IOException

/**
 * A table this device hosts for those nearby, and for friends elsewhere once they are [invite]d. It is open while [stay]
 * runs, until the host [leave]s. There may be no [game] until the host picks one. [saved] is as for a [Room].
 */
class HostedTable(
    game: Game<*>?,
    private val host: String,
    rules: Rules,
    seeds: () -> Long,
    look: Map<String, String> = emptyMap(),
    pace: Pace = Pace.UNHURRIED,
    stock: Stock = Stock(),
    saved: SavedGames = SavedGames(),
) {
    private val room = Room(game, host, rules, seeds, look, pace = pace, stock = stock, saved = saved)
    private val left = Job()
    private val sign = MutableStateFlow(Sign(host, game?.name))
    private val reachedBy = MutableStateFlow(emptyList<String>())
    private val inviting = MutableStateFlow<Invitation?>(null)
    private var lastInviting: Job? = null
    private val strandings = Channel<Unit>(Channel.CONFLATED)

    /** Where the host's own player stands. */
    val place: Flow<Place> get() = room.place

    val chat: Chat get() = room.chat

    /** As [Room.example]. */
    suspend fun example(): Example? = room.example()

    /** As [Room.passes]. */
    val passes: List<Pair<String, String>> get() = room.passes

    /** What a guest whose device does not find the table can type to reach it, known once the table is open. */
    val typed: StateFlow<List<String>> get() = reachedBy

    /** Null until friends elsewhere are invited. */
    val invitation: StateFlow<Invitation?> get() = inviting

    /** Each time the table is open to friends elsewhere again, but not where the last invite led: they need a new one. */
    val stranded: Flow<Unit> = strandings.receiveAsFlow()

    /** Fails with a [java.io.IOException] if the table cannot be opened. */
    suspend fun stay(neighborhood: Neighborhood, presence: Presence) = presence.during(Stay.Hosting) {
        neighborhood.open(sign, room::serve) { typed ->
            coroutineScope {
                val following = launch { typed.collect { reachedBy.value = it } }

                try {
                    left.join()
                } finally {
                    // Only a table still open can tell its guests it has ended, so it is told here even when this is cancelled
                    room.close()
                    following.cancel()
                }
            }
        }
    }

    /** Lets in friends who are not nearby, until the host [leave]s. [address] is as [Internet.open] takes it. */
    suspend fun invite(internet: Internet, address: PublicAddress? = null) = coroutineScope {
        inviting.value = Invitation.Opening
        // One that has lost its way in goes on trying, at the port this one needs
        lastInviting?.cancelAndJoin()

        val letting = launch {
            val invites = inviting.map { (it as? Invitation.Open)?.code }

            try {
                internet.open(host, address, { room.serve(it, invites) }, onMoved = ::follow, room.invite) { first ->
                    follow(Invitation.Open(first))
                    awaitCancellation()
                }
            } catch (shut: IOException) {
                inviting.value = shut.invitation
            }
        }
        lastInviting = letting
        // A host can leave while the router is still being asked
        val leaving = launch {
            left.join()
            letting.cancel()
        }

        letting.join()
        leaving.cancel()
    }

    private fun follow(invitation: Invitation) {
        if (invitation is Invitation.Open) {
            // Guests hear on their lines of a move from one open invite to the next
            if (inviting.value !is Invitation.Open && room.invite !in setOf(null, invitation.code)) strandings.trySend(Unit)
            room.invited(invitation.code)
        }
        inviting.value = invitation
    }

    fun leave() {
        left.complete()
    }

    /** Deals to everyone at the table, or goes back to the lobby when the game does not take that many. */
    fun deal() {
        if (!room.deal()) gather()
    }

    /** Goes back to the lobby, with the game kept to be resumed. */
    fun pause() = room.pause()

    /** As [Room.goOnWithout]. */
    fun goOnWithout(seats: Set<Seat>) = room.goOnWithout(seats)

    /** As [Room.played]. */
    fun played(kept: KeptGame): Boolean = room.played(kept)

    /** As [Room.resumption]. */
    fun resumption(kept: KeptGame): Resumption = room.resumption(kept)

    /** Ends the game, finished or not, and goes back to the lobby. */
    fun gather() = room.gather()

    /** As [Room.resume]. */
    fun resume(live: LiveGame): Boolean = room.resume(live).also { resumed ->
        if (resumed) sign.value = Sign(host, live.kept.game.name)
    }

    /** As [Room.change]. */
    fun change(game: Game<*>, rules: Rules) {
        room.change(game, rules)
        sign.value = Sign(host, game.name)
    }

    /** As [Room.rule]. */
    fun rule(game: Game<*>, rules: Rules) = room.rule(game, rules)

    /** As [Room.seatMore]. */
    fun seatMore(isOn: Boolean) = room.seatMore(isOn)

    /** As [Room.seatedIn]. */
    fun seatedIn(game: Game<*>): Int = room.seatedIn(game)

    /** As [Room.pick]. */
    fun pick(player: String, pick: Pick) = room.pick(player, pick)

    /** As [Room.leavesOut]. */
    fun leavesOut(game: Game<*>): Boolean = room.leavesOut(game)

    fun takeVote(games: List<Game<*>>) = room.takeVote(games)

    fun callOffVote() = room.callOffVote()

    fun vote(game: String, isFor: Boolean) = room.vote(game, isFor)

    fun playFor(goal: Goal) = room.playFor(goal)

    fun topUp(by: Int) = room.topUp(by)

    fun clearBoard() = room.clearBoard()

    fun wear(look: Map<String, String>) = room.wear(look)
}
