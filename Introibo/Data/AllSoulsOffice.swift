import Foundation

/// All Souls (the Commemoration of All the Faithful Departed) as Divinum
/// Officium prints it in each book. The day is the Office of the Dead with
/// its own lessons, little hours and Compline, and DO's own rules for its days
/// (moved to the 3rd when the 2nd is a Sunday; in the older books its Vespers
/// are of the following day; in Divino Afflatu the Compline of the Dead is
/// said on the evening before). Like the Monastic Breviary (MonasticOffice),
/// the apps show DO's page for those hours instead of assembling them
/// (scripts/office_qa/do_allsouls_extract.py → build_office_allsouls.py).
///
///   office_allsouls.json     texts [[lat, en]], parts, hours (part lists),
///                            days {"1962"|"1955"|"pre1955"|"monastic": {"yyyy-mm-dd": {hour slug: hour}}}
///   office_allsouls_es.json  the Spanish of every text, index for index ("" where DO prints none)
///   office_allsouls_fr.json  the French, likewise
///
/// Android mirror: data/content/AllSoulsOffice.kt
final class AllSoulsOffice {
    struct Bundle: Decodable {
        var texts: [[String?]] = []
        var parts: [MonasticOffice.MPart] = []
        var hours: [[Int]] = []
        var days: [String: [String: [String: Int]]] = [:]
    }

    private lazy var bundle: Bundle = Self.decode("office_allsouls", as: Bundle.self) ?? Bundle()
    private var columns: [String: [String?]] = [:]

    private static func decode<T: Decodable>(_ name: String, as type: T.Type) -> T? {
        guard let url = Foundation.Bundle.main.url(forResource: name, withExtension: "json"),
              let data = try? Data(contentsOf: url) else { return nil }
        return try? JSONDecoder().decode(T.self, from: data)
    }

    private func column(_ lang: VernacularLanguage) -> [String?]? {
        if lang == .english { return nil }
        if let c = columns[lang.rawValue] { return c }
        let c = Self.decode("office_allsouls_\(lang.rawValue)", as: [String?].self) ?? []
        columns[lang.rawValue] = c
        return c
    }

    private static func key(_ date: Date) -> String {
        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = .current
        let c = cal.dateComponents([.year, .month, .day], from: date)
        return String(format: "%04d-%02d-%02d", c.year ?? 0, c.month ?? 0, c.day ?? 0)
    }

    /// Whether DO's page stands for `slug` on `date` in `book`.
    func covers(book: String, date: Date, slug: String) -> Bool {
        bundle.days[book]?[Self.key(date)]?[slug] != nil
    }

    /// `template` with DO's `book` page for its hour on `date`, or nil where the day is assembled.
    func hour(_ template: Hour, book: String, date: Date, lang: VernacularLanguage) -> Hour? {
        guard let h = bundle.days[book]?[Self.key(date)]?[template.slug], h < bundle.hours.count else { return nil }
        var out = template
        out.parts = MonasticOffice.render(bundle.hours[h], texts: bundle.texts, parts: bundle.parts, column: column(lang))
        return out
    }
}
