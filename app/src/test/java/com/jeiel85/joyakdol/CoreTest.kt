package com.jeiel85.joyakdol

import com.jeiel85.joyakdol.core.Matching
import com.jeiel85.joyakdol.core.Shore
import org.junit.Assert.*
import org.junit.Test

class CoreTest {
    private val shores = (1..30).map { Shore(it) }
    /** A shore of [rows] where a digit is a stone with that picture and a dot a bare cell, to try ways on. */
    private fun lay(shore: Shore, vararg rows: String) = IntArray(shore.cells) { rows[it / shore.wide][it % shore.wide].let { c -> if (c == '.') -1 else c - '0' } }

    @Test fun `every shore is full of stones in pairs, and a pair can be taken at once`() = shores.forEach { s ->
        assertEquals(0, s.cells % 2); assertTrue(s.start.all { it in 0 until s.kinds }); assertTrue(s.kinds <= Shore.KINDS)
        val of = s.start.groupBy { it }.mapValues { it.value.size }
        assertEquals("shore ${s.number}", s.kinds, of.size); assertTrue("shore ${s.number} $of", of.values.all { it % 2 == 0 })
        val pair = s.pair(s.start); assertNotNull("shore ${s.number}", pair)
        assertEquals(s.start[pair!!.first], s.start[pair.second]); assertNotNull(s.way(s.start, pair.first, pair.second))
    }

    @Test fun `a shore is the same every time and later ones are bigger`() {
        for (n in listOf(1, 11, 27)) assertArrayEquals(Shore(n).start, Shore(n).start)
        assertEquals(20, shores[0].cells); assertEquals(5, shores[0].kinds); assertEquals(88, shores.last().cells); assertEquals(Shore.KINDS, shores.last().kinds)
        assertTrue(shores.zipWithNext().all { (a, b) -> a.cells <= b.cells && a.kinds <= b.kinds })
        assertFalse(shores[0].start.contentEquals(shores[1].start))
    }

    /** Whether a way with two turns at most exists, found another way than the game does: by trying every pair of corners. */
    private fun joinable(s: Shore, t: IntArray, a: Int, b: Int): Boolean {
        fun bare(x: Int, y: Int) = x !in 1..s.wide || y !in 1..s.tall || t[(y - 1) * s.wide + x - 1] < 0
        fun clear(p: Pair<Int, Int>, q: Pair<Int, Int>): Boolean {   // a straight run, its ends not looked at
            if (p.first != q.first && p.second != q.second) return false
            return if (p.first == q.first) (minOf(p.second, q.second) + 1 until maxOf(p.second, q.second)).all { bare(p.first, it) } else (minOf(p.first, q.first) + 1 until maxOf(p.first, q.first)).all { bare(it, p.second) }
        }
        val p = a % s.wide + 1 to a / s.wide + 1; val q = b % s.wide + 1 to b / s.wide + 1
        if (clear(p, q)) return true
        for (x in 0..s.wide + 1) { val c = x to p.second; val d = x to q.second
            if ((c == p || bare(c.first, c.second) && clear(p, c)) && (d == q || bare(d.first, d.second) && clear(d, q)) && (c == d || clear(c, d)) && c != q && d != p) return true }
        for (y in 0..s.tall + 1) { val c = p.first to y; val d = q.first to y
            if ((c == p || bare(c.first, c.second) && clear(p, c)) && (d == q || bare(d.first, d.second) && clear(d, q)) && (c == d || clear(c, d)) && c != q && d != p) return true }
        return false
    }

    @Test fun `a way runs straight, round one corner or round two, over bare cells and round the outside, never through a stone`() {
        val s = shores[0]   // four wide, five down
        val t = lay(s, "1..1", "2332", ".4..", "5.45", "6776")
        assertEquals(listOf(1 to 1, 4 to 1), s.way(t, 0, 3))                       // straight over bare cells
        assertEquals(listOf(2 to 2, 3 to 2), s.way(t, 5, 6))                       // side by side
        assertEquals(3, s.way(t, 9, 14)!!.size)                                    // round one corner, either of two
        assertTrue(s.way(t, 9, 14)!![1] in listOf(2 to 4, 3 to 3))
        assertEquals(listOf(1 to 5, 1 to 6, 4 to 6, 4 to 5), s.way(t, 16, 19))     // round the outside, below
        assertNull(s.way(t, 12, 15))                                                // a stone lies between, and every way round takes three corners
        assertNull(s.way(t, 4, 7))                                                  // shut in above and below
        assertNull(s.way(t, 0, 0)); assertNull(s.way(t, 0, 1)); assertNull(s.way(t, 1, 2)); assertNull(s.way(t, -1, 3)); assertNull(s.way(t, 0, 99))
        // On shores as they are played: a way is found exactly where trying all corners finds one, every piece of it is straight, and all but its ends is bare.
        for (shore in shores.filter { it.number % 4 == 1 }) {
            val m = Matching(shore)
            repeat(shore.cells / 4) { m.hint()?.let { (a, b) -> m.take(a, b) } }
            val now = IntArray(shore.cells) { m.at(it) }
            for (a in now.indices) for (b in now.indices) {
                val w = shore.way(now, a, b)
                assertEquals("shore ${shore.number} $a to $b", a != b && now[a] >= 0 && now[b] >= 0 && joinable(shore, now, a, b), w != null)
                if (w == null) continue
                assertTrue(w.size in 2..4); assertEquals(a % shore.wide + 1 to a / shore.wide + 1, w.first()); assertEquals(b % shore.wide + 1 to b / shore.wide + 1, w.last())
                for ((p, q) in w.zipWithNext()) {
                    assertTrue(p != q && (p.first == q.first || p.second == q.second))
                    val between = if (p.first == q.first) (minOf(p.second, q.second) + 1 until maxOf(p.second, q.second)).map { p.first to it } else (minOf(p.first, q.first) + 1 until maxOf(p.first, q.first)).map { it to p.second }
                    for ((x, y) in between + w.drop(1).dropLast(1)) assertTrue("$a to $b through $x,$y", x !in 1..shore.wide || y !in 1..shore.tall || now[(y - 1) * shore.wide + x - 1] < 0)
                }
            }
        }
    }

    @Test fun `only two stones with the same picture and a way between them are taken`() {
        val s = shores[4]; val m = Matching(s)
        val (a, b) = m.hint()!!
        val other = (0 until s.cells).first { m.at(it) != m.at(a) }
        assertNull(m.take(a, other)); assertNull(m.take(a, a)); assertNull(m.take(-1, b)); assertNull(m.take(a, s.cells)); assertEquals(0, m.pairs); assertEquals(s.cells, m.left)
        // Two of a picture with no way between them stay.
        val shut = (0 until s.cells).firstNotNullOfOrNull { x -> (x + 1 until s.cells).firstOrNull { y -> s.start[x] == s.start[y] && s.way(s.start, x, y) == null }?.let { x to it } }
        if (shut != null) { assertNull(m.take(shut.first, shut.second)); assertEquals(0, m.pairs) }
        val way = m.take(b, a); assertNotNull(way); assertEquals(-1, m.at(a)); assertEquals(-1, m.at(b)); assertEquals(1, m.pairs); assertEquals(s.cells - 2, m.left); assertEquals(b to a, m.last)
        assertNull(m.take(a, b))
    }

    @Test fun `taking pairs as they come clears every shore, and the water mixes the stones whenever none can be taken`() {
        var mixings = 0
        shores.forEach { s ->
            val m = Matching(s); var guard = 0
            while (!m.done) {
                val (a, b) = m.hint() ?: throw AssertionError("shore ${s.number}: no pair with ${m.left} stones left")
                val before = (0 until s.cells).map { m.at(it) }.filter { it >= 0 }.sorted()
                assertNotNull(m.take(a, b)); assertTrue(guard++ < s.cells)
                // Mixed or not, the same stones are left but for the two, and in the same cells.
                val after = (0 until s.cells).map { m.at(it) }.filter { it >= 0 }.sorted()
                assertEquals(before.size - 2, after.size); assertEquals(-1, m.at(a)); assertEquals(-1, m.at(b))
                if (m.mixed) assertNotNull(s.pair(IntArray(s.cells) { m.at(it) }))
            }
            assertEquals(s.cells / 2, m.pairs); assertNull(m.hint()); assertFalse(m.undo()); mixings += m.mixings
        }
        assertTrue("the water never had to mix", mixings > 0)
    }

    @Test fun `taking back puts the pair and the stones where they were, also across a mixing`() {
        val s = shores.first { sh -> Matching(sh).let { m -> while (!m.done && m.mixings == 0) m.hint()!!.let { (a, b) -> m.take(a, b) }; m.mixings > 0 } }
        val m = Matching(s); val seen = ArrayList<List<Int>>()
        while (m.mixings == 0) { seen += (0 until s.cells).map { m.at(it) }; m.hint()!!.let { (a, b) -> m.take(a, b) } }
        assertTrue(m.mixed); val mixedLay = (0 until s.cells).map { m.at(it) }
        // One more after the mixing, then back over it and to the very start.
        m.hint()!!.let { (a, b) -> m.take(a, b) }; assertTrue(m.undo()); assertEquals(mixedLay, (0 until s.cells).map { m.at(it) }); assertEquals(1, m.mixings)
        for (lay in seen.reversed()) { assertTrue(m.undo()); assertEquals(lay, (0 until s.cells).map { m.at(it) }) }
        assertEquals(0, m.mixings); assertFalse(m.mixed); assertFalse(m.undo()); assertEquals("", m.log)
    }

    @Test fun `a shore comes back from its log, and a log that could not have been played is not used`() {
        val s = shores[9]; val m = Matching(s)
        repeat(9) { m.hint()!!.let { (a, b) -> m.take(a, b) } }
        val back = Matching(s, m.log)
        assertEquals(m.log, back.log); assertEquals((0 until s.cells).map { m.at(it) }, (0 until s.cells).map { back.at(it) }); assertEquals(m.mixings, back.mixings)
        val (a, b) = Matching(s).hint()!!; val other = (0 until s.cells).first { s.start[it] != s.start[a] }
        for (bad in listOf("x", "$a", "$a,$other", "$a,$b;$a,$b", "$a,$b,1", "999,$b", "$a,$b;;x")) { val x = Matching(s, bad); assertEquals("log $bad", "", x.log); assertEquals(s.cells, x.left) }
        val whole = Matching(s); while (!whole.done) whole.hint()!!.let { (p, q) -> whole.take(p, q) }
        assertTrue(Matching(s, whole.log).done)
    }
}
