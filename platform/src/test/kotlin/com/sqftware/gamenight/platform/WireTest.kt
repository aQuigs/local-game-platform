package com.sqftware.gamenight.platform

import com.sqftware.gamenight.table.Difficulty
import com.sqftware.gamenight.table.GameCategory
import com.sqftware.gamenight.table.Handling
import com.sqftware.gamenight.table.Hold
import com.sqftware.gamenight.table.Length
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.Premove
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Snapshot
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.Timer
import com.sqftware.gamenight.table.outcomeOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import org.junit.Test

/** The messages as they cross a line. A change here is a change every app already out there has to follow. */
class WireTest {
    private val playing = Snapshot(version = 4, TableView(emptyList()), moves = listOf(Move.Say("1"), Move.Say("2")), offeredSince = 3, toAct = setOf(Seat(0)), outcome = null)

    @Test
    fun aGuestIsToldWhereItStandsLikeThis() {
        val seated = FromHost.Seated("War", listOf("Ann", "Bea"), Seat(1), key = "k", match = 3)

        assertEquals("""{"type":"seated","game":"War","players":["Ann","Bea"],"seat":1,"key":"k","match":3}""", seated.written())
        assertEquals(seated, readFromHost(seated.written()))
    }

    @Test
    fun aGuestIsToldWhoIsAwayAndHowToPlayLikeThis() {
        val guide = Guide(listOf("Win."), listOf(HouseRule.Switch("Jokers", on = false), HouseRule.Pick("Rounds", "All")))
        val seated = FromHost.Seated("War", listOf("Ann", "Bea"), Seat(0), key = "k", match = 3, away = setOf(Seat(1)), guide)

        assertEquals(
            """{"type":"seated","game":"War","players":["Ann","Bea"],"seat":0,"key":"k","match":3,"away":[1],"guide":{"howToPlay":["Win."],""" +
                """"rules":[{"type":"switch","label":"Jokers","on":false},{"type":"pick","label":"Rounds","choice":"All"}]}}""",
            seated.written(),
        )
        assertEquals(seated, readFromHost(seated.written()))
    }

    @Test
    fun aGuestIsToldHowTheNightStandsLikeThis() {
        val seated = FromHost.Seated("War", listOf("Ann", "Bea"), Seat(1), key = "k", match = null, standings = listOf(Standing("Ann", Tally(played = 2, won = 1, lost = 1))))

        assertEquals(
            """{"type":"seated","game":"War","players":["Ann","Bea"],"seat":1,"key":"k","match":null,"standings":[{"player":"Ann","tally":{"played":2,"won":1,"lost":1}}]}""",
            seated.written(),
        )
        assertEquals(seated, readFromHost(seated.written()))
    }

    @Test
    fun aGuestIsToldHowTheTableLooksLikeThis() {
        val seated = FromHost.Seated("War", listOf("Ann", "Bea"), Seat(1), key = "k", match = null, look = mapOf("felt" to "BLUE"))

        assertEquals("""{"type":"seated","game":"War","players":["Ann","Bea"],"seat":1,"key":"k","match":null,"look":{"felt":"BLUE"}}""", seated.written())
        assertEquals(seated, readFromHost(seated.written()))
    }

    @Test
    fun aGuestIsToldTheTableHasMovedLikeThis() {
        val seated = FromHost.Seated("War", listOf("Ann", "Bea"), Seat(1), key = "k", match = null, moved = "http://203.0.113.7:1/#gamenight:abc")

        assertEquals("""{"type":"seated","game":"War","players":["Ann","Bea"],"seat":1,"key":"k","match":null,"moved":"http://203.0.113.7:1/#gamenight:abc"}""", seated.written())
        assertEquals(seated, readFromHost(seated.written()))
    }

    @Test
    fun aVoteIsTakenLikeThis() {
        val seated = FromHost.Seated("War", listOf("Ann", "Bea"), Seat(1), key = "k", match = null, ballot = listOf(Candidate("War"), Candidate("Yahtzee", setOf(Seat(0), Seat(1)), PieceKind.DIE, fewest = 2, most = 6, length = Length.SHORT, difficulty = Difficulty.EASY)))

        assertEquals("""{"type":"seated","game":"War","players":["Ann","Bea"],"seat":1,"key":"k","match":null,"ballot":[{"game":"War"},{"game":"Yahtzee","votes":[0,1],"medium":"DIE","fewest":2,"most":6,"length":"SHORT","difficulty":"EASY"}]}""", seated.written())
        assertEquals(seated, readFromHost(seated.written()))
        assertEquals("""{"type":"vote","game":"Golf","isFor":true}""", FromGuest.Vote("Golf", isFor = true).written())
    }

    @Test
    fun everyCategoryOfGamesIsToldByItsMedium() = assertEquals(GameCategory.entries, GameCategory.entries.map { Candidate("War", medium = it.medium).category })

    @Test
    fun theChatCrossesLikeThis() {
        val said = FromHost.Said(listOf(Remark(number = 1, by = "Ann", text = "Hi")))

        assertEquals("""{"type":"said","remarks":[{"number":1,"by":"Ann","text":"Hi"}]}""", said.written())
        assertEquals(said, readFromHost(said.written()))
        assertEquals("""{"type":"say","text":"Hi"}""", FromGuest.Say("Hi").written())
    }

    @Test
    fun aSnapshotCrossesWithEverythingItHolds() {
        val over = playing.copy(moves = emptyList(), toAct = emptySet(), outcome = outcomeOf(listOf(setOf(Seat(1)), setOf(Seat(0), Seat(2))), mapOf(0 to "more points before leftover tiles")))

        assertEquals(
            """{"type":"showing","match":2,"version":4,"offeredSince":3,"toAct":[0],"places":null,"view":{"piles":[]},"moves":[{"type":"say","word":"1"},{"type":"say","word":"2"}]}""",
            playing.showing(match = 2).written(),
        )
        val waiting = playing.copy(moves = emptyList(), premoves = listOf(Premove(Move.Say("1")), Premove(listOf(Move.Say("1"), Move.Say("2")))))

        for (snapshot in listOf(playing, over, waiting, playing.copy(isStudied = true))) {
            assertEquals(snapshot, (readFromHost(snapshot.showing(match = 2).written()) as FromHost.Showing).snapshot())
        }
        assertEquals("but for what its own player has set aside", waiting, (readFromHost(waiting.copy(queued = Premove(Move.Say("1"))).showing(match = 2).written()) as FromHost.Showing).snapshot())
    }

    @Test
    fun aGameThatHoldsCrossesWithItsTimeStandingStill() {
        val held = playing.copy(moves = emptyList(), timer = Timer(3.minutes, TimeSource.Monotonic.markNow() + 2.minutes), hold = Hold(setOf(Seat(1))))
        val counting = playing.copy(moves = emptyList(), hold = Hold(emptySet(), Timer(3.seconds, TimeSource.Monotonic.markNow() + 3.seconds)))

        val written = held.showing(match = 2).written()
        assertTrue(written, written.endsWith(""","hold":{"awaiting":[1]}}"""))
        val shown = (readFromHost(written) as FromHost.Showing).snapshot()
        val end = checkNotNull(shown.timer).end
        val left = -end.elapsedNow()
        assertEquals(held.hold, shown.hold)
        assertTrue("$left", left in 1.minutes..2.minutes && left == -end.elapsedNow())

        val goesOn = checkNotNull((readFromHost(counting.showing(match = 2).written()) as FromHost.Showing).snapshot().hold?.goesOn)
        assertTrue(-goesOn.end.elapsedNow() in 2.seconds..3.seconds)
    }

    @Test
    fun aGuestAsksAndPlaysLikeThis() {
        assertEquals("""{"type":"join","protocol":4,"wire":$TABLE_WIRE,"name":"Bea"}""", FromGuest.Join(PROTOCOL, TABLE_WIRE, "Bea").written())
        assertEquals("""{"type":"play","match":2,"seen":4,"move":{"type":"say","word":"1"}}""", FromGuest.Play(match = 2, seen = 4, Move.Say("1")).written())
        assertEquals("""{"type":"askExample","asked":1}""", FromGuest.AskExample(1).written())
    }

    @Test
    fun anExampleIsPackedSmallerAndReadAsItWas() {
        val example = Example(TableView(emptyList()), listOf("Ann", "Bea"), listOf(ExampleStep(TableView(emptyList()), after = 1_000, said = "Bea plays.")), said = "Everyone is dealt.")

        assertEquals(example, unpackedExample(example.packed()))

        val rolling = example.copy(steps = List(500) { example.steps.single() })
        assertTrue(rolling.packed().length < 1_000)
        assertEquals(rolling, unpackedExample(rolling.packed()))
    }

    @Test
    fun whatIsNotAPackedExampleIsNoneAtAll() {
        for (text in listOf("", "{}", "not base64", packed("no example"), packed("x".repeat(9 * 1024 * 1024)))) {
            assertNull(unpackedExample(text))
        }
    }

    @Test
    fun aRaceIsTimedLikeThis() {
        val snapshot = playing.copy(promptedSince = listOf(2, null))
        val showing = snapshot.showing(match = 2)
        val call = FromHost.Call(match = 2, call = 7, Moment(since = 2, after = 250))

        assertEquals(
            """{"type":"showing","match":2,"version":4,"offeredSince":3,"toAct":[0],"places":null,"view":{"piles":[]},"moves":[{"type":"say","word":"1"},{"type":"say","word":"2"}],"promptedSince":[2,null]}""",
            showing.written(),
        )
        assertEquals(showing, readFromHost(showing.written()))
        assertEquals(
            """{"type":"play","match":2,"seen":4,"move":{"type":"say","word":"1"},"after":240}""",
            FromGuest.Play(match = 2, seen = 4, Move.Say("1"), after = 240).written(),
        )
        assertEquals("""{"type":"call","match":2,"call":7,"upTo":{"since":2,"after":250}}""", call.written())
        assertEquals(FromGuest.Heard(call = 7), readFromGuest("""{"type":"heard","call":7}"""))
    }

    @Test
    fun aHandThatIsPutOtherwiseCrossesLikeThis() {
        val lies = Handling(listOf(7, 5, 6), up = setOf(7), isClosed = true)

        assertEquals("""{"type":"handle","match":2,"handling":{"order":[7,5,6],"up":[7],"isClosed":true}}""", FromGuest.Handle(match = 2, lies).written())
        assertTrue(""""handled":{"0":{"order":[7,5,6],"up":[7],"isClosed":true}}""" in playing.copy(handled = mapOf(Seat(0) to lies)).showing(match = 2).written())
    }

    @Test
    fun aDrawingCrossesLikeThis() {
        assertEquals("""{"type":"draw","match":2,"sketch":5,"from":3,"more":[1001,-1]}""", FromGuest.Draw(match = 2, sketch = 5, from = 3, listOf(1001, -1)).written())
        assertEquals("""{"type":"drawn","sketch":5,"from":3,"more":[1001,-1]}""", FromHost.Drawn(sketch = 5, from = 3, listOf(1001, -1)).written())
    }

    @Test
    fun whatIsSaidInPrivateCrossesLikeThisAsNothingAnOlderAppTakesForTheChat() {
        assertEquals("""{"type":"confide","match":2,"text":"Psst","to":[1]}""", FromGuest.Confide(match = 2, "Psst", setOf(Seat(1))).written())
        assertEquals("""{"type":"confided","confidences":[{"number":1,"by":0,"text":"Psst"}]}""", FromHost.Confided(listOf(Confidence(1, Seat(0), "Psst"))).written())
    }

    @Test
    fun aMessageFromALaterVersionIsReadForWhatThisOneKnows() {
        assertEquals(FromHost.Parted(Parting.ENDED), readFromHost("""{"type":"parted","why":"ENDED","until":"tomorrow"}"""))

        val seated = readFromHost("""{"type":"seated","game":"War","players":["Ann"],"seat":0,"key":"k","match":null,"goal":{"prize":"GLORY","target":20}}""") as FromHost.Seated
        assertEquals(Goal(target = 20), seated.goal)
    }

    @Test
    fun whatIsNotAMessageIsNothing() {
        assertNull(readFromGuest("hello"))
        assertNull(readFromGuest("""{"type":"shuffle"}"""))
        assertNull(readFromHost("""{"type":"parted","why":"BORED"}"""))
    }
}
