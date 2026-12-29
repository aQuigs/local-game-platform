package com.sqftware.gamenight

import com.sqftware.gamenight.games.catalog.Catalog
import com.sqftware.gamenight.table.Game

/** What [each] comes to for every game in the catalog, in its order, several at a time: there are so many that one after another takes minutes. */
fun <T> ofEveryGame(each: (Game<*>) -> T): List<T> = Catalog.parallelStream().map(each).toList()
