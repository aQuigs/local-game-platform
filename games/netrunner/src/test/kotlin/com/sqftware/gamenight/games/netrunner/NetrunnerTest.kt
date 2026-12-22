package com.sqftware.gamenight.games.netrunner

import com.sqftware.gamenight.table.GameContract

class NetrunnerTest : GameContract<Table>(Netrunner) {
    override val seeds = 1L..20L
}
