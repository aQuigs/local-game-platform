package com.sqftware.gamenight.games.eelsandescalators

import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.settled
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Seat a is in turn, and b and c come after them. */
class EelsTest {
    private val a = Seat(0)
    private val b = Seat(1)
    private val c = Seat(2)

    private val showMode = Rules.DEFAULT.with(EelsAndEscalators.show, true)

    /** Players on these [spaces], with [laid] on the board and what seat a rolled, if anything. None has a character left to use but those of [sailors]. Each of the [hands] is by its seat, and the last card of a pack is drawn first. */
    private fun table(
        vararg spaces: Int,
        laid: List<Laid> = emptyList(),
        rolled: Throw? = null,
        hands: Map<Seat, List<Card>> = emptyMap(),
        sailors: Map<Seat, Sailor> = emptyMap(),
        packs: List<Card> = emptyList(),
        rules: Rules = Rules.DEFAULT,
    ) = EelsState(
        rules, seed = 3, spaces.mapIndexed { index, space -> Player(space, hands[Seat(index)].orEmpty().map(::Copy), sailors[Seat(index)] ?: Sailor.PEARL.takeIf { !rules[EelsAndEscalators.show] }, hasUsed = Seat(index) !in sailors) },
        Turn(a, if (rolled == null) Phase.BEFORE else Phase.ROLLED, throws = listOfNotNull(rolled)), first = a, toLay = emptyList(), laid = laid,
        packs = Pack.entries.associateWith { pack -> packs.filter { it.pack == pack }.map { Copy(it, 1) } }, sailors = listOf(Sailor.LARRY, Sailor.GARY), dice = rolled,
    )

    /** Without what comes of it by itself. */
    private fun EelsState.does(seat: Seat, act: Act): EelsState {
        assertTrue("$seat may $act: ${may(seat)}", act in may(seat))

        return makes(Answer(seat, act))
    }

    private fun EelsState.act(seat: Seat, act: Act): EelsState = EelsAndEscalators.settled(does(seat, act))
    private fun EelsState.goes(seat: Seat, space: Int) = act(seat, Act.Goes(seat, space))
    private fun EelsState.plays(seat: Seat, card: Card, on: Seat? = null) = act(seat, Act.Plays(this[seat].hand.first { it.card == card }, on))
    private fun EelsState.goals(seat: Seat) = may(seat).filterIsInstance<Act.Goes>().map { it.space }.toSet()
    private val EelsState.spaces get() = players.map { it.space }

    private val escalator = Laid(Ride.FIRST_ESCALATOR, 3, 14)
    private val another = Laid(Ride.SECOND_ESCALATOR, 15, 29)
    private val third = Laid(Ride.THIRD_ESCALATOR, 30, 37)
    private val eel = Laid(Ride.FIRST_EEL, 16, 6)
    private val anotherEel = Laid(Ride.SECOND_EEL, 7, 3)

    // The board

    @Test
    fun `every piece lies with both ends on squares and its entry on the side it is entered from`() {
        for (laid in listOf(escalator, another, third, eel, anotherEel)) assertTrue("$laid", laid.exit in laid.ride.exits(laid.entry))
        assertEquals(SQUARES.toList(), Ride.YOU_LOSE.squares)
        assertTrue(Ride.entries.filter { it.isEel && it != Ride.YOU_LOSE }.all { eel -> eel.squares.all { from -> eel.exits(from).all { it < from } } })
        assertTrue(Ride.entries.filter { !it.isEel }.all { escalator -> escalator.squares.all { from -> escalator.exits(from).all { it > from } } })
    }

    @Test
    fun `the You Lose Eel comes first, on the first row, and no other eel nearer to START`() {
        val dealt = EelsAndEscalators.start(3, Rules.DEFAULT, seed = 1)
        val first = dealt.active
        assertEquals((1..10).map { Act.Lays(Ride.YOU_LOSE, it) }, dealt.acts(first))

        val laid = dealt.does(Answer(first, Act.Lays(Ride.YOU_LOSE, 9)))
        assertTrue(laid.isLaying)
        val next = laid.may(laid.waitsFor.single())
        val moved = if (laid.asked != null) laid.after(Answer(first, DONE)) else laid
        assertTrue("$next", moved.toLay.first() == Ride.FIRST_ESCALATOR)
        val escalated = moved.does(Answer(moved.active, Act.Lays(Ride.FIRST_ESCALATOR, 20))).run { after(Answer(active, DONE)) }
        assertEquals("whoever lays an Escalator lays an Eel too", moved.active, escalated.active)
        assertTrue(escalated.acts(escalated.active).all { (it as Act.Lays).square > 9 })
    }

    @Test
    fun `a piece can be turned until its player is done, or moved again`() {
        val dealt = EelsAndEscalators.start(2, showMode.with(EelsAndEscalators.youLose, false), seed = 1).copy(toLay = listOf(Ride.FIRST_ESCALATOR, Ride.FIRST_EEL))
        val seat = dealt.active
        val laid = dealt.does(seat, Act.Lays(Ride.FIRST_ESCALATOR, 3))
        val turned = laid.does(seat, Act.Lays(Ride.FIRST_ESCALATOR, 14))

        assertEquals(Laid(Ride.FIRST_ESCALATOR, 3, 14), turned.laid.single())
        assertEquals(dealt.toLay, turned.toLay)
        assertEquals(listOf(Ride.FIRST_EEL), turned.does(seat, DONE).toLay)
        assertEquals(emptyList<Laid>(), turned.does(seat, BACK).laid)
    }

    @Test
    fun `once all is laid, everyone has a character and whoever goes first rolls`() {
        val dealt = EelsAndEscalators.start(4, Rules.DEFAULT, seed = 1)
        val over = generateSequence(dealt) { table -> table.may(table.waitsFor.single()).let { table.does(table.waitsFor.single(), if (DONE in it) DONE else it.first()) } }.first { it.toLay.isEmpty() }

        assertEquals(7, over.laid.size)
        assertEquals(4, over.players.mapNotNull { it.sailor }.toSet().size)
        assertEquals(Turn(over.first), over.turn)
    }

    // The dice

    @Test
    fun `two numbers go ahead or back by their sum, and only ahead in Show Mode`() {
        val five = Throw(Face.TWO, Face.THREE)

        assertEquals(setOf(15, 5), table(10, 0, rolled = five).goals(a))
        assertEquals(setOf(5), table(0, 0, rolled = five).goals(a))
        assertEquals(setOf(15), table(10, 0, rolled = five, rules = showMode).goals(a))
    }

    @Test
    fun `a picture with a number is that many, or one space toward the nearest of its kind`() {
        val rolled = Throw(Face.EEL, Face.TWO)

        assertEquals(setOf(12, 8, 11), table(10, 0, laid = listOf(escalator, Laid(Ride.FIRST_EEL, 14, 4)), rolled = rolled).goals(a))
        assertEquals("as near either way", setOf(12, 8, 11, 9), table(10, 0, laid = listOf(Laid(Ride.FIRST_EEL, 14, 4), Laid(Ride.SECOND_EEL, 6, 2)), rolled = rolled).goals(a))
    }

    @Test
    fun `two alike go to the nearest of those and ride it`() {
        val laid = listOf(escalator, another, eel)

        assertEquals(setOf(3), table(5, 0, laid = laid, rolled = Throw.TWO_ESCALATORS).goals(a))
        assertEquals(listOf(14, 0), table(5, 0, laid = laid, rolled = Throw.TWO_ESCALATORS).goes(a, 3).spaces)
        assertEquals(listOf(6, 0), table(5, 0, laid = laid, rolled = Throw.TWO_EELS).goes(a, 16).spaces)
    }

    @Test
    fun `an Eel and an Escalator draw a card and go one space, or nowhere in Show Mode`() {
        val mixed = Throw(Face.EEL, Face.ESCALATOR)

        assertEquals(setOf(11, 9), table(10, 0, rolled = mixed).goals(a))
        assertTrue(STAY in table(10, 0, rolled = mixed).may(a))
        assertEquals(listOf(STAY), table(10, 0, rolled = mixed, rules = showMode).may(a))
    }

    // Riding

    @Test
    fun `only the end that a piece is entered at takes anyone along`() {
        val laid = listOf(escalator, eel)
        val two = Throw(Face.ONE, Face.ONE)

        assertEquals(14, table(1, 0, laid = laid, rolled = two).goes(a, 3)[a].space)
        assertEquals(6, table(14, 0, laid = laid, rolled = two).goes(a, 16)[a].space)
        assertEquals(6, table(4, 0, laid = laid, rolled = two).goes(a, 6)[a].space)
        assertEquals(14, table(12, 0, laid = laid, rolled = two).goes(a, 14)[a].space)
    }

    @Test
    fun `whoever stops at the You Lose Eel is out, and comes back with another character for two pictures`() {
        val out = table(2, 9, laid = listOf(Laid(Ride.YOU_LOSE, 4)), rolled = Throw(Face.ONE, Face.ONE)).goes(a, 4)
        assertTrue(out[a].isOut)
        assertEquals(b, out.active)
        assertFalse(a in out.playing())

        val later = out.copy(turn = Turn(a))
        val rolls = (1L..40L).map { later.copy(seed = it).act(a, Act.Rolls) }
        for (rolled in rolls) assertEquals("${rolled.dice}", rolled.dice!!.hasNumber, rolled[a].isOut)
        val back = rolls.first { !it[a].isOut }
        assertEquals(START, back[a].space)
        assertEquals(Sailor.LARRY, back[a].sailor)
        assertFalse(back[a].hasUsed)
        assertEquals("that was the turn", b, back.active)
    }

    @Test
    fun `without cards, the last one left wins`() {
        val over = table(2, 9, laid = listOf(Laid(Ride.YOU_LOSE, 4)), rolled = Throw(Face.ONE, Face.ONE), rules = showMode).goes(a, 4)

        assertEquals(b, over.winner)
        assertEquals(listOf(setOf(b), setOf(a)), EelsAndEscalators.outcome(over)!!.places)
    }

    @Test
    fun `without cards, whoever is out is passed over`() {
        val over = table(2, 9, 9, rolled = Throw(Face.ONE, Face.ONE), rules = showMode).with(b) { copy(isOut = true) }.goes(a, 4)

        assertEquals(c, over.active)
    }

    @Test
    fun `FINISH takes no exact number, but for the house rule`() {
        val five = Throw(Face.TWO, Face.THREE)

        assertEquals(a, table(50, 0, rolled = five).goes(a, FINISH).winner)
        assertEquals(setOf(45), table(50, 0, rolled = five, rules = Rules.DEFAULT.with(EelsAndEscalators.exact, true)).goals(a))
        assertEquals(setOf(FINISH, 43), table(48, 0, rolled = five, rules = Rules.DEFAULT.with(EelsAndEscalators.exact, true)).goals(a))

        val buddy = InForce(Copy(Card.BUBBLE_BUDDY), b, during = b)
        assertEquals("nor does a card", setOf(45), table(20, 50, rolled = five, rules = Rules.DEFAULT.with(EelsAndEscalators.exact, true)).copy(inForce = listOf(buddy)).goes(a, 25).goals(b))
    }

    @Test
    fun `three Escalators in a row win by the house rule alone`() {
        val laid = listOf(escalator, another, third)
        fun ridden(rules: Rules) = table(2, 0, laid = laid, rolled = Throw(Face.ONE, Face.TWO), rules = rules).with(a) { copy(climbs = 2, hasClimbed = true, space = 0) }.goes(a, 3)

        assertEquals(a, ridden(Rules.DEFAULT.with(EelsAndEscalators.threes, true)).winner)
        assertNull(ridden(Rules.DEFAULT).winner)
    }

    // Cards

    @Test
    fun `where someone comes to rest they draw for what is printed there, and everyone draws after a round`() {
        val packs = listOf(Card.ONE_EEL, Card.RIDE_THE_NEAREST, Card.VISIT, Card.ONE_SPACE, Card.TWO_LESS, Card.RIDE_UP)
        fun rested(on: Int) = table(on - 2, 0, 0, rolled = Throw(Face.ONE, Face.ONE), packs = packs).goes(a, on)[a].hand.map { it.card }

        assertEquals(listOf(Card.ONE_EEL), rested(13))
        assertEquals(listOf(Card.RIDE_THE_NEAREST), rested(12))
        assertEquals(listOf(Card.RIDE_UP), rested(16))
        assertEquals(emptyList<Card>(), rested(15))

        val round = EelsAndEscalators.settled(table(0, 0, 0, packs = packs).copy(turn = Turn(c, Phase.AFTER)))
        assertEquals(listOf(Card.RIDE_UP, Card.TWO_LESS, Card.ONE_SPACE), round.players.map { it.hand.single().card })
    }

    @Test
    fun `an eleventh card has to go, and its player picks which`() {
        val full = table(11, 0, rolled = Throw(Face.ONE, Face.ONE), hands = mapOf(a to List(10) { Card.BUBBLE_BUDDY }), packs = listOf(Card.ONE_EEL)).goes(a, 13)
        assertEquals(11, full.may(a).size)

        val left = full.act(a, Act.Discards(Copy(Card.ONE_EEL, 1)))
        assertEquals(List(10) { Card.BUBBLE_BUDDY }, left[a].hand.map { it.card })
    }

    @Test
    fun `one card may be played in a player's own turn, and any number in those of others`() {
        val hands = mapOf(a to listOf(Card.ONE_SPACE, Card.BOATING_SCHOOL), b to listOf(Card.ONE_SPACE, Card.ONE_SPACE))
        val played = table(10, 10, hands = hands).plays(a, Card.BOATING_SCHOOL)

        assertEquals(listOf(Act.Rolls), played.may(a))
        val one = played.plays(b, Card.ONE_SPACE).goes(b, 11)
        assertEquals(12, one.plays(b, Card.ONE_SPACE).goes(b, 12)[b].space)
    }

    @Test
    fun `three more or less count on the next number alone`() {
        val more = table(10, 0, rolled = Throw(Face.ONE, Face.ONE), hands = mapOf(a to listOf(Card.BOATING_SCHOOL))).plays(a, Card.BOATING_SCHOOL)
        assertEquals(setOf(15, 5), more.goals(a))
        assertEquals(0, more.goes(a, 15)[a].extra)

        val less = table(10, 0, rolled = Throw(Face.ONE, Face.ONE), hands = mapOf(b to listOf(Card.LITTER_BOX))).plays(b, Card.LITTER_BOX, on = a).act(a, OKAY)
        assertEquals(emptySet<Int>(), less.goals(a))
        assertEquals(listOf(STAY), less.may(a))
        assertEquals("and are used up by staying", 0, less.act(a, STAY)[a].extra)
    }

    @Test
    fun `a card that harms someone waits for them, and HIYA blocks it`() {
        val laid = listOf(eel)
        val played = table(20, 0, laid = laid, hands = mapOf(a to listOf(Card.DOWN_THE_NEAREST), b to emptyList())).with(b) { copy(space = 15) }.plays(a, Card.DOWN_THE_NEAREST, on = b)
        assertEquals(setOf(b), played.waitsFor)
        assertEquals(listOf(OKAY), played.may(b))
        assertEquals(6, played.act(b, OKAY)[b].space)

        val blocking = table(20, 15, laid = laid, hands = mapOf(a to listOf(Card.DOWN_THE_NEAREST), b to listOf(Card.HIYA))).plays(a, Card.DOWN_THE_NEAREST, on = b)
        val blocked = blocking.act(b, Act.Plays(Copy(Card.HIYA)))
        assertEquals(15, blocked[b].space)
        assertEquals(emptyList<Copy>(), blocked[b].hand)
    }

    @Test
    fun `whoever is asked about a card in time, it happens to if they are silent`() {
        val played = table(20, 15, laid = listOf(eel), hands = mapOf(a to listOf(Card.DOWN_THE_NEAREST), b to listOf(Card.HIYA))).plays(a, Card.DOWN_THE_NEAREST, on = b)

        assertEquals(6, EelsAndEscalators.settled(EelsAndEscalators.timeUp(played))[b].space)
    }

    @Test
    fun `silence leaves an Eel that is to be moved where it lies`() {
        val moving = table(20, 0, laid = listOf(eel, anotherEel), hands = mapOf(b to listOf(Card.ONE_EEL))).plays(b, Card.ONE_EEL)
        val silent = generateSequence(moving) { if (it.asked == null) null else EelsAndEscalators.settled(EelsAndEscalators.timeUp(it)) }.take(5).last()

        assertNull(silent.asked)
        assertEquals(moving.laid, silent.laid)
    }

    @Test
    fun `those asked about one card answer it each on their own`() {
        val asked = table(20, 15, 9, hands = mapOf(a to listOf(Card.PLANKTONS_REVENGE), c to listOf(Card.HIYA))).plays(a, Card.PLANKTONS_REVENGE)
        fun EelsState.prompts(seat: Seat) = EelsAndEscalators.choices(this, seat).map { it.prompt }.toSet()

        assertEquals(asked.prompts(c), asked.act(b, OKAY).prompts(c))
    }

    @Test
    fun `those asked the same one after another have all of the time each`() {
        val first = table(14, 0, 9, rolled = Throw(Face.ONE, Face.ONE), laid = listOf(anotherEel), packs = listOf(Card.EELS_FOR_THE_REST)).goes(a, 16)
        val second = first.act(b, NO)

        assertEquals(listOf(setOf(b), setOf(c)), listOf(first, second).map { it.waitsFor })
        assertNotNull(EelsAndEscalators.timer(second))
        assertNotEquals(EelsAndEscalators.timerFrom(first), EelsAndEscalators.timerFrom(second))
    }

    @Test
    fun `whoever a card could still knock out is asked`() {
        val laid = listOf(Laid(Ride.FIRST_EEL, 24, 20), Laid(Ride.YOU_LOSE, 21))
        val two = table(30, 19, laid = laid, hands = mapOf(a to listOf(Card.TOUGH_LUCK), b to listOf(Card.HIYA))).plays(a, Card.TOUGH_LUCK, on = b)
        assertEquals(setOf(b), two.waitsFor)
        assertTrue(two.act(b, OKAY)[b].isOut)

        val swap = table(21, 5, laid = laid, hands = mapOf(a to listOf(Card.SWAP_PLACES))).plays(a, Card.SWAP_PLACES, on = b)
        assertEquals(setOf(b), swap.waitsFor)
    }

    @Test
    fun `Patrick sends a card on, to whoever played it as well`() {
        val played = table(20, 15, 18, laid = listOf(eel), hands = mapOf(a to listOf(Card.DOWN_THE_NEAREST)), sailors = mapOf(b to Sailor.PATRICK)).plays(a, Card.DOWN_THE_NEAREST, on = b)
        assertEquals(setOf(Act.Uses(a), Act.Uses(c), OKAY), played.may(b).toSet())

        val sent = played.act(b, Act.Uses(a))
        assertEquals(listOf(6, 15, 18), sent.spaces)
        assertTrue(sent[b].hasUsed)
        assertEquals("the third is asked as well", setOf(c), played.act(b, Act.Uses(c)).waitsFor)
    }

    @Test
    fun `what Patrick sends on happens to them as it would have to Patrick`() {
        val patrick = mapOf(b to Sailor.PATRICK)
        val under = table(20, 31, 9, laid = listOf(eel), hands = mapOf(a to listOf(Card.EEL_UNDER)), sailors = patrick).plays(a, Card.EEL_UNDER, on = b).act(a, DONE)
        val slid = under.act(b, Act.Uses(c)).act(c, OKAY)
        assertEquals(listOf(20, 31, slid.laid.single().exit), slid.spaces)

        val swap = table(16, 20, hands = mapOf(a to listOf(Card.SWAP_PLACES)), sailors = patrick, packs = listOf(Card.ONE_SPACE, Card.VISIT)).plays(a, Card.SWAP_PLACES, on = b).act(b, Act.Uses(a))
        assertEquals(listOf(16, 20), swap.spaces)
        assertEquals(emptyList<Copy>(), swap[a].hand)
    }

    @Test
    fun `whoever is struck already is not asked again when it is sent on to them`() {
        val asked = table(20, 15, 9, hands = mapOf(a to listOf(Card.PLANKTONS_REVENGE), c to listOf(Card.HIYA)), sailors = mapOf(b to Sailor.PATRICK)).plays(a, Card.PLANKTONS_REVENGE)
        val sent = asked.act(c, OKAY).act(b, Act.Uses(c))

        assertNull(sent.asked)
        assertEquals(listOf(0, 15, 0), sent.spaces)
    }

    @Test
    fun `two alike leave those with cards a moment to turn them over`() {
        val rolled = generateSequence(1L) { it + 1 }.map { table(10, 0, laid = listOf(escalator, eel), hands = mapOf(b to listOf(Card.EELS_TO_ESCALATORS), c to emptyList())).copy(seed = it).does(a, Act.Rolls) }
            .map { rolled -> EelsAndEscalators.onward(rolled)!! }.first { it.dice == Throw.TWO_EELS && it.asked != null }
        assertTrue(EelsAndEscalators.canBeStopped(rolled))

        val turned = rolled.act(b, Act.Plays(Copy(Card.EELS_TO_ESCALATORS)))
        assertEquals(Throw.TWO_ESCALATORS, turned.dice)
        assertEquals(setOf(3), turned.goals(a))
        assertEquals("unless nobody does", setOf(16), EelsAndEscalators.settled(rolled).goals(a))
        val waiting = rolled.does(b, WAIT)
        assertEquals(setOf(b), waiting.waitsFor)
        assertEquals(setOf(16), waiting.act(b, OKAY).goals(a))
    }

    @Test
    fun `an Eel put to sleep and Escalators out of service take nobody along for a round`() {
        val two = Throw(Face.ONE, Face.ONE)
        val asleep = table(14, 0, laid = listOf(eel, escalator), rolled = two, hands = mapOf(b to listOf(Card.SWEET_VICTORY))).plays(b, Card.SWEET_VICTORY)
        assertEquals(16, asleep.goes(a, 16)[a].space)

        val out = table(1, 0, laid = listOf(escalator), rolled = two, hands = mapOf(a to listOf(Card.OUT_OF_SERVICE))).plays(a, Card.OUT_OF_SERVICE).goes(a, 3)
        assertEquals(3, out[a].space)
        assertEquals(1, out.inForce.size)
        assertEquals(0, EelsAndEscalators.settled(out.copy(turn = Turn(b, Phase.AFTER))).inForce.size)

        val later = table(20, 0, 0, laid = listOf(escalator), hands = mapOf(b to listOf(Card.OUT_OF_SERVICE))).plays(b, Card.OUT_OF_SERVICE).copy(turn = Turn(a, Phase.AFTER))
        assertEquals("through the turn of whoever played it", 1, EelsAndEscalators.settled(later).inForce.size)
        assertEquals("and that of the third", 1, EelsAndEscalators.settled(later.copy(turn = Turn(b, Phase.AFTER))).inForce.size)
        assertEquals("until the turn it was played in is around again", 0, EelsAndEscalators.settled(later.copy(turn = Turn(c, Phase.AFTER))).inForce.size)
    }

    @Test
    fun `a lost Eel is back once anyone rolls two Eels and has moved`() {
        val gone = table(20, 0, laid = listOf(eel, anotherEel), hands = mapOf(b to listOf(Card.LOST_EEL))).plays(b, Card.LOST_EEL).act(b, Act.Picks(Ride.FIRST_EEL))
        assertEquals(listOf(Ride.SECOND_EEL), gone.laid.map { it.ride })

        val moved = gone.copy(dice = Throw.TWO_EELS, turn = Turn(a, Phase.ROLLED, throws = listOf(Throw.TWO_EELS))).goes(a, 7)
        assertEquals(3, moved[a].space)
        val back = moved.act(a, Act.Lays(Ride.FIRST_EEL, 30)).act(a, DONE)
        assertEquals(30, back.laid.first { it.ride == Ride.FIRST_EEL }.entry)
        assertEquals(0, back.inForce.size)
    }

    @Test
    fun `Mrs Krabs's heart has whoever a card is played on draw two`() {
        val heart = InForce(Copy(Card.POOR_OLD_HEART), c, during = c)
        val played = table(20, 15, hands = mapOf(a to listOf(Card.TWO_LESS)), packs = listOf(Card.ONE_SPACE, Card.VISIT, Card.RIDE_UP)).copy(inForce = listOf(heart)).plays(a, Card.TWO_LESS, on = b).act(b, OKAY)

        assertEquals(listOf(Card.RIDE_UP, Card.VISIT), played[b].hand.map { it.card })
        assertEquals(0, played.inForce.size)
    }

    @Test
    fun `everyone goes back to START for Plankton but whoever blocks it`() {
        val asked = table(20, 15, 9, hands = mapOf(a to listOf(Card.PLANKTONS_REVENGE), c to listOf(Card.HIYA))).plays(a, Card.PLANKTONS_REVENGE)
        assertEquals(setOf(b, c), asked.waitsFor)

        assertEquals(listOf(0, 0, 9), asked.act(c, Act.Plays(Copy(Card.HIYA))).act(b, OKAY).spaces)
    }

    @Test
    fun `an Eel put under someone takes them down`() {
        val played = table(20, 31, laid = listOf(eel), hands = mapOf(a to listOf(Card.EEL_UNDER))).plays(a, Card.EEL_UNDER, on = b)
        val laid = EelsAndEscalators.settled(played.does(a, DONE))

        assertEquals(31, laid.laid.single().entry)
        assertEquals(laid.laid.single().exit, laid.act(b, OKAY)[b].space)
    }

    @Test
    fun `all of a kind move so many spaces along together`() {
        val moved = table(20, 0, laid = listOf(escalator, another, eel), hands = mapOf(a to listOf(Card.ESCALATORS_BY_TWO))).plays(a, Card.ESCALATORS_BY_TWO).act(a, FORWARD)

        assertEquals(listOf(5, 17, 16), moved.laid.map { it.entry })
    }

    @Test
    fun `Bubble Buddy moves along with the others, either way, for a round`() {
        val buddy = InForce(Copy(Card.BUBBLE_BUDDY), b, during = b)
        val moved = table(20, 30, rolled = Throw(Face.ONE, Face.TWO)).copy(inForce = listOf(buddy)).goes(a, 23)

        assertEquals(setOf(33, 27), moved.goals(b))
        assertEquals(27, moved.goes(b, 27)[b].space)
        assertEquals(30, moved.act(b, STAY)[b].space)
    }

    @Test
    fun `any Escalator that is passed may be taken for a round, either way, while they run`() {
        val passing = InForce(Copy(Card.PASSING_BY), b, during = b)
        val passed = table(16, 0, laid = listOf(escalator, another, Laid(Ride.THIRD_ESCALATOR, 18, 26)), rolled = Throw(Face.ONE, Face.TWO)).copy(inForce = listOf(passing))
        assertEquals(setOf(19, 13, 15, 18), passed.goals(a))

        val service = InForce(Copy(Card.OUT_OF_SERVICE), b, during = b)
        assertEquals(setOf(19, 13), passed.copy(inForce = listOf(passing, service)).goals(a))
    }

    @Test
    fun `another turn comes right after this one`() {
        val again = table(20, 30, hands = mapOf(a to listOf(Card.JELLYFISH_JAM))).plays(a, Card.JELLYFISH_JAM).copy(turn = Turn(a, Phase.AFTER, hasPlayed = true), dice = Throw(Face.ONE, Face.ONE))

        assertEquals(Turn(a), EelsAndEscalators.settled(again).turn)
    }

    // Characters

    @Test
    fun `a power works once`() {
        val pearl = table(20, 30, rolled = Throw(Face.ONE, Face.TWO), sailors = mapOf(a to Sailor.SPONGEBOB), laid = listOf(escalator)).act(a, Act.Uses())

        assertEquals(Throw.TWO_ESCALATORS, pearl.dice)
        assertEquals(setOf(3), pearl.goals(a))
        assertFalse(Act.Uses() in pearl.may(a))
    }

    @Test
    fun `Pearl rolls again up to ten times and picks any of it`() {
        var rolled = table(20, 30, rolled = Throw(Face.THREE, Face.THREE), sailors = mapOf(a to Sailor.PEARL))
        var times = 0
        while (Act.Uses() in rolled.may(a) && rolled.winner == null) {
            rolled = rolled.act(a, Act.Uses())
            times++
        }

        assertEquals(10, times)
        assertEquals(11, rolled.turn.throws.size)
        assertTrue(rolled.goals(a).containsAll(setOf(26, 14)))
    }

    @Test
    fun `Sandy kicks whoever she lands on back, and Jellyfish and a card stop whoever was passed`() {
        val two = Throw(Face.ONE, Face.ONE)
        val sandy = table(20, 22, rolled = two, sailors = mapOf(a to Sailor.SANDY)).goes(a, 22).act(a, Act.Uses(b)).act(b, OKAY)
        assertEquals(listOf(22, 0), sandy.spaces)

        val jellyfish = table(20, 21, 9, rolled = two, sailors = mapOf(a to Sailor.JELLYFISH)).goes(a, 22)
        assertEquals(listOf(Act.Uses(b)), jellyfish.may(a) - Act.EndsTurn)
        assertEquals("b misses the next turn", c, jellyfish.act(a, Act.Uses(b)).act(b, OKAY).active)
    }

    @Test
    fun `Gary rides the next two Escalators after an Eel`() {
        val slid = table(14, 0, laid = listOf(eel, escalator, another), rolled = Throw(Face.ONE, Face.ONE), sailors = mapOf(a to Sailor.GARY)).goes(a, 16)

        assertEquals(29, slid.act(a, Act.Uses())[a].space)
        assertEquals(6, slid.act(a, NO)[a].space)
    }

    @Test
    fun `a card is drawn once for where a move ends, and never for where it began`() {
        val packs = listOf(Card.ALL_RIDE, Card.EACH_ESCALATOR, Card.VISIT, Card.ONE_SPACE)
        val gary = table(14, 0, laid = listOf(eel, escalator, Laid(Ride.SECOND_ESCALATOR, 15, 24)), rolled = Throw(Face.ONE, Face.ONE), sailors = mapOf(a to Sailor.GARY), packs = packs).goes(a, 16).act(a, Act.Uses())
        assertEquals(24, gary[a].space)
        assertEquals(1, gary[a].hand.size)

        val service = InForce(Copy(Card.OUT_OF_SERVICE), b, during = b)
        val sent = table(16, 0, laid = listOf(escalator), hands = mapOf(a to listOf(Card.WOOOO)), packs = packs).copy(inForce = listOf(service)).plays(a, Card.WOOOO, on = a)
        assertEquals(16, sent[a].space)
        assertEquals(emptyList<Copy>(), sent[a].hand)
    }

    @Test
    fun `Mrs Puff slides up, and Larry brings an Escalator along`() {
        val puff = table(5, 0, laid = listOf(eel), rolled = Throw.TWO_EELS, sailors = mapOf(a to Sailor.PUFF)).act(a, Act.Uses())
        assertEquals(16, puff[a].space)

        val larry = table(20, 0, laid = listOf(escalator), rolled = Throw(Face.ONE, Face.TWO), sailors = mapOf(a to Sailor.LARRY)).goes(a, 23).act(a, Act.Uses())
        assertEquals(23, larry.laid.single().entry)
        assertEquals(larry.laid.single().exit, larry.act(a, DONE)[a].space)
    }

    @Test
    fun `Mr Krabs draws from every deck for his next card, whoever's turn it is`() {
        val krabs = table(20, 11, sailors = mapOf(b to Sailor.KRABS), packs = listOf(Card.ONE_EEL, Card.RIDE_THE_NEAREST, Card.VISIT)).act(b, Act.Uses())
        assertNull(krabs.asked)
        assertEquals(setOf(a), krabs.waitsFor)

        val drawn = EelsAndEscalators.settled(krabs.copy(turn = Turn(b, Phase.ROLLED, throws = listOf(Throw(Face.ONE, Face.ONE))), dice = Throw(Face.ONE, Face.ONE))).goes(b, 13)
        assertEquals(setOf(Card.ONE_EEL, Card.RIDE_THE_NEAREST, Card.VISIT), drawn[b].hand.map { it.card }.toSet())
    }

    @Test
    fun `the packs are as large as the box has them, and twice that past six players`() {
        assertEquals(listOf(54, 26, 26), Pack.entries.map { Card.pack(it, 6).size })
        assertEquals(listOf(108, 52, 52), Pack.entries.map { Card.pack(it, 7).toSet().size })
    }
}
