package com.ultimate.launcher.data.search

import java.text.Normalizer

/** Typo-tolerant scoring used by Spotlight and every list search. Higher is better, 0 = no match. */
object FuzzyMatcher {
    fun normalize(s: String): String =
        Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").trim()

    fun score(query: String, target: String): Int {
        val q = normalize(query)
        val t = normalize(target)
        if (q.isEmpty()) return 0
        if (t == q) return 1000
        if (t.startsWith(q)) return 900 - (t.length - q.length).coerceAtMost(100)
        // Word prefix ("tg" -> "Google Translate" style initials / "map" -> "Google Maps")
        val words = t.split(Regex("[\\s._\\-]+")).filter { it.isNotEmpty() }
        if (words.any { it.startsWith(q) }) return 800
        val initials = words.joinToString("") { it.take(1) }
        if (initials.startsWith(q) && q.length >= 2) return 700
        if (t.contains(q)) return 600
        // Subsequence match
        var i = 0
        for (c in t) if (i < q.length && c == q[i]) i++
        if (i == q.length && q.length >= 2) return 400 + q.length * 10 - (t.length - q.length).coerceAtMost(60)
        // Typo tolerance: Damerau-Levenshtein against each word and the prefix of the full string
        if (q.length >= 3) {
            val maxDist = if (q.length <= 4) 1 else 2
            val candidates = words + t.take(q.length)
            val best = candidates.minOf { w -> distance(q, w.take(q.length + 1)).coerceAtMost(distance(q, w)) }
            if (best <= maxDist) return 300 - best * 50
        }
        return 0
    }

    /** Optimal string alignment distance (Levenshtein with transpositions). */
    fun distance(a: String, b: String): Int {
        val d = Array(a.length + 1) { IntArray(b.length + 1) }
        for (i in 0..a.length) d[i][0] = i
        for (j in 0..b.length) d[0][j] = j
        for (i in 1..a.length) for (j in 1..b.length) {
            val cost = if (a[i - 1] == b[j - 1]) 0 else 1
            d[i][j] = minOf(d[i - 1][j] + 1, d[i][j - 1] + 1, d[i - 1][j - 1] + cost)
            if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) d[i][j] = minOf(d[i][j], d[i - 2][j - 2] + cost)
        }
        return d[a.length][b.length]
    }
}
