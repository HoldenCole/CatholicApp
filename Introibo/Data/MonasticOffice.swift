import Foundation

/// The 1963 Monastic Breviary (Breviarium Monasticum) as Divinum Officium
/// prints it. The hours are not re-derived by rule: like the Matins lessons
/// of the Roman books, the apps show DO's own text for each date of the table
/// (scripts/office_qa/do_monastic_extract.py → build_office_monastic.py).
///
///   office_monastic.json     texts [[lat, en]], parts, hours (part lists), days {date: [hour per hours]}
///   office_monastic_es.json  the Spanish of every text, index for index (null where none)
///   office_monastic_fr.json  the French, likewise
///
/// A vernacular text the column lacks falls back to the English, then to
/// the Latin, as everywhere in the Office.
///
/// Android mirror: data/content/MonasticOffice.kt
final class MonasticOffice {
    struct Bundle: Decodable {
        var texts: [[String?]] = []
        var parts: [MPart] = []
        var hours: [[Int]] = []
        var days: [String: [Int]] = [:]
    }

    /// One part: `t` its type, the rest indices into `Bundle.texts`.
    struct MPart: Decodable {
        let t: String
        var l: Int? = nil
        var x: Int? = nil
        var r: Int? = nil
        var v: [Int]? = nil
        var ti: Int? = nil
        var f: Int? = nil
    }

    /// The order of a day's hours in the table.
    static let hourOrder = ["matutinum", "laudes", "prima", "tertia", "sexta", "nona", "vesperae", "completorium"]

    private lazy var bundle: Bundle = Self.decode("office_monastic", as: Bundle.self) ?? Bundle()
    private var columns: [String: [String?]] = [:]

    private static func decode<T: Decodable>(_ name: String, as type: T.Type) -> T? {
        guard let url = Foundation.Bundle.main.url(forResource: name, withExtension: "json"),
              let data = try? Data(contentsOf: url) else { return nil }
        return try? JSONDecoder().decode(T.self, from: data)
    }

    private func column(_ lang: VernacularLanguage) -> [String?]? {
        if lang == .english { return nil }
        if let c = columns[lang.rawValue] { return c }
        let c = Self.decode("office_monastic_\(lang.rawValue)", as: [String?].self) ?? []
        columns[lang.rawValue] = c
        return c
    }

    private static func key(_ date: Date) -> String {
        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = .current
        let c = cal.dateComponents([.year, .month, .day], from: date)
        return String(format: "%04d-%02d-%02d", c.year ?? 0, c.month ?? 0, c.day ?? 0)
    }

    /// Whether the table covers `date`.
    func covers(_ date: Date) -> Bool { bundle.days[Self.key(date)] != nil }

    /// `template` (its name, time, glyph, introduction) with the monastic hour of `date`, or nil outside the table.
    func hour(_ template: Hour, date: Date, lang: VernacularLanguage) -> Hour? {
        guard let row = bundle.days[Self.key(date)],
              let index = Self.hourOrder.firstIndex(of: template.slug), index < row.count,
              row[index] < bundle.hours.count else { return nil }
        var h = template
        h.parts = Self.render(bundle.hours[row[index]], texts: bundle.texts, parts: bundle.parts, column: column(lang))
        return h
    }

    /// The parts `ids` of a bundle cut from Divinum Officium (this table, or the
    /// Office of the Dead's: DeadOffice) as the Office views draw them; `col` is
    /// the vernacular column (nil in English), falling back to the English, then the Latin.
    static func render(_ ids: [Int], texts: [[String?]], parts bparts: [MPart], column col: [String?]?) -> [Hour.Part] {
        func lat(_ i: Int?) -> String? {
            guard let i, i < texts.count, let t = texts[i].first else { return nil }
            return t
        }
        func ver(_ i: Int?) -> String? {
            guard let i, i < texts.count else { return nil }
            if let col, i < col.count, let v = col[i] { return v }
            let t = texts[i]
            if t.count > 1, let en = t[1] { return en }
            return t.first ?? nil
        }
        var parts: [Hour.Part] = []
        for pid in ids where pid < bparts.count {
            let p = bparts[pid]
            var out = Hour.Part(type: p.t)
            out.label = lat(p.l)
            switch p.t {
            case "psalm", "canticle":
                out.verses = (p.v ?? []).map { Hour.Part.Verse(lat: lat($0) ?? "", eng: ver($0) ?? "") }
            case "heading":
                break
            case "hymn":
                out.title = lat(p.ti); out.lat = lat(p.x); out.eng = ver(p.x)
            case "vr":
                if p.x == nil && p.r == nil { continue }
                out.lat = lat(p.x) ?? lat(p.r); out.eng = ver(p.x) ?? ver(p.r)
                if p.x != nil { out.latR = lat(p.r); out.engR = ver(p.r) }
            case "reading", "capitulum":
                out = Hour.Part(type: "reading")
                out.label = lat(p.l); out.ref = lat(p.f); out.lat = lat(p.x); out.eng = ver(p.x)
            default:
                out.ref = lat(p.f); out.lat = lat(p.x); out.eng = ver(p.x)
            }
            parts.append(out)
        }
        return parts
    }
}
