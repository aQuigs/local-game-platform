package com.sqftware.gamenight.games.life

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** The first turns of The Game of Life, one player starting work and the other going to college first, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 222, still = 9, "Drive from your first job to retirement. Whoever has the most money at the end wins.", listOf(
    moved(1, """{"type":"say","word":"Pink peg"}""", "Bea goes first, and picks a peg to drive her car."),
    moved(1, """{"type":"say","word":"Career","at":[{"name":"space 12"}]}""", "She starts a career at once. The cards make her an artist, with a low salary of \$20,000."),
    moved(1, """{"type":"say","word":"Spin","at":[{"name":"spinner"}]}""", "She spins 8, past two Pay Days that pay her salary, to a ski accident that costs \$5,000."),
    moved(0, """{"type":"say","word":"Pink peg"}""", "Ann is next, and picks a peg to drive hers."),
    moved(0, """{"type":"say","word":"College","at":[{"name":"space 0"}]}""", "She goes to college first, with \$40,000 in loans. After that, she can pick her job."),
    moved(0, """{"type":"say","word":"Spin","at":[{"name":"spinner"}]}""", "She spins 3 and makes friends, for a LIFE tile. What it's worth shows only at the end."),
    moved(1, """{"type":"say","word":"Spin","at":[{"name":"spinner"}]}""", "Bea spins 9, but every car has to stop at a red space. This one is her wedding."),
    moved(1, """{"type":"say","word":"Blue peg"}""", "A second peg gets into her car, and she gets a LIFE tile too."),
    moved(1, """{"type":"say","word":"Spin","at":[{"name":"spinner"}]}""", "After a red space, she spins again. Her honeymoon is worth another tile."),
    moved(0, """{"type":"say","word":"Spin","at":[{"name":"spinner"}]}""", "Ann spins 9, up to the end of college. Now she can pick one of three careers."),
    moved(0, """{"type":"flip","from":{"name":"pick ACCOUNTANT"},"to":{"name":"pick ACCOUNTANT"},"word":"Choose"}""", "She picks accountant. Whoever has to pay taxes will pay them to her."),
    moved(0, """{"type":"flip","from":{"name":"pick SALARY_90"},"to":{"name":"pick SALARY_90"},"word":"Choose"}""", "She gets to pick a salary too, and takes the highest of the three."),
    moved(0, """{"type":"say","word":"Spin","at":[{"name":"spinner"}]}""", "She spins again, to a Pay Day. \$90,000 is already more than college cost her."),
))
