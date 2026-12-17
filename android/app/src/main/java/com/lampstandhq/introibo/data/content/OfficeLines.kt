package com.lampstandhq.introibo.data.content

/**
 * How the hour views pair the Latin and the vernacular of a hymn and of a
 * responsory, so that the two columns stay aligned even when the two texts
 * are cut differently (a translation that spreads the doxology over two
 * stanzas, a lesson table that breaks a ℟. over two lines).
 *
 * Swift mirror: Introibo/Data/OfficeLines.swift
 */
object OfficeLines {

    /**
     * A hymn's stanzas, Latin beside vernacular. DO's "_" line counts as the
     * blank line between stanzas; vernacular stanzas beyond the Latin's last
     * stay with that last stanza (a doxology given two stanzas in English).
     */
    fun stanzas(lat: String, eng: String): List<Pair<String, String>> {
        fun split(t: String) = t.replace(Regex("\n[ \t]*_[ \t]*\n"), "\n\n").split("\n\n")
            .map { it.trim('\n') }.filter { it.isNotBlank() }
        val l = split(lat)
        var e = split(eng)
        if (l.isEmpty()) return listOf(lat to eng)
        // a translation printed without its stanza breaks, line for line the Latin: cut it as the Latin is cut
        if (e.size == 1 && l.size > 1) {
            val el = e[0].split("\n")
            val sizes = l.map { it.split("\n").size }
            if (el.size == sizes.sum()) {
                var k = 0
                e = sizes.map { n -> el.subList(k, k + n).joinToString("\n").also { k += n } }
            }
        }
        return l.mapIndexed { i, s ->
            val v = if (i == l.size - 1 && e.size > l.size) e.drop(i).joinToString("\n\n") else e.getOrElse(i) { "" }
            s to v
        }
    }

    /** The kind of a responsory line: "R", "V", or "" for a line that continues the one before. */
    private fun kind(l: String): String {
        val t = l.trim()
        return when {
            t.startsWith("℣") || t.startsWith("V.") -> "V"
            t.startsWith("℟") || t.startsWith("R.") -> "R"
            else -> ""
        }
    }

    /**
     * A responsory's lines, Latin beside vernacular. Lines are taken in units
     * (a ℟. or ℣. line with the unmarked lines that continue it); when the two
     * texts have as many units they pair in order, otherwise by their ℟./℣.
     * sequence (the longest common one), a unit the other side lacks standing
     * alone.
     */
    fun responsory(lat: String, eng: String): List<Pair<String, String>> {
        val ll = lat.split("\n").filter { it.isNotBlank() }
        val el = eng.split("\n").filter { it.isNotBlank() }
        if (ll.size == el.size) return ll.zip(el)
        fun units(ls: List<String>): List<String> {
            val out = ArrayList<String>()
            for (l in ls) {
                if (out.isNotEmpty() && kind(l).isEmpty()) out[out.size - 1] = out.last() + "\n" + l else out += l
            }
            return out
        }
        val lu = units(ll)
        val eu = units(el)
        if (lu.size == eu.size) return lu.zip(eu)
        // longest common subsequence of the ℟./℣. kinds
        val n = lu.size; val m = eu.size
        val dp = Array(n + 1) { IntArray(m + 1) }
        for (i in n - 1 downTo 0) for (j in m - 1 downTo 0) {
            dp[i][j] = if (kind(lu[i]) == kind(eu[j])) dp[i + 1][j + 1] + 1 else maxOf(dp[i + 1][j], dp[i][j + 1])
        }
        val out = ArrayList<Pair<String, String>>()
        var i = 0; var j = 0
        while (i < n && j < m) {
            when {
                kind(lu[i]) == kind(eu[j]) && dp[i][j] == dp[i + 1][j + 1] + 1 -> { out += lu[i] to eu[j]; i++; j++ }
                dp[i + 1][j] >= dp[i][j + 1] -> { out += lu[i] to ""; i++ }
                else -> { out += "" to eu[j]; j++ }
            }
        }
        while (i < n) { out += lu[i] to ""; i++ }
        while (j < m) { out += "" to eu[j]; j++ }
        return out
    }
}
