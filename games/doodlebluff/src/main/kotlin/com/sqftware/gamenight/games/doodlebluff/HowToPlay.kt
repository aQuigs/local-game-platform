package com.sqftware.gamenight.games.doodlebluff

import com.sqftware.gamenight.games.doodlebluff.DoodleBluff.FOUND
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.replayed

internal fun lessons(rules: Rules): List<Lesson> = listOf(
    Lesson("Draw odd titles, and fool the others with titles that you make up for their drawings. Whoever has the most points at the end wins."),
    Lesson(
        "Everyone gets an odd title of their own and draws it, all at the same time. You have ${rules[DoodleBluff.timeOption]} seconds. Keep your screen to yourself, and don't write any words. " +
            (if (rules[DoodleBluff.adultOption]) "Half of the titles are for adults only. " else "") +
            "Everyone draws ${if (rules[DoodleBluff.drawingsOption] == 1) "once" else "${rules[DoodleBluff.drawingsOption]} times"}.",
        title = "Drawing",
        shows = own,
    ),
    Lesson("Then everyone looks at one drawing at a time. Unless it's yours, make up a title for it that the others will take for the real one."),
    Lesson(
        "All the titles are mixed with the real one and some that the app adds. Tap the one you think is real. You can't pick your own. " +
            "You get $FOUND points if you find the real title, and whoever drew it gets a point for each player who does. You also get a point for each player who picks the title you made up.",
        title = "Finding the real title",
        shows = picked,
    ),
    Lesson("Tap the heart beside any title you like, except your own. Likes score nothing, but at the end you'll see whose titles had the most."),
)

private val played = checkNotNull(DoodleBluff.replayed(recorded)).map { it.first.match.state }

private val own = Illustration(listOf(played.first().strips()), "One player's title, which only that player sees: “${played.first().prompts.first().title}.”")

private val picked = Illustration(
    listOf(played.last().strips()),
    "Six titles for one drawing. The real one is “${played.last().titles.single { it.isReal }.words},” which one player picked: $FOUND points for that player, and 1 for whoever drew it. Another player picked a title that someone made up, who gets 1 point.",
)

private fun DoodleState.strips() = Scene(TableView(DoodleBluff.view(this, Seat(0)).piles.filter { it.kind == PieceKind.STRIP }))
