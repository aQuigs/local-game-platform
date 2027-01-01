package com.sqftware.gamenight.games.scoundrel

import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.MOST_SEATED
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PiecePlace
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.lastWord
import com.sqftware.gamenight.table.looks
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.watchedApart
import com.sqftware.gamenight.table.with
import kotlin.random.Random
import kotlinx.serialization.Serializable

/** One player's game, with whose cards they look at in place of their own, if anyone's. */
@Serializable
data class Hand(val delve: Delve, val watched: Seat? = null)

@Serializable
data class ScoundrelState(val hands: List<Hand>, val rules: Rules) {
    val seats: List<Seat> get() = seats(hands.size)
}

/** A dungeon of playing cards: each player makes their own way through the same one, a room at a time, and whoever comes out of it in the best health wins. */
object Scoundrel : Game<ScoundrelState> {
    private const val WEAPON = "weapon"

    val equalOption = RuleOption.Switch("scoundrel.equal", "A weapon slays an equal monster", default = false)

    override val name = "Scoundrel"
    override val overview = "A dungeon crawl with a pack of cards. Fight monsters, find weapons and drink potions, alone or against friends in the same dungeon."
    override val traits = Traits(Length.SHORT, Difficulty.MODERATE)
    override val serializer = ScoundrelState.serializer()
    override val wire = 221
    override val players = 1..MOST_SEATED
    override val usualMost = 6
    override val options = listOf(equalOption)
    override val category = GameCategory.CARDS
    override val isNiche = true
    override val inPlay get() = recorded
    override val hasHands = true
    override val deals = true
    override val takesTurns = false
    override val isReplayed = false

    override fun howToPlay(rules: Rules) = lessons(rules)

    val avoid = Move.Say("Avoid the room")

    fun dungeon(seat: Seat) = PileId("dungeon", seat)

    fun room(seat: Seat, slot: Int) = PileId("room$slot", seat)

    fun weapon(seat: Seat) = PileId(WEAPON, seat)

    fun discards(seat: Seat) = PileId("discard", seat)

    /** Turns up the next room from a dungeon of so many cards [left]. A flip would have a button, where the one to avoid the room comes next. */
    internal fun entering(seat: Seat, left: Int) = Move.PointAt(dungeon(seat), left - 1)

    override fun start(players: Int, rules: Rules, seed: Long) = deal(players, dungeon.shuffled(Random(seed)), rules)

    /** A game in the same dungeon for everyone, for [start] and for tests that need to know every card. */
    internal fun deal(players: Int, dungeon: List<Card>, rules: Rules = Rules.DEFAULT) = ScoundrelState(List(players) { Hand(Delve(dungeon)) }, rules)

    override fun choices(state: ScoundrelState, seat: Seat): List<Choice<ScoundrelState>> {
        val (delve, watched) = state.hands[seat.index]
        val looks = looks(state.hands.size, seat, watched) { state.with(seat) { copy(watched = it) } }

        return if (watched != null || delve.isOver) looks else state.plays(seat) + looks
    }

    private fun ScoundrelState.plays(seat: Seat): List<Choice<ScoundrelState>> = with(hands[seat.index].delve) {
        fun Move.leadsTo(next: Delve) = then { with(seat) { copy(delve = next) } }
        if (isToTurnUp) return listOf(entering(seat, left).leadsTo(turnedUp()))

        val faces = room.withIndex().flatMap { (slot, card) ->
            fun facing(to: PileId, isSlain: Boolean = false) = Move.Play(room(seat, slot), listOf(0), to).leadsTo(facing(slot, isSlain))

            when {
                card == null -> emptyList()
                card.isWeapon -> listOf(facing(weapon(seat)))
                card.isMonster && canSlay(card, rules[equalOption]) -> listOf(facing(weapon(seat), isSlain = true), facing(discards(seat)))
                else -> listOf(facing(discards(seat)))
            }
        }

        faces + listOfNotNull(avoid.leadsTo(avoiding()).takeIf { mayAvoid })
    }

    private fun ScoundrelState.with(seat: Seat, change: Hand.() -> Hand) = copy(hands = hands.with(seat, hands[seat.index].change()))

    /** Nobody is kept waiting by those who are done, though they may still look at the others' cards. */
    override fun waitingOn(state: ScoundrelState, able: Set<Seat>): Set<Seat> = able.filterTo(mutableSetOf()) { !state.hands[it.index].delve.isOver }

    override fun outcome(state: ScoundrelState): Outcome? =
        if (state.hands.all { it.delve.isOver }) placedByHighest(state.hands.size) { state.hands[it.index].delve.score } else null

    override val stats: Stats<ScoundrelState> = Stats(
        count("Slain by weapon") { seat -> faced(seat)?.isMonster == true && playedTo(weapon(seat)) },
        count("Fought barehanded") { seat -> faced(seat)?.isMonster == true && playedTo(discards(seat)) },
        most("Most slain by one weapon") { seat -> after.hands[seat.index].delve.slain.size },
        count("Rooms avoided") { seat -> moveOf(seat) == avoid },
    )

    /** The card that [seat] faced by this, if it did. */
    private fun Change<ScoundrelState>.faced(seat: Seat): Card? = (moveOf(seat) as? Move.Play)?.let { after.hands[seat.index].delve.last?.card }

    private fun Change<ScoundrelState>.playedTo(pile: PileId) = (move as? Move.Play)?.to == pile

    override fun showsAtOnce(move: Move, view: TableView): Boolean {
        if (move !is Move.Play) return true

        // The discards lie face down, and a new weapon sends the old one there with all that lies on it
        val joins = view.pile(move.to)?.pieces.isNullOrEmpty() || (view[PiecePlace(move.from, 0)] as? Card)?.isMonster == true

        return move.to.name == WEAPON && joins
    }

    override fun view(state: ScoundrelState, seat: Seat) = state.shownTo(seat)

    override fun watched(state: ScoundrelState, alike: TableView) = watchedApart(alike, said = outcome(state)?.lastWord())
}
