import Foundation

// MARK: - OfficeLines
//
// How the hour views pair the Latin and the vernacular of a hymn and of a
// responsory, so that the two columns stay aligned even when the two texts
// are cut differently (a translation that spreads the doxology over two
// stanzas, a lesson table that breaks a ℟. over two lines).
//
// Kotlin mirror: android/.../data/content/OfficeLines.kt

enum OfficeLines {

    /// A hymn's stanzas, Latin beside vernacular. DO's "_" line counts as the
    /// blank line between stanzas; vernacular stanzas beyond the Latin's last
    /// stay with that last stanza (a doxology given two stanzas in English).
    static func stanzas(_ lat: String, _ eng: String) -> [(String, String)] {
        func split(_ t: String) -> [String] {
            t.replacingOccurrences(of: "\n[ \t]*_[ \t]*\n", with: "\n\n", options: .regularExpression)
                .components(separatedBy: "\n\n")
                .map { $0.trimmingCharacters(in: CharacterSet(charactersIn: "\n")) }
                .filter { !$0.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty }
        }
        let l = split(lat)
        var e = split(eng)
        if l.isEmpty { return [(lat, eng)] }
        // a translation printed without its stanza breaks, line for line the Latin: cut it as the Latin is cut
        if e.count == 1 && l.count > 1 {
            let el = e[0].components(separatedBy: "\n")
            let sizes = l.map { $0.components(separatedBy: "\n").count }
            if el.count == sizes.reduce(0, +) {
                var k = 0
                e = sizes.map { n in defer { k += n }; return el[k..<(k + n)].joined(separator: "\n") }
            }
        }
        return l.enumerated().map { i, s in
            let v: String
            if i == l.count - 1 && e.count > l.count { v = e[i...].joined(separator: "\n\n") }
            else { v = i < e.count ? e[i] : "" }
            return (s, v)
        }
    }

    /// The kind of a responsory line: "R", "V", or "" for a line that continues the one before.
    private static func kind(_ l: String) -> String {
        let t = l.trimmingCharacters(in: .whitespaces)
        if t.hasPrefix("℣") || t.hasPrefix("V.") { return "V" }
        if t.hasPrefix("℟") || t.hasPrefix("R.") { return "R" }
        return ""
    }

    /// A responsory's lines, Latin beside vernacular. Lines are taken in units
    /// (a ℟. or ℣. line with the unmarked lines that continue it); when the two
    /// texts have as many units they pair in order, otherwise by their ℟./℣.
    /// sequence (the longest common one), a unit the other side lacks standing
    /// alone.
    static func responsory(_ lat: String, _ eng: String) -> [(String, String)] {
        let ll = lat.components(separatedBy: "\n").filter { !$0.trimmingCharacters(in: .whitespaces).isEmpty }
        let el = eng.components(separatedBy: "\n").filter { !$0.trimmingCharacters(in: .whitespaces).isEmpty }
        if ll.count == el.count { return Array(zip(ll, el)) }
        func units(_ ls: [String]) -> [String] {
            var out: [String] = []
            for l in ls {
                if !out.isEmpty && kind(l).isEmpty { out[out.count - 1] += "\n" + l } else { out.append(l) }
            }
            return out
        }
        let lu = units(ll), eu = units(el)
        if lu.count == eu.count { return Array(zip(lu, eu)) }
        // longest common subsequence of the ℟./℣. kinds
        let n = lu.count, m = eu.count
        var dp = Array(repeating: Array(repeating: 0, count: m + 1), count: n + 1)
        if n > 0 && m > 0 {
            for i in stride(from: n - 1, through: 0, by: -1) {
                for j in stride(from: m - 1, through: 0, by: -1) {
                    dp[i][j] = kind(lu[i]) == kind(eu[j]) ? dp[i + 1][j + 1] + 1 : max(dp[i + 1][j], dp[i][j + 1])
                }
            }
        }
        var out: [(String, String)] = []
        var i = 0, j = 0
        while i < n && j < m {
            if kind(lu[i]) == kind(eu[j]) && dp[i][j] == dp[i + 1][j + 1] + 1 { out.append((lu[i], eu[j])); i += 1; j += 1 }
            else if dp[i + 1][j] >= dp[i][j + 1] { out.append((lu[i], "")); i += 1 }
            else { out.append(("", eu[j])); j += 1 }
        }
        while i < n { out.append((lu[i], "")); i += 1 }
        while j < m { out.append(("", eu[j])); j += 1 }
        return out
    }
}
