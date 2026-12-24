package com.sqftware.gamenight.games.secrethitler

import com.sqftware.gamenight.games.secrethitler.SecretHitler.ballot
import com.sqftware.gamenight.games.secrethitler.SecretHitler.envelope
import com.sqftware.gamenight.games.secrethitler.SecretHitler.lent
import com.sqftware.gamenight.games.secrethitler.SecretHitler.sign
import com.sqftware.gamenight.games.secrethitler.SecretHitler.space
import com.sqftware.gamenight.games.secrethitler.SecretHitler.tiles
import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Dye
import com.sqftware.gamenight.table.Fact
import com.sqftware.gamenight.table.Orb
import com.sqftware.gamenight.table.Piece
import com.sqftware.gamenight.table.PieceKind
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.PileLayout
import com.sqftware.gamenight.table.PilePlace
import com.sqftware.gamenight.table.PileView
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.PrintedBoard
import com.sqftware.gamenight.table.PrintedCard
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.TableView
import com.sqftware.gamenight.table.bare
import com.sqftware.gamenight.table.counted
import com.sqftware.gamenight.table.named

/** The rows of a [PrintedBoard.REICHSTAG] with the election tracker, and those with the Fascist track. */
internal val ELECTIONS = 61..81
internal val TRACK = 83..164

/** Where everything lies on a [PrintedBoard.REICHSTAG]. */
private object Ground {
    private const val STEP = 34
    private val across = mapOf(Policy.LIBERAL to (36 to 18), Policy.FASCIST to (19 to 102))

    val deck = bare(4, 168, 22, 31)
    val discards = bare(214, 168, 22, 31)

    /** What the President holds, and then the Chancellor, for everyone else. */
    val sessions = listOf(bare(36, 170, 80, 31), bare(124, 170, 80, 31))

    fun space(policy: Policy, at: Int) = across.getValue(policy).let { (left, top) -> bare(left + STEP * at, top, 32, 45) }

    /** Where the election tracker is after so many [failures]. */
    fun tracker(failures: Int) = bare(79 + 23 * failures, 65, 10, 10)
}

internal fun SecretHitlerState.seenBy(seat: Seat): TableView {
    val held = held(seat)

    return TableView(
        board() + everyone.flatMap { if (isSeen(it)) listOfNotNull(turnedUp(it).takeIf { _ -> it != seat }) else listOf(signed(it), voted(it)) } + inSession(seat) +
            if (isSeen(seat)) held.copy(pieces = held.secret, secret = emptyList()) else held,
        notice,
        facts(seat),
        deck = Deck.BALLOTS,
        board = if (roles.size < 7) PrintedBoard.REICHSTAG else if (roles.size < 9) PrintedBoard.REICHSTAG_7 else PrintedBoard.REICHSTAG_9,
        ask = if (seat in asked) ask() else "",
    )
}

private val List<Print?>.faces: List<Piece?> get() = map { it?.let(::PrintedCard) }

private fun SecretHitlerState.isSeen(seat: Seat) = isWhoSeen || stage == Stage.Ending.WON && isHitler(seat) && (victory == Victory.HITLER_KILLED || victory == Victory.HITLER_ELECTED)

private fun SecretHitlerState.board(): List<PileView> {
    val spaces = Policy.entries.flatMap { policy ->
        val passed = passed(policy)

        List(policy.toWin) { at -> PileView(space(policy, at), "${policy.word} policy ${at + 1}", PileLayout.STACK, listOfNotNull(policy.print.takeIf { at < passed }).faces, Ground.space(policy, at), deck = Deck.ARTICLES) }
    }

    return spaces + listOf(
        PileView(SecretHitler.deck, "Policies to draw", PileLayout.STACK, (if (stage == Stage.Peeking) deck.drop(SecretHitlerState.DRAWN) else deck).map { null }, Ground.deck, deck = Deck.ARTICLES).counted(),
        PileView(SecretHitler.discards, "Discarded policies", PileLayout.STACK, discarded.map { null }, Ground.discards, deck = Deck.ARTICLES).counted(),
        PileView(SecretHitler.tracker, "Election tracker", PileLayout.STACK, listOf(Orb(Dye.BLUE)), Ground.tracker(failures), kind = PieceKind.CHIP),
    )
}

/** A place at a seat for [print], or for its back where it [isHidden], which stays there without it. */
private fun slip(id: PileId, print: Print?, isHidden: Boolean = false) =
    PileView(id, "", PileLayout.ROW, listOfNotNull(print).faces.map { if (isHidden) null else it }, gaps = if (print == null) setOf(0) else emptySet(), kind = PieceKind.SLIP, deck = Deck.BALLOTS)

private fun SecretHitlerState.signed(seat: Seat) = slip(sign(seat), if (seat == president) Print.PRESIDENT else if (seat == chancellor) Print.CHANCELLOR else null)

private fun SecretHitlerState.voted(seat: Seat) = slip(ballot(seat), votes[seat]?.let { if (it) Print.JA else Print.NEIN }, isHidden = stage == Stage.Voting)

private fun SecretHitlerState.turnedUp(seat: Seat) = PileView(envelope(seat), "", PileLayout.ROW, listOf(roles[seat.index]).faces, deck = Deck.WEIMAR)

/** Where whoever is at work on them holds what only they see: some tiles, or someone's party card. */
private class Session(val seat: Seat, val id: PileId, val deck: Deck, val faces: List<Print>, val backs: List<Print?> = faces.map { null })

private val SecretHitlerState.session: Session? get() = when (stage) {
    Stage.Discarding -> Session(president, tiles(president), Deck.ARTICLES, held.map { it.print })
    is Stage.Enacting, Stage.Vetoing -> chancellor?.let { Session(it, tiles(it), Deck.ARTICLES, held.map { policy -> policy.print }) }
    Stage.Peeking -> Session(president, tiles(president), Deck.ARTICLES, deck.take(SecretHitlerState.DRAWN).map { it.print })
    is Stage.Looking -> Session(president, lent(president), Deck.WEIMAR, listOf(party(stage.at)), listOf(Print.PARTY_CARD))
    else -> null
}

private fun SecretHitlerState.party(seat: Seat) = if (isFascist(seat)) Print.FASCIST_PARTY else Print.LIBERAL_PARTY

/** On the table before the one who holds them, for everyone but them. */
private fun SecretHitlerState.inSession(seat: Seat): List<PileView> =
    listOfNotNull(session?.takeIf { it.seat != seat }?.run { PileView(id, "", PileLayout.SPREAD, backs.faces, Ground.sessions[if (this.seat == president) 0 else 1], deck = deck) })

/** What [seat] holds: its role and party cards, or what it is at work on. */
private fun SecretHitlerState.held(seat: Seat): PileView {
    val session = session?.takeIf { it.seat == seat }
    if (session != null) return session.run { PileView(id, "", PileLayout.SPREAD, backs.faces, deck = deck, secret = faces.faces) }

    val hasLentParty = (stage as? Stage.Looking)?.at == seat
    val faces = listOfNotNull(roles[seat.index], party(seat).takeUnless { hasLentParty })

    return PileView(envelope(seat), "", PileLayout.SPREAD, faces.map { it.back }.faces, deck = Deck.WEIMAR, secret = faces.faces)
}

private fun SecretHitlerState.facts(seat: Seat): List<Fact> {
    if (isWhoSeen) return everyone.map { Fact(roles[it.index].word, seats = setOf(it)) }

    return listOfNotNull(
        Fact("Fascists", "$fascists and Hitler"),
        Fact("Can't be Chancellor:", limited.sortedBy { it.index }.named).takeIf { limited.isNotEmpty() && (stage == Stage.Nominating || stage == Stage.Voting) },
    ) + everyone.mapNotNull { of -> record(of)?.let { Fact(it, seats = setOf(of)) } } + if (isSeen(seat)) emptyList() else secrets(seat)
}

private val SecretHitlerState.fascists get() = roles.count { it in SecretHitler.FASCISTS }

private fun SecretHitlerState.partyOf(seat: Seat) = if (isFascist(seat)) "Fascist" else "Liberal"

/** What everyone knows of [seat]: which policies it passed, and whether it is out of the game or, once that would have ended it, was elected Chancellor. */
private fun SecretHitlerState.record(seat: Seat): String? {
    val passed = Policy.entries.mapNotNull { policy -> enacted.count { it.policy == policy && seat in it.by }.takeIf { it > 0 }?.let { "$it${policy.word.first()}" } }.joinToString(" ")

    return listOfNotNull(passed.ifEmpty { null }, if (seat in dead) "executed" else if (seat in cleared) "not Hitler" else null).joinToString().ifEmpty { null }
}

/** What [seat] sees only while it peeks. */
private fun SecretHitlerState.secrets(seat: Seat): List<Fact> {
    val known = if (!isFascist(seat) || isHitler(seat) && roles.size > KNOWN_TO_HITLER) emptyMap() else (everyone - seat).filter { isFascist(it) }.associateWith { if (isHitler(it)) "Hitler" else "Fascist" }
    val seen = investigated.filterValues { it == seat }.keys.associateWith { "${partyOf(it)} party" }

    val line = when {
        stage == Stage.Discarding && seat == president -> "Discard one. ${chancellor!!.named} gets the other two"
        stage is Stage.Enacting && seat == chancellor -> "Enact one. The other is discarded"
        stage is Stage.Looking && seat == president -> "${stage.at.named} is in the ${partyOf(stage.at)} party" + if (isFascist(stage.at)) ", as Hitler is" else ""
        stage == Stage.Peeking && seat == president -> "From the top: ${deck.take(SecretHitlerState.DRAWN).joinToString { it.word }}"
        isHitler(seat) -> if (known.isEmpty()) "You're Hitler. The Fascists know you, but you don't know them" else "You're Hitler. Your Fascist is marked. Act like a Liberal"
        isFascist(seat) -> "You're a Fascist. Get Fascist policies passed, or Hitler elected"
        else -> "You're a Liberal. Get Liberal policies passed, or Hitler killed"
    }

    return listOf(Fact(line, isSecret = true)) + (seen + known).entries.groupBy({ it.value }, { it.key }).map { (word, seats) -> Fact(word, seats = seats.toSet(), isSecret = true) }
}

/** Whom the table waits for. */
private val SecretHitlerState.asked: Collection<Seat> get() = when (stage) {
    Stage.Voting -> living - votes.keys
    is Stage.Enacting -> listOfNotNull(chancellor)
    else -> listOf(president)
}

private fun SecretHitlerState.ask(): String = when (stage) {
    Stage.Nominating -> chancellor?.let { "Call the vote on ${it.named}?" } ?: "Pick a Chancellor"

    Stage.Voting -> {
        val chancellor = checkNotNull(chancellor)

        "Elect ${president.named} and ${chancellor.named}?" + when {
            isDangerous && chancellor !in cleared -> " Fascists win if ${chancellor.named} is Hitler"
            isLastChance -> " If not, the top policy passes"
            else -> ""
        }
    }

    Stage.Discarding -> "Peek, and discard one"
    is Stage.Enacting -> "Peek, and enact one"
    Stage.Vetoing -> "Discard both policies?" + if (isLastChance) " Then the top policy passes" else ""
    Stage.Peeking -> "Peek, then put them back"
    is Stage.Looking -> "Peek, then give it back"
    is Stage.Using -> stage.at?.let { "${stage.power.says} ${it.named}?" } ?: stage.power.asks
    else -> ""
}

/** Whether one more government to fail is one too many. */
private val SecretHitlerState.isLastChance get() = failures == SecretHitlerState.TO_CHAOS - 1

/** With no more players than this, Hitler knows the Fascist. */
private const val KNOWN_TO_HITLER = 6
