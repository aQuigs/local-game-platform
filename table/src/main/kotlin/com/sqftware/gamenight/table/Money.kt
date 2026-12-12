package com.sqftware.gamenight.table

import kotlin.math.abs

/** An amount of play money, as it is printed and said. */
val Int.dollars: String get() = (if (this < 0) "-$" else "$") + "${abs(this)}".reversed().chunked(3).joinToString(",").reversed()
