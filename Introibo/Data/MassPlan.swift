import Foundation

/// A proper part of the Mass, in the order it is said.
enum MassPart {
    case introit, collect, lesson, epistle, gradual, alleluia, tract, sequence, gospel
    case offertory, secret, communion, postcommunion, superPopulum
    /// Ember Saturday: the hymn of the three young men after the fifth lesson.
    case hymn
}

/// One element of the assembled Mass. The Missal screen and the share/PDF
/// walk both render the same list, so they can never drift apart.
/// Android mirror: MassStep (data/content/MassPlan.kt).
enum MassStep {
    /// An Ordinary section, already adapted to the day; `canon` marks the Canon.
    case ordinary(MissalSection, canon: Bool)
    case proper(MassPart, ProperText)
    case reading(MassPart, ProperReading)
    /// A commemoration or other second prayer after the Collect, Secret or Postcommunion.
    case added(MassPart, AddedPrayer)
}

/// The rubrics that assemble the Mass of a day from the Ordinary
/// (missal.json, canon_variants.json) and the day's proper. Checked day by
/// day against Divinum Officium's missa.pl (scripts/mass_qa).
///
/// Android mirror: MassPlan (data/content/MassPlan.kt) — keep the two in step.
enum MassPlan {

    enum Triduum { case none, holyThursday, goodFriday, easterVigil }

    /// The day being assembled. `ordo` is the rite's ordo entry for the date.
    struct Day {
        let proper: MassProper
        let ctx: LiturgicalContext
        let rite: MissalRite
        let ordo: OrdoEntry?
        /// The temporal-cycle key of the date ("pasc7-1", "quad6-4", "adv1-3" …).
        let temporal: String
        let triduum: Triduum

        init(proper: MassProper, ctx: LiturgicalContext, rite: MissalRite, ordo: OrdoEntry?) {
            self.proper = proper
            self.ctx = ctx
            self.rite = rite
            self.ordo = ordo
            let t = ordo?.temporal ?? ctx.temporalKey ?? ""
            self.temporal = t
            if ordo?.winner == "sanctoral" { triduum = .none }
            // Before 1955 the Mass of Holy Thursday kept its Credo, dismissal,
            // blessing and Last Gospel (DO); only its Canon is proper.
            else if (t == "quad6-4" || proper.slug.hasPrefix("quad6-4")) && rite != .pre1955 { triduum = .holyThursday }
            else if t == "quad6-5" || proper.slug.hasPrefix("quad6-5") { triduum = .goodFriday }
            else if t == "quad6-6" || proper.slug.hasPrefix("quad6-6") { triduum = .easterVigil }
            else { triduum = .none }
        }

        var sanctoral: Bool { ordo?.winner == "sanctoral" }

        /// A Mass for the dead (All Souls); Good Friday's black is not a Requiem.
        var requiem: Bool { proper.color == "black" && triduum == .none }

        /// A Mass of the season in Passiontide: Psalm 42 and the Glória Patri
        /// (Introit, Lavabo) are left out. A feast in Passiontide (St Joseph,
        /// the Annunciation) keeps them.
        var passiontideOfSeason: Bool {
            ctx.season == .passion && !sanctoral && triduum != .easterVigil
                // the Seven Sorrows on Passion Friday (pre-1955) is a feast
                && ["Dominica", "Feria", "Sabbato"].contains(where: { proper.title.hasPrefix($0) })
        }

        var month: Int { Calendar.liturgical.component(.month, from: ctx.date) }
        var dayOfMonth: Int { Calendar.liturgical.component(.day, from: ctx.date) }
        var inChristmasOctave: Bool { (month == 12 && dayOfMonth >= 25) || (month == 1 && dayOfMonth == 1) }
    }

    // MARK: Glória, Credo

    /// Glória in excélsis (DO gloriflag).
    static func gloria(_ d: Day) -> Bool {
        switch d.triduum {
        case .holyThursday, .easterVigil: return true
        case .goodFriday: return false
        case .none: break
        }
        if let o = d.proper.glorOverride { return o }
        if d.requiem { return false }
        if d.proper.color == "violet" { return false }
        if (d.ordo?.name ?? "").range(of: "Vigilia", options: .caseInsensitive) != nil { return false }
        // Every feast says the Glória, whatever its class.
        if d.sanctoral { return true }
        if d.rite != .rite1962 { return gloriaBefore1960(d) }
        let t = d.temporal
        if t.hasPrefix("adv") || t.hasPrefix("quad") { return false }
        if t.hasPrefix("pasc") { return true }
        if d.ctx.season == .christmas { return true }
        return d.ctx.isSunday
    }

    /// The days of the season in the older rites: Paschaltide and
    /// Christmastide, the Sundays outside the penitential seasons, and the
    /// I-class days.
    private static func gloriaBefore1960(_ d: Day) -> Bool {
        let season = d.ctx.season
        if season == .easter || season == .christmas { return true }
        if d.ctx.isSunday {
            return ![.advent, .septuagesima, .lent, .passion].contains(season)
        }
        return d.proper.rank == 1
    }

    /// An octave kept before 1955 whose feast has the Creed: the octave gives
    /// the Creed to every Mass said within it but a feria's or a vigil's, and
    /// its preface to those without one of their own (O'Connell, The
    /// Celebration of Mass, 1940, pp. 199–204).
    private struct Octave { let privileged: Bool; let preface: String? }

    private static func octaveBefore1955(_ d: Day) -> Octave? {
        guard d.rite == .pre1955 else { return nil }
        let t = d.temporal
        let day = d.month * 100 + d.dayOfMonth
        func within(_ first: String, _ last: String) -> Bool { t.count == first.count && t >= first && t <= last }
        if (106...113).contains(day) { return Octave(privileged: true, preface: "epiphany") }
        if within("pasc5-4", "pasc6-4") { return Octave(privileged: true, preface: "ascension") }
        if within("pent01-4", "pent02-4") { return Octave(privileged: true, preface: "nativity") }
        if within("pent02-5", "pent03-5") { return Octave(privileged: true, preface: "sacred-heart") }
        if within("pasc2-3", "pasc3-3") { return Octave(privileged: false, preface: "joseph") }
        if (629...706).contains(day) { return Octave(privileged: false, preface: "apostles") }
        if (815...822).contains(day) || (1208...1215).contains(day) { return Octave(privileged: false, preface: "bvm") }
        if (1101...1108).contains(day) { return Octave(privileged: false, preface: nil) }
        return nil
    }

    /// The Credo (DO Credo; 1960 Rubricæ generales nn. 475–476 for the 1962 rite).
    static func credo(_ d: Day) -> Bool {
        if d.triduum != .none { return false }
        if octaveBefore1955(d) != nil && !d.requiem && !isFeriaOrVigil(d) { return true }
        if d.requiem { return false }
        // Every Sunday, whatever is kept on it: also a feast that has none of its own.
        if d.ctx.isSunday { return true }
        if let o = d.proper.credoOverride { return o }
        let name = d.ordo?.name ?? d.proper.title
        if name.range(of: "Vigilia", options: .caseInsensitive) != nil { return false }
        // Within the octave of Christmas.
        if d.inChristmasOctave { return true }
        let t = d.temporal
        if !d.sanctoral {
            // Within the octaves of Easter and Pentecost; other temporal
            // days only by their own rule (a I-class feria — Ash Wednesday,
            // Holy Week — has none).
            if t.hasPrefix("pasc0-") || t.hasPrefix("pasc7-") { return true }
            let ferial = name.hasPrefix("Feria") || name.hasPrefix("Sabbato")
            return d.proper.rank == 1 && !ferial
        }
        if d.proper.rank == 1 { return true }
        if isApostleOrEvangelistNatalis(d.proper, rite: d.rite) { return true }
        // Before 1960 the Doctors had the Credo; the 1960 code dropped it.
        if d.rite != .rite1962 && isDoctor(d.proper) { return true }
        return false
    }

    /// A Mass of simple rite even within an octave: a feria's, a vigil's.
    private static func isFeriaOrVigil(_ d: Day) -> Bool {
        let name = d.ordo?.name ?? d.proper.title
        if name.range(of: "Vigilia", options: .caseInsensitive) != nil { return true }
        return !d.sanctoral && name.range(of: "infra octav", options: .caseInsensitive) == nil
            && (name.hasPrefix("Feria") || name.hasPrefix("Sabbato"))
    }

    private static func isApostleOrEvangelistNatalis(_ p: MassProper, rite: MissalRite) -> Bool {
        let o = p.title.lowercased()
        // 1960: the Conversion and Commemoration of St Paul and the
        // Dedication of the Basilicas are not the Apostles' natalitia (no
        // Credo); the older rubrics gave them one.
        if rite == .rite1962 && ["conversion", "commemoration", "dedicatione"].contains(where: { o.contains($0) }) {
            return false
        }
        return ["apostoli", "apostolorum", "evangelistæ", "evangelistae", "evangelistarum"].contains(where: { o.contains($0) })
    }

    private static func isPope(_ p: MassProper) -> Bool {
        let o = p.title.lowercased()
        return (o.contains("papæ") || o.contains("pontific")) && !o.contains("apostol")
    }

    private static func isDoctor(_ p: MassProper) -> Bool {
        let o = p.title.lowercased()
        return ["doctoris", "doctorum", "doctores", "eccles. doct."].contains(where: { o.contains($0) })
    }

    // MARK: Preface

    static func prefaceSlug(_ d: Day) -> String {
        var explicit = d.proper.preface
        // The Common of Supreme Pontiffs' preface of the Apostles yields to
        // the season's in Advent, Lent and Paschaltide (DO: 12-11, 04-22, 04-26, 1955: 03-12).
        if explicit == "apostles" && isPope(d.proper) && [.advent, .lent, .passion, .easter, .pentecost].contains(d.ctx.season) {
            explicit = nil
        }
        let wanted: String
        if let e = explicit, !e.isEmpty { wanted = "preface-\(e)" } else { wanted = seasonalPreface(d) }
        return ContentStore.shared.missal.contains(where: { $0.slug == wanted }) ? wanted : "preface"
    }

    /// The preface of a Mass that has none of its own: the octave's (before
    /// 1955), the season's, on the other Sundays the Trinity's, else the
    /// common one (1960 Rubricæ generales nn. 482–498). Advent has none: its
    /// own preface is a later concession to some places.
    static func seasonalPreface(_ d: Day) -> String {
        let t = d.temporal
        if let octave = octaveBefore1955(d), let preface = octave.preface {
            // A Sunday yields only to the privileged octaves, and Our Lady's
            // preface is not said in a Mass of the season of Advent.
            let allowed = d.ctx.isSunday ? octave.privileged : (d.sanctoral || d.ctx.season != .advent)
            if allowed { return "preface-\(preface)" }
        }
        let ofSunday = d.ctx.isSunday ? "preface-trinity" : "preface"
        switch d.ctx.season {
        case .advent: return ofSunday
        case .christmas: return (d.month == 1 && d.dayOfMonth >= 6) ? "preface-epiphany" : "preface-nativity"
        case .septuagesima: return ofSunday
        case .lent: return "preface-lent"
        case .passion: return "preface-cross"
        case .easter, .pentecost:
            if t == "pasc6-6" || t.hasPrefix("pasc7-") { return "preface-pentecost" }
            if isAscensiontide(t) { return "preface-ascension" }
            return "preface-easter"
        case .perAnnum: return ofSunday
        }
    }

    /// Ascension Thursday to the Friday before the Vigil of Pentecost.
    private static func isAscensiontide(_ t: String) -> Bool {
        t == "pasc5-4" || t == "pasc5-5" || t == "pasc5-6" || (t.hasPrefix("pasc6-") && t != "pasc6-6")
    }

    /// The words of a preface that change with the day, as two keys of the
    /// "preface_words" in canon_variants.json: those that stand in missal.json
    /// and those of the day. The rubrics before the Prefaces in the Missal: "Et
    /// te in Annuntiatióne, vel Visitatióne … secundum denominationem Festi";
    /// at Easter "in hac potíssimum nocte", "die" to the Saturday, then "in hoc
    /// potíssimum"; "hodiérna die" from the Vigil of Pentecost to the Saturday.
    static func prefaceWords(_ d: Day, _ slug: String) -> (stands: String, said: String)? {
        let t = d.temporal
        switch slug {
        case "preface-bvm":
            return occasionOfOurLady(d).map { ("bvm", "bvm-\($0)") }
        case "preface-joseph":
            return d.proper.slug.hasPrefix("05-01") ? ("joseph", "joseph-solemnity") : nil
        case "preface-easter":
            if t == "quad6-6" { return ("easter", "easter-night") }
            return t.hasPrefix("pasc0-") ? nil : ("easter", "easter-season")
        case "preface-pentecost":
            return t == "pasc6-6" || t.hasPrefix("pasc7-") ? ("pentecost", "pentecost-day") : nil
        default:
            return nil
        }
    }

    /// Nil for the other feasts of Our Lady: "Et te in Festivitáte".
    private static func occasionOfOurLady(_ d: Day) -> String? {
        let p = d.proper.slug
        if p.hasPrefix("C10") { return "veneration" }  // her Saturday
        if p.hasPrefix("03-25") { return "annunciation" }
        if p.hasPrefix("07-02") { return "visitation" }
        if p.hasPrefix("08-15") { return "assumption" }
        if p.hasPrefix("09-08") || p.hasPrefix("09-sab-oct") { return "nativity" }
        if p.hasPrefix("11-21") { return "presentation" }
        // Lourdes too: "In Apparitióne B.M.V. Immaculátæ".
        if p.hasPrefix("12-08") || p.hasPrefix("02-11") { return "conception" }
        if p.hasPrefix("09-15") || p.hasPrefix("quad5-5") { return "transfixion" }
        if p.hasPrefix("07-16") { return "commemoration" }
        // Within her octaves, the day's feast (but the Immaculate Heart on the 22nd).
        if d.rite != .pre1955 { return nil }
        let day = d.month * 100 + d.dayOfMonth
        if (816...821).contains(day) { return "assumption" }
        if (1209...1215).contains(day) { return "conception" }
        return nil
    }

    static func preface(_ d: Day) -> MissalSection? {
        let slug = prefaceSlug(d)
        guard var s = section(slug) else { return nil }
        let store = ContentStore.shared
        guard let words = prefaceWords(d, slug),
              let old = store.canonVariant("preface_words", key: words.stands),
              let new = store.canonVariant("preface_words", key: words.said) else { return s }
        func first(_ text: String, _ a: String, _ b: String) -> String {
            guard let r = text.range(of: a) else { return text }
            return text.replacingCharacters(in: r, with: b)
        }
        s.body = s.body.map { line in
            var l = line
            l.lat = first(l.lat, old.lat, new.lat)
            l.eng = first(l.eng, old.eng, new.eng)
            return l
        }
        return s
    }

    // MARK: Canon

    /// The proper Communicántes / Hanc ígitur (and on Holy Thursday the
    /// Qui prídie) of the day, as a canon_variants.json key.
    static func canonVariantKey(_ d: Day) -> String? {
        let t = d.temporal
        let m = d.month, day = d.dayOfMonth
        let pre1955 = d.rite == .pre1955
        if d.triduum == .holyThursday || (!d.sanctoral && t == "quad6-4") { return "holy_thursday" }
        if (m == 12 && day >= 25) || (m == 1 && day == 1) { return "christmas" }
        if m == 1 && day == 6 { return "epiphany" }
        if pre1955 && m == 1 && (7...13).contains(day) { return "epiphany" }
        if t == "quad6-6" { return "easter_vigil" }
        if t.hasPrefix("pasc0-") { return "easter" }
        if t == "pasc5-4" { return "ascension" }
        if pre1955 && (t == "pasc5-5" || t == "pasc5-6" || (t.hasPrefix("pasc6-") && t != "pasc6-5" && t != "pasc6-6")) {
            return "ascension"
        }
        if t == "pasc6-6" || t.hasPrefix("pasc7-") { return "pentecost" }
        return nil
    }

    static func canon(_ d: Day) -> MissalSection? {
        let store = ContentStore.shared
        guard var section = store.missal.first(where: { $0.slug == "canon" }) else { return nil }
        let key = canonVariantKey(d)
        func swap(_ type: String, _ line: MissalSection.Line) -> MissalSection.Line {
            guard let key = key, let v = store.canonVariant(type, key: key) else { return line }
            var l = line
            l.lat = v.lat
            l.eng = v.eng
            return l
        }
        section.body = section.body.map { line in
            let swapped: MissalSection.Line
            if line.lat.hasPrefix("Commúnicántes") || line.lat.hasPrefix("Communicántes") { swapped = swap("communicantes", line) }
            else if line.lat.hasPrefix("Hanc ígitur") { swapped = swap("hanc_igitur", line) }
            else if line.lat.hasPrefix("Qui prídie") { swapped = swap("qui_pridie", line) }
            else { swapped = line }
            return withJosephClause(swapped, rite: d.rite)
        }
        return section
    }

    /// The 1962 Canon (decree of 13 Nov 1962) names St Joseph in the
    /// Communicántes; the older rites do not.
    static func withJosephClause(_ line: MissalSection.Line, rite: MissalRite) -> MissalSection.Line {
        guard rite == .rite1962,
              line.lat.hasPrefix("Commúnicántes") || line.lat.hasPrefix("Communicántes"),
              !line.lat.contains("beáti Joseph") else { return line }
        var l = line
        if let r = l.lat.range(of: "Jesu Christi: sed et") {
            l.lat.replaceSubrange(r, with: "Jesu Christi: sed et beáti Joseph, ejúsdem Vírginis Sponsi: sed et")
        }
        // Only one anchor is present: English, or the Spanish or French text.
        let anchors: [(String, String)] = [
            (": and also of the blessed Apostles",
             ": and also of blessed Joseph, spouse of the same Virgin: and also of the blessed Apostles"),
            (": y también de tus bienaventurados Apóstoles",
             ": y también del bienaventurado José, esposo de la misma Virgen: y también de tus bienaventurados Apóstoles"),
            (", puis de vos bienheureux apôtres",
             ", puis du bienheureux Joseph, époux de la même Vierge, puis de vos bienheureux apôtres"),
        ]
        for (anchor, with) in anchors {
            if let r = l.eng.range(of: anchor) {
                l.eng.replaceSubrange(r, with: with)
                break
            }
        }
        return l
    }

    // MARK: Adapted Ordinary sections

    private static func section(_ slug: String) -> MissalSection? {
        ContentStore.shared.missal.first(where: { $0.slug == slug })
    }

    private static let vernacularGloriaPatri = try! NSRegularExpression(
        pattern: #"\s*(Glory be to the Father|Gloria al Padre|Gloire au Père).*$"#)

    private static func stripVernacularGloria(_ s: String) -> String {
        vernacularGloriaPatri.stringByReplacingMatches(in: s, range: NSRange(s.startIndex..., in: s), withTemplate: "")
    }

    /// The Lavabo without its Glória Patri (Passiontide of the season, Requiems).
    static func withoutLavaboGloria(_ s: MissalSection) -> MissalSection {
        var out = s
        out.body = s.body.map { line in
            guard line.lat.hasPrefix("Lavábo") else { return line }
            var l = line
            if let r = l.lat.range(of: " Glória Patri") { l.lat = String(l.lat[..<r.lowerBound]) }
            l.eng = stripVernacularGloria(l.eng)
            return l
        }
        return out
    }

    /// Agnus Dei with "miserére nobis" thrice (Holy Thursday: no Pax).
    private static func agnusThriceMiserere(_ s: MissalSection) -> MissalSection {
        guard s.body.count >= 3 else { return s }
        var out = s
        var third = s.body[0]
        third.rubric = nil
        out.body = Array(s.body.prefix(2)) + [third]
        return out
    }

    /// The Introit without its Glória Patri. The verse is a line of its own
    /// in Latin and in every vernacular; a text without one is unchanged.
    static func stripIntroitGloria(_ t: ProperText) -> ProperText {
        let lat = t.lat.components(separatedBy: "\n")
        let eng = t.eng.components(separatedBy: "\n")
        func bare(_ s: String) -> String {
            var x = s.trimmingCharacters(in: .whitespaces)
            for p in ["℣.", "V."] where x.hasPrefix(p) { x = String(x.dropFirst(p.count)).trimmingCharacters(in: .whitespaces) }
            return x
        }
        guard let i = lat.firstIndex(where: { bare($0).hasPrefix("Glória Patri") }) else { return t }
        let newEng: [String]
        if eng.count == lat.count {
            newEng = eng.enumerated().filter { $0.offset != i }.map { $0.element }
        } else {
            newEng = eng.filter { line in
                let b = bare(line)
                return !(b.hasPrefix("Glory be to the Father") || b.hasPrefix("Gloria al Padre") || b.hasPrefix("Gloire au Père"))
            }
        }
        return ProperText(lat: lat.enumerated().filter { $0.offset != i }.map { $0.element }.joined(separator: "\n"),
                          eng: newEng.joined(separator: "\n"), ref: t.ref)
    }

    // MARK: Dismissal, Last Gospel

    static func dismissalSlug(_ d: Day) -> String {
        if d.requiem { return "requiescant" }
        if d.triduum == .holyThursday { return "benedicamus" }
        if d.temporal.hasPrefix("pasc0-") || d.triduum == .easterVigil { return "ite-alleluia" }
        if gloria(d) || d.rite == .rite1962 { return "ite" }
        return "benedicamus"
    }

    /// The Last Gospel's section slug, or nil where none is said.
    static func lastGospelSlug(_ d: Day, gospelIsPrologue: Bool) -> String? {
        // Holy Thursday (the procession to the altar of repose follows), the
        // Vigil; before 1955 both have St John's.
        if d.triduum != .none { return d.triduum == .easterVigil && d.rite == .pre1955 ? "ultimum" : nil }
        // A Mass whose Gospel is the Prologue of St John (the third Mass of
        // Christmas): none in 1960; before, the Gospel of the Epiphany.
        if gospelIsPrologue {
            return (d.rite == .rite1962 || section("ultimum-epiphany") == nil) ? nil : "ultimum-epiphany"
        }
        // Palm Sunday: a Mass that follows no blessing of palms has the
        // Gospel of the blessing (Matt 21:1-9). `palmSunday` adds when.
        if (d.proper.slug.hasPrefix("quad6-0") || d.temporal == "quad6-0") && section("ultimum-palm-sunday") != nil {
            return "ultimum-palm-sunday"
        }
        return "ultimum"
    }

    /// Palm Sunday, whose Mass differs as it follows the procession or not.
    private static func palmSunday(_ d: Day) -> Bool { !d.sanctoral && d.temporal == "quad6-0" }

    /// When the prayers at the foot of the altar are left out because a blessing
    /// goes before the Mass: on Palm Sunday from 1955, and by the rubrics of 1960
    /// (n. 424) on 2 February and Ash Wednesday too.
    private static func leftOutAfterCeremony(_ d: Day) -> String? {
        let day = ceremonyDay(d)
        if (palmSunday(d) && d.rite != .pre1955) || (day == "02-02" && d.rite == .rite1962) {
            return ContentStore.shared.uiString("missal.note.after_procession",
                "Left out, as far as the Introit, when the Mass follows the procession.")
        }
        if day == "quadp3-3" && d.rite == .rite1962 {
            return ContentStore.shared.uiString("missal.note.after_ashes",
                "Left out, as far as the Introit, when the Mass follows the blessing of ashes.")
        }
        return nil
    }

    /// `s` with `note` at its head.
    private static func withNote(_ s: MissalSection, _ note: String) -> MissalSection {
        guard !s.body.isEmpty else { return s }
        var m = s
        m.body[0].rubric = [note, s.body[0].rubric].compactMap { $0 }.joined(separator: " ")
        return m
    }

    /// Before 1955 the Gospel of a commemorated Sunday, greater weekday or vigil, or of
    /// a commemorated feast that has one strictly its own, is the last one in place of
    /// St John's Prologue (Additiones et Variationes IX; scripts/mass_qa/last_gospels.py).
    static func commemoratedLastGospel(_ d: Day) -> MissalSection? {
        guard d.rite == .pre1955 else { return nil }
        let table = ContentStore.shared.massCommemorations()
        guard let entry = table.lastGospels[dateKey(d)]?.split(separator: " "), entry.count == 2,
              let name = table.prayers[String(entry[0])]?.name,
              let gospel = ContentStore.shared.massGospel(String(entry[1])),
              let frame = section("ultimum-commemoratio"), frame.body.count == 3 else { return nil }
        let (greeting, answer, thanks) = (frame.body[0], frame.body[1], frame.body[2])
        func parts(_ t: String) -> (opening: String, text: String) {
            let lines = t.components(separatedBy: "\n")
            let first = lines[0].replacingOccurrences(of: "+", with: "✠").trimmingCharacters(in: CharacterSet(charactersIn: " ."))
            return (first + ".", lines.dropFirst().joined(separator: "\n"))
        }
        let lat = parts(gospel.lat), eng = parts(gospel.eng)
        return MissalSection(
            slug: frame.slug,
            label: frame.label,
            title: "\(frame.title) · \(name.lat)",
            english: "\(frame.english ?? "") · \(name.eng)",
            body: [
                .init(lat: "\(greeting.lat) \(lat.opening) \(answer.lat)",
                      eng: "\(greeting.eng) \(eng.opening) \(answer.eng)",
                      rubric: "\(greeting.rubric ?? "") (\(gospel.ref ?? ""))."),
                .init(lat: lat.text, eng: eng.text),
                thanks,
            ])
    }

    /// The day as the tables by date write it ("2027-02-22").
    private static func dateKey(_ d: Day) -> String {
        let c = Calendar.liturgical.dateComponents([.year, .month, .day], from: d.ctx.date)
        return String(format: "%04d-%02d-%02d", c.year ?? 0, c.month ?? 0, c.day ?? 0)
    }

    // MARK: The walk

    /// Ordinary sections shown when no Mass resolves (the plain Ordo Missæ).
    static func ordinaryOnly() -> [MissalSection] {
        ContentStore.shared.missal.filter { s in
            !s.slug.hasPrefix("preface-") && !s.slug.hasPrefix("ultimum-") && !["agnus-requiem", "ite-alleluia"].contains(s.slug)
        }
    }

    /// A reading of two lessons kept as one ("Os 6:1-6; Ex 12:1-11", the
    /// texts parted by "¶"), as two; otherwise the reading itself.
    static func splitLessons(_ r: ProperReading) -> [ProperReading] {
        func parts(_ s: String) -> [String] {
            // A "¶" on a line of its own parts the lessons (not "¶ Prophetia …").
            let re = try! NSRegularExpression(pattern: #"\n\s*¶\s*\n"#)
            let marked = re.stringByReplacingMatches(in: s, range: NSRange(s.startIndex..., in: s), withTemplate: "\u{1F}")
            return marked.components(separatedBy: "\u{1F}").map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }
        }
        let lat = parts(r.lat)
        guard lat.count >= 2 else { return [r] }
        let eng = parts(r.eng)
        let refs = r.ref.components(separatedBy: ";").map { $0.trimmingCharacters(in: .whitespaces) }
        return lat.indices.map { i in
            ProperReading(ref: i < refs.count ? refs[i] : "",
                          lat: lat[i],
                          eng: eng.count == lat.count ? eng[i] : (i == 0 ? r.eng : ""))
        }
    }

    /// The day's key in ceremonies.json: 2 February by its date, the others by the
    /// season. Nil on the days that have no ceremonies, so the file is not loaded.
    private static func ceremonyDay(_ d: Day) -> String? {
        if d.month == 2 && d.dayOfMonth == 2 { return "02-02" }
        if d.sanctoral { return nil }
        let t = d.temporal
        return t.hasPrefix("quad6-") || t == "quadp3-3" || t == "pasc6-6" ? t : nil
    }

    /// The ceremonies of the day that stand at `slot`; most days have none.
    private static func ceremonies(_ d: Day, _ slot: Ceremonies.Slot) -> [MassStep] {
        guard let day = ceremonyDay(d) else { return [] }
        let table = ContentStore.shared.ceremonies()
        let slugs = table.plan[d.rite.rawValue]?[day]?[slot.rawValue] ?? []
        return slugs.compactMap { slug in table.sections.first { $0.slug == slug } }.map { .ordinary($0, canon: false) }
    }

    /// The parts of a day that has ceremonies, each with the place in `steps`
    /// where it begins: a list to go to them by. Empty on every other day.
    static func contents(_ steps: [MassStep]) -> [(name: String, step: Int)] {
        let named = steps.enumerated().compactMap { i, s -> (name: String, step: Int)? in
            guard case .ordinary(let section, _) = s, let name = section.contents else { return nil }
            return (name, i)
        }
        if named.isEmpty { return [] }
        // The Mass begins at the foot of the altar, or at the Kyrie; Good Friday has none.
        let mass = steps.firstIndex {
            if case .ordinary(let s, _) = $0 { return s.slug == "preces" || s.slug == "kyrie" }
            return false
        }
        let passion = steps.firstIndex {
            if case .reading(.gospel, _) = $0 { return true }
            return false
        }
        let own = mass.map { (name: ContentStore.shared.uiString("missal.contents.mass", "The Mass"), step: $0) }
            ?? (name: ContentStore.shared.uiString("missal.contents.passion", "The Passion"), step: passion ?? 0)
        return (named + [own]).sorted { $0.step < $1.step }
    }

    /// Good Friday: no Mass is said, so none of the Ordinary. The proper
    /// texts in the order of the rite: the first lesson and its tract, the
    /// prayer, the second lesson and its tract, the Passion. The ceremonies
    /// stand before them (from 1955) and after them.
    private static func goodFriday(_ d: Day) -> [MassStep] {
        let p = d.proper
        let lessons = splitLessons(p.epistle)
        var out = ceremonies(d, .before)
        out += [.reading(.lesson, lessons[0]), .proper(.tract, p.introit), .proper(.collect, p.collect)]
        for l in lessons.dropFirst() { out.append(.reading(.lesson, l)) }
        if let g = p.gradual { out.append(.proper(.tract, g)) }
        out.append(.reading(.gospel, p.gospel))
        out += ceremonies(d, .gospel)
        return out
    }

    /// The day's own prayer and the second prayers after it. The first keeps its
    /// conclusion, unless the next is said under one conclusion with it; of the
    /// others only the last has one (Rubricae generales 1960, nn. 436-437, 446),
    /// and with it the one that may be said in its place.
    private static func prayers(_ d: Day, _ part: MassPart, _ own: ProperText) -> [MassStep] {
        let table = ContentStore.shared.massCommemorations()
        let ids = table.days[d.rite.rawValue]?[dateKey(d)]?.split(separator: " ") ?? []
        let added = ids.compactMap { sign -> (sign: Character, prayer: SecondPrayers)? in
            let id = String(sign.drop { "&|?".contains($0) })
            guard let p = table.prayers[id], let first = sign.first else { return nil }
            return (sign: first, prayer: p)
        }
        guard let first = added.first else { return [.proper(part, own)] }
        var out: [MassStep] = [.proper(part, first.sign == "&" ? withoutConclusion(own) : own)]
        for (i, a) in added.enumerated() {
            let t: SecondPrayer
            switch part {
            case .secret: t = a.prayer.secreta
            case .postcommunion: t = a.prayer.postcommunio
            default: t = a.prayer.oratio
            }
            let last = i == added.count - 1 || a.sign == "&" || (i == added.count - 2 && added[i + 1].sign == "|")
            let end = last ? table.conclusions[t.end] : nil
            let link: AddedPrayer.Link
            switch a.sign {
            case "&": link = .oneConclusion
            case "|": link = .or
            case "?": link = .adLibitum
            default: link = .none
            }
            out.append(.added(part, AddedPrayer(
                name: a.prayer.name,
                text: ProperText(lat: end.map { t.lat + "\n" + $0.lat } ?? closed(t.lat),
                                 eng: end.map { t.eng + "\n" + $0.eng } ?? closed(t.eng)),
                common: a.prayer.common ?? false,
                link: link)))
        }
        return out
    }

    /// A prayer without its last line, the conclusion.
    private static func withoutConclusion(_ t: ProperText) -> ProperText {
        func cut(_ s: String) -> String {
            let lines = s.trimmingCharacters(in: .whitespacesAndNewlines).components(separatedBy: "\n")
            return lines.count > 1 ? lines.dropLast().joined(separator: "\n") : s
        }
        return ProperText(lat: closed(cut(t.lat)), eng: closed(cut(t.eng)), ref: t.ref)
    }

    /// A prayer that leads on to its conclusion ("liberémur:") ends in a full stop without it.
    private static func closed(_ s: String) -> String {
        var t = Substring(s)
        while let c = t.last, " :;,".contains(c) { t = t.dropLast() }
        return t.count < s.count || t.last?.isLetter == true ? t + "." : s
    }

    static func steps(proper: MassProper, ctx: LiturgicalContext, rite: MissalRite, showLeonine: Bool) -> [MassStep] {
        let ordo = ContentStore.shared.ordoForDate(ctx.date, rite: rite)
        return steps(Day(proper: proper, ctx: ctx, rite: rite, ordo: ordo), showLeonine: showLeonine)
    }

    static func steps(_ d: Day, showLeonine: Bool) -> [MassStep] {
        var out: [MassStep] = []
        let p = d.proper
        func ord(_ slug: String, _ adapt: (MissalSection) -> MissalSection = { $0 }) {
            if let s = section(slug) { out.append(.ordinary(adapt(s), canon: false)) }
        }

        if d.triduum == .goodFriday { return goodFriday(d) }
        out += ceremonies(d, .before)
        // The Easter Vigil's Mass begins at the Kyrie (the Litany ends in
        // it): no Introit, and from 1955 no Prayers at the Foot of the Altar.
        let vigil = d.triduum == .easterVigil
        // Its Epistle (Col 3:1-4) is the last lesson of the slot; the others
        // are among the ceremonies.
        var epistle = p.epistle
        if vigil, let last = splitLessons(p.epistle).last {
            let ref = p.epistle.ref.components(separatedBy: ";").last?.trimmingCharacters(in: .whitespaces) ?? ""
            epistle = ProperReading(ref: ref, lat: last.lat, eng: last.eng)
        }

        if !vigil || d.rite == .pre1955 {
            // Prayers at the Foot of the Altar. Psalm 42 is left out in Masses
            // of the season in Passiontide and at Requiems; the rest is said.
            ord("preces") {
                let s = (d.passiontideOfSeason || d.requiem) ? $0.withoutPsalm42() : $0
                guard let note = leftOutAfterCeremony(d) else { return s }
                return withNote(s, note)
            }
            ord("confiteor")
            ord("versiculi")
            ord("aufer")
        }
        if !vigil {
            out.append(.proper(.introit, d.passiontideOfSeason ? stripIntroitGloria(p.introit) : p.introit))
        }
        ord("kyrie")
        if gloria(d) { ord("gloria") }
        // Ember days: the lessons before the Epistle, each with its chant and
        // the collect that follows it. The second prayers come after the last
        // collect, before the Epistle (n. 442).
        let lessons = p.lessons ?? []
        let lastCollect = lessons.lastIndex { $0.collect != nil }
        out += lastCollect == nil ? prayers(d, .collect, p.collect) : [.proper(.collect, p.collect)]
        for (i, l) in lessons.enumerated() {
            out.append(.reading(.lesson, l.lesson))
            if let c = l.chant { out.append(.proper(l.hymn ? .hymn : .gradual, c)) }
            if let c = l.collect { out += i == lastCollect ? prayers(d, .collect, c) : [.proper(.collect, c)] }
        }
        out.append(.reading(.epistle, epistle))
        if let g = p.gradual { out.append(.proper(.gradual, g)) }
        if let a = p.alleluia { out.append(.proper(.alleluia, a)) }
        if let t = p.tract { out.append(.proper(.tract, t)) }
        if let s = p.sequence { out.append(.proper(.sequence, s)) }
        out.append(.reading(.gospel, p.gospel))
        out += ceremonies(d, .gospel)
        if credo(d) { ord("credo") }

        // No Offertory antiphon at the Vigil.
        if !vigil { out.append(.proper(.offertory, p.offertory)) }
        ord("offertory_prayers") { (d.passiontideOfSeason || d.requiem) ? withoutLavaboGloria($0) : $0 }
        out += prayers(d, .secret, p.secret)

        if let s = preface(d) { out.append(.ordinary(s, canon: false)) }
        ord("sanctus")
        if let c = canon(d) { out.append(.ordinary(c, canon: true)) }
        ord("pater")
        ord("libera")
        if vigil {
            // no Agnus Dei at the Vigil
        } else if d.requiem {
            ord("agnus-requiem")
        } else if d.triduum == .holyThursday {
            ord("agnus") { agnusThriceMiserere($0) }
        } else {
            ord("agnus")
        }
        // The prayer for peace (Dómine Jesu Christe, qui dixísti) is left out
        // at Requiems, on Holy Thursday and at the Vigil (no Pax).
        ord("orationes-ante-communionem") { s in
            guard d.requiem || d.triduum != .none, !s.body.isEmpty else { return s }
            var out = s
            var rest = Array(s.body.dropFirst())
            if !rest.isEmpty && rest[0].rubric == nil { rest[0].rubric = s.body[0].rubric }
            out.body = rest
            return out
        }
        ord("panem-caelestem")
        ord("domine")
        ord("communio-sacerdotis")
        // The Confiteor and communion of the faithful (retained in
        // preconciliar practice; suppressed by Inter Oecumenici 1964).
        ord("confiteor-communion")
        // At the Vigil, Lauds of Easter (Vespers before 1955) take the place of the Communion antiphon.
        if !vigil { out.append(.proper(.communion, p.communion)) }
        ord("ablutiones")
        out += ceremonies(d, .postcommunion)
        out += prayers(d, .postcommunion, p.postcommunion)
        // Lenten ferias: the Prayer over the People.
        if let sp = p.superPopulum { out.append(.proper(.superPopulum, sp)) }

        // The dismissal precedes the Placeat; the blessing is left out at
        // Requiems and on Holy Thursday.
        ord(dismissalSlug(d))
        ord("placeat")
        if !d.requiem && d.triduum != .holyThursday { ord("benedictio") }
        if let lg = lastGospelSlug(d, gospelIsPrologue: p.gospel.lat.contains("In princípio erat Verbum")) {
            if lg == "ultimum", let own = commemoratedLastGospel(d) {
                out.append(.ordinary(own, canon: false))
            } else if lg != "ultimum-palm-sunday" {
                ord(lg)
            } else if d.rite == .pre1955 {
                // After the blessing of palms: St John's, and from 1955 none.
                ord("ultimum") {
                    withNote($0, ContentStore.shared.uiString("missal.note.after_palms",
                        "When the Mass follows the blessing of palms:"))
                }
                ord(lg)
            } else {
                ord(lg) {
                    withNote($0, ContentStore.shared.uiString("missal.note.no_last_gospel",
                        "There is no Last Gospel when the Mass follows the blessing of palms."))
                }
            }
        }
        // Leonine Prayers — after Low Mass (a setting); not on Holy Thursday.
        if showLeonine && d.triduum == .none && d.temporal != "quad6-4" { ord("leonine") }
        out += ceremonies(d, .after)
        return out
    }
}
