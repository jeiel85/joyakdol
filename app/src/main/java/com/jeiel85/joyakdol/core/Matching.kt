package com.jeiel85.joyakdol.core

/** One shore being cleared: the pairs taken so far. [log] is an earlier [Matching.log]. */
class Matching(val shore: Shore, log: String = "") {
    private var tiles = shore.start.copyOf()
    private val taken = ArrayList<Pair<Int, Int>>()
    /** How often the water has mixed the stones because no pair could be taken. */
    var mixings = 0; private set
    /** The last pair made the water mix the stones. */
    var mixed = false; private set

    init {
        // A log is used only when every pair in it could have been taken.
        val old = log.split(";").filter { it.isNotEmpty() }.map { p -> p.split(",").map { it.toIntOrNull() } }
        if (!old.all { it.size == 2 && it[0] != null && it[1] != null && take(it[0]!!, it[1]!!) != null }) reset()
    }

    /** The picture on the stone at [cell], or -1 where there is none. */
    fun at(cell: Int) = tiles[cell]
    val pairs get() = taken.size
    val last get() = taken.lastOrNull()
    val left get() = tiles.count { it >= 0 }
    val log get() = taken.joinToString(";") { "${it.first},${it.second}" }
    val done get() = left == 0

    /**
     * Takes the stones at [a] and [b] when they show the same picture and a way joins them; returns that way, or null.
     * When no pair is left to take after that, the water mixes the stones that remain.
     */
    fun take(a: Int, b: Int): List<Pair<Int, Int>>? {
        if (a !in tiles.indices || b !in tiles.indices || tiles[a] < 0 || tiles[a] != tiles[b]) return null
        val way = shore.way(tiles, a, b) ?: return null
        tiles[a] = -1; tiles[b] = -1; taken += a to b
        mixed = !done && shore.pair(tiles) == null
        if (mixed) tiles = shore.mixed(tiles, ++mixings)
        return way
    }

    /** Puts the last pair back, and the stones as they lay before it; false when none was taken, or the shore is done. */
    fun undo(): Boolean {
        if (taken.isEmpty() || done) return false
        val keep = taken.dropLast(1); reset(); keep.forEach { (a, b) -> take(a, b) }
        return true
    }

    fun reset() { tiles = shore.start.copyOf(); taken.clear(); mixings = 0; mixed = false }

    /** A pair that can be taken now; null when the shore is done. */
    fun hint() = if (done) null else shore.pair(tiles)
}
