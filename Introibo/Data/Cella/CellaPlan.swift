import Foundation

/// What the reader has chosen for the Cella tab, kept as one JSON record (key
/// "cella.plan"). Prayers with a time of day are not here: they stay in the
/// prayer rule, so the Oratio tab and Cella show the same ones. Pure values:
/// every change returns a new record. Android mirror: data/cella/CellaPlan.kt.
struct CellaPlan: Codable, Equatable {
    struct Item: Codable, Hashable { var id: String; var at: String }

    var spirituality: String? = nil
    /// The switches turned off in Customize.
    var off: [String] = [CellaPlan.psalm, CellaPlan.homily, CellaPlan.notes]
    /// "time" or "kind".
    var arrange = "time"
    var items: [Item] = []
    /// For each novena begun, the days on which it was prayed (yyyy-MM-dd, in order).
    var novenas: [String: [String]] = [:]

    static let practices = "practices"
    static let devotions = "devotions"
    static let imitation = "imitation"
    static let daily = "daily"
    static let year = "year"
    static let saint = "saint"
    static let psalm = "psalm"
    static let homily = "homily"
    static let notes = "notes"

    static let times = ["morning", "midday", "evening", "allday"]

    init() {}

    /// A record written by an earlier version may lack a field.
    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        spirituality = try c.decodeIfPresent(String.self, forKey: .spirituality)
        off = try c.decodeIfPresent([String].self, forKey: .off) ?? off
        arrange = try c.decodeIfPresent(String.self, forKey: .arrange) ?? arrange
        items = try c.decodeIfPresent([Item].self, forKey: .items) ?? items
        novenas = try c.decodeIfPresent([String: [String]].self, forKey: .novenas) ?? novenas
    }

    private func with(_ change: (inout CellaPlan) -> Void) -> CellaPlan {
        var p = self
        change(&p)
        return p
    }

    private static func slug(_ id: String) -> String { id.hasPrefix("devotion:") ? String(id.dropFirst(9)) : id }

    func shows(_ s: String) -> Bool { !off.contains(s) }

    func switched(_ s: String, on: Bool) -> CellaPlan {
        with { p in
            if on { p.off.removeAll { $0 == s } } else if !p.off.contains(s) { p.off.append(s) }
        }
    }

    func arranged(by: String) -> CellaPlan { with { $0.arrange = by } }

    func has(_ id: String) -> Bool { items.contains { $0.id == id } }

    /// `id` at `at`; adding a novena again begins it anew.
    func added(_ id: String, at: String) -> CellaPlan {
        with { p in
            if let i = p.items.firstIndex(where: { $0.id == id }) { p.items[i].at = at; return }
            p.items.append(Item(id: id, at: at))
            p.novenas[Self.slug(id)] = nil
        }
    }

    func removed(_ id: String) -> CellaPlan {
        with { p in
            p.items.removeAll { $0.id == id }
            p.novenas[Self.slug(id)] = nil
        }
    }

    /// `s` is followed: its practices replace those of the order followed before.
    func following(_ s: Spirituality?) -> CellaPlan {
        with { p in
            p.spirituality = s?.id
            p.items.removeAll { $0.id.hasPrefix("practice:") }
            if let s { p.items += s.practices.map { Item(id: "practice:\(s.id).\($0.id)", at: $0.at) } }
        }
    }

    /// The day of the novena on `date` (from 0), or nil when it was finished
    /// before. A day left out is not lost: the next one follows the last prayed.
    func novenaDay(_ d: Devotion, date: Date) -> Int? {
        let key = date.dayKey
        let n = (novenas[d.slug] ?? []).filter { $0 < key }.count
        return n < d.days.count ? n : nil
    }

    func novenaPrayed(_ slug: String, date: Date) -> Bool { (novenas[slug] ?? []).contains(date.dayKey) }

    func prayedNovena(_ slug: String, date: Date, done: Bool) -> CellaPlan {
        with { p in
            let days = (p.novenas[slug] ?? []).filter { $0 != date.dayKey }
            p.novenas[slug] = done ? (days + [date.dayKey]).sorted() : days
        }
    }
}

extension Date {
    /// The civil day as "yyyy-MM-dd".
    var dayKey: String {
        let c = Calendar.liturgical.dateComponents([.year, .month, .day], from: self)
        return String(format: "%04d-%02d-%02d", c.year ?? 0, c.month ?? 0, c.day ?? 0)
    }
    /// The day of the year as "MM-dd".
    var monthDayKey: String { String(dayKey.dropFirst(5)) }

    var dayOfYear: Int { Calendar.liturgical.ordinality(of: .day, in: .year, for: self) ?? 1 }

    /// Whole days from `other` to self.
    func days(since other: Date) -> Int {
        let cal = Calendar.liturgical
        return cal.dateComponents([.day], from: cal.startOfDay(for: other), to: cal.startOfDay(for: self)).day ?? 0
    }
}
