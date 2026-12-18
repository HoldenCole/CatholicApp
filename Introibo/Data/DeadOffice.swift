import Foundation

/// The Office of the Dead (Officium Defunctorum) as Divinum Officium prints
/// its votive office (Commune C9) in each book: Vespers, Matins and Lauds,
/// shown on one page in that order. As for the Monastic Breviary
/// (MonasticOffice), the apps show DO's own text rather than re-deriving it
/// (scripts/office_qa/do_dead_extract.py → build_office_dead.py).
///
///   office_dead.json     texts [[lat, en]], parts, hours (part lists),
///                        books {"1962"|"1955"|"pre1955"|"monastic": [vesperae, matutinum, laudes]},
///                        nocturns {book: [Matins with the 1st, 2nd, 3rd nocturn]}
///   office_dead_es.json  the Spanish of every text, index for index (null where none)
///   office_dead_fr.json  the French, likewise
///
/// The book follows the Office form chosen in Settings: the Monastic
/// Breviary's when that is chosen, else the Roman book of the Missal rite.
/// Where Matins has a single nocturn (1955), DO says the one of the weekday:
/// the 1st on Sunday, Monday and Thursday, the 2nd on Tuesday and Friday,
/// the 3rd on Wednesday and Saturday.
///
/// Android mirror: data/content/DeadOffice.kt
final class DeadOffice {
    struct Bundle: Decodable {
        var texts: [[String?]] = []
        var parts: [MonasticOffice.MPart] = []
        var hours: [[Int]] = []
        var books: [String: [Int]] = [:]
        var nocturns: [String: [Int]] = [:]
    }

    static let slug = "office-of-the-dead"
    static let books = ["1962", "1955", "pre1955", "monastic"]

    private lazy var bundle: Bundle = Self.decode("office_dead", as: Bundle.self) ?? Bundle()
    private var columns: [String: [String?]] = [:]

    private static func decode<T: Decodable>(_ name: String, as type: T.Type) -> T? {
        guard let url = Foundation.Bundle.main.url(forResource: name, withExtension: "json"),
              let data = try? Data(contentsOf: url) else { return nil }
        return try? JSONDecoder().decode(T.self, from: data)
    }

    private func column(_ lang: VernacularLanguage) -> [String?]? {
        if lang == .english { return nil }
        if let c = columns[lang.rawValue] { return c }
        let c = Self.decode("office_dead_\(lang.rawValue)", as: [String?].self) ?? []
        columns[lang.rawValue] = c
        return c
    }

    /// The book of the Office form chosen in Settings: the Monastic Breviary, else the Roman book of `rite`.
    static func book(rite: MissalRite, form: OfficeForm) -> String {
        form == .monastic1963 ? "monastic" : rite.rawValue
    }

    /// The single nocturn of `date` (0, 1, 2): the 1st on Sunday, Monday and Thursday, the 2nd on Tuesday and Friday, the 3rd on Wednesday and Saturday.
    static func nocturn(_ date: Date) -> Int {
        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = .current
        let monday1 = (cal.component(.weekday, from: date) + 5) % 7 + 1   // Monday 1 … Sunday 7
        return (monday1 - 1) % 3
    }

    /// `template` (its name, description, glyph) with the Office of the Dead of `book` on `date`, or nil when the bundle lacks it.
    func hour(_ template: Hour, book: String, lang: VernacularLanguage, date: Date) -> Hour? {
        guard var row = bundle.books[book] else { return nil }
        if let week = bundle.nocturns[book], Self.nocturn(date) < week.count, row.count > 1 {
            row[1] = week[Self.nocturn(date)]
        }
        let col = column(lang)
        var parts: [Hour.Part] = []
        for h in row where h < bundle.hours.count {
            parts += MonasticOffice.render(bundle.hours[h], texts: bundle.texts, parts: bundle.parts, column: col)
        }
        if parts.isEmpty { return nil }
        var out = template
        out.parts = parts
        return out
    }

    /// Where the part `index` of `from` (a search hit's anchor, indexed on the
    /// 1962 book) falls in `to` (the reader's book): the same text at the same
    /// occurrence, else the nearest index `to` has.
    static func anchor(_ index: Int, from: Hour, to: Hour) -> Int {
        let clamped = max(0, min(index, to.parts.count - 1))
        guard index >= 0, index < from.parts.count else { return clamped }
        let k = key(from.parts[index])
        let nth = from.parts[..<index].filter { key($0) == k }.count
        let hits = to.parts.indices.filter { key(to.parts[$0]) == k }
        if nth < hits.count { return hits[nth] }
        return hits.last ?? clamped
    }

    private static func key(_ p: Hour.Part) -> String {
        [p.type, p.label ?? "", p.lat ?? "", p.verses?.first?.lat ?? ""].joined(separator: "\u{1}")
    }
}
