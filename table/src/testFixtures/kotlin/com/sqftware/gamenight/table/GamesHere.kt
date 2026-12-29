package com.sqftware.gamenight.table

import java.io.File

/**
 * The games of the module that a test runs for, as its task says where to find their classes, for a test of every game to be one of each game's own: a
 * change to one runs none of the others'.
 */
val gamesHere: List<Game<*>> by lazy {
    val folders = checkNotNull(System.getProperty("games")) { "No module says which games these are" }.split(File.pathSeparator).map(::File)
    val classes = folders.flatMap { folder -> folder.walk().filter { it.extension == "class" }.map { it.relativeTo(folder).path.removeSuffix(".class").replace(File.separatorChar, '.') } }
    val games = classes.map { Class.forName(it, false, Game::class.java.classLoader) }.filter { Game::class.java.isAssignableFrom(it) }.mapNotNull { it.theOnlyOne as Game<*>? }

    games.sortedBy { it.name }.also { check(it.isNotEmpty()) { "No game in $folders" } }
}

/** The object that this class is of, if it is of one, as every game in the catalog is. */
val Class<*>.theOnlyOne: Any? get() = declaredFields.firstOrNull { it.name == "INSTANCE" }?.get(null)
