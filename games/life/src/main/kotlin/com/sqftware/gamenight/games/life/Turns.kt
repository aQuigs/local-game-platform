package com.sqftware.gamenight.games.life

import com.sqftware.gamenight.table.Deck
import com.sqftware.gamenight.table.Notice
import com.sqftware.gamenight.table.Seat
import com.sqftware.gamenight.table.Spinner
import com.sqftware.gamenight.table.dollars
import com.sqftware.gamenight.table.inTurnAfter
import com.sqftware.gamenight.table.named
import com.sqftware.gamenight.table.with
import kotlin.random.Random

/** What comes next by itself, one step at a time for all to see. */
internal fun LifeState.step(): LifeState? = when (val task = task) {
    is Task.Asked -> null
    null -> if (outcome == null) passed() else null
    Task.Spun -> stopped()
    is Task.Drive -> driven(task.left)
    Task.Land -> landed()
    is Task.DrawJob -> drawing(task)
    is Task.ShowJob -> done()
    Task.DrawHome -> housed()
    Task.DrawTile -> tiled()
    Task.DrawPension -> (PENSION * spun).let { done().earned(turn, it).telling("collects a pension of ${it.dollars}") }
    Task.Award -> awarded()
    is Task.Reveal -> revealed(task.seat)
}

/** With the task at hand done, and those that come of it [next]. */
internal fun LifeState.done(vararg next: Task) = copy(todo = next.toList() + todo.drop(1))

internal fun LifeState.telling(text: String, seat: Seat = turn) = copy(notice = Notice(text, seat))

/** To go on with [then] once the wheel has come to rest, before which nothing tells where it will. */
internal fun LifeState.spinning(then: (Int) -> Task): LifeState {
    val random = Random(seed)
    val number = Spinner.numbers.random(random)

    return done(Task.Spun, then(number)).copy(spun = number, spins = spins + 1, seed = random.nextLong(), speeder = null).telling("spins the wheel")
}

/** What [from] pays [to] someone or the bank, which lends them what they are short of. */
internal fun LifeState.paid(amount: Int, to: Seat? = null, from: Seat = turn): LifeState {
    val loans = loansFor(amount, from)
    val paid = earned(from, loans * LOAN - amount).changed(from) { copy(loans = this.loans + loans) }

    return (if (to == null) paid else paid.earned(to, amount)).telling("pays ${to?.named ?: "the bank"} ${amount.dollars}${borrowing(loans)}", from)
}

/** None once [seat] has come to retire, when nobody would collect them. */
internal fun LifeState.loansFor(amount: Int, seat: Seat = turn): Int {
    val short = (amount - player(seat).cash).coerceAtLeast(0)

    return if (player(seat).left == 0) 0 else (short + LOAN - 1) / LOAN
}

private fun borrowing(loans: Int) = if (loans == 0) "" else ", with ${if (loans == 1) "a loan" else "$loans loans"}"

internal fun LifeState.caught(speeder: Seat, officer: Seat) = paid(TICKET, officer, speeder).copy(speeder = null).telling("catches ${speeder.named} speeding, and collects ${TICKET.dollars}", officer)

internal fun LifeState.started(inCollege: Boolean) = if (inCollege) {
    done(Task.Spin(first = true)).moved(Road.college).changed(turn) { copy(loans = loans + 2) }.telling("starts college, with two loans to pay for it")
} else {
    done(*drawingJobs(), Task.Spin(first = true)).moved(Road.career).telling("starts a career")
}

internal fun LifeState.enrolled() = done(*drawingJobs(2, mayKeep = true)).charged(SCHOOL, Career.TEACHER)

/** A career and then a salary. */
private fun drawingJobs(count: Int = 1, mayKeep: Boolean = false) = arrayOf(Task.DrawJob(Deck.CAREER, count, mayKeep), Task.DrawJob(Deck.SALARY, count, mayKeep))

internal fun LifeState.hired(job: Job) = when (job) {
    is Career -> changed(turn) { copy(career = job) }.telling("is now in a new career: ${job.title}")
    is Salary -> changed(turn) { copy(salary = job) }.telling("has a salary of ${job.pay.dollars}")
}

internal fun LifeState.tradedSalary(with: Seat) =
    done().changed(turn) { copy(salary = player(with).salary) }.changed(with) { copy(salary = mover.salary) }.telling("trades salaries with ${with.named}")

/** With [ware] bought and the task at hand done, or asked first where it takes a loan. */
internal fun LifeState.buying(ware: Ware) = if (loansFor(cost(ware)) == 0) done().bought(ware) else copy(todo = listOf(Task.Borrow(ware)) + todo)

internal fun LifeState.bought(ware: Ware): LifeState {
    val paid = paid(cost(ware))
    val price = cost(ware).dollars + borrowing(loansFor(cost(ware)))

    return when (ware) {
        is Stock -> paid.invested(ware).telling("buys stock ${ware.number} for $price")
        is Policy -> paid.changed(turn) { copy(policies = policies + ware) }.telling("insures their ${ware.name.lowercase()} for $price")
    }
}

internal fun LifeState.invested(stock: Stock) = changed(turn) { copy(stocks = stocks + stock) }.telling("has stock ${stock.number}")

internal fun LifeState.divested(stock: Stock) = changed(turn) { copy(stocks = stocks - stock) }.telling("loses stock ${stock.number}")

internal fun LifeState.tookTile(from: Seat): LifeState {
    val tile = player(from).tiles.last()

    return done().changed(from) { copy(tiles = tiles - tile) }.changed(turn) { copy(tiles = tiles + tile) }.telling("takes a LIFE tile from ${from.named}")
}

internal fun LifeState.retired(to: Estate): LifeState {
    val retired = changed(turn) { copy(estate = to, spot = null) }

    return when {
        to == Estate.MILLIONAIRE -> retired.done().telling("retires to ${to.title}")
        tiles.isEmpty() -> retired.done().telling("retires to ${to.title}, with no LIFE tiles left")
        else -> retired.done(Task.DrawTile).telling("retires to ${to.title}")
    }
}

internal fun LifeState.changed(seat: Seat, change: Player.() -> Player) = copy(players = players.with(seat, player(seat).change()))

private fun LifeState.moved(to: Int) = changed(turn) { copy(spot = to) }.copy(lastMoved = turn)

private fun LifeState.earned(seat: Seat, amount: Int) = changed(seat) { copy(cash = cash + amount) }

/** To whoever is next, or once everyone has retired to the end. */
private fun LifeState.passed(): LifeState {
    val next = seats.filterNot(::isRetired).inTurnAfter(turn).firstOrNull() ?: return copy(todo = listOf(Task.Award) + seats.map(Task::Reveal))
    val player = player(next)

    return when {
        player.losesTurn -> copy(turn = next).changed(next) { copy(losesTurn = false) }.telling("misses a turn", next)
        player.spot == null -> copy(turn = next, todo = opening)
        else -> copy(turn = next, todo = listOf(Task.Spin(first = true)))
    }
}

/** The number pays whoever has stock in it, and a 10 is too fast. */
private fun LifeState.stopped(): LifeState {
    val investor = seats.firstOrNull { seat -> player(seat).stocks.any { it.number == spun } }
    val officer = holder(Career.POLICE_OFFICER).takeIf { spun == Spinner.numbers.last && it != turn }
    val told = done().telling("spins $spun")

    return when {
        investor == turn -> told.earned(turn, DIVIDEND).telling("spins $spun, and collects ${DIVIDEND.dollars}")
        investor != null -> told.earned(investor, DIVIDEND).telling("spins $spun, which pays ${investor.named} ${DIVIDEND.dollars}")
        officer == null -> told
        rules[Life.callingOut] -> told.copy(speeder = turn)
        else -> told.caught(turn, officer)
    }
}

/** One space on, as long as there are more to go or somebody else is here. */
private fun LifeState.driven(left: Int): LifeState {
    val spot = checkNotNull(mover.spot)
    if (left == 0 && !isTaken(spot)) return done(Task.Land)

    val more = maxOf(left, 1)
    val next = Road.after(spot).singleOrNull() ?: return done(Task.Turn(more))

    return turned(next, more)
}

/** The first of so many spaces [left] is [spot]. */
internal fun LifeState.turned(spot: Int, left: Int): LifeState {
    val effect = Road.spaces[spot].effect
    val isPassing = left > 1 || isTaken(spot)
    val moved = done(if (effect is Effect.Stop) Task.Land else Task.Drive(left - 1)).moved(spot)

    return if (effect == Effect.PayDay && isPassing) moved.salaried() else moved
}

private fun LifeState.salaried() = checkNotNull(mover.salary).pay.let { earned(turn, it).telling("collects ${it.dollars} on Pay Day") }

private fun LifeState.landed(): LifeState = when (val effect = Road.spaces[checkNotNull(mover.spot)].effect) {
    Effect.Start -> done()
    Effect.PayDay -> done().salaried()
    is Effect.Collect -> done().earned(turn, effect.amount).telling("collects ${effect.amount.dollars}")
    is Effect.Pay -> when {
        effect.unless in mover.policies -> done().telling("is insured, and pays nothing")
        effect.perChild && mover.children == 0 -> done().telling("has no children to pay for")
        else -> done().charged(effect.amount * if (effect.perChild) mover.children else 1, effect.to)
    }
    Effect.TaxesDue -> done().charged(checkNotNull(mover.salary).taxes, Career.ACCOUNTANT)
    Effect.GoodLife -> done(Task.DrawTile)
    is Effect.Birth -> done(Task.DrawTile).changed(turn) { copy(riders = riders + effect.babies) }.telling(if (effect.babies.size == 1) "has a baby" else "has twins")
    Effect.LoseTurn -> done().changed(turn) { copy(losesTurn = true) }.telling("loses their next turn")
    Effect.SpinAgain -> if (isLeading) done().telling("is in the lead, and doesn't spin again") else done(Task.Spin()).telling("spins again")
    Effect.NewCareer -> done(*drawingJobs()).telling("starts a new career")
    Effect.StockGain -> if (stocksLeft.isEmpty()) done().telling("finds no stock left") else done(Task.PickStock)
    Effect.StockLoss -> when (mover.stocks.size) {
        0 -> done().telling("has no stock to lose")
        1 -> done().divested(mover.stocks.single())
        else -> done(Task.ReturnStock)
    }
    Effect.Pension -> done(Task.SpinPension)
    Effect.NightSchool -> done(Task.Enroll)
    Effect.SalaryTrade -> if (traders.isEmpty()) done().telling("has nobody to trade salaries with") else done(Task.TradeSalary)
    Effect.JobSearch -> done(*drawingJobs(3), Task.Spin()).changed(turn) { copy(hasDegree = true) }.telling("graduates")
    Effect.Wedding -> done(Task.PickPeg, Task.DrawTile, Task.Spin()).telling("gets married")
    Effect.HouseHunt -> done(Task.DrawHome, Task.InsureHome, Task.Spin()).telling("is buying a house")
    Effect.Retirement -> retiring()
}

private fun LifeState.retiring(): LifeState {
    val debt = mover.loans * REPAYMENT

    return done(Task.PickEstate).changed(turn) { copy(cash = cash - debt, loans = 0) }.telling(if (debt == 0) "retires" else "retires, and repays ${debt.dollars}")
}

/** What a space costs goes to whoever has the [career] on it, which costs them nothing themselves. */
private fun LifeState.charged(amount: Int, career: Career?): LifeState {
    val holder = career?.let(::holder)

    return if (holder == turn) telling("is the ${career.title}, and pays nothing") else paid(amount, holder)
}

/** One card is theirs at once, and more are for them to choose from. Where none is left that they could have, they keep their own. */
private fun LifeState.drawing(task: Task.DrawJob): LifeState {
    val random = Random(seed)
    val jobs = jobsLeft(task.deck).shuffled(random).take(task.count)
    val state = copy(seed = random.nextLong())

    return when {
        jobs.isEmpty() -> state.done()
        task.count > 1 -> state.done(Task.PickJob(jobs, task.mayKeep))
        else -> state.done(Task.ShowJob(jobs.single())).hired(jobs.single())
    }
}

private fun LifeState.housed(): LifeState {
    val random = Random(seed)
    val home = homesLeft.random(random)

    return done().paid(home.price).changed(turn) { copy(home = home) }.copy(seed = random.nextLong())
}

private fun LifeState.tiled(): LifeState = when {
    tiles.isNotEmpty() -> done().copy(tiles = tiles.drop(1)).changed(turn) { copy(tiles = tiles + this@tiled.tiles.first()) }.telling("gets a LIFE tile")
    !rules[Life.takingTiles] || givers.isEmpty() -> done().telling("finds no LIFE tiles left")
    givers.size == 1 -> tookTile(givers.single())
    else -> done(Task.TakeTile)
}

/** Those who tie share them. */
private fun LifeState.awarded(): LifeState {
    val millionaires = seats.filter { player(it).estate == Estate.MILLIONAIRE }
    if (millionaires.isEmpty()) return done().copy(notice = Notice("Nobody is at Millionaire Estates"))

    val most = millionaires.maxOf { player(it).cash }
    val richest = millionaires.filter { player(it).cash == most }
    val each = prize.size / richest.size
    val shared = richest.foldIndexed(this) { index, state, seat -> state.changed(seat) { copy(tiles = tiles + prize.drop(index * each).take(each)) } }

    return shared.done().copy(prize = prize.drop(each * richest.size), notice = Notice("${richest.joinToString(" and ") { it.named }} ${if (richest.size == 1) "is" else "are"} the richest at Millionaire Estates: $each LIFE tiles"))
}

private fun LifeState.revealed(seat: Seat) = done().copy(revealed = revealed + seat).telling("has ${player(seat).tiles.sumOf { it.worth }.dollars} in LIFE tiles", seat)
