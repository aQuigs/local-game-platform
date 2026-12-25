package com.sqftware.gamenight.games.weredoomed

import com.sqftware.gamenight.games.weredoomed.Civilization.AUTOCRACY
import com.sqftware.gamenight.games.weredoomed.Civilization.DEMOCRACY
import com.sqftware.gamenight.games.weredoomed.Civilization.CORPORATOCRACY
import com.sqftware.gamenight.games.weredoomed.Civilization.TECHNOCRACY
import com.sqftware.gamenight.games.weredoomed.Civilization.THEOCRACY
import com.sqftware.gamenight.games.weredoomed.Token.INFLUENCE
import com.sqftware.gamenight.games.weredoomed.Token.RESOURCE
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.with

private const val EAGLE = "Eagle"
private const val ROCKET = "Rocket"
private const val YES = "Yes"
private const val NO = "No"

/** What someone who may take from [Event.NUCLEAR_ZONE] says to that. */
internal val LEAVES_IT = Option.Word("Leave it")

/** To whom each holder passes [Event.BUREAUCRATIC_HELL], after the first has gone left. */
private val HELL = listOf("the oldest", "the tallest", "whoever’s last name comes first", "whoever has the longest hair", "whoever sits farthest north")

/**
 * Plays [case] on from what has been answered so far: asks the next thing, or does what comes of it all. Where a card says that somebody picks, points, votes
 * or says how something in the room went, that is a question here.
 */
internal fun DoomedState.playing(case: Case): DoomedState = with(case) {
    when (event) {
        Event.AIRTIGHT_ALIBI, Event.FILIBUSTER -> this@playing

        Event.ASSASSINATION_ATTEMPT -> {
            val reader = if (step == 0) checkNotNull(reading).by else who(0)

            when {
                step == 0 -> asking(saysHow(copy(answered = listOf(Option.Who(reader))), "Did it hit ${reader.named}?", "Hit", "Miss"))
                isLast("Miss") -> saying("missed", by)
                !isIn(reader) -> this@playing
                // By now another card may have ended the reading
                else -> copy(asks = if (reading == null) asks else asks.dropLast(1), skipped = skipped + reader).losing(reader, INFLUENCE).saying("is hit, and loses all Influence", reader)
            }
        }

        Event.BALANCE_OF_POWER -> sharing(INFLUENCE).saying("shares all Influence equally", by)

        Event.CORRUPT_OFFICIAL -> if (step == 0) pointing(case, "Whom do you bribe?") else moving(by, who(), RESOURCE, 2).moving(who(), by, INFLUENCE, 2).run { copy(ordered = ordered + (who() to by)) }.saying("will choose the next action of ${who().named}", by)

        Event.COUNTERMEASURES -> copy(asks = asks.filterNot { it is Ask.Falling }).saying("takes countermeasures. Nobody is eliminated", by, Sound.CHEER)

        Event.DARK_WHISPERS -> claiming(case, "Did ${by.named} talk you into that nuke?") { gaining(by, INFLUENCE, 10).saying("whispered that: 10 Influence", by) }

        Event.DOOMSDAY_MACHINE -> if (step == 0) pointing(case, "Who else is nuked?", targets(by, Action.NUKE)) else removing(6).launching(by, who())

        Event.EMBEDDED_AGENT, Event.ENTRAPMENT -> if (step == 0) pointing(case, "Before whom does it go?") else laying(case, before = who(), isDown = true).saying("places a card face down before ${who().named}", by)

        Event.FAKE_DOCUMENTS -> answering(case) { moving(it.by, by, INFLUENCE, it.took + 3) }.saying("planted fake documents, and takes 3 Influence", by)

        Event.INDUSTRIAL_ESPIONAGE -> fromProject(by, 8).losing(by, INFLUENCE).saying("takes 8 Resources from the Project, and has no Influence left", by)

        Event.SEASONED_DIPLOMAT -> gaining(by, INFLUENCE, 10).saying("is a seasoned diplomat: 10 Influence", by)

        Event.UNDER_THE_RADAR -> gaining(by, INFLUENCE, 8).copy(idle = idle.with(by, 0)).saying("flew under the radar: 8 Influence", by)

        Event.MINEFIELD -> answering(case) { moving(it.by, by, RESOURCE, it.took).laying(case, before = it.by).saying("stepped on a mine! Keep a finger on it", it.by, Sound.CLICK) }

        Event.PREMATURE_EVACUATION -> if (project < 25) saying("tried to fly off, but the rocket isn’t ready", by) else removing(25).eliminating(by, Fate.AWAY).saying("escapes on a private rocket", by, Sound.CHEER)

        Event.PSYCHOLOGICAL_WARFARE -> claiming(case, "Did ${by.named} make you change your mind?") { asking(Ask.Tokens(case, Way.TAKE, mapOf(by to 8), setOf(it.by))).saying("got to ${it.by.named}, and takes 8 tokens", by) }

        Event.REDISTRIBUTION -> sharing(RESOURCE).saying("shares all Resources equally", by)

        Event.SABOTAGE -> answering(case) { losing(it.by, RESOURCE, it.took).losing(it.by, INFLUENCE, 2).saying("sabotages ${it.by.named}", by) }

        Event.SMELL_OF_NAPALM -> answering(case) { moving(it.at!!, by, RESOURCE).saying("loves the smell of napalm, and takes all Resources", by) }

        Event.CONSPIRACY_EXPOSED -> answering(case) { moving(it.at!!, by, INFLUENCE, 4).saying("exposes a conspiracy, and steals 4 more Influence", by) }

        Event.SECRET_BUNKER -> when (step) {
            0 -> pointing(case, "Who was in the bunker?", everyone.filter { fates[it.index] == Fate.OUT })
            1 -> copy(fates = fates.with(who(), Fate.IN)).saying("comes out of a secret bunker", who()).run { pointing(case, "Who gives ${who().named} 6 tokens?", living - who()) }
            else -> asking(Ask.Tokens(case, Way.TAKE, mapOf(who(0) to 6), setOf(who())))
        }

        Event.STRATEGIC_DEFENSE -> if (step == 0) picking(case, cancelable(by), "Which event do you cancel?") else canceling(last as Option.Card).removing(10)

        // From here on, whatever is read aloud

        Event.CATASTROPHIC_MELTDOWN -> choosing(case, "Be eliminated", "Remove 30") { if (it == 0) eliminating(by).saying("gives their life for the rocket", by, Sound.BUST) else removing(30).saying("removes 30 from the Project", by) }

        Event.OUT_OF_FUEL -> choosing(case, "Never Produce", "Remove 15") { if (it == 0) laying(case, before = by).saying("can’t Produce anymore", by) else removing(15).saying("removes 15 from the Project", by) }

        Event.STRIKE -> choosing(case, "Discard all Influence", "Let them strike") { if (it == 0) losing(by, INFLUENCE).saying("puts down the revolt with all their Influence", by) else laying(case).saying("lets them strike. Nobody can Produce next round", by) }

        Event.COVER_UP -> choosing(case, "Have zero Influence", "Remove 20") { if (it == 0) laying(case, before = by).losing(by, INFLUENCE).saying("has zero Influence from now on", by) else removing(20).saying("removes 20 from the Project", by) }

        Event.PORTAL_TO_HELL -> choosing(case, "Remove 13", "Take 8 and Nuke") {
            if (it == 0) removing(13).gaining(by, INFLUENCE, 6).saying("closes the portal: 6 Influence", by)
            else fromProject(by, 8).run { copy(vengeful = vengeful + by) }.saying("takes 8 Resources, and must Nuke next turn", by)
        }

        Event.FORM_AN_ALLIANCE -> if (step == 0) pointing(case, "Who is your ally?") else laying(case, before = who()).gaining(by, INFLUENCE, 6).gaining(who(), INFLUENCE, 6).parting(Event.SWORN_ENEMIES, by, who()).saying("and ${who().named} are allies: 6 Influence each", by)

        Event.SWORN_ENEMIES -> if (step == 0) pointing(case, "Who is your enemy?") else laying(case, before = who()).parting(Event.FORM_AN_ALLIANCE, by, who()).saying("and ${who().named} are sworn enemies", by)

        Event.MUTUALLY_ASSURED_DESTRUCTION, Event.TERRORIST_DEMANDS -> laying(case, before = by).saying("has a finger on the button", by)

        Event.SACRED_CATACLYSM, Event.OFFSHORE_ACCOUNT, Event.MARAUDERS -> laying(case, before = by)

        Event.RISE_OF_THE_MACHINES -> removing(20)

        Event.FAREWELL_TO_ARMS -> if (step == 0) voting(case, "Who lays down their arms?") else laying(case, before = who()).saying("can’t Invade or Nuke", who())

        Event.AT_ATTENTION -> if (step == 0) pointing(case, "Who has to stand?") else laying(case, before = who()).saying("stands at attention", who())

        Event.BLOCKADE -> if (step == 0) pointing(case, "Who may not eat or drink?") else laying(case, before = who()).saying("may not eat or drink", who())

        Event.RED_TAPE -> if (step == 0) pointing(case, "Who counts to 60?") else laying(case, before = who()).saying("counts to 60 before every action", who())

        Event.RESOURCES_FROM_CHERNOBYL -> if (step == 0) pointing(case, "Whose Resources glow?") else laying(case, before = who()).saying("may not touch a Resource", who())

        Event.SHORTAGE -> if (step == 0) pointing(case, "Who runs short?") else laying(case, before = who()).saying("loses 1 Resource whenever they Produce", who())

        Event.BLAME -> if (step == 0) pointing(case, "Who is to blame?", living) else laying(case, before = who()).saying("is to blame. Whoever nukes them first gains 10 Influence", who())

        Event.BUREAUCRATIC_HELL -> {
            // In whoever's hands it is, the first time to the left of whoever drew it
            val holder = if (step == 0) from(by).drop(1).firstOrNull() ?: by else who()

            when (step) {
                in HELL.indices -> pointing(case, "Pass it to ${HELL[step]}", living, holder)
                HELL.size -> pointing(case, "Pass it to whoever drew it", listOf(by).filter(::isIn), holder)
                else -> saying("gets the card back, and discards it", by)
            }
        }

        Event.CHAIN_REACTION -> if (step == 0) pointing(case, "Who discards 6 tokens?", living) else {
            val beside = from(who()).drop(1).let { setOfNotNull(it.firstOrNull(), it.lastOrNull()) }

            discarding(case, beside.associateWith { 2 } + (who() to 6)).saying("discards 6 tokens, and their neighbors 2 each", who())
        }

        Event.HEAVY_IS_THE_HEAD -> laying(case, before = by).gaining(by, INFLUENCE, 3).saying("balances it on their head: 3 Influence", by)

        Event.COLD_WAR -> when {
            !isLater -> laying(case)
            step == 0 -> voting(case, "Who takes the coin and draws an event?")
            else -> copy(coin = who(), stage = Stage.Draw).saying("takes the coin and draws an event", who())
        }

        Event.DEATH_BY_COMMITTEE -> if (step == 0) voting(case, "Who is left behind?") else laying(case, before = who()).fromProject(who(), 10).copy(coin = who()).saying("is left behind, with 10 Resources and the coin", who())

        Event.HUMANITARIAN_AID -> if (step == 0) pointing(case, "Who needs aid?") else asking(Ask.Tokens(case, Way.LOOT, (living - who()).associateWith { Int.MAX_VALUE }, setOf(who()))).saying("is being looted!", who(), Sound.JEER)

        Event.ELECT_PROJECT_HEAD -> when {
            step == 0 -> electing(case, "Who takes everything in the Project?")
            step == 1 -> asking(Ask.Pick(Matter.Of(case), setOf(who()), listOf(Option.Word("Keep it all"), Option.Word("Return it")), Settling.FIRST, "Keep all $project Resources?"))
            isLast("Keep it all") -> fromProject(who(0), project).saying("keeps everything in the Project!", who(0), Sound.JEER)
            else -> saying("returns it all to the Project", who(0), Sound.CHEER)
        }

        Event.THERE_IS_NO_GOD -> all(THEOCRACY).fold(laying(case)) { state, seat -> state.gaining(seat, RESOURCE, 6) }

        Event.GERRYMANDERING -> all(DEMOCRACY).fold(laying(case)) { state, seat -> state.losing(seat, INFLUENCE) }

        Event.SINGULARITY -> all(TECHNOCRACY).fold(laying(case)) { state, seat -> state.gaining(seat, INFLUENCE, 10) }

        Event.WORLD_DOMINATION -> all(AUTOCRACY).fold(laying(case)) { state, seat -> state.fromProject(seat, 6) }

        Event.GLADIATORIAL_COMBAT -> when (step) {
            0 -> pointing(case, "Whom do you challenge?")
            1 -> asking(saysWho(case, "Who won the thumb war?", listOf(by, who())))
            else -> gaining(who(), INFLUENCE, 3).saying("wins the thumb war, undying respect and 3 Influence", who(), Sound.CHEER)
        }

        Event.TERROR_CAMPAIGN -> when {
            step == 0 -> pointing(case, "Whom does it hit?")
            step == 1 -> calling(case, by)
            isCalled(case) -> chanced().discarding(case, mapOf(who(0) to 6)).saying("discards 6 tokens", who(0))
            else -> chanced().saying("got lucky", who(0)).pointing(copy(answered = emptyList()), "Who else?", (living - by - who(0)).ifEmpty { living - by })
        }

        Event.SATELLITE_NETWORK -> if (step == 0) asking(Ask.Pick(Matter.Of(case), living.toSet(), listOf(Option.Word("Dropped it"), Option.Word("Caught it")), Settling.EACH, "Did you catch it?"))
        else each.values.count { it == Option.Word("Dropped it") }.let { removing(7 * it).saying(if (it == 0) "Everyone caught theirs" else "$it dropped: ${7 * it} off the Project") }

        Event.BOYCOTT -> laying(case).giving(case, all(CORPORATOCRACY).associateWith { minOf(5, this@playing[it].total) })

        Event.MANIFEST_DESTINY -> asking(Ask.Tokens(case, Way.TAKE, mapOf(by to 6), (players - by).toSet(), mayStop = true))

        Event.TRICKLE_DOWN -> fromProject(by, 6).giving(case, mapOf(by to minOf(6, project)), RESOURCE, mayStop = true)

        Event.TOUCHING_SPEECH -> if (step == 0) asking(Ask.Pick(Matter.Of(case), (living - by).toSet(), listOf(Option.Word("No"), Option.Word("Yes")), Settling.EACH, "Did ${by.named} touch your shoulder?"))
        else each.values.count { it == Option.Word("Yes") }.let { gaining(by, INFLUENCE, it).saying("touched $it: $it Influence", by) }

        Event.NUCLEAR_ZONE -> {
            val order = everyone.reversed().let { it.drop(it.indexOf(by) + 1) + it.take(it.indexOf(by) + 1) }
            val taken = if (step > 0 && last != LEAVES_IT) fromProject(order[step - 1], 8).saying("takes 8 Resources", order[step - 1]) else this@playing

            when {
                step == order.size -> taken
                isIn(order[step]) -> taken.picking(case, listOf(LEAVES_IT, Option.Word("Take 8")), "Take 8 Resources from the Project?", order[step])
                else -> taken.playing(told(LEAVES_IT))
            }
        }

        Event.REPTILIAN_OVERLORDS -> living.fold(laying(case).joining(reptilians)) { state, seat -> state.moving(seat, state.reptilians, INFLUENCE, 1) }

        Event.ARTIFICIAL_INTELLIGENCE -> laying(case).joining(ai).fromProject(ai, 8)

        Event.REVOLUTION -> when {
            !isUp(event) -> laying(case).asking(Ask.Pick(Matter.Of(case), (living - all(DEMOCRACY).toSet()).toSet(), all(DEMOCRACY).map(Option::Who), Settling.EACH, "Which Democracy gets your Influence?"))
            else -> each.entries.fold(this@playing) { state, (from, to) -> state.moving(from, (to as Option.Who).seat, INFLUENCE) }
        }

        Event.STARE_DOWN -> if (step == 0) from(coin).sortedByDescending { this@playing[it].total }.take(2).let { pair ->
            // The two of them are settled now, whatever they have by the end of it
            if (pair.size < 2) this@playing else asking(saysWho(copy(answered = pair.map(Option::Who)), "Who blinked first?", pair)).saying("and ${pair[1].named} stare into each other’s eyes", pair[0])
        } else (setOf(who(0), who(1)) - who()).single().let { brave ->
            if (isIn(brave)) moving(who(), brave, RESOURCE).moving(who(), brave, INFLUENCE).saying("blinked, and gives everything to ${brave.named}", who()) else this@playing
        }

        // Only the reader watched them all
        Event.SYCOPHANTS -> if (step == 0) pointing(case, "Who clapped the longest?") else gaining(who(), INFLUENCE, 5).saying("clapped the longest: 5 Influence", who())

        Event.SYSTEM_REBOOT -> when {
            isLast("Done") -> this@playing
            else -> ((last as? Option.Card)?.let { canceling(it).removing(5) } ?: this@playing).run { picking(case, faceUp() + Option.Word("Done"), "Which event do you cancel, for 5 Resources each?") }
        }

        Event.EXECUTOR -> if (step == 0) electing(case, "Who is the Executor?") else laying(case, before = who()).saying("decides who boards the rocket", who())

        Event.RAPTURE -> when {
            step == 0 -> asking(Ask.Pick(Matter.Of(case), all(THEOCRACY).toSet(), listOf(Option.Word("Stay with the sinners"), Option.Word("Rise")), Settling.EACH, "Take 10 Resources from the Project and win?"))
            else -> from(by).filter { each[it] == Option.Word("Rise") }.fold(this@playing) { state, seat -> if (state.project < 10) state else state.removing(10).eliminating(seat, Fate.AWAY).saying("rises to heaven", seat, Sound.CHEER) }
        }

        Event.RICH_GET_RICHER -> if (step == 0) asking(saysWho(case, "Who has the most cash?", living)) else fromProject(who(), 6).saying("has the most cash, and takes 6 Resources", who())

        Event.SLEEPING_GIANT -> when {
            !isLater -> laying(case)
            step == 0 -> asking(Ask.Pick(Matter.Of(case), setOf(by), listOf(Option.Word("Stay dead"), Option.Word("Rise")), Settling.FIRST, "Rise as the giant, and eliminate two others?"))
            isLast("Stay dead") -> this@playing
            step == 1 -> clearing(checkNotNull(lies(event))).run { copy(fates = fates.with(by, Fate.IN)) }.saying("rises as the giant!", by, Sound.BLAST).run { pointing(case, "Whom do you eliminate?") }
            else -> eliminating(who()).saying("is crushed by the giant", who(), Sound.BUST).run { if (case.step == 2) pointing(case, "And whom else?") else this }
        }

        Event.SONG_OF_MY_PEOPLE -> if (step == 0) voting(case, "Whose anthem is the best?") else gaining(who(), INFLUENCE, 5).saying("sang the best anthem: 5 Influence", who(), Sound.CHEER)

        Event.TOO_BIG_TO_FAIL -> if (step == 0) electing(case, "Who is too big to fail?") else laying(case, before = who()).saying("is too big to fail", who())

        Event.UNITED_FRONT -> if (step == 0) electing(case, "Who takes all Influence?") else (players - who()).fold(this@playing) { state, seat -> state.moving(seat, who(), INFLUENCE) }.saying("takes all Influence", who())

        Event.WE_COME_IN_PEACE -> when {
            step == 0 -> electing(case, "Who greets the visitors?")
            step == 1 -> calling(case, who())
            isCalled(case) -> chanced().gaining(who(0), RESOURCE, 8).saying("called it. The visitors give 8 Resources", who(0), Sound.CHEER)
            else -> chanced().removing(10).eliminating(who(0)).saying("is taken away by the visitors, with 10 Resources", who(0), Sound.BUST)
        }

        Event.HISTORY_REPEATS -> chanced().run { copy(deck = deck.shuffled(random)) }.drawing(by)

        // What only changes the rules while it lies there
        Event.RIGHTFUL_ADDRESS, Event.DECORUM_IN_THE_FORUM, Event.FALLOUT, Event.CHAOS, Event.ONE_PERCENT, Event.ADMIT_NOTHING, Event.ANARCHY, Event.ARMCHAIR_CRITIC, Event.CORPORATE_TAKEOVER,
        Event.DENY_EVERYTHING, Event.INFLATION, Event.LAISSEZ_FAIRE, Event.SCRAMBLE, Event.MAX_CAPACITY, Event.NEO_LUDDISM, Event.POPULATION_CONTROL, Event.TINFOIL_HATS, Event.UNEXPECTED_COSTS,
        Event.RELIABLE_SOURCES,
        -> laying(case)
    }
}

// What cards ask

private fun DoomedState.picking(case: Case, options: List<Option>, asks: String, by: Seat = case.by) = asking(Ask.Pick(Matter.Of(case), setOf(by), options, Settling.FIRST, asks))

/** Has whoever drew or played it, or [by], point at one of [among], by default any other. */
private fun DoomedState.pointing(case: Case, asks: String, among: List<Seat> = living - case.by, by: Seat = case.by) = picking(case, among.map(Option::Who), asks, by)

/** The first of its two choices costs its reader more. */
private fun DoomedState.choosing(case: Case, vararg words: String, then: DoomedState.(chosen: Int) -> DoomedState) =
    if (case.step == 0) picking(case, words.map(Option::Word), "Choose one") else then(words.indexOf((case.last as Option.Word).text))

/** Anyone says how something in the room went. */
private fun DoomedState.saysHow(case: Case, asks: String, vararg words: String) = Ask.Pick(Matter.Of(case), living.toSet(), words.map(Option::Word), Settling.FIRST, asks)

private fun DoomedState.saysWho(case: Case, asks: String, among: List<Seat>) = Ask.Pick(Matter.Of(case), living.toSet(), among.map(Option::Who), Settling.FIRST, asks)

/** Has [seat] call the coin before it is flipped, and whether that was right. */
private fun DoomedState.calling(case: Case, seat: Seat) = picking(case, listOf(Option.Word(EAGLE), Option.Word(ROCKET)), "Call the coin", seat)

private fun DoomedState.isCalled(case: Case) = case.isLast(if (random.nextBoolean()) EAGLE else ROCKET)

/** The action that [case] answers, which nothing else can then. */
private fun DoomedState.answering(case: Case, then: DoomedState.(Deed) -> DoomedState) = checkNotNull(case.deed).let { copy(deeds = deeds - it.by).then(it) }

/** Has whoever acted say whether what [case] claims is so. If not, it goes back to its player, who can't claim that again. */
private fun DoomedState.claiming(case: Case, asks: String, then: DoomedState.(Deed) -> DoomedState): DoomedState {
    val claimed = checkNotNull(case.deed)

    return when {
        case.step == 0 -> picking(case, listOf(Option.Word(NO), Option.Word(YES)), asks, claimed.by)
        !isIn(case.by) -> this
        case.isLast(YES) -> answering(case, then)
        else -> copy(hands = hands.with(case.by, hands[case.by.index] + case.event), deck = deck - case.event, deeds = deeds[claimed.by]?.let { deeds + (it.by to it.copy(denied = it.denied + case.event)) } ?: deeds).saying("had nothing to do with it", case.by)
    }
}

/** Has each of [owed] discard so many tokens of their own, or as many as they have. */
private fun DoomedState.discarding(case: Case, owed: Map<Seat, Int>) = asking(Ask.Tokens(case, Way.DISCARD, owed))

private fun DoomedState.giving(case: Case, owed: Map<Seat, Int>, token: Token? = null, mayStop: Boolean = false) =
    asking(Ask.Tokens(case, Way.GIVE, owed.filterValues { it > 0 }, players.toSet(), token, mayStop))

// What cards do

/** Puts the event of [case] on the table, from under the deck, where it went as it was drawn or played. */
private fun DoomedState.laying(case: Case, before: Seat? = null, isDown: Boolean = false) = copy(deck = deck - case.event, laid = laid + Laid(case.event, case.by, round, before, isDown))

private fun DoomedState.joining(other: Seat) = copy(fates = fates.with(other, Fate.IN))

/** Without the [event] that these two had between them. */
private fun DoomedState.parting(event: Event, one: Seat, other: Seat) =
    laid.firstOrNull { it.event == event && setOf(it.by, it.before) == setOf(one, other) }?.let(::clearing) ?: this

/** The events that lie face up. */
private fun DoomedState.faceUp() = laid.filter { !it.isDown }.map { Option.Card(it.event) }

/** Any event that [seat] could cancel: the one under way, one on the table, or one that somebody else holds, unseen. */
internal fun DoomedState.cancelable(seat: Seat): List<Option.Card> =
    listOfNotNull(underway?.let { Option.Card(it.event) }) + laid.map { Option.Card(it.event) } + (living - seat).flatMap { holder -> hands[holder.index].map { Option.Card(it, holder) } }

/** Whether [card] is still where it was when it could first be picked. */
internal fun DoomedState.isThere(card: Option.Card): Boolean = if (card.holder != null) card.event in hands[card.holder.index] else underway?.event == card.event || laid.any { it.event == card.event }

/** The public event that is being read or resolved, unless it lies on the table already. */
internal val DoomedState.underway: Case? get() = asks.firstNotNullOfOrNull { it.case }?.takeIf { !it.event.isClandestine && laid.none { card -> card.event == it.event } }

internal fun DoomedState.canceling(card: Option.Card): DoomedState {
    if (card.holder != null) return copy(hands = hands.with(card.holder, hands[card.holder.index] - card.event), deck = deck + card.event).saying("loses a card", card.holder)
    val lying = laid.firstOrNull { it.event == card.event }
    // It took the place of a round of contributions, which there now is after all
    val isInstead = card.event == Event.COLD_WAR && asks.any { it.case?.event == card.event }

    return copy(asks = asks.filterNot { it.case?.event == card.event }, stage = if (isInstead) Stage.Contribute() else stage, given = if (isInstead) given.map { 0 } else given)
        .run { lying?.let(::clearing) ?: this }.saying(if (lying?.isDown == true) "A card that lay face down is canceled" else "${card.event.title} is canceled")
}

// Tokens, one at a time

/** Whether [seat] may take or hand over a [token] of [from]'s now, as [tokens] says. */
internal fun DoomedState.isMovable(tokens: Ask.Tokens, token: Token, from: Seat): Boolean = (tokens.token == null || tokens.token == token) && (this[from][token] > 0 || isHidden(from, token) && tokens.way == Way.TAKE)

/** [seat] takes, gives or discards one [token], from or to [other]. Whoever hides that they have none has to show it. */
internal fun DoomedState.handing(tokens: Ask.Tokens, seat: Seat, token: Token, other: Seat): DoomedState {
    if (tokens.way == Way.TAKE && this[other][token] == 0) return showing(other, token).saying("has no ${token.word}" + if (token == RESOURCE) "s" else "", other)

    val moved = when (tokens.way) {
        Way.DISCARD -> losing(seat, token, 1)
        Way.TAKE, Way.LOOT -> moving(other, seat, token, 1)
        Way.GIVE -> moving(seat, other, token, 1)
    }
    val left = tokens.owed.getValue(seat) - 1
    val now = tokens.copy(owed = if (left == 0) tokens.owed - seat else tokens.owed + (seat to left))

    return moved.copy(asks = asks.map { if (it == tokens) now else it })
}

/** [seat] loots the card at [position] of [other]'s. */
internal fun DoomedState.looting(seat: Seat, other: Seat, position: Int): DoomedState =
    hands[other.index].let { theirs -> copy(hands = hands.with(other, theirs.filterIndexed { at, _ -> at != position }).with(seat, hands[seat.index] + theirs[position])) }

/** Without what is asked of anyone who has no tokens left to give, or nobody to take one from, nor a card to pick that has gone since. */
internal fun DoomedState.reckoned(): DoomedState {
    val pick = asks.lastOrNull() as? Ask.Pick
    if (pick != null) return pick.options.filter { it !is Option.Card || isThere(it) }.let { left -> if (left == pick.options) this else copy(asks = asks.dropLast(1) + if (left.isEmpty()) emptyList() else listOf(pick.copy(options = left))) }
    val tokens = asks.lastOrNull() as? Ask.Tokens ?: return this
    val owed = tokens.owed.filterKeys { seat ->
        when (tokens.way) {
            Way.DISCARD, Way.GIVE -> (if (tokens.token == null) this[seat].total > 0 else this[seat][tokens.token] > 0) && (tokens.way == Way.DISCARD || tokens.with.any { it != seat })
            Way.TAKE -> tokens.with.any { this[it].total > 0 }
            Way.LOOT -> tokens.with.any { this[it].total > 0 || hands[it.index].isNotEmpty() }
        }
    }

    return copy(asks = if (owed.isEmpty()) asks.dropLast(1) else asks.dropLast(1) + tokens.copy(owed = owed))
}

/** Ends what [seat] may go on with. */
internal fun DoomedState.stopping(tokens: Ask.Tokens, seat: Seat): DoomedState = copy(asks = asks.map { if (it == tokens) tokens.copy(owed = tokens.owed - seat) else it }.filterNot { it is Ask.Tokens && it.owed.isEmpty() })

// Fingers, and what an event forbids

/** Whoever was to keep a finger on [card] has none there, in which case its button has done its work. */
internal fun DoomedState.lifting(card: Laid): DoomedState = clearing(card).run {
    val finger = checkNotNull(card.before)

    if (card.event == Event.MINEFIELD && isIn(finger)) eliminating(finger).saying("lets go of the mine", finger, Sound.BLAST) else saying("lets go of the button", finger)
}

/** Looks at a card that lies face down, for whoever [looks] to find out what it is. */
internal fun DoomedState.looking(looks: Seat, card: Laid): DoomedState {
    val caught = if (card.event == Event.ENTRAPMENT) looks else card.by

    return clearing(card).losing(caught, INFLUENCE).saying(if (card.event == Event.ENTRAPMENT) "falls into a trap, and loses all Influence" else "is exposed by ${looks.named}, and loses all Influence", caught, Sound.BUST)
}

/** Whether what [event] costs is too much for one player's word. */
private val Event.isGrave get() = this == Event.RESOURCES_FROM_CHERNOBYL || this == Event.RED_TAPE || this == Event.BLOCKADE

/** Whom [caller] can have caught at what [event] forbids: whoever it lies before, or anyone. */
internal fun DoomedState.suspects(caller: Seat, event: Event): List<Seat> {
    val before = lies(event)?.before

    return if (before == null || event == Event.RESOURCES_FROM_CHERNOBYL) living - caller else listOf(before)
}

/** [caller] says that [accused] did what [event] forbids, which where that is grave another has to agree with. */
internal fun DoomedState.catching(caller: Seat, event: Event, accused: Seat): DoomedState {
    val called = copy(calling = calling - caller)
    val others = living - caller - accused

    return when {
        lies(event) == null -> called
        event.isGrave && caller != accused && others.isNotEmpty() -> called.asking(Ask.Pick(Matter.Charge(event, accused), others.toSet(), listOf(INNOCENT, GUILTY), Settling.FIRST, "${caller.named} says ${accused.named} ${event.crime}. So?"))
        else -> called.punishing(event, accused)
    }
}

internal fun DoomedState.catchingCheat(accused: Seat): DoomedState {
    val taken = slipped?.takeIf { it.seat == accused && it.left - left < DoomedState.ANSWERING } ?: return saying("isn’t cheating", accused)

    // The card itself may be gone by then
    return copy(slipped = null, hands = hands.with(accused, hands[accused.index] - Event.AIRTIGHT_ALIBI), deck = deck + hands[accused.index].filter { it == Event.AIRTIGHT_ALIBI })
        .losing(accused, RESOURCE, taken.purse.resources).losing(accused, INFLUENCE, taken.purse.influence).saying("was cheating, and puts it all back", accused, Sound.JEER)
}

/** What whoever breaks it did. */
internal val Event.crime: String get() = when (this) {
    Event.RIGHTFUL_ADDRESS -> "used a name"
    Event.DECORUM_IN_THE_FORUM -> "said “I”"
    Event.AT_ATTENTION -> "sat down"
    Event.ARMCHAIR_CRITIC -> "complained"
    Event.HEAVY_IS_THE_HEAD -> "dropped it"
    Event.RESOURCES_FROM_CHERNOBYL -> "touched it"
    Event.RED_TAPE -> "didn’t count to 60"
    Event.BLOCKADE -> "ate or drank"
    else -> ""
}

internal fun DoomedState.punishing(event: Event, accused: Seat): DoomedState = when (event) {
    Event.RIGHTFUL_ADDRESS -> losing(accused, INFLUENCE, 2)
    Event.DECORUM_IN_THE_FORUM, Event.ARMCHAIR_CRITIC -> losing(accused, INFLUENCE, 1)
    Event.HEAVY_IS_THE_HEAD -> clearing(checkNotNull(lies(event))).losing(accused, INFLUENCE)
    Event.AT_ATTENTION -> losing(accused, INFLUENCE)
    Event.RED_TAPE -> losing(accused, INFLUENCE).losing(accused, RESOURCE)
    else -> eliminating(accused)
}.saying(event.crime + if (event.isGrave && event != Event.RED_TAPE) ", and is eliminated" else "", accused, Sound.JEER)

/** [seat] helps itself to a [token] from its bag, while nobody looks. */
internal fun DoomedState.slipping(seat: Seat, token: Token): DoomedState = gaining(seat, token, 1).run {
    val before = this@slipping.slipped?.takeIf { it.seat == seat }?.purse ?: Purse()

    copy(slipped = Slipped(seat, before.with(token, before[token] + 1), left))
}
