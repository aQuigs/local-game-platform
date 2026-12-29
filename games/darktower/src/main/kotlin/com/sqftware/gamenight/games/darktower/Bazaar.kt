package com.sqftware.gamenight.games.darktower

import com.sqftware.gamenight.games.darktower.Phase.Trading
import com.sqftware.gamenight.table.Count
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.TowerPicture
import com.sqftware.gamenight.table.TowerTune
import com.sqftware.gamenight.table.twoDigits

/** In the order that the tower shows them. One that is an [item] is sold by itself, and to nobody who has it. */
enum class Goods(val picture: TowerPicture, val title: String, val prices: IntRange = 17..24, val item: Item? = null) {
    WARRIOR(TowerPicture.WARRIOR, "A warrior", 5..8),
    FOOD(TowerPicture.FOOD, "Food", 1..1),
    BEAST(Item.BEAST),
    SCOUT(Item.SCOUT),
    HEALER(Item.HEALER),
    ;

    constructor(item: Item) : this(item.picture, "A ${item.picture.word}", item = item)
}

/** [band] with what is asked for, less the gold for that. */
private fun Trading.sold(band: Band): Band {
    val bought = when (goods) {
        Goods.WARRIOR -> band.copy(warriors = band.warriors + count)
        Goods.FOOD -> band.copy(food = band.food + count)
        else -> band.copy(items = band.items + checkNotNull(goods.item))
    }

    return bought.copy(gold = band.gold - sum)
}

/** With so many [more] asked for, if [band] has room for that, whether or not it has the gold. */
internal fun Trading.more(band: Band, more: Int = 1): Trading? = copy(count = count + more).takeIf { it.sold(band).run { warriors <= MOST && food <= MOST } }

internal fun Show.bazaar(): Phase {
    play(TowerTune.BAZAAR)

    return offered(Trading(Goods.WARRIOR, Goods.entries.associateWith { roll(it.prices) }))
}

/** Shows how many are asked for, but closes the Bazaar to whoever asks for more than they have the gold for. One by itself is bought at once. */
internal fun Show.asked(trade: Trading): Phase = when {
    trade.sum > band.gold -> closed()
    trade.goods.item != null -> paid(trade)
    else -> offered(trade)
}

/** Shows the price, or once there are any, how many are asked for. */
internal fun Show.offered(trade: Trading): Phase {
    val (goods, _, _, count) = trade

    if (count == 0) {
        ask(goods.picture, Notice("${goods.title} for ${trade.price} gold"), trade.price.twoDigits)
    } else {
        val asked = if (goods == Goods.FOOD) "$count food" else "${Count(count, "warrior", "warriors")}"
        ask(goods.picture, Notice("$asked, ${trade.price} gold each"), count.twoDigits, isFlashing = true)
    }

    return trade
}

/** The next goods that it has yet to own. A bargain is forgotten, also for when they come around again. */
internal fun Show.offeredNext(trade: Trading): Phase {
    val goods = Goods.entries.let { it + it }.drop(trade.goods.ordinal + 1).first { it.item !in band.items }

    return offered(Trading(goods, trade.prices))
}

/** Three times in four the price comes down, and after that one in two. */
internal fun Show.haggled(trade: Trading): Phase = if (roll() < if (trade.haggled == 0) 12 else 8) offered(trade.copy(haggled = trade.haggled + 1)) else closed()

private fun Show.closed(): Phase {
    light(TowerPicture.BAZAAR_CLOSED, Notice("The Bazaar closes"), tune = TowerTune.FAILURE)

    return over()
}

internal fun Show.paid(trade: Trading): Phase {
    band = trade.sold(band)
    countGold()

    return over()
}
