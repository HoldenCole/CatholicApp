import Foundation

/// One row of the day. `id` is what it opens and what its tick is kept under.
struct CellaItem: Hashable, Identifiable {
    enum Kind { case practice, devotion, reading }

    let id: String
    let at: String
    let kind: Kind
    let title: String
    var sub = ""

    /// The prayer rule's slug, when the row is one of its prayers.
    var prayer: String? { id.hasPrefix("prayer:") ? String(id.dropFirst(7)) : nil }

    /// The slug of the novena, when the row is one.
    var novena: String? {
        guard id.hasPrefix("devotion:") else { return nil }
        let slug = String(id.dropFirst(9))
        return ContentStore.shared.devotion(slug)?.isNovena == true ? slug : nil
    }
}

/// What the Cella tab shows on a date: the prayers of the rule, the devotions
/// and practices the reader has added, and the readings of the day.
/// Android mirror: data/cella/CellaDay.kt.
enum CellaDay {
    private static var store: ContentStore { .shared }

    static func ui(_ key: String, _ en: String) -> String { store.uiString("cella.\(key)", en) }

    /// `rule`: the prayer rule by time of day, in order.
    static func items(_ date: Date, plan: CellaPlan, rule: [(at: String, slugs: [String])], followedSaint: String?,
                      rite: MissalRite = .rite1962, latinOnly: Bool = false) -> [CellaItem] {
        var out: [CellaItem] = []
        if plan.shows(CellaPlan.devotions) {
            for (at, slugs) in rule {
                out += slugs.compactMap { item("prayer:\($0)", at: at, plan: plan, date: date, latinOnly: latinOnly) }
            }
            out += plan.items.filter { !$0.id.hasPrefix("practice:") }
                .compactMap { item($0.id, at: $0.at, plan: plan, date: date, latinOnly: latinOnly) }
        }
        if plan.shows(CellaPlan.practices) {
            out += plan.items.filter { $0.id.hasPrefix("practice:") }
                .compactMap { item($0.id, at: $0.at, plan: plan, date: date, latinOnly: latinOnly) }
            if let s = store.saint(slug: followedSaint ?? "") {
                out.append(CellaItem(id: "saint:\(s.slug)", at: "allday", kind: .practice,
                                     title: ui("saint_rule", "The rule of {0}").replacingOccurrences(of: "{0}", with: s.name),
                                     sub: s.title.strippingEm))
            }
        }
        return out + readings(date, plan: plan, rite: rite, latinOnly: latinOnly)
    }

    /// The row of a prayer, devotion or practice; nil when it no longer exists or its novena is finished.
    static func item(_ id: String, at: String, plan: CellaPlan, date: Date, latinOnly: Bool = false) -> CellaItem? {
        let (type, rest) = id.cut(":")
        switch type {
        case "prayer":
            if rest.hasPrefix("office-") {
                guard let h = store.hour(slug: String(rest.dropFirst(7))) else { return nil }
                return CellaItem(id: id, at: at, kind: .devotion, title: latinOnly ? h.name : h.eng, sub: latinOnly ? "" : h.name)
            }
            guard let p = store.prayer(slug: rest) else { return nil }
            return CellaItem(id: id, at: at, kind: .devotion, title: latinOnly ? p.title.strippingEm : p.eng, sub: latinOnly ? "" : p.title.strippingEm)
        case "devotion":
            guard let d = store.devotion(rest) else { return nil }
            guard d.isNovena else { return CellaItem(id: id, at: at, kind: .devotion, title: d.title, sub: d.sub) }
            guard let day = plan.novenaDay(d, date: date) else { return nil }
            let sub = ui("day_of", "Day {0} of {1}").replacingOccurrences(of: "{0}", with: "\(day + 1)").replacingOccurrences(of: "{1}", with: "\(d.days.count)")
            return CellaItem(id: id, at: at, kind: .devotion, title: d.title, sub: sub)
        case "open":
            return openTitle(rest).map { CellaItem(id: id, at: at, kind: .devotion, title: $0.title, sub: $0.latin) }
        case "practice":
            return practice(rest).map { CellaItem(id: id, at: at, kind: .practice, title: $0.t) }
        default:
            return nil
        }
    }

    /// A row opened from the library or a spirituality's page, not one of the day's: it has no time, and is not ticked.
    static func fromLibrary(_ id: String, date: Date, latinOnly: Bool) -> CellaItem? {
        if id.hasPrefix("devotion:"), let d = store.devotion(String(id.dropFirst(9))) {
            return CellaItem(id: id, at: "", kind: .devotion, title: d.title, sub: d.sub)
        }
        return item(id, at: "", plan: CellaPlan(), date: date, latinOnly: latinOnly)
    }

    static func openTitle(_ what: String) -> (title: String, latin: String)? {
        switch what {
        case "rosary": return (ui("rosary", "The Holy Rosary"), "Rosárium")
        case "stations": return (ui("stations", "The Way of the Cross"), "Via Crucis")
        case "confession": return (ui("confession", "Examination of Conscience"), "Exámen Consciéntiæ")
        default: return nil
        }
    }

    static func practice(_ id: String) -> Spirituality.Practice? {
        let (order, name) = id.cut(".")
        return store.spirituality(order)?.practices.first { $0.id == name }
    }

    private static func readings(_ date: Date, plan: CellaPlan, rite: MissalRite, latinOnly: Bool) -> [CellaItem] {
        var out: [CellaItem] = []
        func add(_ id: String, _ at: String, _ title: String, _ sub: String) {
            out.append(CellaItem(id: "reading:\(id)", at: at, kind: .reading, title: title, sub: sub))
        }
        if plan.shows(CellaPlan.daily), let p = store.properForDate(date, rite: rite) {
            let refs = [p.epistle.ref, p.gospel.ref].filter { !$0.isBlank }.map { displayRef($0, latinOnly: latinOnly) }
            add("daily", "morning", ui("daily", "Daily readings"), refs.joined(separator: " · "))
        }
        if plan.shows(CellaPlan.saint), !martyrology(date).isEmpty {
            add("saint", "morning", ui("saint", "Saint of the day"), ui("martyrology", "From the Roman Martyrology"))
        }
        if plan.shows(CellaPlan.psalm) {
            add("psalm", "morning", ui("psalm", "Psalm of the day"), displayRef(DailyPsalm.verse(for: date).ref, latinOnly: latinOnly))
        }
        if plan.shows(CellaPlan.year), Library.hasVernacular, let c = GuerangerYear.chapters(date, index: Library.year).first {
            add("year", "midday", ui("year", "The Liturgical Year"), c.title)
        }
        if plan.shows(CellaPlan.imitation), let (id, c) = imitation(date) {
            let (b, n) = id.cut("-")
            add("imitation", "evening", ui("imitation", "The Imitation of Christ"),
                "\(romanNumeral(Int(b) ?? 0)), \(n) · \(latinOnly || !Library.hasVernacular ? c.lat : c.eng)")
        }
        if plan.shows(CellaPlan.homily), !homily(date, rite: rite).isEmpty {
            add("homily", "evening", ui("homily", "Homily from Matins"), dayName(date, rite: rite, latinOnly: latinOnly))
        }
        return out
    }

    /// Every chapter of the Imitation as "book-chapter", in order.
    static let imitationIds: [String] = Library.imitation.books.enumerated().flatMap { b, book in
        book.chapters.indices.map { "\(b + 1)-\($0 + 1)" }
    }

    static func imitationChapter(_ id: String) -> Imitation.Chapter? {
        let (b, n) = id.cut("-")
        guard let b = Int(b), let n = Int(n), Library.imitation.books.indices.contains(b - 1),
              Library.imitation.books[b - 1].chapters.indices.contains(n - 1) else { return nil }
        return Library.imitation.books[b - 1].chapters[n - 1]
    }

    /// The chapter of the Imitation for `date`: the four books in order, begun again when finished.
    static func imitation(_ date: Date) -> (String, Imitation.Chapter)? {
        guard !imitationIds.isEmpty else { return nil }
        let id = imitationIds[(date.dayOfYear - 1) % imitationIds.count]
        return imitationChapter(id).map { (id, $0) }
    }

    /// The feast or feria of `date` in the reader's language.
    static func dayName(_ date: Date, rite: MissalRite, latinOnly: Bool) -> String {
        guard let name = store.ordoForDate(date, rite: rite)?.name else { return "" }
        return latinOnly ? name : store.ordoNameEnglish(name) ?? name
    }

    /// The Martyrology's entries for the day itself (at Prime it is read a day ahead).
    static func martyrology(_ date: Date) -> [MartyrologyEntry] { store.martyrology?.days[date.monthDayKey]?.entries ?? [] }

    /// The Father's homily on the day's Gospel, from the lessons of Matins.
    static func homily(_ date: Date, rite: MissalRite) -> [Hour.Part] {
        let lessons = (store.hourForDate(slug: "matutinum", date: date, rite: rite)?.parts ?? [])
            .filter { $0.variationKey?.hasPrefix("lectio") == true && !($0.lat ?? "").isBlank }
        guard let at = lessons.firstIndex(where: { $0.lat!.contains("Homilía") || $0.lat!.contains("Homília") }) else { return [] }
        return Array(lessons[at...])
    }

    /// "Luke 21:25-33" for the Missal's "Luc 21:25-33"; the Latin abbreviation in Latin only.
    static func displayRef(_ ref: String, latinOnly: Bool) -> String {
        if latinOnly { return ref }
        guard let r = Library.parse(ref), let b = Library.info(r.book),
              let m = String(ref.drop { $0.isNumber || $0 == " " || $0 == "." }).groups(#"\d+[:,].*$"#) else { return ref }
        return Library.name(b) + " " + m[0]
    }

    static func romanNumeral(_ n: Int) -> String {
        let r = ["", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"]
        return r.indices.contains(n) ? r[n] : "\(n)"
    }
}
