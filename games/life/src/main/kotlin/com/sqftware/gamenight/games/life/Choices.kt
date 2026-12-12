package com.sqftware.gamenight.games.life

import com.sqftware.gamenight.table.Choice
import com.sqftware.gamenight.table.Move
import com.sqftware.gamenight.table.PileId
import com.sqftware.gamenight.table.Print
import com.sqftware.gamenight.table.Rider
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.dollars
import com.sqftware.gamenight.table.then

internal object Say {
    val blue = Move.Say("Blue peg")
    val pink = Move.Say("Pink peg")
    val spin = Move.Say("Spin", at = listOf(Piles.spinner))
    val college = Move.Say("College", at = listOf(Piles.space(Road.college)))
    val career = Move.Say("Career", at = listOf(Piles.space(Road.career)))
    val buy = Move.Say("Buy")
    val repay = Move.Say("Pay off a loan")
    val done = Move.Say("Done")
    val back = Move.Say("Back")
    val enroll = Move.Say("Pay ${SCHOOL.dollars}")
    val skip = Move.Say("Skip")
    val keep = Move.Say("Keep mine")
    val uninsured = Move.Say("Don't insure")
    val speeding = Move.Say("Speeding!")

    fun borrow(amount: Int) = Move.Say("Borrow ${amount.dollars}")

    fun insure(cost: Int) = Move.Say("Insure ${cost.dollars}")

    /** By the first space of a road. */
    fun turn(spot: Int) = Move.Say(Road.spaces[spot].words.substringBefore('.'), at = listOf(Piles.space(spot)))

    fun retire(to: Estate) = Move.Say(to.title, at = listOf(Piles.estate(to)))
}

internal object Piles {
    val spinner = PileId("spinner")
    val middle = PileId("middle")

    fun space(spot: Int) = PileId("space $spot")

    fun estate(estate: Estate) = PileId("estate ${estate.name}")

    /** What a seat lives by. */
    fun papers(of: Seat) = PileId("papers", of)

    fun tiles(of: Seat) = PileId("tiles", of)

    /** One that is laid out to choose. */
    fun of(print: Print) = PileId("pick ${print.name}")
}

/** What [seat] may do: the turn is one seat's, but anyone's speeding is the officer's business. */
internal fun LifeState.choices(seat: Seat): List<Choice<LifeState>> {
    val calls = if (speeder != null && seat == officer) listOf(Say.speeding.then { caught(speeder, seat) }) else emptyList()

    return calls + if (seat == turn) choices() else emptyList()
}

private fun LifeState.choices(): List<Choice<LifeState>> = picks().map { (print, effect) -> Piles.of(print).let { Move.Flip(it, it, "Choose") }.then { effect() } } + when (val task = task as? Task.Asked) {
    null, Task.PickStock, Task.ReturnStock -> emptyList()
    Task.PickPeg -> listOf(Say.blue to Rider.BLUE, Say.pink to Rider.PINK).map { (say, rider) -> say.then { done().changed(turn) { copy(riders = riders + rider) } } }
    Task.PickPath -> listOf(Say.college.then { started(inCollege = true) }, Say.career.then { started(inCollege = false) })
    is Task.Spin -> (if (task.first) errands() else emptyList()) + Say.spin.then { spinning(Task::Drive) }
    Task.Shop -> listOf(Say.done.then { done() })
    is Task.Borrow -> listOf(Say.back.then { done(Task.Shop) }, Say.borrow(loansFor(STOCK) * LOAN).then { done().bought(task.stock) })
    Task.SpinPension -> listOf(Say.spin.then { spinning { Task.DrawPension } })
    is Task.Turn -> Road.after(checkNotNull(mover.spot)).map { spot -> Say.turn(spot).then { turned(spot, task.left) } }
    Task.Enroll -> listOf(Say.skip.then { done() }, Say.enroll.then { enrolled() })
    Task.TradeSalary -> traders.map { seat -> Move.Point(seat).then { tradedSalary(seat) } } + Say.skip.then { done() }
    is Task.PickJob -> listOf(Say.keep.then { done() }).filter { task.mayKeep }
    Task.InsureHome -> listOf(Say.uninsured.then { done() }, Say.insure(cost(Policy.HOME)).then { done().insured(Policy.HOME) })
    Task.TakeTile -> givers.map { seat -> Move.Point(seat).then { tookTile(seat) } }
    Task.PickEstate -> Estate.entries.map { estate -> Say.retire(estate).then { retired(estate) } }
}

/** The cards that are laid out for the mover, and what comes of picking each. */
internal fun LifeState.picks(): List<Pair<Print, () -> LifeState>> = when (val task = task) {
    Task.Shop -> uninsured.map { policy -> policy.print to { done().insured(policy) } } + stocksForSale.map { stock -> stock.print to { if (loansFor(STOCK) == 0) done().bought(stock) else done(Task.Borrow(stock)) } }
    is Task.PickJob -> task.drawn.map { job -> job.print to { done().hired(job) } }
    Task.PickStock -> stocksLeft.map { stock -> stock.print to { done().invested(stock) } }
    Task.ReturnStock -> mover.stocks.map { stock -> stock.print to { done().divested(stock) } }
    else -> emptyList()
}

/** What may be seen to before the first spin of a turn. */
private fun LifeState.errands() = listOfNotNull(
    Say.repay.then { repaid() }.takeIf { mover.loans > 0 && mover.cash >= REPAYMENT },
    Say.buy.then { copy(todo = listOf(Task.Shop) + todo) }.takeIf { uninsured.isNotEmpty() || stocksForSale.isNotEmpty() },
)

private fun LifeState.repaid() = changed(turn) { copy(cash = cash - REPAYMENT, loans = loans - 1) }.telling("pays off a loan")

/** Only one can be bought. */
internal val LifeState.stocksForSale get() = if (mover.stocks.isEmpty()) stocksLeft else emptyList()
