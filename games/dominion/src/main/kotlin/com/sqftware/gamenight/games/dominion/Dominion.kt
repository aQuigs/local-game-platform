package com.sqftware.gamenight.games.dominion

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Tiebreaker
import com.sqftware.gamenight.table.Traits
import com.sqftware.gamenight.table.atTheEnd
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.most
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.sum
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds

/** Dominion, the base game in its second edition: everyone builds a deck of their own as they play, from the same supply. */
object Dominion : Game<Realm> {
    /** One of the [Kingdom]s, or ten cards at random after those. */
    val kingdom = RuleOption.Pick("dominion.kingdom", "Kingdom", (0..Kingdom.entries.size).toList(), 0, Kingdom.entries.associate { it.ordinal to it.title } + (Kingdom.entries.size to "Random"))

    override val name = "Dominion"
    override val overview = "The game that started deck building. Everyone begins with the same ten weak cards and buys better ones, to draw them again and again."
    override val traits = Traits(Length.MEDIUM, Difficulty.MODERATE)
    override val serializer = Realm.serializer()
    override val players = 2..6
    override val category = GameCategory.CARDS
    override val isNiche = true
    override val wire = 272
    override val hasHands = true
    override val deals = true
    override val options = listOf(kingdom)

    /** Within a turn of several Actions, the next of which draws the Treasures for a Gold. */
    override val inPlay = MidGame(after = 94, deal = 402, seats = 3)

    override val stats = Stats<Realm>(
        atTheEnd("Provinces") { seat -> this[seat].cards.count { it == Card.PROVINCE } },
        count("Actions played") { seat -> after.turn.seat == seat && added { realm -> realm[seat].inPlay.count { it.isAction } } > 0 },
        most("Most coins in a turn") { seat -> before.takeIf { it.turn.seat == seat && it.isBuying && it.asked == null }?.toSpend },
        sum("Curses given") { seat -> if (before.turn.seat == seat) added { realm -> before.others.sumOf { other -> realm[other].cards.count { it == Card.CURSE } } } else null },
        atTheEnd("Cards in the deck") { seat -> this[seat].cards.size },
        rounds = Rounds("turn", label = "Points after each turn", points = { realm -> seats(realm.players.size).associate { setOf(it) to realm[it].points } }) { endsTurn },
    )

    private val Change<Realm>.endsTurn: Boolean get() = added { realm -> realm.players.sumOf { it.turns } } > 0

    override fun howToPlay(rules: Rules) = lessons(rules)

    override fun start(players: Int, rules: Rules, seed: Long): Realm =
        Realm.dealt(players, rules.set?.cards?.toList() ?: Card.entries.filter { !it.isBasic }.shuffled(Random(seed)).take(10), seed)

    override fun choices(state: Realm, seat: Seat): List<Choice<Realm>> = state.choices(seat)

    override fun isContested(state: Realm) = false

    /** A card that goes onto a deck is not seen there, nor are several on a discard pile. */
    override fun showsAtOnce(move: Move, view: TableView) = move !is Move.Play || move.to.name != "deck" && !(move.to.name == "discard" && (move.most ?: 1) > 1)

    override fun onward(state: Realm): Realm? = when {
        state.isOver -> null
        state.asked != null -> if (state.asked.question.asks.isEmpty()) state.after(null) else null
        state.isTurnDone -> state.does(Deed.CleansUp)
        else -> null
    }

    override fun pause(state: Realm) = if (state.asked?.question?.isToRead == true) 2000.milliseconds else 800.milliseconds

    override fun view(state: Realm, seat: Seat): TableView = state.seen(seat)

    override fun outcome(state: Realm): Outcome? = if (state.isOver) placedByHighest(state.players.size, Tiebreaker("fewer turns") { -state[it].turns }) { state[it].points } else null
}

/** The ten that the kingdom is made of, or null for any. */
internal val Rules.set: Kingdom? get() = Kingdom.entries.getOrNull(this[Dominion.kingdom])
