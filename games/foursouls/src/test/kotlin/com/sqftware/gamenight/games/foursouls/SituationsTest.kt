package com.sqftware.gamenight.games.foursouls

import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.seats
import kotlin.random.Random
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * What each card does, by the 1002 situations that another version of the game is tested with, a table with what someone does there and what comes of it on each line of
 * `situations.jsonl`. They are by HardDie, under the license beside them. Of what they expect, nothing is made of the numbers of rules, nor of most kinds of event.
 */
class SituationsTest {
    @Test
    fun everySituationComesOutAsItShould() {
        val lines = checkNotNull(javaClass.getResource("/situations.jsonl")).readText().trim().lines()
        val wrong = lines.map { Json.parseToJsonElement(it).jsonObject }.filter { situation -> OTHERWISE.keys.none { it in checkNotNull(situation.text("name")) } }.mapNotNull { situation ->
            val amiss = runCatching { SituationPlayed(situation).amiss() }.getOrElse { listOf("$it at ${it.stackTrace.firstOrNull { at -> "foursouls" in at.className }}") }

            if (amiss.isEmpty()) null else "${situation.text("name")}: ${situation.text("title")}\n    ${amiss.joinToString("\n    ")}"
        }

        assertEquals("${wrong.size} of ${lines.size}\n${wrong.joinToString("\n")}", 0, wrong.size)
    }

    private companion object {
        /** Those that we play in another way, by part of their names, and why. */
        val OTHERWISE = mapOf(
            "extra-loot-play-in-response" to "A character turns sideways as the card is played that this is for",
            "trinity_shield/others-cant-activate-items" to "As above",
            "asks-which-6-to-remove" to "Counters of gold go last, unasked, since that is always better",
            "a-mixed-cost-asks-which-counters" to "As above",
            "jar_of_flies/a-gold-counter-counts-toward-3" to "As above",
            "member_card/orders-the-deck-and-discounts-the-shop" to "Nobody says they will buy what they can't pay for",
            "dogma-the-harbingers-discarded" to "The Harbingers is to be attacked before anything else",
            "team-game" to "No game of ours has teams",
            "declined-6-cent-gift" to "What is given can't be declined",
            "blind_rage/cain-must-attack-the-deck" to "Isaac must too, as the room is there on his turn already",
            "blood_lust_r/first-attack-adds-another" to "As above",
            "punching_bag/in-a-room-slot" to "Nothing puts an item there",
            "shadow_of_famine/one-loot-card" to "A character turns sideways as the card is played that this is for",
            "bum_bo/bum-bo-first" to "The Penny comes before Bum-Bo!, unasked, since that is always better",
            "bum_bo/counterfeit-penny-first" to "As above",
            "hanger/adds-a-shop-slot" to "Nobody says they will buy what they can't pay for",
            "shop_upgrade/adds-2-shop-slots-and-an-attack" to "As above",
            "steamy_sale/full-price-for-the-treasure-deck" to "As above",
            "jawbone/steals-before-the-purchase-is-chosen" to "What can't be paid for is over before anything is picked",
            "jawbone/steals-from-the-stack-before-the-purchase-is-chosen" to "As above",
            "cursed_horf/rolling-a-2-deals-2-damage" to "What a die was rolled for comes before whatever it sets off, unasked",
            "ouija_board/puts-a-revealed-event-in-a-slot" to "Nobody says they will buy what they can't pay for",
            "void/discards-a-shop-item" to "As above",
            "lord_of_the_pit/cancels-a-declared-attack" to "Whoever attacks says what before they can do anything else",
            "the_bible/no-cancel-without-an-attack" to "What only one part of a card can do now is that one, unasked",
            "knight/takes-damage-on-a-1" to "It is hurt by the roll itself, so that the roll is still the first of the turn",
            "the_lost/recharges-a-character-at-end-of-turn" to "Only a character that is sideways is offered",
            "distant_admiration/cancelled-play-uses-a-loot-play-later" to "What must be played can't be put back",
        )
    }
}

private operator fun JsonElement.get(key: String): JsonElement? = jsonObject[key]
private fun JsonElement.text(key: String): String? = this[key]?.jsonPrimitive?.content
private fun JsonElement.number(key: String): Int? = this[key]?.jsonPrimitive?.int
private fun JsonElement.isTrue(key: String): Boolean = this[key]?.jsonPrimitive?.boolean == true
private fun JsonElement.list(key: String): List<JsonElement> = this[key]?.jsonArray.orEmpty()
private fun JsonElement.words(key: String): List<String> = list(key).map { it.jsonPrimitive.content }

/** A situation played from its table on. */
private class SituationPlayed(private val situation: JsonObject) {
    private val setup = checkNotNull(situation["setup"])

    /** One thing alone is done, which is over once nothing more comes of it, or several, each of which plays on for as long as nobody has a choice. */
    private val isAlone = situation["steps"] == null
    private val steps = situation["steps"]?.jsonArray ?: JsonArray(listOf(checkNotNull(situation["action"])))

    private val dice = setup.list("rolls").map { it.jsonPrimitive.int }.toMutableList()
    private val choices = mutableListOf<String>()
    private var table = laid()

    // What has happened, since the last step began and in all
    private val resolved = mutableListOf<String>()
    private val rolled = mutableListOf<Int>()
    private val happened = mutableListOf<Pair<String, Int?>>()
    private var isRolledAgain = false

    fun amiss(): List<String> {
        val amiss = mutableListOf<String>()
        var isAllowed = true

        for ((index, step) in steps.withIndex()) {
            val next = steps.getOrNull(index + 1)?.text("kind")
            val asks = step["expect"]?.get("prompt") != null || index == steps.lastIndex && situation["expect"]?.get("prompt") != null
            val since = Triple(resolved.size, rolled.size, happened.size)
            val wasAllowed = takes(step)
            if (wasAllowed) settles(stopsToAsk = asks || next == "choose", stopsToThrow = next == "throw")

            step["expect"]?.let { expected -> amiss += missed(expected, wasAllowed, since).map { "step ${index + 1}: $it" } }
            isAllowed = isAllowed && wasAllowed
        }

        return amiss + missed(checkNotNull(situation["expect"]), isAllowed, Triple(0, 0, 0)) + if (dice.isEmpty()) emptyList() else listOf("never rolls $dice")
    }

    // The table

    private fun laid(): Table {
        val players = setup.list("players")
        val active = Seat(checkNotNull(setup.number("active")))
        val random = Random(1)
        val rooms = setup.words("rooms")
        val piles = Stock.entries.filter { it != Stock.ROOMS || rooms.isNotEmpty() }.associateWith { stock ->
            val on = setup["decks"]?.words(stock.word).orEmpty()
            val cards = if (stock == Stock.ROOMS) List(3) { Copy(card("eternal_chest"), it + 1) } else allCards.filter { it.kind == stock.kind }.flatMap { it.copies(setOf(Box.BASE)) }

            Pile(cards.shuffled(random) + on.asReversed().map { Copy(card(it), 0) })
        }
        val turn = Turn(active, when (setup.text("phase")) { "end" -> Phase.END; "start" -> Phase.START; else -> Phase.ACTION }, attacks = 1 - (setup.number("attacks") ?: 1), bought = 1 - (setup.number("purchases") ?: 1), owedToDeck = setup.number("must_attack_deck") ?: 0)
        val bare = Table(
            seats = players.mapIndexed { index, player ->
                val more = (if (index == active.index) 1 - (setup.number("loot_plays") ?: 1) else 0) - (player.number("extra_loot_plays") ?: 0)

                Player(player.number("cents") ?: 0, player.words("hand").map { Copy(card(it), 0) }, isDead = player.isTrue("dead"), played = more)
            },
            things = emptyList(),
            piles = piles,
            slots = mapOf(Stock.MONSTERS to setup.words("monsters").size, Stock.TREASURE to setup.words("shop").size, Stock.ROOMS to rooms.size).filterKeys { it in piles },
            turn = turn,
            seed = 1,
            outside = allCards.filter { it.kind == Kind.CHARACTER && !it.isOutside },
        )

        val laid = listOf(Stock.MONSTERS to "monsters", Stock.TREASURE to "shop", Stock.ROOMS to "rooms").flatMap { (stock, key) -> setup.words(key).mapIndexed { slot, id -> id to Spot.Slot(stock, slot) } } +
            setup.words("bonus_souls").map { it to Spot.Aside } +
            players.flatMapIndexed { index, player -> (listOf(checkNotNull(player.text("character"))) + player.words("items")).map { it to Spot.With(Seat(index)) } + player.words("souls").map { it to Spot.SoulOf(Seat(index)) } }
        val with = laid.fold(bare) { table, (id, spot) ->
            val player = spot.seat?.let { players[it.index] }
            val counters = (player ?: setup).list("counters").filter { it.text("card") == id || it.text("card") == "character" && card(id).kind == Kind.CHARACTER }.associate { it.text("name") to checkNotNull(it.number("count")) }
            val isUsed = player?.words("deactivated").orEmpty().let { id in it || "character" in it && card(id).kind == Kind.CHARACTER }

            val tally = card(id).does.goals?.each.orEmpty().mapIndexed { goal, _ -> counters.entries.firstOrNull { it.key.orEmpty().startsWith("${goal + 1}.") }?.value ?: 0 }
            table.placed(Copy(card(id), 0), spot) { copy(isUsed = isUsed || spot is Spot.Slot && this.isUsed, tally = tally, counters = if (counters.isEmpty() || tally.isNotEmpty()) this.counters else (counters - KINDS).values.sum(), gold = counters[GOLD] ?: 0, levels = counters[LEVEL] ?: 0, isMadeEternal = isMadeEternal || id in player?.words("eternal").orEmpty(), hurt = (if (card.kind == Kind.CHARACTER) player?.number("damage") else setup["monster_damage"]?.number(id)) ?: 0) }.second
        }

        val declared = setup.text("declared")?.let { if (it == "attack") Declaration.ATTACK else Declaration.BUY }
        val owing = with.monsters.filter { it.card.id in setup.words("must_attack_one_of") }.map { it.number }.toSet()
        val said = with.copy(turn = turn.copy(owedTo = listOf(owing))).let { if (declared == null) it else it.pushed { Waiting.Declared(it, Cause(active), declared) } }

        return setup.list("stack").fold(said) { table, waiting -> table.withWaiting(waiting) }.let { if (setup["phase"] == null) it.settled() else it }
    }

    private fun Table.withWaiting(waiting: JsonElement): Table {
        val by = Seat(checkNotNull(waiting.number("owner")))
        val card = waiting.text("card")?.let(::card)

        return when (waiting.text("kind")) {
            null -> pushed { Waiting.Roll(it, Cause(by), checkNotNull(waiting.number("dice_roll"))) }

            "attack_roll" -> {
                val on = waiting.number("slot")?.takeIf { waiting.isTrue("from_deck") }?.let { slot -> placed(Copy(checkNotNull(card), 0), Spot.Slot(Stock.MONSTERS, slot - 1)).second } ?: this
                val fought = on.monsters.first { it.card == card }.number

                on.copy(turn = turn.copy(attacks = turn.attacks + 1, fight = Fight(fought))).pushed { Waiting.Roll(it, Cause(by), checkNotNull(waiting.number("dice_roll")), fought) }
            }

            "trigger" -> (things(by) + rooms).first { it.card == card }.let { thing -> pushed { Waiting.WentOff(it, Cause(by, thing.number, Part(thing.card, thing.card.does.abilities.first { ability -> ability.moment != null }.number))) } }

            else -> {
                val isLoot = waiting.text("kind") == "play"
                val (thing, table) = if (isLoot) placed(Copy(checkNotNull(card), 0), Spot.Between) else (things(by) + rooms).first { it.card == card } to this
                val said = waiting.words("choices")
                val uses = thing.card.does.abilities.filter { if (isLoot) it.how == How.PLAYED else it.isUse }
                val ability = uses.firstOrNull { use -> said.any { means(it, Target.OfWord(use.word.orEmpty())) } } ?: uses.firstOrNull()
                val aim = ability?.aim?.let { aim -> Scope(table, Cause(by, thing.number)).targets(aim).first { target -> said.any { table.means(it, target) } } }
                val cause = Cause(by, thing.number, ability?.let { Part(thing.card, it.number) }, aim, copy = thing.copy)

                table.pushed { if (isLoot) Waiting.Loot(it, cause) else Waiting.Use(it, cause) }
            }
        }
    }

    // What is done

    /** Does what [step] says, or tells that it may not be done. There, a character is turned sideways before the card is played that this is for. */
    private fun takes(step: JsonElement): Boolean {
        val seat = Seat(step.number("player") ?: table.active.index)
        choices.clear()
        choices += step.words("choices")

        val action = when (val kind = step.text("kind")) {
            "choose", "pass" -> return true
            "throw" -> return true.also { if (isToRoll) rolls() }
            "play" -> if (table.lootPlaysLeft(seat) > 0) Action.Plays(table[seat].hand.first { it.card.id == step.text("card") }) else return false
            "activate" -> {
                val thing = (table.things(seat) + table.souls(seat) + table.rooms).firstOrNull { it.id == step.text("card") } ?: return false
                if (thing.isPlayers && "Put a shop item into discard." !in choices) return (!thing.isUsed && table.mayPlayLoot(seat)).also { if (it) table = table.with(thing.number) { copy(isUsed = true) }.with(seat) { copy(played = played - 1) } }
                val abilities = thing.cards.flatMap { card -> List(if (card.does.borrowsFromShop) 2 else 0) { null } + card.does.abilities.filter { it.how != How.THEN && it.within == null }.map { Part(card, it.number) } }
                val number = step.number("ability") ?: if (step["expect"]?.isTrue("allowed") == false && step["expect"]?.get("allowed") != null) 0 else null
                if (number != null && number >= abilities.size) return false
                val part = number?.let(abilities::get)
                if (part != null && part !in table.usable(seat, thing)) return false
                part?.ability?.word?.let { choices.add(0, "word $it") }

                Action.Uses(thing.number)
            }

            "give" -> Action.Gives(Seat(checkNotNull(step.number("to"))), checkNotNull(step.number("amount")))
            "attack" -> Action.Declares(Declaration.ATTACK)
            "purchase" -> Action.Declares(Declaration.BUY)
            "end_turn" -> Action.Declares(Declaration.END)

            "reveal" -> {
                table = table.with(Stock.MONSTERS) { copy(deck = deck + Copy(card(checkNotNull(step.text("card"))), 0)) }
                choices.addAll(0, listOf("ask.deck.monster", "ask.slot 1"))
                Action.Declares(Declaration.ATTACK)
            }

            else -> error("$kind is nothing anyone does")
        }

        // Whoever did what waits may respond to it there, and so may anyone as a turn starts or ends
        val isIdle = table.stack.isEmpty() && seat == table.active && table.turn.phase == Phase.ACTION
        val open = table.copy(isShowing = false, window = if (isIdle) null else Window(number = 0, okayed = emptySet()))
        if (action !in open.actions(seat)) return false

        changes(open.done(seat, action))
        return true
    }

    /** Has everyone say OK and answer as was said, until there is nothing left but for whoever's turn it is to do something. */
    private fun settles(stopsToAsk: Boolean, stopsToThrow: Boolean) {
        while (table.winners.isEmpty()) {
            val question = table.asked?.question
            val next = table.next()

            if (stopsToThrow && (isToRoll || isRolledAgain)) return Unit.also { isRolledAgain = false }
            when {
                isToRoll -> rolls()
                table.isShowing -> changes(table.sawIt())
                next != null -> if (isAlone && table.stack.isEmpty() && table.turn.phase == Phase.END && (next.turn.phase != Phase.END || next.asked != null)) return else changes(next)

                question != null -> {
                    val picked = choices.indexOfFirst { said -> question.options.any { table.means(said, it, question) } }
                    if (picked < 0 && stopsToAsk) return
                    if (choices.remove("ask.cancel")) {
                        changes(table.done(question.seat, Action.PutsBack))
                        continue
                    }

                    // What was said may be for what is asked next, if they would
                    val unsaid = (listOfNotNull(question.silence) + question.options.filter { it in NONE }).firstOrNull().takeIf { it != Doing.NO || choices.isEmpty() }
                    answers(if (picked < 0) unsaid ?: question.options.first() else choices.removeAt(picked).let { said -> question.options.first { table.means(said, it, question) } })
                }

                table.isOpen -> table.waitsFor.forEach { changes(table.done(it, Action.SaysOkay)) }
                else -> return
            }
        }
    }

    /** Whether a die is up to its player, for a fight or what a card says. */
    private val isToRoll get() = table.asked?.question?.options == listOf(Target.OfWord("Roll")) || table.next() == null && !table.isShowing && table.asked == null && !table.isOpen && table.turn.fight != null

    private fun rolls() = if (table.asked == null) changes(table.done(table.active, Action.RollsAttack)) else answers(Target.OfWord("Roll"))

    private fun answers(with: Target) = changes(table.done(checkNotNull(table.asked).question.seat, Action.Answers(with)))

    /** Goes on to [next], whose die shows what the situation says it does. */
    private fun changes(next: Table) {
        val before = table
        val several = next.asked?.takeIf { it.question.dice.isNotEmpty() }
        if (several != null) return several.run { table = from.throwing(List(question.dice.size) { dice.removeFirst() }).run(act, said) }

        val top = before.stack.lastOrNull()?.takeIf { (before.window != null || it is Waiting.Step) && next.window == null && next.stack.none { left -> left.number == it.number } }
        if (top != null && top !is Waiting.Declared) resolved += nameOf(top)
        if (top is Waiting.Roll) rolled += before.countedAs(top)

        val rolls = next.stack.filterIsInstance<Waiting.Roll>()
        val thrown = rolls.firstOrNull { roll -> roll.throws > 0 && before.stack.none { it.number == roll.number } } ?: rolls.firstOrNull { top != null && nameOf(top) in REROLLERS && before.seed != next.seed && next.asked == null }
        if (thrown != null && before.stack.any { it.number == thrown.number }) isRolledAgain = true
        val value = if (thrown == null) null else dice.removeFirstOrNull()
        table = if (value == null) next else next.copy(stack = next.stack.map { if (it == thrown) thrown.copy(value = value) else it })

        for (seat in seats(table.seats.size)) {
            if (next[seat].isDead && !before[seat].isDead) happened += "died" to seat.index
            if (next.character(seat).timesHurt > before.character(seat).timesHurt) happened += "damaged" to seat.index
        }
    }

    private fun nameOf(waiting: Waiting): String = when (waiting) {
        is Waiting.Roll -> if (waiting.fight == null) "dice_roll" else "attack_roll"
        is Waiting.Hit -> "damage"
        is Waiting.Dying -> "death"
        is Waiting.Step -> if (waiting.what == Rest.PENALTY) "death_penalty" else "death_step"
        else -> waiting.cause.part?.card?.id ?: waiting.cause.copy?.card?.id.orEmpty()
    }

    // What comes of it

    private fun missed(expected: JsonElement, wasAllowed: Boolean, since: Triple<Int, Int, Int>): List<String> {
        val missed = mutableListOf<String>()
        fun <T> check(what: String, wanted: T?, got: T) {
            if (wanted != null && wanted != got) missed += "$what is $got, not $wanted"
        }
        fun ids(key: String, of: JsonElement) = if (of[key] == null) null else of.words(key).sorted()

        check("allowed", expected.isTrue("allowed"), wasAllowed)
        check("active", expected.number("active"), table.active.index)
        check("loot plays", expected.number("loot_plays"), table.lootPlaysLeft(table.active))
        check("attacks", expected.number("attacks"), table.attacksLeft + table.turn.moreDeckAttacks - if ((table.asked?.act as? Act.Happens)?.waiting.let { it is Waiting.Declared && it.what == Declaration.ATTACK }) 1 else 0)
        check("rolls", expected["resolved_rolls"]?.jsonArray?.map { it.jsonPrimitive.int }, rolled.drop(since.second))
        if (expected["resolved"] != null) {
            val got = resolved.drop(since.first).iterator()
            if (!expected.words("resolved").all { name -> got.asSequence().any { it == name } }) missed += "resolved ${resolved.drop(since.first)}, not ${expected.words("resolved")}"
        }

        for (player in expected.list("after")) {
            val seat = Seat(checkNotNull(player.number("player")))
            val used = table.things(seat).filter { it.isUsed }
            fun names(things: List<Thing>) = things.map { if (it.isPlayers) "character" else it.id }.sorted()

            check("$seat's ¢", player.number("cents"), table[seat].cents)
            check("$seat's hand", player.number("hand"), table[seat].hand.size)
            check("$seat's hand", ids("hand_cards", player), table[seat].hand.map { it.card.id }.sorted())
            check("$seat's damage", player.number("damage"), table.character(seat).hurt)
            check("$seat's health", player.number("hp"), table.health(seat.target))
            check("$seat's attack", player.number("atk"), table.attack(seat.target))
            check("$seat's death", player["dead"]?.jsonPrimitive?.boolean, table[seat].isDead)
            check("$seat's souls", player.number("souls"), table.score(seat))
            check("$seat's souls", ids("soul_cards", player), names(table.souls(seat)))
            check("$seat's items", ids("items", player), names(table.items(seat)))
            check("$seat's used", ids("deactivated", player), names(used))
            for (counter in player.list("counters")) {
                check("$seat's counters", counter.number("count"), counted(counter, table.things(seat) + table.souls(seat)))
            }
        }

        for (counter in expected.list("counters")) check("counters", counter.number("count"), counted(counter, table.things))
        expected["winners"]?.let { check("winners", it.jsonArray.map { winner -> winner.jsonPrimitive.int }.toSet(), table.winners.map { winner -> winner.index }.toSet()) }

        for (monster in expected.list("monsters")) {
            val id = monster.text("card")
            val found = monster.number("slot")?.let { slot -> table.monsters.firstOrNull { it.at == Spot.Slot(Stock.MONSTERS, slot - 1) } } ?: (table.monsters + table.rooms).firstOrNull { it.id == id }
            val isGone = found == null && (table.piles.values.any { pile -> pile.discard.any { it.card.id == id } } || table.things.any { it.isSoul && it.card.id == id })
            check("$id's death", monster["dead"]?.jsonPrimitive?.boolean, isGone)
            if (monster.isTrue("dead")) continue

            check("the monster", id, found?.id)
            check("$id's damage", monster.number("damage"), found?.hurt)
            check("$id's health", monster.number("hp"), found?.let { table.health(it.target) })
            check("$id's attack", monster.number("atk"), found?.let { table.attack(it.target) })
            check("$id's number", monster.number("evasion"), found?.let(table::dice))
        }

        for (stock in table.piles.keys) {
            val key = stock.word
            val pile = table.piles.getValue(stock)
            expected["decks"]?.takeIf { it[key] != null }?.words(key)?.let { check("top of the $key deck", it, pile.deck.asReversed().take(it.size).map { copy -> copy.card.id }) }
            expected["deck_bottoms"]?.takeIf { it[key] != null }?.words(key)?.let { check("bottom of the $key deck", it.sorted(), pile.deck.take(it.size).map { copy -> copy.card.id }.sorted()) }
            expected["discards"]?.let { check("$key discard", ids(key, it), pile.discard.map { copy -> copy.card.id }.sorted()) }
        }

        for (event in expected.list("events").filter { it.text("kind") in setOf("died", "damaged") }) {
            val isSo = happened.drop(since.third).any { (kind, player) -> kind == event.text("kind") && (event.number("player") ?: player) == player }
            check("${event.text("kind")} ${event.number("player")}", !event.isTrue("none"), isSo)
        }

        expected["prompt"]?.let { prompt ->
            val question = table.asked?.question
            val wanted = prompt.words("options").filter { it != "ask.cancel" }
            // Nobody is asked where there is but one answer
            if (question != null || wanted.size != 1) check("the question", prompt.number("player"), question?.seat?.index)
            if (question != null && prompt["options"] != null) {
                val said = question.options.filter { option -> wanted.none { table.means(it, option, question) } && option !in listOf(Doing.DONE, Doing.NO) }
                if (said.isNotEmpty() || wanted.any { label -> question.options.none { table.means(label, it, question) } }) missed += "asked ${question.says} ${question.options}, not $wanted"
            }
        }

        return missed
    }

    private fun counted(counter: JsonElement, among: List<Thing>): Int = among.first { it.id == counter.text("card") || counter.text("card") == "character" && it.isPlayers }.run {
        when (val name = counter.text("name")) { GOLD -> gold; LEVEL -> levels; "goals" -> goalsMet; else -> if (tally.isEmpty()) counters else tally[checkNotNull(name).first().digitToInt() - 1] }
    }

    /** What stays its name there when it is turned over. */
    private val Thing.id get() = copy.card.front.id

    // The names its options have there

    private fun Table.means(label: String, target: Target, question: Question? = null): Boolean = when (target) {
        is Target.OfPlayer -> label.startsWith("player ${target.seat.index + 1} ")
        is Target.OfNumber -> label.removePrefix("-") == "${question?.dice?.getOrNull(target.number) ?: target.number}"
        is Target.OfStock -> label == "ask.deck.${target.stock.word}"
        is Target.OfCard -> label == target.copy.card.id
        is Target.OfBoth -> error("Asked one at a time")

        is Target.OfWaiting -> when (val waiting = stack.first { it.number == target.number }) {
            is Waiting.Roll -> label == "ask.roll_of ${waiting.value}"
            else -> label.substringBefore(':') == waiting.cause.part?.card?.id
        }

        is Target.OfThing -> thing(target.number).let { thing ->
            val slot = (thing?.at as? Spot.Slot)?.number

            label.removePrefix("card.restock.discard ") in setOf(thing?.card?.id, thing?.id) || slot != null && (label == "ask.slot ${slot + 1}" || label.startsWith("ask.slot_card ${slot + 1} "))
        }

        is Target.OfWord -> when {
            label in WORDS -> target.word == WORDS[label]
            label.startsWith("word ") -> target.word == label.removePrefix("word ")
            label.removeSuffix(".") == target.word -> true
            label.startsWith("ask.put_into_discard") -> target.word == "Discard it" && question.shows(label)
            label.startsWith("ask.put_on_bottom") -> target.word == "Put it on the bottom" && question.shows(label)
            label.startsWith("ask.keep_on_top") -> target.word == "Keep it on top" && question.shows(label)
            label in setOf("ask.yes", "ask.accept") -> target !in NONE
            label in setOf("ask.none", "ask.decline") -> target in NONE
            label.startsWith("card.auction_gavel.bid") -> target.word == "${label.substringAfterLast(' ')}¢"
            label.startsWith("ask.number.roll") -> target.word == "A roll of ${label.substringAfterLast(' ')}"
            label.startsWith("ask.number.") -> target.word in listOf("Loot", "").map { "$it ${label.substringAfterLast(' ')}".trim() }.flatMap { listOf(it, "$it¢", "$it damage") }
            label == "ask.no" -> target == Doing.NO
            target.word == "Leave" -> rooms.any { it.card.id == label }
            label in setOf("ask.done", "ask.dont_swap") -> target == Doing.DONE
            label in setOf("1", "6") -> target.word == "Make it a $label"
            ':' in label -> target.word.startsWith(card(label.substringBefore(':')).name)
            else -> false
        }
    }

    private fun Question?.shows(label: String) = this == null || cards.any { it.card.id == label.substringAfterLast(' ') }

    private companion object {
        const val GOLD = "gold"
        const val LEVEL = "level"
        val KINDS = setOf(GOLD, LEVEL)

        /** What says no to something. */
        val NONE = listOf(Doing.DONE, Doing.NO, Target.OfWord("Gain 1¢"), Target.OfWord("Pass"), Target.OfWord("Stay"))

        /** Whose use throws a die again that lies there already. */
        val REROLLERS = setOf("the_d6", "dice_shard", "dads_lost_coin", "the_missing_page", "isaacs_blessing")

        val WORDS = mapOf(
            "Add 1 to a roll." to "Add 1",
            "Subtract 1 from a roll." to "Subtract 1",
            "Choose a player. Prevent the next 1 damage they would take this turn." to "Prevent 1 damage",
            "Discard a loot card, then loot 1." to "Discard 1, loot 1",
            "Look at a player's hand. You may swap a card from your hand with one of theirs." to "Look at a hand",
            "Loot 1, then put a card from your hand on top of the loot deck." to "Loot 1, put 1 back",
            "Put each monster not being attacked on the bottom of the monster deck." to "The monsters go under",
            "Steal 1¢ from another player." to "Steal 1¢",
            "Take 1 damage and gain 4¢." to "1 damage for 4¢",
            "Take 2 damage and gain 8¢." to "2 damage for 8¢",
            "card.cheese_grater.discard" to "Discard it",
            "card.restock_machine.monsters" to "Discard the monsters",
            "Put the top card of the monster deck in a monster slot not being attacked." to "Put out a new monster",
            "Put a shop item into discard." to "Discard a shop item",
            "card.the_scourge.whip" to "Whip",
            "card.the_scourge.whiff" to "Whiff",
            "ask.counter.add" to "Add a counter",
            "ask.counter.remove_named gold" to "Remove a gold counter",
            "card.devil_deal.loot" to "Loot 2, take 1 damage",
            "card.devil_deal.search" to "Take 2 damage, find a guppy item",
            "ask.plus_one" to "Add 1",
            "ask.minus_one" to "Subtract 1",
            "Discard your hand, then loot equal to the number of cards discarded." to "Discard your hand, loot as many",
            "Put a monster not being attacked into discard." to "Discard a monster or shop item",
            "card.gimpy.atk" to "Gain +2 attack",
            "card.gimpy.cents" to "Gain 2¢",
        )
    }
}
