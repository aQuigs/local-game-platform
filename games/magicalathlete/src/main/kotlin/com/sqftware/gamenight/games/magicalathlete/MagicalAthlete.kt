package com.sqftware.gamenight.games.magicalathlete

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.MidGame
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Outcome
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Premove
import com.sqftware.gamenight.table.Rounds
import com.sqftware.gamenight.table.RuleOption
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scores
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Stats
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Worth
import com.sqftware.gamenight.table.after
import com.sqftware.gamenight.table.atTheEnd
import com.sqftware.gamenight.table.count
import com.sqftware.gamenight.table.glide
import com.sqftware.gamenight.table.placedByHighest
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.then
import com.sqftware.gamenight.table.together
import com.sqftware.gamenight.table.with
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** Magical Athlete, in its edition of 2025: each player drafts a team of racers, each with a power of its own, and they run four races, one racer in each. */
object MagicalAthlete : Game<MagicalAthleteState> {
    val tracks = RuleOption.Pick("magicalathlete.tracks", "Tracks", listOf(MILD_AND_WILD, MILD, WILD), MILD_AND_WILD, mapOf(MILD_AND_WILD to "Mild and Wild", MILD to Track.MILD_MILE.title, WILD to Track.WILD_WILDS.title))
    val drafts = RuleOption.Switch("magicalathlete.draft", "Draft racers", default = true)

    /** How many players each run two racers at once at the most. */
    val double = RuleOption.Pick("magicalathlete.double", "Two racers each", listOf(2, 3), 2, mapOf(2 to "With 2 players", 3 to "With 2 or 3 players"), most = mapOf(3 to 3))

    override val name = "Magical Athlete"
    override val players = 2..6
    override val options = listOf(tracks, drafts, double)
    override val category = GameCategory.BOARD
    override val inPlay = MidGame(60)
    override val hasHands = true
    override val wire = 251

    val die = PileId("die")
    val predictions = PileId("predictions")
    val nextRace = Move.Say("Next race")
    val standUp = Move.Say("Stand up")

    fun die(seat: Seat) = PileId("die", seat)
    fun hand(seat: Seat) = PileId("hand", seat)

    /** The cards of those that a seat has in the race, in the order of their numbers there. */
    fun racing(seat: Seat) = PileId("racing", seat)
    fun duelist(id: Int) = PileId("duel $id")

    /** The card at a place of the line, or of those that a power has its player pick from. */
    fun offered(place: Int) = PileId("racer ${place + 1}")

    private const val LINES_OF_TWO = 8

    override fun howToPlay(rules: Rules) = lessons(rules)

    override fun worths(rules: Rules) = Racer.entries.map { Worth(it.title, it.words, PieceKind.TOKEN, listOf(it.token())) }

    override fun start(players: Int, rules: Rules, seed: Long): MagicalAthleteState {
        val random = Random(seed)
        val dealt = MagicalAthleteState(0, rules, Phase.RollingOff(seats(players).toSet()), Racer.entries.shuffled(random), List(players) { emptyList() })
        val team = PRIZES.size * dealt.each
        val now = if (rules[drafts]) dealt.lineUp() else dealt.copy(teams = dealt.deck.chunked(team).take(players), deck = dealt.deck.drop(team * players))

        return now.copy(seed = random.nextLong())
    }

    /** The next line of racers to draft from. */
    private fun MagicalAthleteState.lineUp(): MagicalAthleteState {
        val long = if (teams.size == 2) LINES_OF_TWO else teams.size * 2

        return copy(line = deck.take(long), deck = deck.drop(long))
    }

    override fun choices(state: MagicalAthleteState, seat: Seat): List<Choice<MagicalAthleteState>> = with(state) {
        when (phase) {
            is Phase.RollingOff -> if (seat in phase.rolling && seat !in phase.faces) listOf(Move.Roll(die(seat)).then { rolledOff(phase, seat) }) else emptyList()
            is Phase.Drafting -> if (phase.order.firstOrNull() != seat) emptyList() else line.indices.filter { line[it] != null }.map { at ->
                Move.Play(offered(at), listOf(0), hand(seat), word = "Draft").then { drafted(phase, at) }
            }
            is Phase.Picking -> picks(phase, seat)
            is Phase.Racing -> phase.race.optionsOf(seat).flatMap { option -> movesOf(phase.race, option.pick).map { move -> move.then { copy(phase = Phase.Racing(phase.race.after(option))) } } }
            is Phase.Raced -> if (races == PRIZES.size) emptyList() else listOf(nextRace.together { nextUp(phase.race) })
        }
    }

    private fun MagicalAthleteState.picks(phase: Phase.Picking, seat: Seat): List<Choice<MagicalAthleteState>> {
        val mine = phase.picked[seat.index]

        return when {
            phase.isDone(each) -> emptyList()
            mine.size < each -> teams[seat.index].indices.map { at -> Move.Play(hand(seat), listOf(at), racing(seat), word = "Race").then { picked(phase, seat, mine + teams[seat.index][at]) } }
            else -> listOf(Move.Take(racing(seat), hand(seat), "Take back").then { picked(phase, seat, emptyList()) })
        }
    }

    private fun MagicalAthleteState.picked(phase: Phase.Picking, seat: Seat, mine: List<Racer>): MagicalAthleteState {
        val all = teams[seat.index] + phase.picked[seat.index]

        return copy(teams = teams.with(seat, all - mine.toSet()), phase = phase.copy(picked = phase.picked.with(seat, mine)))
    }

    private fun Phase.Picking.isDone(each: Int) = picked.all { it.size == each }

    private fun MagicalAthleteState.rolledOff(phase: Phase.RollingOff, seat: Seat): MagicalAthleteState {
        val random = Random(seed)
        val face = random.nextInt(1, 7)

        return copy(seed = random.nextLong(), phase = phase.copy(faces = phase.faces + (seat to face)))
    }

    /** Who rolled the highest number that nobody else did, if anyone. */
    internal val Phase.RollingOff.winner: Seat? get() = faces.entries.groupBy({ it.value }, { it.key }).filterValues { it.size == 1 }.maxByOrNull { it.key }?.value?.single()

    private fun MagicalAthleteState.wonOff(phase: Phase.RollingOff): MagicalAthleteState {
        val first = phase.winner ?: return copy(phase = Phase.RollingOff(phase.rolling))

        return if (line.isEmpty()) picking(first) else copy(phase = Phase.Drafting(first, snake(first)))
    }

    /** Around from [first] and back again, until the line is all taken. */
    private fun MagicalAthleteState.snake(first: Seat): List<Seat> {
        val around = List(teams.size) { first.after(teams.size, steps = it) }

        return List(line.size / teams.size) { if (it % 2 == 0) around else around.reversed() }.flatten()
    }

    private fun MagicalAthleteState.drafted(phase: Phase.Drafting, at: Int): MagicalAthleteState {
        val seat = phase.order.first()
        val now = copy(teams = teams.with(seat, teams[seat.index] + checkNotNull(line[at])), line = line.with(at, null), phase = phase.copy(order = phase.order.drop(1)))
        val left = phase.first.after(teams.size)

        return when {
            now.phase != phase.copy(order = emptyList()) -> now
            now.teams.sumOf { it.size } < PRIZES.size * each * teams.size -> now.lineUp().run { copy(phase = Phase.Drafting(left, snake(left))) }
            else -> now.copy(line = emptyList(), phase = Phase.RollingOff(seats.toSet()))
        }
    }

    private fun MagicalAthleteState.picking(first: Seat) = copy(phase = Phase.Picking(first, teams.map { emptyList() }))

    private fun MagicalAthleteState.revealed(phase: Phase.Picking): MagicalAthleteState {
        val runners = seats.flatMap { seat -> phase.picked[seat.index].map { seat to it } }.mapIndexed { id, (seat, racer) -> Runner(id, seat, racer) }
        val random = Random(seed)
        val race = Race(track, runners, bronze, deck = deck, champions = champions, seed = random.nextLong(), turn = Turn(runners.first { it.seat == phase.first }.id, Stage.READY))

        return copy(seed = random.nextLong(), phase = Phase.Racing(race.readied()))
    }

    private fun MagicalAthleteState.raced(race: Race): MagicalAthleteState {
        val (gold, silver) = PRIZES[races]
        val won = race.places.zip(listOf(gold, silver)).fold(trophies) { given, (id, chip) -> race.runners[id].seat.let { given.with(it, given[it.index] + chip) } }

        return copy(trophies = won, bronze = race.bronze, races = races + 1, champions = champions + race.runners[race.places.first()].racer, deck = race.deck, phase = Phase.Raced(race))
    }

    /** Whoever did worst in the race that was starts the next: the first to be eliminated, or else the last on the track, or with two racers each whoever made less of it. A tie is rolled off. */
    private fun MagicalAthleteState.nextUp(race: Race): MagicalAthleteState {
        val worst = when {
            each == 2 -> seats.groupBy { seat -> earnedIn(race, seat) }.minBy { it.key }.value
            else -> race.runners.filter { it.place == null }.let { rest -> rest.minWithOrNull(compareBy({ it.out ?: rest.size }, { it.space }))?.let { last -> rest.filter { it.out == last.out && it.space == last.space } }.orEmpty() }.map { it.seat }
        }.ifEmpty { seats }

        return worst.singleOrNull()?.let { picking(it) } ?: copy(phase = Phase.RollingOff(worst.toSet()))
    }

    private fun MagicalAthleteState.earnedIn(race: Race, seat: Seat) =
        race.places.zip(PRIZES[races - 1].toList()).filter { (id, _) -> race.runners[id].seat == seat }.sumOf { it.second.points } + race.bronze[seat.index] - race.hadBronze[seat.index]

    override fun onward(state: MagicalAthleteState): MagicalAthleteState? = with(state) {
        when (phase) {
            is Phase.RollingOff -> if (phase.faces.keys == phase.rolling) wonOff(phase) else null
            is Phase.Drafting, is Phase.Raced -> null
            is Phase.Picking -> if (phase.isDone(each)) revealed(phase) else null
            is Phase.Racing -> if (phase.race.isOver) raced(phase.race) else phase.race.onward()?.let { copy(phase = Phase.Racing(it)) }
        }
    }

    /** What a power did is read, and seen to, before the next goes off. */
    override fun pause(state: MagicalAthleteState): Duration {
        val race = (state.phase as? Phase.Racing)?.race ?: return 1.seconds
        val walk = race.walked.values.filter { it.size > 1 }.maxOfOrNull { by -> glide(standing(by.first()), between(by), standing(by.last())) } ?: Duration.ZERO

        return walk + if (race.isOver) 2.seconds else 1100.milliseconds
    }

    override fun waitingOn(state: MagicalAthleteState, able: Set<Seat>): Set<Seat> {
        val race = (state.phase as? Phase.Racing)?.race ?: return able

        return if (race.isWaiting) able else setOf(race.mover.seat)
    }

    /** The roll of a racer with nothing to decide before it. */
    override fun premoves(state: MagicalAthleteState, seat: Seat): List<Premove> {
        val race = (state.phase as? Phase.Racing)?.race ?: return emptyList()
        val runner = race.racing.filter { it.seat == seat }.singleOrNull()?.takeIf { it.seat != race.mover.seat && it.held != Racer.COPYCAT } ?: return emptyList()
        val decides = with(race.powerOf(runner)) { guesses || instead(race, runner).isNotEmpty() || (starts(race, runner) + before(race, runner)).any { it is Deed.Asks } }

        return if (state.each > 1 || decides || race.optionsOf(seat).isNotEmpty()) emptyList() else listOf(Premove(if (runner.isTripped) standUp else Move.Roll(die)))
    }

    override fun outcome(state: MagicalAthleteState): Outcome? = if (state.races == PRIZES.size) placedByHighest(state.teams.size, score = state::points) else null

    override val stats: Stats<MagicalAthleteState> = Stats(
        count("Races won") { seat -> before.races < after.races && after.race?.run { runners[places.first()].seat } == seat },
        atTheEnd("Bronze points") { seat -> bronzeOf(seat) },
        count("Powers set off") { seat -> before.race?.takeIf { after.race !== it }?.run { queue.firstOrNull()?.by?.let { runners[it].seat } } == seat && move == null },
        count("Trips") { seat -> after.race?.let { now -> before.race?.let { was -> now.runners.indices.any { now.runners[it].seat == seat && now.runners[it].isTripped && !was.runners[it].isTripped } } } == true },
        rounds = Rounds("race", label = "Points after each race", points = { state -> state.seats.associate { setOf(it) to state.points(it) } }) { before.races < after.races },
    )

    // What comes of anything in a race is the host's to say
    override fun showsAtOnce(move: Move, view: TableView) = move is Move.Play || move is Move.Take

    override fun view(state: MagicalAthleteState, seat: Seat): TableView = state.seenBy(seat)
}
