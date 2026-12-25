package com.sqftware.gamenight.games.chardee

import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.captioned
import com.sqftware.gamenight.table.part
import com.sqftware.gamenight.table.with

internal fun lessons(rules: Rules): List<Lesson> {
    val table = Chardee.start(players = 4, rules, seed = 0).copy(turn = 0, stage = Stage.Draw)
    val examples = listOf(Task.TRIVIA, Task.FINGERS, Task.DARE).zip(Level.entries) { task, level -> table.dealt.getValue(level).first { it.task == task } }
    val ahead = listOf(Side(table.sides[0].name, won = table.dealt.getValue(Level.MIND).filter { it.task == Task.TRIVIA }.take(2)), Side(table.sides[0].name, passed = 1))
    val penalty = if (rules[Chardee.drinksOption]) "drinks" else "stands on one leg"

    return listOf(
        Lesson(
            "Two teams race along a plank through three levels: Mind, Body and Spirit. Win the cards you need to get past each one. The first team past Spirit wins, and smashes the other team's piece. " +
                "It's the Game of Games, from It's Always Sunny in Philadelphia.",
        ),
        Lesson(
            "Your team draws a card on your turn and does what it says. Most of them you do in the room, where the other team judges you, and some with a finger on your screen. " +
                "Whoever wins the card keeps it. If you fail one that was yours alone, the other team can steal it by doing better.",
            title = "A turn",
            shows = ahead.zip(listOf("Two cards won in Mind", "The third takes a team on to Body. Body and Spirit take only two each")) { side, what ->
                Scene(table.copy(sides = table.sides.with(0, side)).viewOf(Seat(0)).part(0..119, 0..76), what)
            }.captioned(),
        ),
        Lesson(
            "Each level has a deck of its own, with a few chance cards in it that make you do nothing but take what comes." +
                if (rules[Chardee.drinksOption]) " Drink wine in Mind, beer in Body and the hard stuff in Spirit." else "",
            title = "The cards",
            shows = examples.zip(listOf("Mind: trivia, puzzles and artistry", "Body: physical challenges, pain and endurance", "Spirit: emotional battery and public humiliation")) { card, what -> Scene(table.copy(stage = Stage.Steal(card, "")).viewOf(Seat(0)).part(ROOM_ACROSS, 77..129), what) }.captioned(),
        ),
        Lesson(
            "Nobody may ask a question while the clock runs, curse in Body or drop an accent they were given. Cheating is fine, unless you get caught. " +
                "When someone slips, press Time-out, touch what they did and point at them. Their whole team $penalty for five seconds, which in Body the other team counts out as slowly as it likes. Nobody wins by a cheat: if the other team is on Spirit already, the cheats go back a level instead.",
            title = "The Book of Rules",
            shows = listOf(Scene(table.copy(timeOut = TimeOut(Seat(0)), spoken = Spoken(examples.last(), PLACES.keys.take(2)), sides = table.sides.map { it.copy(passed = 1) }).viewOf(Seat(0)).part(ROOM_ACROSS, ROOM_DOWN), "What each one costs")).captioned(),
        ),
        Lesson(
            "One chance card locks your team in the dog kennel. To get out, eat every ingredient of a cake: tap them all, as fast as you can. You have 10 seconds a turn.",
            title = "Jail",
            shows = listOf(Scene(table.copy(stage = Stage.Jail(left = 6), sides = table.sides.with(0, table.sides[0].copy(eaten = listOf(5, 2, 9, 0, 7, 3)))).viewOf(Seat(0)).part(0..119, ROOM_DOWN), "Two of a cake's ingredients are nearly gone, and one is eaten")).captioned(),
        ),
        Lesson(
            "The game lasts ${rules[Chardee.clockOption]} minutes at most. When the buzzer goes, finish the card you are on. Then the team that is further along wins, and if both are on the same level, the black card decides.",
            title = "Time's up",
            shows = listOf(Scene(table.copy(stage = Stage.BlackCard(), left = 0).viewOf(Seat(0)).part(ROOM_ACROSS, ROOM_DOWN), "One team calls heads or tails")).captioned(),
        ),
    )
}

/** Where on the table a card or the Book of Rules lies. */
private val ROOM_ACROSS = 32..119
private val ROOM_DOWN = 77..154
