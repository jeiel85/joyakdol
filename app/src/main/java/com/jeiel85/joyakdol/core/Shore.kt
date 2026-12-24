package com.jeiel85.joyakdol.core

import kotlin.random.Random

/** Shore [number]: stones with pictures, two or more of each, to be taken away in pairs. The number seeds it, so it is the same for everyone. */
class Shore(val number: Int) {
    val wide: Int
    val tall: Int
    val kinds: Int
    /** The picture on the stone of every cell at the start. */
    val start: IntArray

    val cells get() = wide * tall

    init {
        val (w, h) = SIZES[((number - 1) / 3).coerceAtMost(SIZES.lastIndex)]
        wide = w; tall = h
        // Four stones of a picture as a rule; fewer pictures make an easier shore.
        kinds = ((cells + 3) / 4).coerceAtMost(KINDS)
        start = mixed(IntArray(cells) { (it / 2) % kinds }, 0)
    }

    /** The stones of [tiles] laid out anew in the cells that hold one, so that at least one pair can be taken. The [turn]th mixing of a shore is always the same. */
    fun mixed(tiles: IntArray, turn: Int): IntArray {
        val random = Random(number * 7919L + 37 + 1000003L * turn)
        val places = tiles.indices.filter { tiles[it] >= 0 }; val out = tiles.copyOf()
        do { val deal = places.map { tiles[it] }.shuffled(random); places.forEachIndexed { i, p -> out[p] = deal[i] } } while (places.isNotEmpty() && pair(out) == null)
        return out
    }

    /**
     * The way from the stone at [a] to the stone at [b]: straight runs over bare cells or round the outside of the shore, with two turns at most.
     * Null when there is none. The way is given by its corners, both stones included, as x and y where the shore's own cells start at 1.
     */
    fun way(tiles: IntArray, a: Int, b: Int): List<Pair<Int, Int>>? {
        if (a == b || a !in tiles.indices || b !in tiles.indices || tiles[a] < 0 || tiles[b] < 0) return null
        val w = wide + 2; val h = tall + 2
        fun wider(cell: Int) = (cell / wide + 1) * w + cell % wide + 1
        val from = wider(a); val to = wider(b)
        fun bare(p: Int): Boolean { val x = p % w - 1; val y = p / w - 1; return x !in 0 until wide || y !in 0 until tall || tiles[y * wide + x] < 0 }
        val turns = IntArray(w * h) { 9 }; val back = IntArray(w * h) { -1 }
        var edge = listOf(from); turns[from] = -1
        for (t in 0..2) {
            val next = ArrayList<Int>()
            for (p in edge) for ((dx, dy) in DIRS) {
                var x = p % w + dx; var y = p / w + dy
                while (x in 0 until w && y in 0 until h) {
                    val q = y * w + x
                    if (q != to && !bare(q)) break
                    if (turns[q] > t) { turns[q] = t; back[q] = p; next += q }
                    if (q == to) break
                    x += dx; y += dy
                }
            }
            if (turns[to] <= t) break
            edge = next
        }
        if (turns[to] > 2) return null
        val out = ArrayList<Pair<Int, Int>>(); var p = to
        while (p >= 0) { out.add(0, p % w to p / w); p = back[p] }
        return out
    }

    /** Two stones with the same picture that can be taken now; null when there are none. */
    fun pair(tiles: IntArray): Pair<Int, Int>? {
        for (a in tiles.indices) if (tiles[a] >= 0) for (b in a + 1 until tiles.size) if (tiles[b] == tiles[a] && way(tiles, a, b) != null) return a to b
        return null
    }

    companion object {
        /** There are pictures for this many kinds of stone. */
        const val KINDS = 18
        private val DIRS = listOf(0 to -1, 1 to 0, 0 to 1, -1 to 0)
        private val SIZES = listOf(4 to 5, 5 to 6, 6 to 6, 6 to 7, 6 to 8, 7 to 8, 7 to 10, 8 to 10, 8 to 11)
    }
}
