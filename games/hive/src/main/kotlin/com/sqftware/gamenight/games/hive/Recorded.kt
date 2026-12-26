package com.sqftware.gamenight.games.hive

import com.sqftware.gamenight.table.Recording
import com.sqftware.gamenight.table.moved

/** A short game up to its end, for a newcomer to watch. */
internal val recorded = Recording(seats = 2, seed = 1, still = 15, "Surround the other queen bee with tiles, on all six of its sides.", listOf(
    moved(0, """{"type":"play","from":{"name":"reserve","seat":0},"positions":[4],"to":{"name":"0,0"}}""", "Ann has the white tiles and goes first. She places an ant."),
    moved(1, """{"type":"play","from":{"name":"reserve","seat":1},"positions":[1],"to":{"name":"1,0"}}""", "Bea's first tile has to touch it. It's a spider."),
    moved(0, """{"type":"play","from":{"name":"reserve","seat":0},"positions":[2],"to":{"name":"0,-1"}}""", "From now on, a new tile may only touch its own color. Ann adds a beetle."),
    moved(1, """{"type":"play","from":{"name":"reserve","seat":1},"positions":[4],"to":{"name":"2,-1"}}""", "Bea does the same with an ant, on her side of the hive."),
    moved(0, """{"type":"play","from":{"name":"reserve","seat":0},"positions":[3],"to":{"name":"-1,1"}}""", "Ann adds a grasshopper."),
    moved(1, """{"type":"play","from":{"name":"reserve","seat":1},"positions":[3],"to":{"name":"1,1"}}""", "So does Bea."),
    moved(0, """{"type":"play","from":{"name":"reserve","seat":0},"positions":[0],"to":{"name":"-2,2"}}""", "It's Ann's fourth turn, so her queen bee has to come out now."),
    moved(1, """{"type":"play","from":{"name":"reserve","seat":1},"positions":[0],"to":{"name":"0,2"}}""", "Bea has to place hers too. From now on, both can also move their tiles."),
    moved(0, """{"type":"play","from":{"name":"0,-1"},"positions":[0],"to":{"name":"0,0"}}""", "A beetle can climb. Ann's goes up onto her own ant."),
    moved(1, """{"type":"play","from":{"name":"2,-1"},"positions":[0],"to":{"name":"-2,1"}}""", "Bea's ant runs around the edge of the hive, and stops beside Ann's queen bee."),
    moved(0, """{"type":"play","from":{"name":"0,0"},"positions":[1],"to":{"name":"0,1"}}""", "The beetle comes down again, beside Bea's queen bee."),
    moved(1, """{"type":"play","from":{"name":"0,2"},"positions":[0],"to":{"name":"-1,2"}}""", "Bea's queen bee slides away, one place at a time. But three of its sides are taken now."),
    moved(0, """{"type":"play","from":{"name":"-2,2"},"positions":[0],"to":{"name":"-2,3"}}""", "Ann's queen bee slides away too, and has only one side taken."),
    moved(1, """{"type":"play","from":{"name":"-2,1"},"positions":[0],"to":{"name":"-3,3"}}""", "Bea's ant goes after it."),
    moved(0, """{"type":"play","from":{"name":"0,0"},"positions":[0],"to":{"name":"0,2"}}""", "Ann's own ant is free again. It takes a fourth side of Bea's queen bee."),
    moved(1, """{"type":"play","from":{"name":"reserve","seat":1},"positions":[2],"to":{"name":"2,-1"}}""", "Bea places her second beetle."),
    moved(0, """{"type":"play","from":{"name":"reserve","seat":0},"positions":[2],"to":{"name":"-2,1"}}""", "Ann places hers, close to Bea's queen bee."),
    moved(1, """{"type":"play","from":{"name":"1,1"},"positions":[0],"to":{"name":"-1,3"}}""", "Bea's grasshopper jumps to Ann's queen bee. But it lands beside her own queen bee too!"),
    moved(0, """{"type":"play","from":{"name":"-2,1"},"positions":[0],"to":{"name":"-2,2"}}""", "Ann's beetle takes the last side. Bea's queen bee is surrounded, and Ann wins!"),
))
