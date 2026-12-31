import Foundation

/// The quote on the home page. Android mirror: data/cella/DailyQuote.kt.
struct DailyQuote: Equatable {
    var label = ""
    var ref = ""
    var lat = ""
    var eng = ""
    /// What a tap opens, if anything (CellaNav).
    var link: String? = nil

    /// What the reader has chosen in Settings; `none` leaves the quote out.
    enum Choice: String, CaseIterable, Identifiable {
        case psalm, gospel, imitation, saints, own, none

        var id: String { rawValue }

        var label: String {
            let store = ContentStore.shared
            switch self {
            case .psalm: return store.uiString("settings.quote.psalm", "Psalm of the day")
            case .gospel: return store.uiString("settings.quote.gospel", "The day’s Gospel")
            case .imitation: return store.uiString("settings.quote.imitation", "The Imitation of Christ")
            case .saints: return store.uiString("settings.quote.saints", "Sayings of the saints")
            case .own: return store.uiString("settings.quote.own", "Your own words")
            case .none: return store.uiString("settings.quote.none", "No quote")
            }
        }
    }

    static func of(_ choice: Choice, own: String, date: Date, rite: MissalRite) -> DailyQuote? {
        switch choice {
        case .psalm:
            let v = DailyPsalm.verse(for: date)
            return DailyQuote(label: "Psalmus Hodiernus", ref: v.ref, lat: v.latin, eng: v.english, link: Library.parse(v.ref)?.link)
        case .gospel:
            return gospel(date, rite: rite)
        case .imitation:
            guard let (id, c) = CellaDay.imitation(date) else { return nil }
            let (b, n) = id.cut("-")
            return DailyQuote(label: "De Imitatione Christi", ref: "\(CellaDay.romanNumeral(Int(b) ?? 0)), \(n)",
                              lat: opening(c.l), eng: Library.hasVernacular ? opening(c.e) : "", link: "imitation:\(id)")
        case .saints:
            let s = ContentStore.shared.saints
            guard !s.isEmpty else { return nil }
            let saint = s[(date.dayOfYear - 1) % s.count]
            return DailyQuote(label: "Dicta Sanctorum", ref: saint.name, eng: saint.quote.strippingEm, link: "saint:\(saint.slug)")
        case .own:
            let text = own.trimmingCharacters(in: .whitespacesAndNewlines)
            return text.isEmpty ? nil : DailyQuote(eng: text)
        case .none:
            return nil
        }
    }

    /// The last verse of the day's Gospel, where our Lord's words most often close it.
    private static func gospel(_ date: Date, rite: MissalRite) -> DailyQuote? {
        guard let g = ContentStore.shared.properForDate(date, rite: rite)?.gospel,
              let ref = Library.parse(g.ref), let book = Library.book(ref.book),
              // The last number of the reference ("26:36-75; 27:1-60" ends in another chapter).
              let end = g.ref.groups(#"(?:(\d+):)?(?:\d+-)?(\d+)\D*$"#), let verse = Int(end[2]) else { return nil }
        let chapter = g.ref.allGroups(#"(\d+):"#).last.flatMap { Int($0[1]) } ?? ref.chapter
        guard book.lat.indices.contains(chapter - 1), book.lat[chapter - 1].indices.contains(verse - 1) else { return nil }
        let eng = Library.hasVernacular ? book.eng[chapter - 1][verse - 1] : lastSentence(g.eng.strippingEm)
        return DailyQuote(label: "Evangelium", ref: Library.title(BibleRef(book: ref.book, chapter: chapter)) + ":\(verse)",
                          lat: book.lat[chapter - 1][verse - 1], eng: eng,
                          link: BibleRef(book: ref.book, chapter: chapter, verse: verse).link)
    }

    private static func sentences(_ text: String) -> [String] {
        // A plain space only: French sets a no-break space before the closing quotation mark.
        let marked = text.replacingOccurrences(of: #"(?<=[.!?][”»"’]?)[ \n]+"#, with: "\u{1}", options: .regularExpression)
        return marked.components(separatedBy: "\u{1}")
    }

    /// The first sentences of a chapter, up to about `max` letters.
    static func opening(_ paragraphs: [String], max: Int = 200) -> String {
        let s = sentences(paragraphs.first ?? "")
        var out = s.first ?? ""
        for x in s.dropFirst() {
            if out.count + x.count > max { break }
            out += " \(x)"
        }
        return out
    }

    static func lastSentence(_ text: String, min: Int = 40) -> String {
        let s = sentences(text.trimmingCharacters(in: .whitespacesAndNewlines))
        var out = s.last ?? ""
        for x in s.dropLast().reversed() {
            if out.count >= min { break }
            out = "\(x) \(out)"
        }
        return out
    }
}
