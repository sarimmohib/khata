package com.sarim.khata.domain

import java.util.Locale

/** Small text helpers used for names, search and duplicate detection. */
object Text {

    private val MULTI_SPACE = Regex("\\s+")
    private val NON_ALNUM = Regex("[^\\p{L}\\p{N}]+")

    /** Trims, collapses whitespace and fixes casing: `  abdur   rehman ` -> `Abdur Rehman`. */
    fun normalizeName(raw: String): String =
        raw.trim().replace(MULTI_SPACE, " ").lowercase(Locale.ROOT)
            .split(' ').filter { it.isNotEmpty() }
            .joinToString(" ") { word -> word.replaceFirstChar { it.uppercase() } }

    /** Lower-cased, punctuation-free form used for equality checks. */
    fun foldKey(raw: String): String =
        raw.trim().lowercase(Locale.ROOT).replace(MULTI_SPACE, " ")

    /** Strips every non-alphanumeric character: `Abdur-Rehman!` -> `abdurrehman`. */
    fun skeleton(raw: String): String =
        raw.lowercase(Locale.ROOT).replace(NON_ALNUM, "")

    /** Initials for the avatar, at most two letters. */
    fun initials(name: String): String {
        val parts = name.trim().split(MULTI_SPACE).filter { it.isNotEmpty() }
        return when {
            parts.isEmpty() -> "?"
            parts.size == 1 -> parts[0].take(2).uppercase(Locale.ROOT)
            else -> "${parts.first().first()}${parts.last().first()}".uppercase(Locale.ROOT)
        }
    }

    /** Levenshtein distance, used by the similar-name detector. */
    fun editDistance(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        var prev = IntArray(b.length + 1) { it }
        var cur = IntArray(b.length + 1)
        for (i in 1..a.length) {
            cur[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                cur[j] = minOf(cur[j - 1] + 1, prev[j] + 1, prev[j - 1] + cost)
            }
            val tmp = prev; prev = cur; cur = tmp
        }
        return prev[b.length]
    }

    /** 0.0..1.0 similarity on the folded forms of two names. */
    fun similarity(a: String, b: String): Double {
        val x = skeleton(a)
        val y = skeleton(b)
        if (x.isEmpty() && y.isEmpty()) return 1.0
        if (x.isEmpty() || y.isEmpty()) return 0.0
        if (x == y) return 1.0
        val max = maxOf(x.length, y.length)
        return 1.0 - editDistance(x, y).toDouble() / max.toDouble()
    }

    /**
     * True when two names are close enough to suggest a merge.
     * Catches `Abdur Rehman` / `Abdul Rehman` and `maier` / `Maier`.
     */
    fun namesLookAlike(a: String, b: String): Boolean {
        val x = skeleton(a)
        val y = skeleton(b)
        if (x == y) return true
        if (x.isEmpty() || y.isEmpty()) return false
        if (x.contains(y) || y.contains(x)) return true
        return similarity(x, y) >= 0.75
    }

    /** `true` when [haystack] contains every whitespace-separated word of [query]. */
    fun matchesAllWords(haystack: String, query: String): Boolean {
        val q = query.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) return true
        val h = haystack.lowercase(Locale.ROOT)
        return q.split(MULTI_SPACE).filter { it.isNotEmpty() }.all { h.contains(it) }
    }

    fun truncate(text: String, max: Int): String =
        if (text.length <= max) text else text.take((max - 1).coerceAtLeast(1)) + "…"

    fun oneLine(text: String): String = text.replace(MULTI_SPACE, " ").trim()
}
