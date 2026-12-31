import Foundation

/// Which chapters of Dom Guéranger's Liturgical Year belong to a date: the
/// day's own, else its Sunday's, and the saint of the date after it.
/// Android mirror: data/cella/GuerangerYear.kt.
enum GuerangerYear {
    private static let dayNames = ["sun", "mon", "tue", "wed", "thu", "fri", "sat"]

    private static func day(_ y: Int, _ m: Int, _ d: Int) -> Date {
        Calendar.liturgical.date(from: DateComponents(year: y, month: m, day: d))!
    }

    private static func parts(_ date: Date) -> (y: Int, m: Int, d: Int, dow: Int) {
        let c = Calendar.liturgical.dateComponents([.year, .month, .day, .weekday], from: date)
        return (c.year!, c.month!, c.day!, c.weekday! - 1)
    }

    /// The keys of the season for `date`, the best first; the first with a chapter is used.
    static func seasonKeys(_ date: Date) -> [String] {
        let dow = parts(date).dow
        let sunday = date.addingDays(-dow)
        let own = dayKey(date)
        var out: [String] = []
        if let own { out.append(own) }
        if dow != 0 {
            if let w = week(date) { out.append(w) }
            // The Sunday stands in for a weekday without a chapter, but not
            // across the start of a season (Ash Wednesday, Christmas).
            if own?.hasPrefix("feast:") != true, let s = dayKey(sunday) { out.append(s) }
        } else if let own, own.hasPrefix("sun:advent"), let w = week(date) { out.append(w) }
        return out
    }

    private static func week(_ date: Date) -> String? {
        let p = parts(date)
        let a = date.days(since: Computus.firstSundayOfAdvent(year: p.y))
        return a >= 0 && !(p.m == 12 && p.d >= 24) ? "week:advent:\(a / 7 + 1)" : nil
    }

    /// The key of the day itself in the season, or nil (the days of Christmas go by their date).
    static func dayKey(_ date: Date) -> String? {
        let p = parts(date), dow = p.dow
        let advent = Computus.firstSundayOfAdvent(year: p.y)
        if p.m == 12 && p.d >= 24 { return p.d == 24 ? "feast:christmas-eve" : p.d == 25 ? "feast:christmas" : nil }
        let sinceAdvent = date.days(since: advent)
        if sinceAdvent >= 0 {
            let n = sinceAdvent / 7 + 1
            return dow == 0 ? "sun:advent:\(n)" : "wd:advent:\(n):\(dayNames[dow])"
        }
        if p.m == 1 && p.d <= 6 { return p.d == 6 ? "feast:epiphany" : nil }

        let d = date.days(since: Computus.easterSunday(year: p.y))
        if d < -63 {
            // The first Sunday after the Epiphany falls on 7–13 January.
            let seventh = day(p.y, 1, 7)
            let first = seventh.addingDays((7 - parts(seventh).dow) % 7)
            let since = date.days(since: first)
            if since < 0 { return nil }
            return dow == 0 ? "sun:epiphany:\(since / 7 + 1)" : nil
        }
        if let f = feasts[d] { return "feast:\(f)" }
        if d < -46 { return nil }
        if d < -42 { return "wd:ash:\(dayNames[dow])" }
        if d < -7 {
            let n = (d + 42) / 7 + 1
            return dow == 0 ? "sun:lent:\(n)" : "wd:lent:\(n):\(dayNames[dow])"
        }
        if d < 0 { return "wd:holy:0:\(dayNames[dow])" }
        if d < 7 { return "wd:easter:0:\(dayNames[dow])" }
        if d < 49 { return dow == 0 ? "sun:easter:\(d / 7)" : nil }
        if d < 56 { return "wd:pentecost:0:\(dayNames[dow])" }
        if dow != 0 { return nil }
        // After the 23rd Sunday those left over from the Epiphany are
        // resumed, and the 24th is kept for the last of the year.
        let n = (d - 49) / 7
        let toAdvent = advent.days(since: date) / 7
        if toAdvent == 1 { return "sun:pentecost:24" }
        return n >= 24 ? "sun:epiphany:\(7 - (toAdvent - 1))" : "sun:pentecost:\(n)"
    }

    private static let feasts: [Int: String] = [
        -63: "septuagesima", -56: "sexagesima", -49: "quinquagesima", -46: "ash-wednesday",
        -7: "palm-sunday", -3: "holy-thursday", -2: "good-friday", -1: "holy-saturday",
        0: "easter", 7: "low-sunday", 39: "ascension", 49: "pentecost", 56: "trinity",
        60: "corpus-christi", 68: "sacred-heart",
    ]

    /// The chapters for `date`, in reading order.
    static func chapters(_ date: Date, index: [YearChapter]) -> [YearChapter] {
        var season: [YearChapter] = []
        for k in seasonKeys(date) {
            season = index.filter { $0.key == k }
            if !season.isEmpty { break }
        }
        // No saint is kept from Palm Sunday to Low Sunday.
        let y = parts(date).y
        let e = date.days(since: Computus.easterSunday(year: y))
        let md = date.monthDayKey
        var saint = (-7...7).contains(e) ? [] : index.filter { $0.key == md }
        // St. Andrew is in two volumes, and is read from the one in use.
        if saint.count > 1 && md == "11-30" {
            saint = [date.days(since: Computus.firstSundayOfAdvent(year: y)) >= 0 ? saint.first! : saint.last!]
        }
        var seen = Set<Int>()
        return (season + saint).filter { seen.insert($0.id).inserted }
    }
}
