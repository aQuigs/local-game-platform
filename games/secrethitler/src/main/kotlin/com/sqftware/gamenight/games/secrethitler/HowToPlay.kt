package com.sqftware.gamenight.games.secrethitler

import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Illustration
import com.sqftware.gamenight.table.Lesson
import com.sqftware.gamenight.table.ORDINALS
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.PrintedCard
import com.sqftware.gamenight.table.Rules
import com.sqftware.gamenight.table.Scene
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.captioned
import com.sqftware.gamenight.table.part

internal fun lessons(rules: Rules): List<Lesson> = listOfNotNull(
    Lesson(
        "Most of you are Liberals. The rest are Fascists, and one of those is Hitler. Peek at your cards to see who you are. In each round, everyone elects a President and a Chancellor, and those two pass a policy, which is Liberal or Fascist.",
        shows = listOf(
            Scene(policies(List(Policy.LIBERAL.toWin) { Policy.LIBERAL }), "Five Liberal policies pass, or Hitler is executed: the Liberals win."),
            Scene(policies(List(Policy.FASCIST.toWin) { Policy.FASCIST }), "Six Fascist policies pass: the Fascists win."),
            Scene(policies(List(SecretHitlerState.FOR_HITLER) { Policy.FASCIST }), "Three Fascist policies have passed, and then Hitler is elected Chancellor: the Fascists win.", laid(Deck.WEIMAR, Print.HITLER)),
        ).captioned(),
    ),
    Lesson(
        "Beside Hitler, there is 1 Fascist with 5 or 6 players, 2 with 7 or 8, and 3 with 9 or 10. A peek also marks the players that you know something about. You may say who you are, or lie, but never show your cards.",
        title = "Who knows whom",
        shows = listOf(
            Scene(laid(Deck.WEIMAR, Print.FASCIST_A), "The Fascists see each other and Hitler.", laid(Deck.WEIMAR, Print.FASCIST_B, Print.HITLER)),
            Scene(laid(Deck.WEIMAR, Print.HITLER), "With 5 or 6 players, Hitler sees the one Fascist.", laid(Deck.WEIMAR, Print.FASCIST_A)),
            Scene(laid(Deck.WEIMAR, Print.HITLER), "With 7 players or more, Hitler sees nobody."),
            Scene(laid(Deck.WEIMAR, Print.LIBERAL_A), "The Liberals see nobody."),
        ).captioned(),
    ),
    Lesson(
        "Each round, the next player runs for President. They tap a player to run as Chancellor, talk it over with everyone, and call the vote. Everyone votes, those two as well: Ja is yes, and Nein is no. Once all the votes are in, everyone sees who voted for what. " +
            "The last President and Chancellor to be elected can't run for Chancellor. With five players or fewer left, only the last Chancellor can't. " +
            "Once three Fascist policies have passed, everyone learns whether the new Chancellor is Hitler.",
        title = "The election",
        shows = listOf(3, 2).map { ayes -> elected(ayes) }.captioned(),
    ),
    Lesson(
        "Each time a vote fails, the blue marker moves on. After three in a row, the top policy of the pile passes by itself. It gives nobody a power, and then anyone can run for Chancellor. Whenever a policy passes, the marker goes back to the start.",
        title = "The election tracker",
        shows = listOf(tracked()).captioned(),
    ),
    Lesson(
        "The President draws three policies, discards one in secret, and hands the other two to the Chancellor, who passes one and discards the other. Until it is on the board, neither of them may say anything about it. " +
            "After that, both may say what they had, or lie. Nobody ever sees the discards. The pile starts with 6 Liberal and 11 Fascist policies, and the discards are shuffled in when fewer than three are left. " +
            "Under each name, the table counts what that player passed in office: 1L 2F is one Liberal policy and two Fascist ones.",
        title = "Passing a policy",
        shows = listOf(
            Scene(policies(listOf(Policy.FASCIST, Policy.LIBERAL, Policy.FASCIST)), "The President draws three."),
            Scene(policies(listOf(Policy.LIBERAL, Policy.FASCIST)), "The Chancellor gets two."),
            Scene(policies(listOf(Policy.FASCIST)), "One passes."),
        ).captioned(inOrder = true),
    ),
    Lesson(
        "Some Fascist policies give the President who passed them a power, which has to be used before the next round. They may tell everyone what they saw by it, or lie. " +
            "Nobody can be investigated twice. After a special election, the turn goes to whoever sits after the President who called it, so someone may run twice in a row. " +
            "Whoever is executed can't talk, vote or run. If they weren't Hitler, everyone learns only that.",
        title = "The President's powers",
        shows = listOf(
            Power.PEEK to "The President sees the next three policies. They go back in the same order.",
            Power.INVESTIGATE to "The President sees a player's party card. It says Fascist for Hitler too.",
            Power.SPECIAL_ELECTION to "The President picks who runs for President next.",
            Power.EXECUTION to "The President executes a player. If it was Hitler, the Liberals win.",
        ).map { (power, said) -> Scene(space(power), said) }.captioned(),
    ),
    Lesson(
        "Which policies come with a power depends on how many you are.",
        shows = TRACKS.entries.run { Illustration(map { (players, said) -> Scene(track(players), "$said players") }, joinToString(" ") { (players, said) -> "With $said players, the President ${powers(players)}." }) },
    ),
    Lesson(
        "Once five Fascist policies have passed, the Chancellor may ask to veto the two policies they were handed. If the President agrees, both are discarded, and the marker moves on as if the vote had failed. If not, the Chancellor has to pass one.",
        title = "The veto",
    ),
    Lesson("With 6 players, one Fascist policy is on the board from the start. With 7 or 9, the pile has 10 Fascist policies and not 11.", title = "Rebalanced").takeIf { rules[SecretHitler.rebalanced] },
    Lesson(
        "Secret Hitler was created by Mike Boxleiter, Tommy Maranges and Mac Schubert, and is at secrethitler.com. Its license is Creative Commons BY-NC-SA 4.0. Its pieces are redrawn here for a screen, under the same license.",
        title = "Credits",
    ),
)

private fun laid(deck: Deck, vararg prints: Print, kind: PieceKind = PieceKind.CARD): TableView = com.sqftware.gamenight.table.laid(prints.map(::PrintedCard), kind = kind, deck = deck)

private fun policies(policies: List<Policy>) = laid(Deck.ARTICLES, *policies.map { it.print }.toTypedArray())

/** A game of so many [players] in which nothing has happened yet but what [then] says. */
private fun table(players: Int, then: SecretHitlerState.() -> SecretHitlerState): TableView = SecretHitler.start(players, Rules.DEFAULT, seed = 1).then().seenBy(Seat(0))

/** A vote of five, of whom so many are for it, and what the game makes of it. */
private fun elected(ayes: Int): Scene {
    val voted = SecretHitler.start(5, Rules.DEFAULT, seed = 1).run { copy(stage = Stage.Voting, chancellor = eligible.first(), votes = everyone.associateWith { it.index < ayes }) }
    val isElected = voted.counted().stage == Stage.Discarding
    val ballots = voted.votes.values.map { if (it) Print.JA else Print.NEIN }.toTypedArray()

    return Scene(laid(Deck.BALLOTS, *ballots, kind = PieceKind.SLIP), "$ayes of 5 vote Ja: ${if (isElected) "they are elected" else "they are voted down. So is a tie"}.")
}

private fun tracked(): Scene {
    val last = SecretHitlerState.TO_CHAOS - 1

    return Scene(table(5) { copy(failures = last) }.part(ELECTIONS.first, ELECTIONS.second), "Two governments in a row were voted down. One more, and the top policy passes.")
}

/** The Fascist tracks, by the fewest players of each and all that it is for. */
private val TRACKS = mapOf(5 to "5 or 6", 7 to "7 or 8", 9 to "9 or 10")

private fun track(players: Int): TableView = table(players) { this }.part(0 until PrintedBoard.REICHSTAG.columns, TRACK)

/** The space of a track that is printed with [power]. */
private fun space(power: Power): TableView {
    val (players, passed) = TRACKS.keys.firstNotNullOf { players -> (1..Policy.FASCIST.toWin).firstOrNull { Power.of(players, it) == power }?.let { players to it } }
    val table = table(players) { this }
    val space = table.piles.single { it.id == SecretHitler.space(Policy.FASCIST, passed - 1) }.place as PilePlace.Cell

    return table.part(space.column until space.column + space.columns, space.row until space.row + space.rows)
}

/** What each space of the Fascist track does with so many [players], as the game has it. */
private fun powers(players: Int): String =
    (1 until Policy.FASCIST.toWin).mapNotNull { passed -> Power.of(players, passed)?.let { it to ORDINALS[passed - 1] } }.groupBy({ it.first }, { it.second }).entries.joinToString { (power, after) -> "${power.does} after the ${after.joinToString(" and the ")}" }
