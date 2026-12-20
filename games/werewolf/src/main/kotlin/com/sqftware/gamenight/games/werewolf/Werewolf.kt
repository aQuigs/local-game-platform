package com.sqftware.gamenight.games.werewolf

import com.sqftware.gamenight.table.Change
import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.PrintedCard
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.paragraphs
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.wonBy
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds

/** What the village waits for. */
sealed interface Stage {
    /** For everyone alive to point at someone, and then for what comes of it. */
    sealed interface Dark : Stage

    data object Night : Dark

    /** The witch's own, with who is [attacked]. Everyone says whether it [heals] them, so that nobody can tell who the witch is. */
    data class Witching(val attacked: Seat?, val heals: Map<Seat, Boolean> = emptyMap()) : Dark

    /** For two to accuse the same one. */
    data object Day : Stage

    /** For everyone's vote on the [accused], or with none on going to sleep, and then for it to be seen. */
    data class Voting(val accused: Seat?) : Stage

    /** For the [hunter], who has died, to take someone along before what comes [next]. */
    data class LastShot(val hunter: Seat, val next: Stage) : Stage

    /** For everyone to have seen how it ended, and then who was who. */
    enum class Ending : Stage { WON, REVEALED, OVER }
}

enum class Potion { HEAL, POISON }

data class WerewolfState(
    /** Of each seat in turn. */
    val roles: List<Print>,
    /** Feeds whatever is left to chance. */
    val seed: Long,
    val stage: Stage = Stage.Night,
    val dead: Set<Seat> = emptySet(),
    /** Whom each seat points at: at night in secret, and by day to accuse them, or nobody to go to sleep. */
    val points: Map<Seat, Seat?> = emptyMap(),
    /** Who votes yes, of those who have voted. They stay in sight until the next accusation, or night. */
    val votes: Map<Seat, Boolean> = emptyMap(),
    /** Whom the village has voted on today, and kept. */
    val spared: Set<Seat> = emptySet(),
    /** Who was killed last night. */
    val killed: Set<Seat> = emptySet(),
    /** Whom the seer has looked at. */
    val visions: Set<Seat> = emptySet(),
    /** What the witch has left. */
    val potions: Set<Potion> = Potion.entries.toSet(),
    val notice: Notice? = null,
)

/** Werewolf: the village votes out whom it suspects by day, and the werewolves among them kill by night. Every seat points at night, so that nobody sees who has a reason to. */
object Werewolf : Game<WerewolfState> {
    override val name = "Werewolf"
    override val wire = 46
    override val players = 5..16
    override val category = GameCategory.SOCIAL
    override val inPlay get() = recorded
    override val hasHands = true
    override val takesTurns = false

    internal val hunter = RuleOption.Switch("hunter", "Hunter, who takes someone along", false)
    internal val witch = RuleOption.Switch("witch", "Witch, who heals once and poisons once", false)
    override val options = listOf(hunter, witch)

    /** As many as leave the village a chance. */
    private const val PLAIN_VILLAGERS = 2

    internal fun roles(players: Int, rules: Rules): List<Print> {
        val wolves = if (players < 7) 1 else if (players < 12) 2 else 3
        val needed = List(wolves) { Print.WEREWOLF } + Print.SEER + Print.DOCTOR
        val extra = listOfNotNull(Print.HUNTER.takeIf { rules[hunter] }, Print.WITCH.takeIf { rules[witch] }).take(players - needed.size - PLAIN_VILLAGERS)

        return needed + extra + List(players - needed.size - extra.size) { Print.VILLAGER }
    }

    override fun howToPlay(rules: Rules) = paragraphs(
        "There's one werewolf among you, or two from 7 players, or three from 12. The rest are villagers, and two of those are the seer and the doctor. Peek at your card to see what you are. The werewolves see who the others are, too.",
        "At night, everyone picks a player, so that nobody can tell who does what. Tap one, and tap another to change it.",
        "The werewolves pick whom to kill. Peek again to see whom the others picked, and agree. The seer picks someone, and sees in the morning whether they're a werewolf. The doctor picks someone to save. If you're just a villager, pick anyone.",
        "With a witch, everyone then says whether to heal and picks again, but only the witch's answers count. The witch sees who was attacked, and can heal them. Whoever the witch picks is poisoned, unless it's the witch. Each works once a game.".takeIf { rules[witch] },
        "In the morning, everyone peeks again, so that nobody can tell who has something to see. Then talk about who the werewolves are. You can say anything, and lie.",
        "Tap a player to accuse them. Once two of you accuse the same one, everyone votes. They're out if more than half of you say yes, and night falls. If not, they're safe until tomorrow. You can vote to sleep, too.",
        "The hunter takes someone along when they die.".takeIf { rules[hunter] },
        "If you die, your card is turned up, and you can peek at everyone's. Don't tell!",
        "The village wins once no werewolves are left, and the werewolves once they're half of those alive.",
        "The hunter and the witch only play if there are enough of you for two plain villagers.".takeIf { rules[hunter] || rules[witch] },
    )

    internal fun role(seat: Seat) = PileId("role", seat)

    internal val sleep = Move.Say("Sleep")
    internal val heal = Move.Say("Heal")
    internal val noHeal = Move.Say("Don't heal")
    internal val yes = Move.Say("Yes")
    internal val no = Move.Say("No")

    override fun start(players: Int, rules: Rules, seed: Long): WerewolfState {
        val random = Random(seed)

        return WerewolfState(roles(players, rules).shuffled(random), random.nextLong(), notice = Notice("Night falls. Peek at your card!"))
    }

    override fun choices(state: WerewolfState, seat: Seat): List<Choice<WerewolfState>> = with(state) {
        when (stage) {
            Stage.Night if seat !in dead -> picks(seat)

            // Both stay, as a button that was gone would show without a peek which was pressed
            is Stage.Witching if seat !in dead -> picks(seat) + mapOf(heal to true, noHeal to false).map { (say, isHealed) ->
                say.then { copy(stage = stage.copy(heals = stage.heals + (seat to isHealed))).darkened() }
            }

            Stage.Day if seat !in dead -> (living - seat - spared + null).filterNot { seat in points && points[seat] == it }.map { accused ->
                (accused?.let(Move::Point) ?: sleep).then { accusing(seat, accused) }
            }

            is Stage.Voting if seat !in dead + votes.keys -> listOf(yes.then { voted(seat, true) }, no.then { voted(seat, false) })

            is Stage.LastShot if seat == stage.hunter -> living.map { Move.Point(it).then { (shot) -> buried(setOf(shot), "${seat.named} shoots ${shot.named}, ${who(shot)}.", stage.next) } }

            else -> emptyList()
        }
    }

    override fun onward(state: WerewolfState): WerewolfState? = with(state) {
        when (stage) {
            is Stage.Dark if done.size == living.size -> if (stage is Stage.Witching) brewed(stage) else slept()
            is Stage.Voting if votes.size == living.size -> buried(setOfNotNull(stage.accused), stage.accused?.let { "${it.named} was ${who(it)}." } ?: "The village sleeps.", Stage.Night)
            Stage.Ending.WON -> copy(stage = Stage.Ending.REVEALED)
            Stage.Ending.REVEALED -> copy(stage = Stage.Ending.OVER)
            else -> null
        }
    }

    override fun pause(state: WerewolfState) = if (state.isWhoSeen || state.stage is Stage.Voting) 4.seconds else 2.seconds

    override fun outcome(state: WerewolfState) = with(state) { if (stage == Stage.Ending.OVER) everyone.groupBy { isWolf(it) }.values.wonBy(everyone.filter { isWolf(it) != villageWon }) else null }

    override val stats: Stats<WerewolfState> = Stats(
        count("Wolves voted on") { seat -> votedOn(seat)?.let { before.isWolf(it) } },
        count("Innocents voted on") { seat -> votedOn(seat)?.let { before.isWolf(it) } == false },
        count("Times accused") { seat -> starts { (it.stage as? Stage.Voting)?.accused == seat } },
        count("Nights survived") { seat -> isNightOver && seat !in after.dead },
        count("Lives saved") { seat -> after.roles[seat.index] == savior },
        rounds = Rounds("night") { isNightOver },
    )

    private val Change<WerewolfState>.isNightOver get() = before.stage is Stage.Dark && after.stage !is Stage.Dark

    /** Whom [seat] votes yes on with this, if it does. */
    private fun Change<WerewolfState>.votedOn(seat: Seat): Seat? = (before.stage as? Stage.Voting)?.accused?.takeIf { moveOf(seat) == yes }

    /** Which of the doctor and the witch keeps the prey alive with this, if one does. */
    private val Change<WerewolfState>.savior: Print?
        get() = when {
            before.stage == Stage.Night && after.stage != Stage.Night && before.prey != null && before.prey == before.pointOf(Print.DOCTOR) -> Print.DOCTOR
            Potion.HEAL in before.potions - after.potions -> Print.WITCH
            else -> null
        }

    override fun view(state: WerewolfState, seat: Seat): TableView = with(state) {
        TableView(everyone.map { card(it, seenBy = seat) }, notice, if (stage is Stage.Ending) emptyList() else known + secrets(seat), deck = Deck.VILLAGE, ask = ask(seat))
    }

    private val WerewolfState.everyone get() = seats(roles.size)

    private val WerewolfState.living get() = everyone - dead

    private val WerewolfState.isWhoSeen get() = stage is Stage.Ending && stage > Stage.Ending.WON

    private fun WerewolfState.isWolf(seat: Seat) = roles[seat.index] == Print.WEREWOLF

    private fun WerewolfState.who(seat: Seat) = roles[seat.index].let { "${if (it == Print.WEREWOLF || it == Print.VILLAGER) "a" else "the"} ${it.word.lowercase()}" }

    /** Whom the one with [role] points at, while they live. */
    private fun WerewolfState.pointOf(role: Print) = living.firstOrNull { roles[it.index] == role }?.let(points::get)

    private val WerewolfState.wolves get() = living.filter { isWolf(it) }

    /** Those who have nothing left to say tonight. */
    private val WerewolfState.done get() = if (stage is Stage.Witching) points.keys intersect stage.heals.keys else points.keys

    private val WerewolfState.hasWitch get() = living.any { roles[it.index] == Print.WITCH }

    /** Whom each of the werewolves would kill. */
    private val WerewolfState.bites get() = points.filterKeys { isWolf(it) }.values.filterNotNull().filterNot { isWolf(it) }

    /** Whom most of them would. */
    private val WerewolfState.prey get() = bites.run { shuffled(Random(seed)).maxByOrNull { seat -> count { it == seat } } }

    /** Whether the village has won, once anyone has. */
    private val WerewolfState.villageWon get() = if (wolves.isEmpty()) true else if (wolves.size * 2 >= living.size) false else null

    /** The dead see every card, but for a hunter who is yet to choose. */
    private fun WerewolfState.card(of: Seat, seenBy: Seat): PileView {
        val face = listOf(PrintedCard(roles[of.index]))
        val isUp = isWhoSeen || of in dead
        val isKnown = of == seenBy || seenBy in dead && (stage as? Stage.LastShot)?.hunter != seenBy

        return PileView(
            role(of),
            "",
            if (of == seenBy) PileLayout.SPREAD else PileLayout.ROW,
            if (isUp) face else listOf(null),
            faded = if (of in dead) setOf(0) else emptySet(),
            secret = if (isKnown && !isUp) face else emptyList(),
        )
    }

    /** What everyone knows. */
    private val WerewolfState.known: List<Fact> get() {
        val said: Map<Seat, String> = when (stage) {
            is Stage.Voting if votes.size < living.size -> listOfNotNull(stage.accused).associateWith { "Accused" }
            is Stage.Dark -> emptyMap()
            else -> votes.mapValues { (_, isYes) -> if (isYes) yes.word else no.word } + spared.associateWith { "Safe" } + points.mapValues { (_, at) -> at?.let { "→ ${it.named}" } ?: sleep.word }
        }

        val news = when (stage) {
            is Stage.Dark -> Fact("Picked", "${done.size} of ${living.size}")
            Stage.Day, is Stage.Voting -> Fact("Killed last night:", killed.joinToString(" and ") { it.named }.ifEmpty { "nobody" })
            else -> null
        }

        return listOfNotNull(Fact("Wolves", "${wolves.size}"), news) +
            said.map { (of, word) -> Fact(word, seats = setOf(of)) }
    }

    /** What [seat] sees only while it peeks. */
    private fun WerewolfState.secrets(seat: Seat): List<Fact> {
        if (seat in dead) return emptyList()

        val role = roles[seat.index]
        val learned: Map<Seat, String> = when (role) {
            Print.WEREWOLF -> (wolves - seat).associateWith { "Wolf" }
            Print.SEER -> visions.associateWith { if (isWolf(it)) "Wolf" else "Not a wolf" }
            Print.WITCH -> listOfNotNull((stage as? Stage.Witching)?.attacked.takeIf { Potion.HEAL in potions }).associateWith { "Attacked" }
            else -> emptyMap()
        }
        val pick = listOfNotNull(points[seat].takeIf { stage is Stage.Dark }).associateWith { "Your pick" }
        val prey = if (role == Print.WEREWOLF && stage == Stage.Night) bites.associateWith { at -> "${if (at == points[seat]) "Yours" else "Prey"} ${bites.count { it == at }}/${wolves.size}" } else emptyMap()

        return listOfNotNull(task(seat)?.let { Fact(it, isSecret = true) }) + (learned + pick + prey).map { (of, word) -> Fact(word, seats = setOf(of), isSecret = true) }
    }

    /** What [seat] is, and what that has it do now, or has had it answer. */
    private fun WerewolfState.task(seat: Seat): String? {
        val role = roles[seat.index]
        val task = when (stage) {
            Stage.Night if role == Print.WEREWOLF -> "pick who to kill"
            Stage.Night if role == Print.SEER -> "pick who to look at"
            Stage.Night if role == Print.DOCTOR -> "pick who to save"
            is Stage.Witching if seat in stage.heals -> if (stage.heals.getValue(seat)) "healing" else "not healing"
            is Stage.Witching if role == Print.WITCH && potions.isNotEmpty() -> "${potions.joinToString(" or ") { it.name.lowercase() }}?"
            is Stage.Dark -> "pick anyone"
            Stage.Day -> "accuse someone, or sleep"
            else -> return null
        }

        return "You're ${who(seat)}: $task"
    }

    private fun WerewolfState.ask(seat: Seat) = when (stage) {
        is Stage.Dark if seat in done -> "Peek again, or change your pick"
        is Stage.Witching -> "Peek, answer, and pick someone"
        is Stage.Dark -> "Peek, then pick someone"
        Stage.Day -> "Peek, then accuse or sleep"
        is Stage.Voting -> question(stage.accused)
        is Stage.LastShot -> "Take someone with you"
        else -> ""
    }

    private fun question(accused: Seat?) = accused?.let { "Vote out ${it.named}?" } ?: "Go to sleep?"

    private fun WerewolfState.picks(seat: Seat) = living.map { Move.Point(it).then { (at) -> copy(points = points + (seat to at)).darkened() } }

    private fun WerewolfState.darkened(): WerewolfState {
        val isLast = done.size == living.size && (stage is Stage.Witching || !hasWitch)

        return if (isLast) copy(notice = Notice("Dawn breaks…", sound = Sound.DAWN)) else this
    }

    private fun WerewolfState.slept(): WerewolfState {
        val attacked = prey.takeUnless { it == pointOf(Print.DOCTOR) }
        val seen = copy(seed = Random(seed).nextLong(), visions = visions + setOfNotNull(pointOf(Print.SEER)), points = emptyMap())

        return if (hasWitch) seen.copy(stage = Stage.Witching(attacked), notice = Notice("Witch, heal or not, and pick someone to poison, or yourself. Everyone, do the same!")) else seen.woken(setOfNotNull(attacked))
    }

    private fun WerewolfState.brewed(hour: Stage.Witching): WerewolfState {
        val (witch, picked) = points.entries.first { roles[it.key.index] == Print.WITCH }
        val isHealed = hour.attacked != null && hour.heals.getValue(witch) && Potion.HEAL in potions
        val poisoned = picked.takeIf { it != witch && Potion.POISON in potions }
        val used = setOfNotNull(Potion.HEAL.takeIf { isHealed }, Potion.POISON.takeIf { poisoned != null })

        return copy(potions = potions - used).woken(setOfNotNull(hour.attacked.takeUnless { isHealed }, poisoned))
    }

    private fun WerewolfState.woken(killed: Set<Seat>): WerewolfState {
        val said = if (killed.isEmpty()) "Nobody died in the night." else "${TALES.random(Random(seed))} ${killed.sortedBy { it.index }.joinToString(", and ") { "${it.named}, ${who(it)}" }}."

        return copy(killed = killed).buried(killed, said, Stage.Day)
    }

    /** How the village learns of a death, whatever it was of. */
    private val TALES = listOf(
        "Nobody could wake",
        "There's no sign of",
        "The rooster didn't wake",
        "The village buries",
    )

    /** Without the [killed], and with what that comes to [said]. */
    private fun WerewolfState.buried(killed: Set<Seat>, said: String, next: Stage): WerewolfState {
        val left = copy(dead = dead + killed, stage = next, points = emptyMap(), votes = emptyMap(), spared = emptySet())
        val hunter = killed.firstOrNull { roles[it.index] == Print.HUNTER }?.takeIf { left.villageWon != true }
        val winners = left.villageWon?.let { if (it) "The village wins!" else "The werewolves win!" }

        return when {
            hunter != null -> left.copy(stage = Stage.LastShot(hunter, next), notice = Notice("$said The hunter takes someone along."))
            winners != null -> left.copy(stage = Stage.Ending.WON, notice = Notice("$said $winners"))
            next == Stage.Night -> left.copy(notice = Notice("$said Night falls.", sound = Sound.NIGHTFALL))
            else -> left.copy(notice = Notice(said))
        }
    }

    private fun WerewolfState.accusing(seat: Seat, accused: Seat?): WerewolfState {
        val first = points.keys.firstOrNull { points[it] == accused }

        return if (first != null) {
            val said = "${first.named} and ${seat.named} ${accused?.let { "accuse ${it.named}" } ?: "want to sleep"}"

            copy(stage = Stage.Voting(accused), points = emptyMap(), votes = emptyMap(), notice = Notice("$said. ${question(accused)}"))
        } else {
            copy(points = points + (seat to accused), votes = emptyMap(), notice = Notice(accused?.let { "accuses ${it.named}" } ?: "wants to sleep", seat))
        }
    }

    private fun WerewolfState.voted(seat: Seat, isYes: Boolean): WerewolfState {
        val accused = (stage as Stage.Voting).accused
        val counted = copy(votes = votes + (seat to isYes))
        val ayes = counted.votes.values.count { it }
        val noes = counted.votes.size - ayes

        return when {
            ayes + noes < living.size -> counted
            ayes <= noes -> counted.copy(stage = Stage.Day, spared = spared + setOfNotNull(accused), notice = Notice("${accused?.named?.plus(" stays") ?: "The village stays up"}, $ayes to $noes"))
            else -> counted.copy(notice = Notice("The village ${accused?.named?.let { "votes out $it" } ?: "goes to sleep"}, $ayes to $noes"))
        }
    }
}
