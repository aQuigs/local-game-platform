package com.sqftware.gamenight.table

import kotlin.math.abs
/** With a comma after every three figures: 10,000. */
val Int.grouped: String get() = (if (this < 0) "-" else "") + "${abs(this)}".reversed().chunked(3).joinToString(",").reversed()

/** How much more there is, or less. */
val Int.signed: String get() = if (this < 0) written else "+$this"

/** So many, as it is written, with a minus sign rather than a hyphen. */
val Int.written: String get() = "$this".replace('-', '−')
