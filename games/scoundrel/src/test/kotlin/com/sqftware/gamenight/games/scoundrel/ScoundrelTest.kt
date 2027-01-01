package com.sqftware.gamenight.games.scoundrel

import com.sqftware.gamenight.cards.card
import com.sqftware.gamenight.cards.cards
import com.sqftware.gamenight.games.scoundrel.Scoundrel.avoid
import com.sqftware.gamenight.games.scoundrel.Scoundrel.discards
import com.sqftware.gamenight.games.scoundrel.Scoundrel.equalOption
import com.sqftware.gamenight.games.scoundrel.Scoundrel.room
import com.sqftware.gamenight.games.scoundrel.Scoundrel.weapon
import com.sqftware.gamenight.table.Card
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.GameContract
import com.sqftware.gamenight.table.Match
import com.sqftware.gamenight.table.MatchCheck
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.OddDie
import com.sqftware.gamenight.table.Panel
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Sound
import com.sqftware.gamenight.table.backToYours
import com.sqftware.gamenight.table.legalMoves
import com.sqftware.gamenight.table.line
import com.sqftware.gamenight.table.making
import com.sqftware.gamenight.table.outcomeOf
import com.sqftware.gamenight.table.results
import com.sqftware.gamenight.table.seats
import com.sqftware.gamenight.table.with
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScoundrelContractTest : GameContract<ScoundrelState>(Scoundrel) {
    override fun inReach(state: ScoundrelState, seat: Seat) = seats(state.hands.size).map { other ->
        Scoundrel.view(state.copy(hands = state.hands.with(seat, state.hands[seat.index].copy(watched = other.takeIf { it != seat }))), seat)
    }

    override fun checks(playthrough: Playthrough<ScoundrelState>): List<MatchCheck<ScoundrelState>> =
        super.checks(playthrough) + ::everyoneHasTheWholeDungeon + ::nobodySeesAHiddenCardOrOneOfAnotherThatTheyHaveNotSeen

    private fun everyoneHasTheWholeDungeon(match: Match<ScoundrelState>, told: String) = match.state.hands.forEach { (delve) ->
        val cards = delve.run { unseen + avoided + room.filterNotNull() + weapon + discards }

        assertEquals(told, dungeon.size, cards.size)
        assertEquals(told, dungeon.toSet(), cards.toSet())
        assertTrue("$told: ${delve.health}", delve.health in 0..FULL_HEALTH)
        assertTrue("$told: ${delve.weapon}", delve.weapon.isEmpty() || delve.weapon.first().isWeapon && delve.weapon.drop(1).all { it.isMonster })
    }

    private fun nobodySeesAHiddenCardOrOneOfAnotherThatTheyHaveNotSeen(match: Match<ScoundrelState>, told: String) = match.seats.forEach { seat ->
        val (own, watched) = match.state.hands[seat.index]
        val delve = match.state.hands[(watched ?: seat).index].delve
        val piles = match.snapshot(seat).view.piles
        val shown = piles.flatMap { it.pieces }.filterIsInstance<Card>().toSet()
        val lying = delve.run { unseen + avoided + discards }

        assertEquals("$told, $seat", emptySet<Card>(), shown intersect lying.toSet())
        if (watched != null) assertTrue("$told, $seat", piles.none { it.playsAtTouch })
        if (own.isOver) return@forEach

        assertEquals("$told, $seat", emptySet<Card>(), shown intersect own.unseen.toSet())
        if (delve.last?.card in own.unseen) assertTrue("$told, $seat", piles.all { it.tally.isEmpty() && it.sources.isEmpty() })
    }
}

class ScoundrelTest {
    private val a = Seat(0)
    private val b = Seat(1)

    /** The [dungeon] is written in the order that it comes up. */
    private fun game(dungeon: String, players: Int = 1, rules: Rules = Rules.DEFAULT) = Scoundrel.deal(players, cards(dungeon), rules)

    /** In a [room] that [delve] is met with. */
    private fun met(room: String, delve: Delve = Delve(emptyList()), rules: Rules = Rules.DEFAULT) =
        ScoundrelState(listOf(Hand(delve.copy(room = cards(room).let { it + List(ROOM - it.size) { null } }))), rules)

    private fun ScoundrelState.making(move: Move, seat: Seat = a) = Scoundrel.making(this, seat, move)

    private fun ScoundrelState.entering(seat: Seat = a) = making(Scoundrel.entering(seat, delve(seat).left), seat)

    private fun ScoundrelState.play(card: String, to: (Seat) -> PileId, seat: Seat = a) = Move.Play(room(seat, delve(seat).room.indexOf(card(card))), listOf(0), to(seat))

    private fun ScoundrelState.discarding(vararg cards: String, seat: Seat = a) = cards.fold(this) { state, card -> state.making(state.play(card, ::discards, seat), seat) }

    /** With each of these [cards] taken up as the weapon or slain by it. */
    private fun ScoundrelState.wielding(vararg cards: String, seat: Seat = a) = cards.fold(this) { state, card -> state.making(state.play(card, ::weapon, seat), seat) }

    private fun ScoundrelState.delve(seat: Seat = a) = hands[seat.index].delve

    private val ScoundrelState.health get() = delve().health
    private val ScoundrelState.score get() = delve().score

    private fun ScoundrelState.mayAvoid() = avoid in Scoundrel.legalMoves(this, a)

    private fun ScoundrelState.maySlay(card: String) = play(card, ::weapon) in Scoundrel.legalMoves(this, a)

    private fun ScoundrelState.shown(pile: PileId, to: Seat = a) = Scoundrel.view(this, to).pile(pile)

    @Test
    fun everyoneGoesThroughTheSameDungeonOfMonstersWeaponsAndPotions() {
        val dungeons = Scoundrel.start(3, Rules.DEFAULT, seed = 1).hands.map { it.delve.unseen }

        assertEquals(1, dungeons.distinct().size)
        assertEquals(listOf(26, 9, 9), listOf(Card::isMonster, Card::isWeapon, Card::isPotion).map(dungeons.first()::count))
        assertEquals((2..14).toList(), dungeons.first().filter { it.isMonster }.map { it.strength }.distinct().sorted())
        assertEquals((2..10).toList(), dungeons.first().filter { it.isWeapon }.map { it.strength }.sorted())
    }

    @Test
    fun threeOfTheFourCardsOfARoomAreFacedAndTheFourthStaysForTheNext() {
        val room = game("2C 3D 4S 5H 6S 7S 8S 9S").entering()
        val faced = room.discarding("5H", "2C").wielding("3D")

        assertEquals(cards("2C 3D 4S 5H"), room.delve().room)
        assertEquals(listOf(null, null, card("4S"), null), faced.delve().room)
        assertEquals(listOf(Scoundrel.entering(a, left = 4)), Scoundrel.legalMoves(faced, a))
        assertEquals(cards("6S 7S 4S 8S"), faced.entering().delve().room)
    }

    @Test
    fun aRoomThatIsAvoidedComesUpLastAndTheNextHasToBeFaced() {
        val avoided = game("2C 3C 4C 5C 2S 3S 4S 5S 6S 7S").entering().making(avoid)
        val next = avoided.entering()
        val after = next.discarding("2S", "3S", "4S").entering()

        assertEquals(cards("2S 3S 4S 5S 6S 7S 2C 3C 4C 5C"), avoided.delve().run { unseen + this.avoided })
        assertFalse(next.mayAvoid())
        assertTrue(after.mayAvoid())
        assertEquals(cards("6S 7S 2C 5S"), after.delve().room)
        assertEquals(cards("3C 4C 5C 6S 7S 2C 5S"), after.making(avoid).delve().run { unseen + this.avoided })
    }

    @Test
    fun aRoomCannotBeAvoidedOnceACardOfItWasFaced() = assertFalse(game("2C 3C 4C 5C").entering().discarding("3C").mayAvoid())

    @Test
    fun aMonsterHitsForItsNumberLessThatOfTheWeapon() {
        val room = met("JC 5D 3S 4S")

        assertFalse(room.maySlay("JC"))
        assertEquals(9, room.discarding("JC").health)
        assertEquals(14, room.wielding("5D", "JC").health)
        assertEquals(20, room.wielding("5D", "3S").health)
        assertEquals("Beside a weapon too", 9, room.wielding("5D").discarding("JC").health)
    }

    @Test
    fun aWeaponThatHasSlainOnlySlaysWhatIsWeakerThanItsLast() {
        val delve = Delve(emptyList(), weapon = cards("5D QS 8C"))
        fun slain(rules: Rules) = met("8S 7C 9C 2S", delve, rules).let { room -> listOf("8S", "7C", "9C", "2S").filter { room.maySlay(it) } }

        assertEquals(listOf("7C", "2S"), slain(Rules.DEFAULT))
        assertEquals(listOf("8S", "7C", "2S"), slain(Rules.DEFAULT.with(equalOption, true)))
    }

    @Test
    fun aNewWeaponTakesThePlaceOfTheOldOneAndAllItSlew() {
        val delve = met("9D AS 2S 3S", Delve(emptyList(), weapon = cards("5D QS 8C"))).wielding("9D", "AS").delve()

        assertEquals(cards("9D AS"), delve.weapon)
        assertEquals(cards("5D QS 8C"), delve.discards)
        assertEquals(FULL_HEALTH - 5, delve.health)
    }

    @Test
    fun onlyTheFirstPotionOfARoomHealsAndNeverOverTwenty() {
        val room = met("4H 9H 2C 3H", Delve(cards("5H 6H 7C"), health = 10))
        val healed = room.discarding("4H", "9H")

        assertEquals(14, healed.health)
        assertEquals(Notice("Only one potion a room heals"), Scoundrel.view(healed, a).notice)
        assertEquals("In the next room again", 17, healed.discarding("2C").entering().discarding("5H").health)
        assertEquals(20, met("9H", Delve(emptyList(), health = 15)).discarding("9H").health)
    }

    @Test
    fun aPotionAtFullHealthSaysThatItDoesNothing() {
        val full = met("9H 2C").discarding("9H")

        assertEquals(Notice("You're already at full health"), Scoundrel.view(full, a).notice)
        assertEquals("", full.shown(room(a, 0))?.tally)
    }

    @Test
    fun allThatIsLeftForTheLastRoomIsFaced() {
        val last = game("2C 3C 4C 5C 6C").entering().discarding("2C", "3C", "4C").entering()

        assertEquals(cards("6C 5C"), last.delve().room.filterNotNull())
        assertFalse(last.mayAvoid())
        assertNull(Scoundrel.outcome(last))
        assertEquals(emptyList<Move>(), Scoundrel.legalMoves(last.discarding("5C", "6C"), a))
        assertTrue(last.discarding("5C", "6C").delve().isDead)
    }

    @Test
    fun whoeverMakesItScoresTheirHealthAndAtFullHealthALastPotionToo() {
        val nearlyFull = Delve(emptyList(), health = 18)

        assertEquals(15, met("3C", nearlyFull).discarding("3C").score)
        assertEquals(20 + 7, met("7H", nearlyFull).discarding("7H").score)
        assertEquals("Not to full health", 19, met("4H", Delve(emptyList(), health = 15)).discarding("4H").score)
        assertEquals("Not the last card", 20, met("7H 5D", nearlyFull).discarding("7H").wielding("5D").score)
    }

    @Test
    fun whoeverDiesLosesTheMonstersLeftInTheDungeonButNotThoseInTheRoom() {
        val dead = met("AC KS 5C 9H", Delve(cards("JS 4H 6D"), avoided = cards("2C 10D"), health = 14)).discarding("AC")

        assertEquals(0, dead.health)
        assertEquals(-(11 + 2), dead.score)
        assertEquals(emptyList<Move>(), Scoundrel.legalMoves(dead, a))
        assertEquals(Notice("You die. Monsters left are worth 13"), Scoundrel.view(dead, a).notice)
    }

    @Test
    fun theHighestScoreWinsAndEqualOnesShareAPlace() {
        fun done(health: Int) = Hand(Delve(emptyList(), health = health))
        fun outcome(vararg hands: Hand) = Scoundrel.outcome(ScoundrelState(hands.toList(), Rules.DEFAULT))
        val dead = Hand(Delve(cards("2C"), health = 0))

        assertEquals(outcomeOf(listOf(setOf(b), setOf(a), setOf(Seat(2)))), outcome(done(4), done(9), dead))
        assertEquals(outcomeOf(listOf(setOf(a, b), setOf(Seat(2)))), outcome(done(9), done(9), dead))
    }

    @Test
    fun nobodyIsWaitedForOnceTheyAreDone() {
        val state = game("2C 3C 4C 5C 6C", players = 2)
        val done = state.copy(hands = listOf(Hand(state.delve(a).copy(health = 0)), state.hands[b.index]))

        assertNull(Scoundrel.outcome(done))
        assertEquals(setOf(b), Scoundrel.waitingOn(done, setOf(a, b)))
    }

    @Test
    fun whatAPlayerHasNotTurnedUpYetLiesFaceDownOnTheTableOfAnother() {
        val apart = game("2C 3D 4S 5H 6S 7S 8S 9S", players = 2).entering(b).wielding("3D", "4S", seat = b)
        val looking = apart.making(Move.Point(b))

        assertEquals(listOf(null), looking.shown(room(b, 0))?.pieces)
        assertEquals(listOf(null, null), looking.shown(weapon(b))?.pieces)
        assertNull("What it slays would tell", looking.shown(PileId("limit", b)))
        assertEquals(cards("3D 4S"), looking.making(backToYours).entering().making(Move.Point(b)).shown(weapon(b))?.pieces)
    }

    @Test
    fun whatACardDidToTheHealthGoesFromItsPlaceToTheDie() {
        val hit = met("JC 5D 3S 4S").wielding("5D", "JC")
        val health = checkNotNull(hit.shown(PileId("health", a)))

        assertEquals("−6", hit.shown(room(a, 0))?.tally)
        assertEquals(listOf(room(a, 0)), health.sources)
        assertEquals("14", (health.pieces.single() as OddDie).face)
        assertEquals(Notice("The jack hits you for 11 − 5 = 6"), Scoundrel.view(hit, a).notice)
    }

    @Test
    fun aSignBesideTheWeaponSaysWhatItStillSlays() {
        val fresh = met("5D JC 2S 4S").wielding("5D")
        val used = fresh.wielding("JC")
        fun ScoundrelState.sign() = (shown(PileId("limit", a))?.pieces?.single() as Panel).words

        assertNull(met("5D").shown(PileId("limit", a)))
        assertEquals(listOf("any", "under J", "no more"), listOf(fresh, used, used.wielding("2S")).map { it.sign() })
        assertEquals("up to J", used.copy(rules = Rules.DEFAULT.with(equalOption, true)).sign())
    }

    @Test
    fun aPlayerIsCheeredOnceTheyMakeIt() {
        val out = met("7H").discarding("7H")

        assertEquals(Notice("You made it through with 20 + 7!", sound = Sound.CHEER), Scoundrel.view(out, a).notice)
        assertEquals(listOf(Fact("Score", "27", setOf(a)), Fact("Made it", seats = setOf(a))), Scoundrel.view(out, a).facts)
    }

    @Test
    fun aGameIsToldByWhatWasSlainAndHowManyRoomsWereAvoided() {
        val state = met("5D 9S 3S 2C", Delve(cards("3D 2S 4H 6H")))
        fun next(left: Int) = a to Scoundrel.entering(a, left)
        fun face(slot: Int, to: PileId) = a to Move.Play(room(a, slot), listOf(0), to)

        val results = Scoundrel.results(
            state, players = 1,
            a to avoid,
            next(8), face(0, weapon(a)), face(1, weapon(a)), face(2, discards(a)),
            next(4), face(0, weapon(a)), face(1, weapon(a)), face(2, weapon(a)),
            next(1), face(0, discards(a)), face(3, discards(a)),
        )

        assertEquals(listOf(3), results.line("Slain by weapon"))
        assertEquals(listOf(1), results.line("Fought barehanded"))
        assertEquals(listOf(2), results.line("Most slain by one weapon"))
        assertEquals(listOf(1), results.line("Rooms avoided"))
    }

    @Test
    fun whoeverNeverHadAWeaponSlewNothingWithOne() {
        val results = Scoundrel.results(met("AC KC"), players = 1, *listOf(0, 1).map { a to Move.Play(room(a, it), listOf(0), discards(a)) }.toTypedArray())

        assertNull("Shown where someone has more than none", results.line("Most slain by one weapon"))
    }
}
