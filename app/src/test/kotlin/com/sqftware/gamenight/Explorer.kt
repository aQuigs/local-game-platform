package com.sqftware.gamenight

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/** Touches from a new start, where nothing instead of one goes back. */
private typealias Way = List<Touchable?>

/** [alike] is what it shares with others beside it, as the games of a list, and its [name] tells it from them. */
private class Touchable(val node: SemanticsNode, val alike: String, val name: String) {
    val id = alike to name
    var isTouched = false

    /** One of several to choose from, which all lead to the same. */
    val isChoice = ':' in name || SemanticsProperties.Selected in node.config && node.config.getOrNull(SemanticsProperties.Role) != Role.Tab
}

/**
 * Touches everything there is to touch in an app, wherever that leads, and looks at each window on its way for what nobody could use. Of a crowd alike, as the games of a
 * list, it touches the one that says [mostly], or else a few. It goes by what a [screen] says of itself alone, so it needs to be told of nothing new.
 */
internal class Explorer(private val compose: ComposeContentTestRule, private val mostly: String? = null, private val screen: () -> String) {
    /** What is wrong with each place it has been to, which is named for its screen first. */
    val faults = mutableMapOf<String, MutableSet<String>>()

    /** What it saw and could not find again. */
    val lost: List<String> get() = missed.filterNot { it.first.isTouched }.map { "${it.alike} ${it.name}" }
    private val missed = mutableListOf<Touchable>()

    /** All that is alike, by name, as each was first seen. */
    private val seen = mutableMapOf<String, MutableMap<String, Touchable>>()

    /** Where many were beside each other, which are then told apart by what they do and not by where they are. */
    private val lists = mutableSetOf<String>()

    /** Since when what is on top is awaited. */
    private var since: TimeMark? = null

    /**
     * Until nothing is left, or a window takes too long for it to go on. A way ends where it [is over][isOver]. What there is to touch depends on all that was touched before, so it comes back for what it saw and did
     * not get to by the very touches that led there, from a new [start].
     */
    fun explore(start: () -> Unit, isOver: () -> Boolean = { false }) {
        start()
        val home = screen()

        // The shortest way to all that is said at once, which leaves out what changed nothing, and to what is left. Where what it changed is not said, only the whole way leads there
        val arrivals = mutableMapOf<String, Way>()
        val short = mutableMapOf<Pair<String, String>, Way>()
        val whole = mutableMapOf<Pair<String, String>, Way>()
        var way: Way = emptyList()
        var steps = 0

        fun follow(way: Way): Boolean {
            start()
            return way.all(::again)
        }

        do {
            var gone = way
            var backs = 0

            while (backs <= MOST_BACK) {
                check(++steps < MOST_STEPS) { "There is no end to what can be touched" }
                top()
                if (isOver()) break
                if (!look()) return

                way = arrivals.shortest(windows().flatMap { it.all() }.joinToString(prefix = screen()) { it.said }, way)
                val wanted = touchables().filter { it.isWanted }
                for (each in wanted) {
                    short.shortest(each.id, way + each)
                    whole.shortest(each.id, gone + each)
                }

                // Once there is nothing more, what was done may show behind
                val next = wanted.firstOrNull()
                if (next == null && screen() == home && windows().size == 1) break
                backs = if (next == null) backs + 1 else 0
                way = way + next
                gone = gone + next
                touch(next)
            }

            short.values.removeAll { !it.last()!!.isWanted }
            way = short.values.minByOrNull { it.size }.orEmpty()
            way.lastOrNull()?.let { goal ->
                short -= goal.id
                way = sequenceOf(way, whole.getValue(goal.id)).firstOrNull(::follow) ?: emptyList<Touchable>().also { missed += goal; start() }
            }
        } while (way.isNotEmpty() || short.isNotEmpty())
    }

    private fun <T> MutableMap<T, Way>.shortest(to: T, way: Way): Way = merge(to, way) { old, new -> if (new.size < old.size) new else old }!!

    private val Touchable.first: Touchable get() = seen.getValue(alike).getValue(name)

    /** Whether it says what matters most, and so stands for all alike. */
    private val Touchable.isMostly: Boolean get() = mostly != null && mostly in node.words

    /** Of a crowd, one is, or a few are. */
    private val Touchable.isWanted: Boolean get() {
        val all = seen.getValue(alike).values
        val few = if (isChoice) A_CHOICE else A_FEW

        return !first.isTouched && (all.size <= CROWD && !isChoice || isMostly || all.none { it.isMostly } && all.count { it.isTouched } < few)
    }

    /** Touches what is now where that was, or answers that there is nothing. What another phone has to answer first may take a moment. */
    private fun again(touch: Touchable?): Boolean {
        if (touch == null) return true.also { touch(null) }

        val until = TimeSource.Monotonic.markNow() + MOMENT
        do {
            val now = touchables()
            val it = now.filter { it.name == touch.name }.maxByOrNull { it.alike == touch.alike } ?: now.find { it.alike == touch.alike }
            if (it != null) return true.also { _ -> touch(it) }
        } while (until.hasNotPassedNow())

        return false
    }

    private fun touch(touch: Touchable?) {
        since = TimeSource.Monotonic.markNow()
        if (touch == null) return compose.back()

        touch.first.isTouched = true
        compose.runOnUiThread { touch.node.config[SemanticsActions.OnClick].action?.invoke() }
    }

    /** Notes what is wrong with the window on top, and answers whether it came soon enough. */
    fun look(): Boolean {
        val (place) = top()
        val slow = since?.elapsedNow()?.takeIf { it > LONGEST_WAIT / 2 }
        since = null
        faults.getOrPut(place, ::mutableSetOf) += windows(isBare = true).last().all().flatMap(::faultsOf) + listOfNotNull(slow?.let { "takes $it to show" })

        return slow == null
    }

    /** Where it is, and the window on top there once it has come, since what it shows may still be read from storage. */
    private fun top(): Pair<String, SemanticsNode> {
        var windows = windows()
        compose.waitUntil(LONGEST_WAIT.inWholeMilliseconds) { windows.lastOrNull()?.all()?.any { it.canBeTouched } ?: false || false.also { windows = windows() } }
        val tag = windows.last().all().firstNotNullOfOrNull { it.tag }?.substringBefore(':').orEmpty()

        return "${screen()} $tag ${windows.size}" to windows.last()
    }

    private fun windows(isBare: Boolean = false) = compose.onAllNodes(isRoot(), useUnmergedTree = isBare).fetchSemanticsNodes()

    private fun faultsOf(node: SemanticsNode): List<String> {
        val above = generateSequence(node) { it.parent }
        // None where it is out of sight
        val text = buildList { node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(this) }.firstOrNull()
        val mostLines = if (above.any { it.canBeTouched }) MOST_TO_TOUCH else MOST_TO_READ
        val screens = node.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange)?.run { 1 + maxValue() / maxOf(1, node.size.height) } ?: 0f
        val most = if (above.any { SemanticsProperties.IsPopup in it.config || SemanticsProperties.PaneTitle in it.config }) MOST_TO_CHOOSE else MOST_SCREENS

        return listOfNotNull(
            text?.takeIf { it.lineCount > mostLines }?.let { "says this in ${it.lineCount} lines: ${it.layoutInput.text}" },
            "is ${screens.toInt()} screens long".takeIf { screens > most },
        )
    }

    private fun touchables(): List<Touchable> = top().let { (place, window) -> touchables(window, place) }

    /** What there is to touch in a [node] and below, whose kind and place so far is [alike]. */
    private fun touchables(node: SemanticsNode, alike: String): List<Touchable> {
        val below = node.children
        if (below.size > MANY) lists += alike
        val isFree = node.canBeTouched && SemanticsProperties.Disabled !in node.config && SemanticsActions.Dismiss !in node.config && node.words !in listOf("Back", "Close sheet")

        // Its numbers may change with every touch
        val here = Touchable(node, "$alike ${node.tag?.takeWhile { it.isLetter() }}", node.tag ?: node.words.filterNot { it.isDigit() }).takeIf { isFree }
        here?.let { seen.getOrPut(it.alike, ::mutableMapOf).putIfAbsent(it.name, it) }

        return listOfNotNull(here) + below.flatMapIndexed { index, it ->
            touchables(it, "$alike.${if (alike in lists) it.config.getOrNull(SemanticsProperties.Role) else index}")
        }
    }

    private val SemanticsNode.canBeTouched: Boolean get() = SemanticsActions.OnClick in config

    private val SemanticsNode.tag: String? get() = config.getOrNull(SemanticsProperties.TestTag)

    private val SemanticsNode.words: String get() = (config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() + config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }).joinToString(" ")

    /** All that tells it from another, and from how it was, as whether it is on. */
    private val SemanticsNode.said: String get() = "$tag $words ${config.getOrNull(SemanticsProperties.ToggleableState)} ${config.getOrNull(SemanticsProperties.Selected)} ${SemanticsProperties.Disabled in config}"

    private fun SemanticsNode.all(): Sequence<SemanticsNode> = sequenceOf(this) + children.asSequence().flatMap { it.all() }

    private companion object {
        /** How many lines something says at most, where any more to touch are a paragraph, which nobody reads to tell it from the next. */
        const val MOST_TO_TOUCH = 5
        const val MOST_TO_READ = 20

        /** How many screens there are to go through at most, in a list and in what opens to choose from. */
        const val MOST_SCREENS = 12f
        const val MOST_TO_CHOOSE = 4f

        /** Of which half is far more than anything takes that does not take longer the more there is, even on a busy machine. */
        val LONGEST_WAIT = 10.seconds
        val MOMENT = 200.milliseconds

        /** More than so many alike are a crowd, and so many of them are touched, or of what there is to choose from. */
        const val CROWD = 12
        const val A_FEW = 3
        const val A_CHOICE = 2

        /** More than so many beside each other are a list. */
        const val MANY = 6

        const val MOST_BACK = 8
        const val MOST_STEPS = 3_000
    }
}
