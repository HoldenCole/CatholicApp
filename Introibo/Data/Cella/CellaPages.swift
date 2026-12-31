import Foundation

/// A piece of a page, drawn by CellaReader.
enum CellaBlock: Hashable {
    case heading(String)
    /// Latin and vernacular of the same words, shown by the reader's language setting.
    case line(lat: String, eng: String)
    /// A long text with its Latin; one is shown at a time. Either may be empty.
    case text(eng: [String], lat: [String])
    case note(String)
    /// A link to another screen (CellaNav).
    case open(link: String, label: String)
}

/// One screen of the reader. An item has one or more; the last one's button ticks it.
struct CellaPage: Hashable {
    let item: CellaItem
    let index: Int
    let count: Int
    let title: String
    let sub: String
    /// "I", "II", "III" above the title.
    let numeral: String
    /// Beads to tap, when the prayer is said more than once.
    let beads: Int
    let blocks: [CellaBlock]

    var last: Bool { index == count - 1 }
}

/// The pages of each item: a novena's day and a chaplet step by step, a prayer
/// or a reading on one page. Android mirror: data/cella/CellaPages.kt.
enum CellaPages {
    private static var store: ContentStore { .shared }
    private static func ui(_ key: String, _ en: String) -> String { CellaDay.ui(key, en) }

    private struct Draft {
        let title: String
        var sub = ""
        var numeral = ""
        var beads = 0
        let blocks: [CellaBlock]
    }

    static func of(_ items: [CellaItem], date: Date, plan: CellaPlan, rite: MissalRite, latinOnly: Bool = false) -> [CellaPage] {
        items.flatMap { item -> [CellaPage] in
            let d = drafts(item, date: date, plan: plan, rite: rite, latinOnly: latinOnly)
            return d.enumerated().map { i, x in
                CellaPage(item: item, index: i, count: d.count, title: x.title, sub: x.sub, numeral: x.numeral, beads: x.beads, blocks: x.blocks)
            }
        }
    }

    private static func drafts(_ item: CellaItem, date: Date, plan: CellaPlan, rite: MissalRite, latinOnly: Bool) -> [Draft] {
        let (type, rest) = item.id.cut(":")
        func one(_ b: [CellaBlock]) -> [Draft] { [Draft(title: item.title, sub: item.sub, blocks: b)] }
        switch type {
        case "prayer":
            if rest.hasPrefix("office-") { return one([.open(link: item.id, label: ui("open_hour", "Open the Office"))]) }
            guard let p = store.prayer(slug: rest) else { return [] }
            return one(p.lines.map { .line(lat: $0.lat.strippingEm, eng: $0.eng.strippingEm) })
        case "devotion":
            return devotion(rest, date: date, plan: plan)
        case "practice":
            guard let p = CellaDay.practice(rest) else { return [] }
            return one([.text(eng: [p.d], lat: [])] + (p.link.map { [.open(link: $0, label: linkTitle($0))] } ?? []))
        case "saint":
            guard let s = store.saint(slug: rest) else { return [] }
            return one([.text(eng: [s.quote.strippingEm], lat: []), .open(link: item.id, label: ui("open_saint", "Open the practices"))])
        case "open":
            return one([.open(link: item.id, label: ui("open", "Open"))])
        case "reading":
            return reading(item, rest, date: date, rite: rite, latinOnly: latinOnly)
        default:
            return []
        }
    }

    private static func devotion(_ slug: String, date: Date, plan: CellaPlan) -> [Draft] {
        guard let d = store.devotion(slug) else { return [] }
        // Opened again on a day already prayed, or from the library: that day, or the first.
        let day = d.days[d.isNovena ? plan.novenaDay(d, date: date) ?? 0 : 0]
        return day.steps.enumerated().map { i, s in
            let meditation = ["I", "II", "III"].contains(s.n ?? "")
            let note: [CellaBlock] = i == day.steps.count - 1 && !d.source.isEmpty ? [.note(d.source)] : []
            return Draft(
                title: !s.h.isEmpty ? s.h : !day.title.isEmpty ? day.title : d.title,
                sub: s.n != nil && !meditation ? s.n! : i == 0 ? day.title : "",
                numeral: meditation ? s.n! : "",
                beads: s.times ?? 0,
                blocks: s.lines.map { .line(lat: $0.lat ?? "", eng: $0.eng) } + note)
        }
    }

    private static func reading(_ item: CellaItem, _ which: String, date: Date, rite: MissalRite, latinOnly: Bool) -> [Draft] {
        let day = CellaDay.dayName(date, rite: rite, latinOnly: latinOnly)
        switch which {
        case "daily":
            guard let p = store.properForDate(date, rite: rite) else { return [] }
            var b: [CellaBlock] = []
            func add(_ name: String, _ r: ProperReading) {
                if r.lat.isBlank { return }
                b.append(.heading(name))
                if !r.ref.isBlank { b.append(.note(CellaDay.displayRef(r.ref, latinOnly: latinOnly))) }
                b.append(.line(lat: r.lat.strippingEm, eng: r.eng.strippingEm))
                if let place = Library.parse(r.ref) {
                    b.append(.open(link: place.link, label: ui("whole_chapter", "Read {0}").replacingOccurrences(of: "{0}", with: Library.title(place))))
                }
            }
            for l in p.lessons ?? [] { add(ui("lesson", "Lesson"), l.lesson) }
            add(ui("epistle", "Epistle"), p.epistle)
            add(ui("gospel", "Gospel"), p.gospel)
            return [Draft(title: item.title, sub: day, blocks: b)]
        case "saint":
            return [Draft(title: item.title, sub: day, blocks: [.heading(ui("martyrology", "From the Roman Martyrology"))]
                + CellaDay.martyrology(date).map { .line(lat: $0.lat, eng: $0.eng) })]
        case "psalm":
            let v = DailyPsalm.verse(for: date)
            let whole: [CellaBlock] = Library.parse(v.ref).map { [.open(link: $0.link, label: ui("whole_psalm", "Read the whole psalm"))] } ?? []
            return [Draft(title: item.title, sub: item.sub, blocks: [.line(lat: v.latin, eng: v.english)] + whole)]
        case "homily":
            return [Draft(title: item.title, sub: day, blocks: CellaDay.homily(date, rite: rite).map {
                .line(lat: $0.lat!.strippingEm, eng: ($0.eng ?? "").strippingEm)
            })]
        case "imitation":
            guard let (id, c) = CellaDay.imitation(date) else { return [] }
            let eng = Library.hasVernacular
            return [Draft(title: latinOnly || !eng ? c.lat : c.eng, sub: bookAndChapter(id), blocks: [.text(eng: eng ? c.e : [], lat: c.l)])]
        case "year":
            return GuerangerYear.chapters(date, index: Library.year).map {
                Draft(title: $0.title, sub: $0.volTitle, blocks: [.text(eng: Library.yearText($0), lat: [])])
            }
        default:
            return []
        }
    }

    /// "Book I, chapter 3" for "1-3".
    static func bookAndChapter(_ id: String) -> String {
        let (b, n) = id.cut("-")
        return ui("book_chapter", "Book {0}, chapter {1}")
            .replacingOccurrences(of: "{0}", with: CellaDay.romanNumeral(Int(b) ?? 0)).replacingOccurrences(of: "{1}", with: n)
    }

    /// The name of what a link of spiritualities.json opens.
    static func linkTitle(_ link: String) -> String {
        let (type, rest) = link.cut(":")
        let name: String?
        switch type {
        case "prayer": name = rest.hasPrefix("office-") ? store.hour(slug: String(rest.dropFirst(7)))?.eng : store.prayer(slug: rest)?.eng
        case "reference": name = store.referenceEntry(slug: rest)?.title
        case "saint": name = store.saint(slug: rest)?.name
        case "devotion": name = store.devotion(rest)?.title
        case "open": name = CellaDay.openTitle(rest)?.title
        case "bible":
            let p = rest.split(separator: ":").map(String.init)
            name = p.count > 1 ? Library.title(BibleRef(book: p[0], chapter: Int(p[1]) ?? 1)) : nil
        case "imitation": name = ui("imitation", "The Imitation of Christ")
        default: name = nil
        }
        return name ?? ui("open", "Open")
    }
}
