package com.sqftware.gamenight.games.darktower

import com.sqftware.gamenight.games.darktower.Item.BEAST
import com.sqftware.gamenight.games.darktower.Item.HEALER
import com.sqftware.gamenight.games.darktower.Item.PEGASUS
import com.sqftware.gamenight.games.darktower.Item.SCOUT
import com.sqftware.gamenight.games.darktower.Item.SWORD
import com.sqftware.gamenight.games.darktower.Kingdom.ARISILON
import com.sqftware.gamenight.games.darktower.Kingdom.BRYNTHIA
import com.sqftware.gamenight.games.darktower.Kingdom.DURNIN
import com.sqftware.gamenight.games.darktower.Kingdom.ZENON
import com.sqftware.gamenight.table.Game
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Token
import com.sqftware.gamenight.table.Tower
import com.sqftware.gamenight.table.TowerPicture
import com.sqftware.gamenight.table.TowerTune
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.outlines
import com.sqftware.gamenight.table.play
import com.sqftware.gamenight.table.results
import com.sqftware.gamenight.table.seats
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DarkTowerRulesTest {
    private val ann = Seat(0)
    private val bob = Seat(1)

    /** A band of Arisilon at [at], which has got to [stage]. */
    private fun band(at: Space = Realm.space("a12"), stage: Int = 0, vararg items: Item) = Band(ARISILON, at, stage = stage, items = items.toSet())

    /** Ann's turn, with [others] after her. */
    private fun turnOf(
        band: Band, vararg others: Band = arrayOf(Band(BRYNTHIA)), rules: Rules = Rules.DEFAULT, hoard: Purse = Purse(2, 6), dragon: Space? = null,
        phase: Phase = Phase.Stepping(band.at), tower: Tower = Tower(),
    ) = DarkTowerState(
        rules, players = 1 + others.size, seed = 0, first = ann, brigands = 20, riddle = listOf(Key.GOLD, Key.SILVER),
        now = Beat(tower, World((listOf(band) + others).withIndex().associate { (seat, each) -> Seat(seat) to each }, hoard, dragon), isFought = phase is Phase.Showing),
        phase = phase,
    )

    private fun alone(band: Band, phase: Phase = Phase.Stepping(band.at), tower: Tower = Tower()) = turnOf(band, others = emptyArray(), phase = phase, tower = tower)

    /** The rolls that come to each thing that is [met] by one. */
    private fun byRoll(met: (Int) -> String) = (0..15).groupBy(met)

    private fun rolls(vararg met: Pair<String, IntRange>) = met.associate { (what, rolls) -> what to rolls.toList() }

    /** With the tower about to roll these. */
    private fun DarkTowerState.rolling(vararg rolls: Int) = copy(seed = generateSequence(0L, Long::inc).first { seed -> Random(seed).let { random -> rolls.all { random.roll() == it } } })

    private fun starting(state: DarkTowerState) = object : Game<DarkTowerState> by DarkTower {
        override fun start(players: Int, rules: Rules, seed: Long) = state
    }

    private fun DarkTowerState.words() = DarkTower.legalMoves(this, turn).filterIsInstance<Move.Say>().map { it.word }

    private fun DarkTowerState.says(word: String) = DarkTower.play(this, turn, DarkTower.legalMoves(this, turn).first { it is Move.Say && it.word == word })

    private fun DarkTowerState.goes(to: Space) = DarkTower.play(this, turn, DarkTower.legalMoves(this, turn).first { it is Move.Play && it.to == to.pile })

    private fun DarkTowerState.goes(to: String) = goes(Realm.space(to))

    private fun DarkTowerState.next() = DarkTower.onward(this) ?: if (DarkTower.timer(this) != null) DarkTower.timeUp(this) else null

    private fun Match<DarkTowerState>.next() = onward ?: if (timer != null) timeUp() else null

    /** This and all that the tower shows up to the next round of a battle, or until somebody is to do something. */
    private fun DarkTowerState.shows(): List<DarkTowerState> = generateSequence(this) { if ((it.phase as? Phase.Showing)?.run { beats.isEmpty() && next is Phase.Battle } == true) null else it.next() }.toList()

    /** Pictures with their digits, and tunes in the dark. */
    private fun DarkTowerState.lit(): List<String> = shows().filter { it.shown > 0 }.distinctBy { it.shown }.mapNotNull { state ->
        val tower = state.now.tower
        (tower.picture ?: tower.tune)?.let { "$it ${tower.digits}".trim() }
    }

    private fun DarkTowerState.settled() = shows().last()

    private fun DarkTowerState.annsBand() = world.bands.getValue(ann)

    private fun assertBand(state: DarkTowerState, warriors: Int, gold: Int, food: Int? = null) {
        val band = state.annsBand()
        assertEquals(listOf(warriors, gold, food ?: band.food), listOf(band.warriors, band.gold, band.food))
    }

    @Test
    fun everyoneTakesACitadelAtOnceAndNobodyOneThatIsTaken() {
        val start = DarkTower.start(3, Rules.DEFAULT, seed = 1)
        val citadels = Kingdom.entries.map { Realm.space(Place.CITADEL, it).pile }
        seats(3).forEach { seat -> assertEquals(citadels, DarkTower.legalMoves(start, seat).map { (it as Move.Flip).from }) }

        val taken = DarkTower.play(start, Seat(2), Move.Flip(citadels[1], citadels[1]))
        assertEquals(citadels - citadels[1], DarkTower.legalMoves(taken, ann).map { (it as Move.Flip).from })
        assertEquals(emptyList<Move>(), DarkTower.legalMoves(taken, Seat(2)))

        val chosen = listOf(ann to 3, bob to 0).fold(taken) { state, (seat, citadel) -> DarkTower.play(state, seat, Move.Flip(citadels[citadel], citadels[citadel])) }
        assertEquals(listOf("THEME"), chosen.lit())
        assertEquals("not called before it is over", emptySet<Seat>(), DarkTower.waitingOn(chosen, emptySet()))
        assertEquals(Band(ZENON), chosen.annsBand())
        assertEquals(Phase.Stepping(chosen.band.at), chosen.settled().phase)
    }

    @Test
    fun turnsGoAroundByKingdomAndARoundBeginsWithWhoeverWentFirst() {
        fun begun(turn: Seat) = turnOf(Band(DURNIN), Band(ZENON), Band(ARISILON)).run { copy(first = bob, turn = turn, phase = Phase.Stepping(world.bands.getValue(turn).at)) }
        val turns = generateSequence(begun(bob)) { state -> state.rolling(15).says("Citadel").settled() }.take(5).toList()

        assertEquals(listOf(1, 2, 0, 1, 2), turns.map { it.turn.index })
        assertEquals(listOf(1, 1, 1, 2, 2), turns.map { it.round })
        assertEquals(99, begun(ann).copy(round = 99).says("Citadel").settled().round)
    }

    @Test
    fun eachLevelHasItsBrigands() {
        fun brigands(level: Int) = (1L..400L).map { DarkTower.start(2, Rules.DEFAULT.with(DarkTower.level, level), it).brigands }

        assertEquals((17..32).toSet(), brigands(1).toSet())
        assertEquals((33..64).toSet(), brigands(2).toSet())
        assertEquals((17..64).toSet(), brigands(3).toSet())
        assertTrue("as the first level half the time", brigands(3).count { it <= 32 } in 160..240)
        assertEquals(setOf(16), brigands(4).toSet())
    }

    @Test
    fun theFourthLevelBeginsAtHomeWithAllButEnoughWarriors() {
        val start = DarkTower.start(1, Rules.DEFAULT.with(DarkTower.level, 4), seed = 3)
        val chosen = DarkTower.play(start, ann, Realm.space(Place.CITADEL, ARISILON).pile.let { Move.Flip(it, it) })

        assertEquals(listOf(Key.GOLD, Key.SILVER), chosen.riddle)
        assertEquals(Band(ARISILON, stage = 7, items = setOf(SCOUT, HEALER, BEAST, SWORD)), chosen.annsBand())
    }

    @Test
    fun theRiddleIsOfTwoKeysAndOftenestOfBrassFirst() {
        val riddles = (1L..4_800L).map { DarkTower.start(2, Rules.DEFAULT, it).riddle }

        assertEquals(6, riddles.toSet().size)
        for ((key, sixteenths) in listOf(Key.BRASS to 6, Key.SILVER to 5, Key.GOLD to 5)) assertTrue("$key", riddles.count { it.first() == key } - sixteenths * 300 in -90..90)
    }

    @Test
    fun aMoveMeetsWhatIsRolled() {
        assertEquals(rolls("LOST" to 0..2, "DRAGON" to 3..4, "PLAGUE" to 5..7, "HORN" to 8..10, "BEEP" to 11..15), byRoll { turnOf(band()).rolling(it).says("Move").lit().first() })
    }

    @Test
    fun aTowerAtRestPlaysNothing() {
        val tunes = turnOf(band()).rolling(11).says("Move").shows().map { (DarkTower.view(it, ann).piles.first().pieces.single() as Tower).tune }

        assertEquals(listOf(TowerTune.BEEP, TowerTune.TURN_OVER, null), tunes.distinct())
    }

    @Test
    fun whoeverIsLostGoesBackToWhereTheTurnBegan() {
        val lost = turnOf(band()).goes("a11").goes("a6").rolling(0).says("Move")

        assertEquals("a6", lost.annsBand().at.pile.name)
        assertEquals(listOf("LOST", "TURN_OVER"), lost.lit())
        assertEquals("a12", lost.settled().annsBand().at.pile.name)
        assertEquals(bob, lost.settled().turn)
    }

    @Test
    fun aScoutFindsTheWayForAnotherTurn() {
        val found = turnOf(band(items = arrayOf(SCOUT))).goes("a11").rolling(2).says("Move")

        assertEquals(listOf("LOST", "SCOUT"), found.lit())
        assertEquals(Phase.Stepping(Realm.space("a11")), found.settled().phase)
        assertEquals(ann, found.settled().turn)
        assertEquals(23, found.settled().rolling(11).says("Move").annsBand().food)
    }

    @Test
    fun theDragonTakesAQuarterAndIsSetDownWhereNobodyMayGo() {
        val robbed = turnOf(band(), Band(BRYNTHIA, Realm.space("b7"))).rolling(3).says("Move")
        assertEquals(listOf("DRAGON", "WARRIOR 08", "GOLD 23"), robbed.lit())

        val placing = robbed.settled()
        assertEquals(Purse(4, 13), placing.world.hoard)
        assertEquals(emptyList<String>(), placing.words())

        val places = DarkTower.legalMoves(placing, ann).map { Realm.space((it as Move.Play).to.name) }
        assertTrue(places.all { it.place == Place.PLAIN })
        assertEquals(Realm.spaces.count { it.place == Place.PLAIN } - 2, places.size)

        val placed = placing.goes("b6").goes("b8")
        assertEquals(Realm.space("b8"), placed.world.dragon)
        assertEquals(listOf("TURN_OVER"), placed.says("Done").lit())
        val bobs = placed.says("Done").settled()
        assertTrue(Realm.space("b7").touching.contains(Realm.space("b8")))
        assertFalse(Realm.space("b8") in bobs.inReach(bob))
    }

    @Test
    fun nobodyHasMoreThanNinetyNineOfAnythingOrGoldThatTheyCannotCarry() {
        fun held(warriors: Int, vararg items: Item) = band(items = items).holding(warriors, gold = 120, food = 120).run { listOf(this.warriors, gold, food) }

        assertEquals(listOf(listOf(99, 99, 99), listOf(8, 48, 99), listOf(8, 98, 99), listOf(9, 99, 99)), listOf(held(120), held(8), held(8, BEAST), held(9, BEAST)))
        assertEquals("nor does the Dragon", Purse(99, 99), Purse(90, 95) + Purse(24, 24))
        assertBand(turnOf(band().copy(gold = 60)).rolling(5).says("Move").settled(), warriors = 8, gold = 48)
    }

    @Test
    fun aSwordWinsTheHoardAndSendsTheDragonOff() {
        val slain = turnOf(band(items = arrayOf(SWORD)).copy(gold = 55), hoard = Purse(5, 60), dragon = Realm.space("b8")).rolling(4).says("Move")

        assertEquals(listOf("DRAGON", "SWORD", "WARRIOR 15", "GOLD 90", "TURN_OVER"), slain.lit())
        assertEquals(World(slain.settled().world.bands), slain.settled().world)
        assertEquals(emptySet<Item>(), slain.settled().annsBand().items)
    }

    @Test
    fun plagueTakesTwoAndAHealerBringsTwo() {
        assertEquals(listOf("PLAGUE", "WARRIOR 08", "TURN_OVER"), turnOf(band()).rolling(5).says("Move").lit())
        assertEquals(listOf("PLAGUE", "HEALER", "WARRIOR 12", "TURN_OVER"), turnOf(band(items = arrayOf(HEALER))).rolling(7).says("Move").lit())
        assertEquals("nobody is ever out", listOf("PLAGUE", "WARRIOR 01", "TURN_OVER"), turnOf(band().copy(warriors = 2)).rolling(5).says("Move").lit())
    }

    @Test
    fun theLastWarriorOfAPlayerAloneLosesTheGame() {
        val plagued = alone(band().copy(warriors = 2)).rolling(5).says("Move")
        assertEquals(listOf("PLAGUE", "WARRIORS 00"), plagued.lit().take(2))

        val over = plagued.settled()
        assertEquals(listOf(setOf(ann)), DarkTower.outcome(over)?.places)
        assertEquals(Notice("is defeated", ann), DarkTower.view(over, ann).notice)
        assertEquals("before anything comes of the key", "WARRIORS 00", alone(band().copy(warriors = 1, food = 0)).says("Move").lit().first())
    }

    @Test
    fun foodIsEatenBeforeAnything() {
        fun eaten(warriors: Int, food: Int) = turnOf(band().copy(warriors = warriors, gold = 0, food = food)).rolling(11).says("Move")

        assertEquals(listOf(24, 23, 18), listOf(15, 16, 91).map { eaten(it, food = 25).annsBand().food })
        assertEquals("seen as the key goes down", 24, turnOf(band()).rolling(0).says("Move").run { assertNull(now.tower.picture); annsBand().food })
        assertEquals(listOf("BEEP", "TURN_OVER"), eaten(10, food = 5).lit())
        assertEquals(listOf("LOW_FOOD", "BEEP", "TURN_OVER"), eaten(10, food = 4).lit())
        assertEquals("exactly enough", listOf("LOW_FOOD", "BEEP", "TURN_OVER"), eaten(20, food = 2).lit())
        assertBand(eaten(20, food = 2), warriors = 20, gold = 0, food = 0)
        assertEquals(listOf("DEATH_MARCH", "BEEP", "TURN_OVER"), eaten(20, food = 1).lit())
        assertBand(eaten(20, food = 1), warriors = 19, gold = 0, food = 0)
        assertBand(eaten(40, food = 0), warriors = 39, gold = 0, food = 0)
    }

    @Test
    fun asManyBrigandsAttackAsThereAreWarriorsOrUpToTwoMoreOrFewer() {
        fun brigands(size: Int, more: Int, warriors: Int = 10) = turnOf(band().copy(warriors = warriors)).rolling(8, size, more).says("Move").lit().first { it.startsWith("BRIGANDS") }.substringAfter(' ').toInt()

        assertEquals(listOf(10, 10, 11, 9, 11, 12, 8), listOf(5 to 0, 5 to 15, 6 to 7, 6 to 8, 10 to 0, 11 to 0, 15 to 15).map { (size, more) -> brigands(size, more) })
        assertEquals(1, brigands(15, 15, warriors = 3))
    }

    /** Ann's [warriors] in battle with so many, before a round. */
    private fun battle(warriors: Int, brigands: Int, besiegers: Int? = null, isAlone: Boolean = false, stage: Int = 0): DarkTowerState {
        val band = band(stage = stage).copy(warriors = warriors)
        val phase = Phase.Showing(emptyList(), Phase.Battle(brigands, besiegers))

        return if (isAlone) alone(band, phase, Tower(6)) else turnOf(band, phase = phase, tower = Tower(6))
    }

    /** The next round of it, with [a] for Ann and [b] for the Brigands. */
    private fun DarkTowerState.round(a: Int, b: Int) = checkNotNull(rolling(a - 1, b - 1).next())

    @Test
    fun aRoundHalvesTheBrigandsOrCostsAWarrior() {
        assertEquals("even is won", listOf("WARRIORS 06", "BRIGANDS 03", "ROUND_WON"), battle(6, 6).round(a = 1, b = 1).lit())
        assertEquals(listOf("WARRIORS 05", "BRIGANDS 06", "ROUND_LOST"), battle(6, 6).round(a = 1, b = 2).lit())
        assertEquals(listOf("WARRIORS 03", "BRIGANDS 04", "ROUND_WON"), battle(3, 9).round(a = 3, b = 1).lit())
        assertEquals(listOf("WARRIORS 02", "BRIGANDS 09", "ROUND_LOST"), battle(3, 9).round(a = 2, b = 1).lit())
    }

    @Test
    fun aBattleIsWonWhenNoBrigandIsLeft() {
        val won = battle(6, 1).round(a = 1, b = 1)
        assertEquals(listOf("WARRIORS 06", "BRIGANDS 00", "ROUND_WON"), won.lit())
        assertEquals(Notice("wins the battle", ann), won.settled().now.said)

        assertEquals("as much gold as six can carry", listOf("GOLD 36", "SWORD", "TURN_OVER"), won.settled().rolling(0, 12).next()?.lit())
    }

    @Test
    fun twoWarriorsAreBeatenAtOnceUnlessTheirPlayerIsAlone() {
        assertEquals(listOf("WARRIORS 01", "TURN_OVER"), battle(2, 3).next()?.lit())
        assertTrue(checkNotNull(battle(2, 3).next()).shows().any { it.now.tower.run { picture == TowerPicture.WARRIORS && tune == TowerTune.DEATH_MARCH } })
        assertEquals(listOf("WARRIORS 01", "TURN_OVER"), battle(1, 3).next()?.lit())
        assertEquals(listOf("WARRIORS 02", "BRIGANDS 01", "ROUND_WON"), battle(2, 3, isAlone = true).round(a = 4, b = 1).lit())
        assertEquals(Phase.Over(null), battle(1, 3, isAlone = true).round(a = 1, b = 4).settled().phase)
    }

    @Test
    fun aRetreatCostsAWarriorOnceTheRoundIsOver() {
        val round = battle(6, 6).round(a = 1, b = 2)
        assertEquals(listOf("Retreat"), round.words())
        assertEquals(round.now.lasts, DarkTower.timer(round))
        assertNull(DarkTower.onward(round))

        val retreating = round.says("Retreat")
        assertEquals(Notice("retreats", ann), retreating.now.said)
        assertEquals(emptyList<String>(), retreating.words())
        assertEquals(listOf("WARRIORS 05", "BRIGANDS 06", "ROUND_LOST"), retreating.lit())
        assertEquals(listOf("WARRIORS 04", "TURN_OVER"), retreating.settled().next()?.lit())
        assertEquals("the last round still counts", "GOLD", battle(6, 1).round(a = 1, b = 1).says("Retreat").settled().next()?.lit()?.first()?.substringBefore(' '))
    }

    @Test
    fun aRetreatCostsAPlayerAloneTheirLastWarrior() = assertEquals(Phase.Over(null), battle(1, 3, isAlone = true).says("Retreat").settled().run { checkNotNull(next()).settled().phase })

    @Test
    fun aRetreatIsOfferedOnlyOnceTheHornHasSoundedAndUntilNoBrigandIsLeft() {
        fun DarkTowerState.offers() = shows().dropLast(1).map { state -> state.now.tower.run { picture ?: tune } to ("Retreat" in state.words()) }

        assertEquals(listOf(TowerTune.DOOR_OPENS to false, TowerTune.HORN to true, null to true, TowerPicture.BRIGANDS to true), turnOf(band(Realm.space(Place.TOMB, ARISILON))).rolling(2).says("Tomb").offers())
        assertEquals(listOf(TowerPicture.WARRIORS to true, TowerPicture.BRIGANDS to false), battle(6, 1).round(a = 1, b = 1).offers())
    }

    @Test
    fun aRetreatIsCalledOnceAndHoldsUpNothing() {
        val fought = generateSequence(Match.start(starting(battle(8, 6)), 2, Rules.DEFAULT, seed = 0)) { it.next() }.first { it.state.canRetreat }
        val retreating = checkNotNull(fought.play(ann, Say.retreat, fought.version))

        assertEquals("its time runs on", fought.timer to fought.timerSince, retreating.timer to retreating.timerSince)
        assertEquals("in the same turn", setOf(setOf(ann)), generateSequence(retreating) { it.next() }.takeWhile { it.state.turn == ann }.map { it.toAct }.toSet())

        val atTheHorn = checkNotNull(turnOf(band(Realm.space(Place.TOMB, ARISILON))).rolling(2).says("Tomb").next())
        assertEquals("nor again", emptyList<String>(), atTheHorn.says("Retreat").shows().flatMap { it.words() })
    }

    @Test
    fun theTableWaitsOnWhoeverTheTowerShowsSomethingTo() {
        val shown = turnOf(band(Realm.space(Place.TOMB, ARISILON))).says("Tomb")

        assertEquals(setOf(ann), DarkTower.waitingOn(shown, able = emptySet()))
    }

    @Test
    fun aTombOrARuinHoldsNothingOrBrigandsOrTreasure() = listOf(Place.TOMB, Place.RUIN).forEach { place ->
        val found = byRoll { roll -> turnOf(band(Realm.space(place, ARISILON))).rolling(roll).says(place.key).lit().take(2).joinToString { it.substringBefore(' ') } }

        assertEquals(rolls("DOOR_OPENS_AND_SHUTS, TURN_OVER" to 0..1, "DOOR_OPENS, HORN" to 2..11, "DOOR_OPENS, GOLD" to 12..15), found)
    }

    @Test
    fun anEmptyTombIsHeardToTheEndAndFoundEmptyAsItsDoorShuts() {
        val beats = turnOf(band(Realm.space(Place.TOMB, ARISILON))).rolling(0).says("Tomb").shows().map { it.now }.takeWhile { it.tower.tune != TowerTune.TURN_OVER }

        assertEquals("before the tower lies down", TowerTune.DOOR_OPENS_AND_SHUTS.millis.toLong(), beats.sumOf { it.lasts.inWholeMilliseconds })
        assertEquals(listOf(TowerTune.DOOR_OPENS.millis.toLong(), "finds nothing"), listOf(beats.first().lasts.inWholeMilliseconds, beats.last().said?.text))
    }

    /** What Ann finds in a Tomb with so much gold and then that [roll]. */
    private fun treasure(band: Band, gold: Int, roll: Int, rules: Rules = Rules.DEFAULT) = turnOf(band.copy(at = Realm.space(Place.TOMB, band.kingdom)), rules = rules).rolling(12, gold, roll).says("Tomb")

    @Test
    fun aTreasureIsGoldAndWhatElseIsOfUse() {
        fun found(band: Band) = byRoll { roll -> treasure(band, gold = 0, roll).lit().drop(2).first() }

        assertEquals(listOf("GOLD 43", "GOLD 50"), listOf(0, 7).map { treasure(band(), gold = it, roll = 0).lit()[1] })
        for ((stage, key) in listOf(1 to "BRASS_KEY", 3 to "SILVER_KEY", 5 to "GOLD_KEY")) {
            assertEquals(rolls(key to 0..9, "PEGASUS" to 10..11, "SWORD" to 12..13, "WIZARD" to 14..15), found(band(stage = stage)))
            assertEquals(stage + 1, treasure(band(stage = stage), 0, 0).settled().annsBand().stage)
        }
        for (stage in listOf(0, 2, 4, 6, 7)) assertEquals("no key is to be found", (0..9).toList(), found(band(stage = stage))["TURN_OVER"])
        assertEquals("one Sword is enough", listOf(12, 13), found(band(stage = 1, items = arrayOf(SWORD, PEGASUS)))["TURN_OVER"])
        assertEquals("nobody to curse", "TURN_OVER", alone(band(Realm.space(Place.TOMB, ARISILON))).rolling(12, 0, 14).says("Tomb").lit().last())
    }

    @Test
    fun aCurseMovesAQuarterButItsVictimSeesThatOnlyInTheirOwnTurn() {
        val victim = Band(BRYNTHIA).copy(warriors = 14, gold = 50)
        val wizard = turnOf(band(Realm.space(Place.TOMB, ARISILON)), victim, Band(DURNIN)).rolling(12, 0, 15).says("Tomb").settled()
        assertEquals(listOf("Curse {1}", "Curse {2}"), wizard.words())

        val cursing = wizard.says("Curse {1}")
        assertEquals(Notice("curses {1}", ann), cursing.now.said)
        assertEquals(listOf("WARRIOR 13", "GOLD 55", "TURN_OVER"), cursing.lit())

        val bobs = cursing.settled()
        assertEquals("nothing is seen of it yet", listOf("14", "50"), DarkTower.view(bobs, bob).facts.filter { it.label in setOf("Warriors", "Gold") }.map { it.value })
        assertEquals(listOf<Move>(Keypad.of(Place.PLAIN)), DarkTower.legalMoves(bobs, bob))

        val cursed = bobs.says("Move")
        assertEquals(listOf("CURSED", "WARRIOR 11", "GOLD 38", "TURN_OVER"), cursed.lit())
        assertEquals(victim.copy(warriors = 11, gold = 38, food = 24), cursed.settled().world.bands[bob])
        assertEquals(Seat(2), cursed.settled().turn)
    }

    @Test
    fun aSecondCurseTakesAQuarterOfWhatTheFirstHasLeft() {
        val twice = turnOf(band(), Band(BRYNTHIA, warriors = 14, gold = 50, curse = Purse(11, 38)), phase = Phase.Cursing).says("Curse {1}")

        assertEquals("2 of 11 warriors and 9 of 38 gold", listOf("WARRIOR 12", "GOLD 39", "TURN_OVER"), twice.lit())
        assertEquals(Purse(9, 29), twice.settled().world.bands[bob]?.curse)
        assertNull(twice.settled().says("Move").settled().world.bands[bob]?.curse)
    }

    /** Ann in the Bazaar, where a warrior is 7, a Beast 20, a Scout 21 and a Healer 22. */
    private fun bazaar(band: Band = band(), goods: Goods = Goods.WARRIOR) =
        turnOf(band, phase = Phase.Trading(goods, mapOf(Goods.WARRIOR to 7, Goods.FOOD to 1, Goods.BEAST to 20, Goods.SCOUT to 21, Goods.HEALER to 22)), tower = Tower(1))

    @Test
    fun theBazaarShowsItsGoodsOneByOneAndAroundAgain() {
        val entered = turnOf(band(Realm.space(Place.BAZAAR, ARISILON))).rolling(0, 0, 7, 3).says("Bazaar")
        assertEquals(listOf("BAZAAR", "WARRIOR 05"), entered.lit())
        assertEquals(listOf("FOOD 01", "BEAST 24", "SCOUT 20"), generateSequence(entered.settled()) { it.says("Next").settled() }.drop(1).take(3).map { it.lit().last() }.toList())

        val around = generateSequence(bazaar(band(items = arrayOf(SCOUT)))) { it.says("Next").settled() }.drop(1).take(4).map { (it.phase as Phase.Trading).goods }.toList()
        assertEquals(listOf(Goods.FOOD, Goods.BEAST, Goods.HEALER, Goods.WARRIOR), around)
    }

    @Test
    fun hagglingLowersThePriceOrClosesTheBazaar() {
        fun haggled(state: DarkTowerState, roll: Int) = state.rolling(roll).says("Haggle")

        assertEquals(listOf("WARRIOR 06"), haggled(bazaar(), 11).lit().takeLast(1))
        assertEquals(listOf("BAZAAR_CLOSED", "TURN_OVER"), haggled(bazaar(), 12).lit())

        val once = haggled(bazaar(), 0).settled()
        assertEquals("WARRIOR 05", haggled(once, 7).lit().last())
        assertEquals(listOf("BAZAAR_CLOSED", "TURN_OVER"), haggled(once, 8).lit())

        assertEquals("a bargain is kept while they are counted", "WARRIOR 06", once.says("Buy").settled().says("Back").lit().last())

        val again = generateSequence(once) { it.says("Next").settled() }.drop(5).first()
        assertEquals("a bargain is forgotten", Phase.Trading(Goods.WARRIOR, (once.phase as Phase.Trading).prices), again.phase)
        assertFalse("Haggle" in bazaar(goods = Goods.FOOD).words())
    }

    @Test
    fun warriorsAndFoodAreAskedForOneByOne() {
        val two = bazaar().says("Buy").settled().says("+1")
        assertEquals("WARRIOR 02", two.lit().last())
        assertEquals(Notice("2 warriors, 7 gold each"), two.now.said)
        assertEquals(listOf("+1", "+5", "Pay 14", "Back"), two.words())
        assertBand(two, warriors = 10, gold = 30)

        assertEquals(listOf("GOLD 16", "TURN_OVER"), two.says("Pay 14").lit())
        assertBand(two.says("Pay 14").settled(), warriors = 12, gold = 16)
        assertEquals("WARRIOR 07", two.says("Back").lit().last())
        assertEquals(listOf("Buy", "Haggle", "Next", "Leave"), two.says("Back").words())

        assertFalse("no room for a hundredth", "Buy" in bazaar(band().copy(warriors = 99)).words())
        assertEquals(listOf("Pay 1", "Back"), bazaar(band().copy(food = 98), Goods.FOOD).says("Buy").words())
    }

    @Test
    fun fiveMoreAreAskedForAtOnceWhereThereIsRoomForThem() {
        val food = bazaar(goods = Goods.FOOD).says("Buy").settled()

        assertEquals(listOf("+1", "+5", "Pay 1", "Back"), food.words())
        assertEquals("FOOD 06", food.says("+5").lit().last())
        assertBand(food.says("+5").says("+1").says("Pay 7").settled(), warriors = 10, gold = 23, food = food.annsBand().food + 7)

        fun isOffered(held: Int) = "+5" in bazaar(band().copy(food = held), Goods.FOOD).says("Buy").words()
        assertEquals(listOf(true, false), listOf(93, 94).map(::isOffered))
    }

    @Test
    fun askingForMoreThanTheGoldCoversClosesTheBazaar() {
        val four = bazaar().says("Buy").settled().says("+1").says("+1").says("+1")
        assertEquals(listOf("+1", "+5", "Pay 28", "Back"), four.words())

        val closed = four.says("+1")
        assertEquals(listOf("BAZAAR_CLOSED", "TURN_OVER"), closed.lit())
        assertBand(closed.settled(), warriors = 10, gold = 30)

        assertEquals(listOf("BAZAAR_CLOSED", "TURN_OVER"), four.says("+5").lit())
        assertEquals("not even one", listOf("BAZAAR_CLOSED", "TURN_OVER"), bazaar(band().copy(gold = 6)).says("Buy").lit())
        assertEquals("nor one by itself", listOf("BAZAAR_CLOSED", "TURN_OVER"), bazaar(band().copy(gold = 20), Goods.SCOUT).says("Buy").lit())
    }

    @Test
    fun theTowerThatIsOutHasItsKeysUnderItAndLightsThoseThatItsPlayerCanPress() {
        val open = DarkTower.view(bazaar(), ann)
        val keys = open.piles.filter { it.place is PilePlace.Cell }

        assertEquals(PrintedBoard.TOWERPAD to tower, open.board to open.looming?.id)
        assertEquals(12 to emptyList<Piece?>(), keys.size to keys.flatMap { it.pieces })
        assertEquals(open.piles.filterNot { it.id == tower }, DarkTower.view(battle(8, 3), ann).piles.filterNot { it.id == tower })

        fun lit(state: DarkTowerState, seat: Seat = ann) = DarkTower.legalMoves(state, seat).map { it as Move.Say }.associate { it.word to (it.at.singleOrNull()?.name to it.token?.name) }
        assertEquals(mapOf("Buy" to "Yes/Buy", "Haggle" to "Haggle", "Next" to "No/End", "Leave" to "Clear").mapValues { it.value to it.value }, lit(bazaar()))
        assertEquals(emptyMap<String, Any>(), lit(bazaar(), bob))
        assertEquals("a name has no key", mapOf("Curse {1}" to (null to null)), lit(turnOf(band(), phase = Phase.Cursing)))
    }

    @Test
    fun onTheBoardTheOneKeyIsThatOfThePlace() {
        fun DarkTowerState.key() = DarkTower.legalMoves(this, ann).filterIsInstance<Move.Say>().single().run { Triple(word, at, token?.name) }
        fun at(place: Place) = turnOf(band(Realm.space(place, ARISILON), stage = if (place == Place.DARKTOWER) Band.BACK else 0)).key().third

        assertEquals(Triple("Move", emptyList<PileId>(), "Move"), turnOf(band()).key())
        assertEquals(listOf("Move", "Tomb/Ruin", "Tomb/Ruin", "Bazaar", "Sanctuary/Citadel", "Sanctuary/Citadel", "Dark Tower"), (Place.entries - Place.FRONTIER).map(::at))
        assertEquals("Frontier", turnOf(band(Realm.space("a3"))).goes("F1").key().third)
    }

    @Test
    fun whatMovesOnTheBoardWaitsForTheTowerToLieDown() {
        val lost = turnOf(band()).goes("a11").rolling(0).says("Move").shows()
        val (lies, back) = lost.dropWhile { !it.isTowerOut }.filterNot { it.isTowerOut }

        assertEquals(Tower.LIES_DOWN.milliseconds to null, lies.now.run { lasts to tower.tune })
        assertEquals(listOf("a11", "a12"), listOf(lies, back).map { it.annsBand().at.pile.name })
    }

    @Test
    fun nothingElseIsSeenBeforeTheTowerHasLainDown() {
        val shown = bazaar().says("Leave").shows()

        assertEquals(listOf(Tower.LIES_DOWN.milliseconds), shown.filter { !it.isTowerOut && it.phase is Phase.Showing }.map { it.now.lasts })
    }

    @Test
    fun whatIsSoldByItselfIsBoughtAtOnce() {
        val bought = bazaar(goods = Goods.BEAST).says("Buy")

        assertEquals(listOf("GOLD 10", "TURN_OVER"), bought.lit())
        assertEquals(setOf(BEAST), bought.settled().annsBand().items)
        assertBand(bazaar().says("Leave").settled(), warriors = 10, gold = 30)
    }

    @Test
    fun aSanctuaryGivesWhoeverHasNextToNothing() {
        fun given(warriors: Int, gold: Int, food: Int, vararg rolls: Int) =
            turnOf(band(Realm.space(Place.SANCTUARY, BRYNTHIA), stage = 1).copy(warriors = warriors, gold = gold, food = food)).rolling(*rolls).says("Sanctuary").lit() - listOf("LOW_FOOD", "TURN_OVER")

        assertEquals(listOf("SANCTUARY", "WARRIOR 12", "FOOD 14", "GOLD 16"), given(warriors = 4, gold = 7, food = 6, 3, 0, 0))
        assertEquals("it eats first", listOf("SANCTUARY"), given(warriors = 5, gold = 8, food = 7))
        assertEquals("as much as they can carry", listOf("SANCTUARY", "WARRIOR 06", "GOLD 22"), given(warriors = 1, gold = 6, food = 20, 0, 7))
    }

    @Test
    fun aCitadelDoublesWhoeverIsBackButNotTwiceInARow() {
        fun at(stage: Int, warriors: Int, isRested: Boolean = false) = turnOf(band(Realm.space(Place.CITADEL, ARISILON), stage).copy(warriors = warriors, isRested = isRested))
        fun warriors(stage: Int, warriors: Int, isRested: Boolean = false) = at(stage, warriors, isRested).rolling(0).says("Citadel").settled().annsBand().warriors

        assertEquals(listOf(9, 10, 48, 25), listOf(4, 5, 24, 25).map { warriors(7, it) })
        assertEquals("only with all three keys", 10, warriors(0, 10))
        assertEquals("only there", 10, turnOf(band(Realm.space(Place.SANCTUARY, ARISILON), 7)).says("Sanctuary").settled().annsBand().warriors)
        assertEquals(listOf(4, 10), listOf(4, 10).map { warriors(7, it, isRested = true) })
        assertEquals("even where it gave none", 25, at(7, 25).says("Citadel").settled().annsBand().run { assertTrue(isRested); warriors })

        for (place in Place.entries - Place.CITADEL - Place.FRONTIER) {
            val pressed = turnOf(band(Realm.space(place, ARISILON), 7).copy(isRested = true)).rolling(0).says(place.key)
            assertEquals("$place", place == Place.PLAIN || place == Place.SANCTUARY, pressed.settled().annsBand().isRested)
        }
    }

    @Test
    fun aFrontierOpensToWhoeverHasTheKeyOfTheirKingdom() {
        for (stage in 0..6) {
            val band = band(stage = stage)
            val frontier = Realm.space(Place.FRONTIER, band.kingdom)
            val beside = frontier.touching.first { it.kingdom == band.kingdom && it.place == Place.PLAIN }
            val crossed = turnOf(band.copy(at = beside)).goes(frontier).says("Frontier")

            if (stage % 2 == 0) {
                assertEquals(listOf("FRONTIER", "TURN_OVER"), crossed.lit())
                assertEquals(band.copy(at = frontier, stage = stage + 1, food = 24), crossed.settled().annsBand())
                assertEquals(band.kingdom.after(1), crossed.settled().annsBand().kingdom)
            } else {
                assertEquals(listOf("FRONTIER", "KEY_MISSING", "TURN_OVER"), crossed.lit())
                assertEquals(band.copy(at = beside, food = 24), crossed.settled().annsBand())
            }
        }
    }

    private fun reach(band: Band, dragon: Space? = null, pegasus: PegasusMode = PegasusMode.OFF) = Realm.reach(band, band.at, dragon, pegasus)

    @Test
    fun aPawnStepsToWhatTouchesItsSpaceInItsKingdomOrStays() {
        val open = listOf(
            "with its own Citadel" to Triple(0, "a11", "a11 a10 a12 a13 a14 A-Citadel A-Sanctuary"),
            "but not the tower yet" to Triple(0, "a3", "a3 a2 a4 a5 a15 A-Bazaar F1"),
            "nor another's Citadel" to Triple(1, "b13", "b13 b11 b12 b14 b17"),
            "nor another's tower, from a frontier that it has crossed" to Triple(1, "F1", "b1 b21 b22 b23 b25"),
            "and with all three keys the tower, but no frontier" to Triple(7, "a3", "a3 a2 a4 a5 a15 A-Bazaar A-DarkTower"),
            "which it may go to at once" to Triple(7, "F4", "a1 a19 a20 a22 A-DarkTower"),
        )
        for ((why, each) in open) each.let { (stage, from, to) -> assertEquals(why, to.split(' ').map(Realm::space).toSet(), reach(band(Realm.space(from), stage))) }

        val beside = Realm.space("a11")
        assertEquals("nor to the Dragon", reach(band()) - beside, reach(band(), dragon = beside))
        assertFalse("Frontier" in turnOf(band(Realm.space("F1"), stage = 1)).words())
    }

    @Test
    fun pegasusFliesAcrossAKingdomOnce() {
        val far = Realm.space("a22")
        val band = band(items = arrayOf(PEGASUS))
        assertFalse(far in band.at.touching)

        val flown = turnOf(band).goes("a22")
        assertEquals("not before the key is pressed", setOf(PEGASUS), flown.annsBand().items)
        assertEquals(emptySet<Item>(), flown.rolling(11).says("Move").annsBand().items)
        assertEquals("a22", flown.rolling(11).says("Move").settled().annsBand().at.pile.name)
        assertEquals("a step keeps it", setOf(PEGASUS), turnOf(band).goes("a11").rolling(11).says("Move").settled().annsBand().items)
        assertEquals("spent, though it is lost", band.copy(food = 24, items = emptySet()), flown.rolling(0).says("Move").settled().annsBand())
    }

    /** The kingdoms that Pegasus may take a band to from the Tomb of the kingdom that it is in, at each stage. */
    private fun skies(mode: PegasusMode = PegasusMode.OFF) = (0..7).map { stage ->
        band(stage = stage, items = arrayOf(PEGASUS)).let { band -> reach(band.copy(at = Realm.space(Place.TOMB, band.kingdom)), pegasus = mode).filter { it.place != Place.FRONTIER }.map { it.kingdom }.toSet() }
    }

    private fun pegasusMode(mode: PegasusMode) = Rules.DEFAULT.with(DarkTower.pegasus, mode.ordinal)

    @Test
    fun pegasusFliesIntoTheNextKingdomForWhoeverMayEnterThat() {
        assertEquals(listOf(setOf(ARISILON, BRYNTHIA), setOf(BRYNTHIA), setOf(BRYNTHIA, DURNIN), setOf(DURNIN), setOf(DURNIN, ZENON), setOf(ZENON), setOf(ZENON, ARISILON), setOf(ARISILON)), skies())

        val last = turnOf(band(Realm.space(Place.TOMB, ZENON), 6, PEGASUS))
        assertFalse("home's tower is not open yet", Realm.space(Place.DARKTOWER, ARISILON) in last.inReach(ann))

        val landed = last.goes("A-Citadel")
        assertEquals("whatever it lands on", listOf("Frontier"), landed.words())
        assertEquals(band(Realm.space("A-Citadel"), 7).copy(food = 24), landed.says("Frontier").settled().annsBand())
    }

    @Test
    fun pegasusLandsInTheNextKingdomOnlyOnABuilding() {
        val places = reach(band(items = arrayOf(PEGASUS))).filter { it.kingdom == BRYNTHIA }.map { it.place }.toSet()

        assertEquals(setOf(Place.TOMB, Place.RUIN, Place.BAZAAR, Place.SANCTUARY), places)
    }

    @Test
    fun inPegasusModeEveryBandAlwaysHasPegasus() {
        for (level in listOf(1, DarkTower.SHORT)) {
            val start = DarkTower.start(1, pegasusMode(PegasusMode.ON).with(DarkTower.level, level), seed = 3)
            val chosen = DarkTower.play(start, ann, Realm.space(Place.CITADEL, ARISILON).pile.let { Move.Flip(it, it) })
            assertTrue("level $level", PEGASUS in chosen.annsBand().items)
        }

        val band = band(items = arrayOf(PEGASUS))
        val flown = turnOf(band, rules = pegasusMode(PegasusMode.ON)).goes("a22")
        assertEquals(band.copy(at = Realm.space("a22"), food = 24), flown.rolling(11).says("Move").settled().annsBand())
        assertEquals("lost, it goes back and spends nothing", band.copy(food = 24), flown.rolling(0).says("Move").settled().annsBand())
        assertEquals("found again, as by a band that has it", listOf("PEGASUS", "TURN_OVER"), treasure(band, gold = 0, roll = 10, pegasusMode(PegasusMode.ON)).lit().drop(2))
    }

    @Test
    fun pegasusModeFliesOverAFrontierUnlessFrontiersAreOnFoot() {
        assertEquals(skies(), skies(PegasusMode.ON))
        assertEquals(listOf(ARISILON, BRYNTHIA, BRYNTHIA, DURNIN, DURNIN, ZENON, ZENON, ARISILON).map { setOf(it) }, skies(PegasusMode.IN_KINGDOM))
    }

    private fun siege(warriors: Int = 10) = turnOf(band(Realm.space(Place.DARKTOWER, ARISILON), 7).copy(warriors = warriors))

    @Test
    fun theRiddleOffersAKeyAndThenTheNext() {
        val offered = byRoll { siege().rolling(it).says("Dark Tower").lit().last() }
        assertEquals(mapOf("GOLD_KEY 1" to 6, "BRASS_KEY 1" to 5, "SILVER_KEY 1" to 5), offered.mapValues { it.value.size })

        val keys = generateSequence(siege().rolling(0).says("Dark Tower").settled()) { it.says("Next").settled() }.map { (it.phase as Phase.Riddle).offered }.take(4).toList()
        assertEquals(listOf(Key.GOLD, Key.SILVER, Key.BRASS, Key.GOLD), keys)

        val first = siege().rolling(0).says("Dark Tower").settled()
        assertEquals("the first is not offered again", listOf("SILVER_KEY 2", "BRASS_KEY 2", "SILVER_KEY 2"), listOf(0, 1, 2).map { first.rolling(it).says("First").lit().last() })
        assertEquals("BRASS_KEY 2", first.rolling(0).says("First").says("Next").lit().last())
        assertEquals("SILVER_KEY 2", first.rolling(0).says("First").says("Next").says("Next").lit().last())
    }

    @Test
    fun onlyItsPlayerSeesTheTowerGetUpAndEveryoneElseHearsItOnTheBoard() {
        val state = siege().rolling(0).says("Dark Tower").settled()
        val (anns, bobs) = listOf(ann, bob).map { DarkTower.view(state, it) }

        assertEquals(Tower(3, picture = TowerPicture.GOLD_KEY, digits = "1", isFlashing = true, tune = TowerTune.BEEP, isOut = true), anns.piles.first().pieces.single())
        assertEquals(Tower(3, tune = TowerTune.BEEP), bobs.piles.first().pieces.single())
        assertEquals(listOf(PrintedBoard.TOWERPAD, PrintedBoard.DARKTOWER), listOf(anns.board, bobs.board))
        assertNull(bobs.looming)
        assertEquals(listOf(listOf("First", "Next"), emptyList()), listOf(ann, bob).map { seat -> DarkTower.legalMoves(state, seat).map { (it as Move.Say).word } })
        assertEquals(listOf(Notice("faces the riddle", ann), Notice("storms the tower", ann)), listOf(anns.notice, bobs.notice))
    }

    @Test
    fun theTowerFacesItsPlayerOnEveryScreen() {
        val anns = turnOf(band())
        // So many quarters clockwise from the foot of each screen, where Ann is in Arisilon and Bob in Brynthia
        fun facing(state: DarkTowerState) = listOf(ann, bob).map { seat -> DarkTower.view(state, seat).run { ((piles.first().pieces.single() as Tower).faces + turned).mod(4) } }

        assertEquals(listOf(0, 1), facing(anns))
        assertEquals(listOf(3, 0), facing(anns.passed()))
    }

    @Test
    fun everyoneElseIsToldOnlyWhatTheyHearAndNothingOfWhatABandCarries() {
        val entered = turnOf(band(Realm.space(Place.BAZAAR, ARISILON))).rolling(0, 0, 7, 3).says("Bazaar")
        val shown = entered.shows() + entered.settled().says("Buy").settled().says("Pay 5").shows()
        fun told(seat: Seat) = shown.map { DarkTower.view(it, seat).notice?.text }.distinct()

        assertEquals(listOf("enters the Bazaar", "A warrior for 5 gold", "1 warrior, 5 gold each", "has 25 gold"), told(ann))
        assertEquals(listOf("enters the Bazaar"), told(bob))
        assertEquals("nor its next player", bob to Notice("enters the Bazaar", ann), shown.last().run { turn to DarkTower.view(this, turn).notice })
        assertEquals(emptyList<String>(), DarkTower.view(entered.settled(), bob).facts.filter { it.seats == setOf(ann) }.map { it.words })
    }

    @Test
    fun theTokensOfAllLieOpen() {
        val state = turnOf(band(stage = 4, items = arrayOf(PEGASUS)), Band(BRYNTHIA, stage = 2), Band(DURNIN))
        val shown = DarkTower.view(state, ann).piles.filter { it.id.name == "tokens" }.map { pile -> pile.pieces.map { (it as Token).name } }

        assertEquals(listOf(listOf("Brass Key", "Silver Key", "Pegasus"), listOf("Brass Key")), shown)
    }

    @Test
    fun aWrongKeyEndsTheTurnAndTheRightTwoBeginTheLastBattle() {
        val gold = siege().rolling(0).says("Dark Tower").settled()
        assertEquals(listOf("FAILURE", "TURN_OVER"), gold.says("Next").settled().says("First").lit())

        val silver = gold.rolling(2).says("First").settled()
        val battle = silver.says("Second")
        assertEquals(listOf("HORN", "BRIGANDS 20"), battle.lit())
        assertEquals(Notice("The riddle is solved"), battle.now.said)
        assertEquals(Phase.Battle(20, besiegers = 10), (battle.settled().phase as Phase.Showing).next)
        assertEquals(listOf("FAILURE", "TURN_OVER"), gold.rolling(1).says("First").settled().says("Second").lit())
    }

    @Test
    fun whoeverTakesTheTowerWinsWithAScore() {
        fun over(besiegers: Int, round: Int = 5) = battle(8, 1, besiegers, stage = 7).copy(round = round).round(a = 4, b = 1).settled().run { checkNotNull(next()) }

        val won = over(besiegers = 40)
        assertEquals(listOf("VICTORY", "21"), listOf(won.lit().first(), won.settled().now.tower.digits))
        assertEquals("176 + 20 + 5 - 4 x 45", Phase.Over(21), won.settled().phase)
        assertEquals(listOf(setOf(ann), setOf(bob)), DarkTower.outcome(won.settled())?.places)
        assertEquals(listOf("Score 21 in 5 rounds", null), listOf(ann, bob).map { DarkTower.view(won.settled(), bob).scoreOf(setOf(it)) })
        assertEquals(listOf(99, 0), listOf(over(10).settled(), over(40, round = 30).settled()).map { (it.phase as Phase.Over).score })
    }

    @Test
    fun theBoardIsThereToBeSeenOnceTheLastNumberHasBeen() {
        val won = battle(8, 1, besiegers = 40, stage = 7).round(a = 4, b = 1).settled().run { checkNotNull(next()) }
        val (last, over) = won.shows().takeLast(2)

        assertEquals(listOf(true, false), listOf(last, over).map { it.isTowerOut })
        assertEquals(listOf(null, 3.seconds), listOf(last.outcome, last.now.lasts))
        assertEquals(1, DarkTower.view(over, bob).piles.count { it.id.name == "Arisilon flag" })
    }

    @Test
    fun aFasterTowerWaitsHalfAsLongButPlaysItsTunes() {
        fun lasts(isFast: Boolean, vararg rolls: Int) =
            turnOf(band(), rules = Rules.DEFAULT.with(DarkTower.isFast, isFast)).rolling(*rolls).says("Move").shows().takeWhile { it.phase is Phase.Showing }.map { it.now.lasts.inWholeMilliseconds }

        val (battle, plague) = intArrayOf(8, 0, 0) to intArrayOf(5)
        assertEquals(listOf(1_450L, 2_640L, 1_590L, 1_600L), lasts(isFast = false, *battle))
        assertEquals(listOf(1_450L, 1_320L, 795L, 800L), lasts(isFast = true, *battle))
        assertEquals(listOf(3_080L, 3_230L, 880L, 1_590L, 520L), lasts(isFast = false, *plague))
        assertEquals(listOf(1_540L, 3_230L, 440L, 795L, 520L), lasts(isFast = true, *plague))
    }

    @Test
    fun whatIsSeenCloselyStaysWhileThePawnSteps() {
        val (from, to) = listOf("a12", "a11").map(Realm::space)
        val stepped = turnOf(band(to), phase = Phase.Stepping(from))

        assertEquals(DarkTower.view(turnOf(band(from)), ann).closely, DarkTower.view(stepped, ann).closely)
    }

    @Test
    fun aPlayerAloneSeesTheNextTurnCloselyAsSoonAsTheTowerIsDown() {
        fun looks(state: DarkTowerState) = state.goes("a11").rolling(11).says("Move").shows().map { DarkTower.view(it, ann).closely }
        val next = DarkTower.view(alone(band(Realm.space("a11"))), ann).closely

        assertEquals(listOf(next), looks(alone(band())).distinct())
        assertEquals("of others first", null, looks(turnOf(band())).first())
    }

    @Test
    fun theKingdomThatAPawnIsInIsTheNearestToItsPlayer() {
        for ((stage, citadel) in listOf(ARISILON, BRYNTHIA, DURNIN, ZENON).map { Realm.space(Place.CITADEL, it) }.withIndex()) {
            val view = DarkTower.view(turnOf(band(citadel, stage = 2 * stage)), ann)
            val pawn = view.piles.first { it.id == citadel.pile }.place as PilePlace.Cell

            assertEquals("$citadel", stage, view.turned)
            assertTrue("$citadel at $pawn", pawn.row + pawn.rows > PrintedBoard.DARKTOWER.rows - 20 && pawn.column in 60..120)
        }
        assertEquals("another's", 1, DarkTower.view(turnOf(band()), bob).turned)
    }

    @Test
    fun everySpaceHasItsOutline() {
        for (space in Realm.spaces) assertEquals("$space", 0f, PrintedBoard.DARKTOWER.outlines[space.pile.name]?.run { space.center.let { (x, y) -> far(x.toFloat(), y.toFloat()) } })
    }

    @Test
    fun aGameIsToldInNumbers() {
        val tomb = alone(band(Realm.space(Place.TOMB, ARISILON)).copy(warriors = 1, food = 1)).rolling(12, 0, 0)
        val starved = DarkTower.results(tomb, players = 1, ann to Keypad.of(Place.TOMB), ann to Keypad.of(Place.TOMB))
        assertEquals(listOf(listOf(1), listOf(1), listOf(1), null), listOf("Treasures found", "Warriors lost", "Most warriors at once", "Battles won").map(starved::line))

        val won = generateSequence(Match.start(starting(battle(8, 1, besiegers = 10, stage = 7)), 2, Rules.DEFAULT, seed = 0)) { it.next() }.last().results()
        assertEquals(listOf(listOf(1, 0), listOf(8, 10), null), listOf("Battles won", "Most warriors at once", "Treasures found").map { won?.line(it) })
    }

    @Test
    fun theDragonNeverCutsAnyoneOff() {
        for (space in Realm.spaces) assertTrue("$space", space.touching.isNotEmpty() && space.touching.all { it != space && space in it.touching })

        for (kingdom in Kingdom.entries) {
            val spaces = Realm.spaces.filter { it.kingdom == kingdom || it.place == Place.FRONTIER && it.kingdom == kingdom.after(3) }
            fun around(space: Space, dragon: Space) = space.touching.filter { it in spaces && it != dragon && it.place != Place.FRONTIER }

            for (dragon in spaces.filter { it.place == Place.PLAIN }) {
                val found = mutableSetOf(spaces.first { it.place == Place.FRONTIER && it.kingdom != kingdom })
                while (found.addAll(found.flatMap { around(it, dragon) })) Unit

                assertEquals("$dragon", spaces.filter { it.place != Place.FRONTIER && it != dragon }.toSet(), found.filter { it.place != Place.FRONTIER }.toSet())
            }
        }
    }

    /** As the booklet prints it, for whoever is as lucky as can be. */
    @Test
    fun theShortestWayOfTheBookletIsOpen() {
        val route = "A-Citadel a11 a12 a6 F1 b22 B-Tomb b17 B-Bazaar b15 B-Ruin b7 F2 d18 D-Tomb d13 D-Bazaar d12 D-Ruin d7 D-Sanctuary d6 F3 z24 Z-Tomb z18 Z-Bazaar z14 Z-Ruin z6 F4 a20 A-Tomb a17 A-Citadel a16 A-Bazaar a3 A-DarkTower"
        val spaces = route.split(' ').map(Realm::space)

        val home = spaces.drop(1).fold(Band(ARISILON)) { band, to ->
            assertTrue("$band to $to", to in reach(band))

            band.copy(at = to, stage = band.stage + if (to.place == Place.FRONTIER || to.place == Place.RUIN) 1 else 0)
        }
        assertTrue(home.isBack && home.at.place == Place.DARKTOWER)
    }
}
