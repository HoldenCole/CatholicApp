import Foundation

struct MissalProperEntry: Decodable {
    let officium: String?
    let rank: Double?
    let rule: MissalRule?
    var introitus: ProperText?
    var oratio: ProperText?
    var lectio: ProperText?
    var graduale: ProperText?
    var evangelium: ProperText?
    var offertorium: ProperText?
    var secreta: ProperText?
    var communio: ProperText?
    var postcommunio: ProperText?
    // DO's seasonal forms of the Gradual: gradualeP in Paschaltide, tractus
    // from Septuagesima to Holy Saturday (each with its Gradual verses, as
    // DO's getitem() takes it in place of [Graduale]).
    var gradualeP: ProperText?
    let alleluia: ProperText?
    var tractus: ProperText?
    var sequentia: ProperText?
    /// The Oratio super populum of the Lenten ferias.
    var superpopulum: ProperText?
    /// The lessons before the Epistle (Ember days, the Wednesdays of Lent IV
    /// and Holy Week): each with the chant after it and the collect that
    /// follows; the last collect is the day's own, before the Epistle.
    var lessons: [EmberLesson]?

    struct EmberLesson: Decodable {
        var lectio: ProperText
        var graduale: ProperText?
        var hymn: Bool?
        var oratio: ProperText?
    }

    struct MissalRule: Decodable {
        let gloria: Bool?
        let credo: Bool?
        let preface: String?
        /// Optional redirect to another formulary used as a fallback when this
        /// entry omits the Mass propers. Format: "Sancti/12-25m3", "Tempora/Epi3-0",
        /// "C5" (commune key), or a bare missal key like "epi3-0".
        let commune: String?
        /// Where a rite's rubrics differ (the 1960 code dropped the Credo of
        /// the Doctors, kept the Glória of the Holy Innocents …): overrides
        /// keyed by MissalRite.rawValue ("1962", "1955", "pre1955").
        var byRite: [String: RiteRule]? = nil

        init(gloria: Bool? = nil, credo: Bool? = nil, preface: String? = nil,
             commune: String? = nil, byRite: [String: RiteRule]? = nil) {
            self.gloria = gloria; self.credo = credo; self.preface = preface
            self.commune = commune; self.byRite = byRite
        }

        /// This rule with a rite's overrides applied.
        func forRite(_ rite: MissalRite) -> MissalRule {
            guard let o = byRite?[rite.rawValue] else { return self }
            return MissalRule(gloria: o.gloria ?? gloria, credo: o.credo ?? credo,
                              preface: o.preface ?? preface, commune: commune, byRite: byRite)
        }

        /// This rule, falling back field by field on `other` (a redirecting stub's rule).
        func orElse(_ other: MissalRule?) -> MissalRule {
            guard let other = other else { return self }
            return MissalRule(gloria: gloria ?? other.gloria, credo: credo ?? other.credo,
                              preface: preface ?? other.preface, commune: commune, byRite: byRite)
        }
    }

    struct RiteRule: Decodable {
        let gloria: Bool?
        let credo: Bool?
        let preface: String?
    }

    /// The Mass of this formulary for a day. `stubRule` is the rule of a stub
    /// that redirected here (its Glória, Credo and preface stand when this
    /// formulary has none). `ferialRepeat`: a feria repeating this Sunday
    /// Mass, which then takes neither Glória (outside Paschaltide), Credo nor
    /// the Sunday's preface, and leaves out the Alleluia (Advent) and the
    /// Tract (Septuagesima) of the Sunday. Android mirror: toMassProper.
    func toMassProper(key: String, ordo: OrdoEntry? = nil, rite: MissalRite = .rite1962,
                      stubRule: MissalRule? = nil, ferialRepeat: Bool = false) -> MassProper? {
        guard let intro = introitus, let collect = oratio,
              let epistle = lectio, let gospel = evangelium,
              let off = offertorium, let sec = secreta,
              let comm = communio, let postcomm = postcommunio else {
            return nil
        }
        // DO rank scale: 1.0=ferial, 7.0=highest. Legacy: 1=highest, 5=ferial.
        // Convert so existing rank-based checks behave correctly.
        let doRank = rank ?? 0
        let legacyRank: Int
        if doRank >= 6.0 { legacyRank = 1 }      // 1st class
        else if doRank >= 5.0 { legacyRank = 2 } // 2nd class
        else if doRank >= 4.0 { legacyRank = 3 } // 3rd class
        else if doRank >= 3.0 { legacyRank = 4 } // 4th class
        else { legacyRank = 5 }                   // ferial / commemoration

        let latinTitle = officium ?? key
        let season = ordo?.season
        let paschal = season == "easter"
        // The Gradual the season takes (DO's getitem): the Paschal form in
        // Eastertide, the Tract from Septuagesima, otherwise the Gradual.
        let gradualForSeason: ProperText?
        if paschal, let p = gradualeP { gradualForSeason = p }
        else if ferialRepeat && season == "advent" { gradualForSeason = graduale.map { Self.stripAlleluiaVerse($0) } }
        else if ferialRepeat && (season == "lent" || season == "pre-lent") { gradualForSeason = graduale }
        else if season == "lent" || season == "pre-lent", let t = tractus { gradualForSeason = t }
        else { gradualForSeason = graduale }
        let r = (rule ?? MissalRule()).forRite(rite).orElse(stubRule?.forRite(rite))
        let lenten = season == "lent" || season == "pre-lent"
        let a: (ProperText) -> ProperText = { Self.seasonalAlleluia($0, paschal: paschal, lenten: lenten) }

        return MassProper(
            slug: key,
            title: latinTitle,
            english: latinTitle,
            rank: legacyRank,
            color: ordo?.color ?? "",
            season: ordo?.season,
            introit: a(intro),
            collect: collect,
            epistle: ProperReading(ref: epistle.ref ?? "", lat: epistle.lat, eng: epistle.eng),
            gradual: gradualForSeason.map(a),
            alleluia: alleluia,
            tract: nil,
            sequence: sequentia,
            gospel: ProperReading(ref: gospel.ref ?? "", lat: gospel.lat, eng: gospel.eng),
            offertory: a(off),
            secret: sec,
            communion: a(comm),
            postcommunion: postcomm,
            superPopulum: superpopulum,
            lessons: lessons?.map { l in
                MassLesson(lesson: ProperReading(ref: l.lectio.ref ?? "", lat: l.lectio.lat, eng: l.lectio.eng),
                           chant: l.graduale, hymn: l.hymn ?? false, collect: l.oratio)
            },
            preface: ferialRepeat ? nil : Self.translatePrefaceCode(r.preface),
            glorOverride: ferialRepeat ? paschal : r.gloria,
            credoOverride: ferialRepeat ? false : r.credo
        )
    }

    /// The bracketed alleluias of the Commons, "(Allelúja, allelúja.)": said
    /// in Paschaltide (the brackets dropped), left out otherwise, as DO's
    /// getitem() does. Latin, English, Spanish and French forms.
    private static let bracketedAlleluia = try! NSRegularExpression(
        pattern: #"\s*\(((?:Al+[eé]l[uú][ij]a|Aleluya)[^()]*)\)"#, options: [.caseInsensitive])

    static func paschalAlleluia(_ text: String, paschal: Bool) -> String {
        let range = NSRange(text.startIndex..., in: text)
        return bracketedAlleluia.stringByReplacingMatches(in: text, range: range,
                                                          withTemplate: paschal ? " $1" : "")
    }

    /// A chant's closing alleluia ("… eórum, allelúja."), left out from
    /// Septuagesima to Holy Saturday as DO's "(sed post Septuagesimam
    /// dicitur)" does. A line that is nothing but alleluias stays.
    private static let closingAlleluia = try! NSRegularExpression(
        pattern: #"[,;:.]?\s*(?:(?:Al+[eé]l[uú][ij]a|Aleluya)[,.]?\s*)+$"#, options: [.caseInsensitive])
    private static let onlyAlleluia = try! NSRegularExpression(
        pattern: #"^\s*(?:V\.\s*)?(?:(?:Al+[eé]l[uú][ij]a|Aleluya)[,.]?\s*)+$"#, options: [.caseInsensitive])

    static func lentenAlleluia(_ text: String) -> String {
        text.components(separatedBy: "\n").map { line -> String in
            let r = NSRange(line.startIndex..., in: line)
            if onlyAlleluia.firstMatch(in: line, range: r) != nil { return line }
            guard closingAlleluia.firstMatch(in: line, range: r) != nil else { return line }
            let cut = closingAlleluia.stringByReplacingMatches(in: line, range: r, withTemplate: "")
            let kept = cut.trimmingCharacters(in: .whitespaces)
            return [".", "!", "?"].contains(where: { kept.hasSuffix($0) }) ? kept : kept + "."
        }.joined(separator: "\n")
    }

    /// The Gradual without the Alleluia and its verse that follow it (a feria
    /// of Advent repeating the Sunday's Mass).
    private static let alleluiaVerse = try! NSRegularExpression(
        pattern: #"\s*(Al+[eé]l[uú][ij]a|Aleluya),\s*(Al+[eé]l[uú][ij]a|Aleluya)[.,][\s\S]*$"#, options: [.caseInsensitive])

    static func stripAlleluiaVerse(_ p: ProperText) -> ProperText {
        func t(_ x: String) -> String {
            let r = NSRange(x.startIndex..., in: x)
            let cut = alleluiaVerse.stringByReplacingMatches(in: x, range: r, withTemplate: "")
                .trimmingCharacters(in: .whitespacesAndNewlines)
            return (cut.isEmpty || cut == x.trimmingCharacters(in: .whitespacesAndNewlines)) ? x : cut
        }
        return ProperText(lat: t(p.lat), eng: t(p.eng), ref: p.ref)
    }

    static func seasonalAlleluia(_ p: ProperText, paschal: Bool, lenten: Bool) -> ProperText {
        func t(_ x: String) -> String {
            let y = paschalAlleluia(x, paschal: paschal)
            return lenten ? lentenAlleluia(y) : y
        }
        return ProperText(lat: t(p.lat), eng: t(p.eng), ref: p.ref)
    }

    /// Translates DivinumOfficium preface codes to the slug suffix used by missal.json.
    /// e.g., "Nat" → "nativity", "Pasch" → "easter", "Quad" → "lent".
    static func translatePrefaceCode(_ code: String?) -> String? {
        guard let raw = code, !raw.isEmpty else { return nil }
        // DO codes like "Spiritu=hodierna die" or "Joseph=Festivitáte" have suffix qualifiers.
        // Take just the base code (before "=" or ";").
        let base = raw.split(whereSeparator: { $0 == "=" || $0 == ";" }).first.map(String.init) ?? raw
        let trimmed = base.trimmingCharacters(in: .whitespaces)
        switch trimmed {
        case "Nat", "Nativitate": return "nativity"
        case "Pasch", "Pasc", "Paschalis", "Paschali": return "easter"
        case "Quad", "Quadragesimale", "Quaragesimale": return "lent"
        case "Quad5": return "cross"
        case "Asc", "Ascensione": return "ascension"
        case "Spiritu", "Pentecostes": return "pentecost"
        case "Epi", "Epiphania": return "epiphany"
        case "Trinitate", "Trinitatis": return "trinity"
        case "Joseph", "Josephi": return "joseph"
        case "Maria", "BMV", "Mariae": return "bvm"
        case "Apos", "Apostolis", "Apostolorum": return "apostles"
        case "Cruc", "Cruce", "Crucis": return "cross"
        case "Adv", "Adventus": return "advent"
        case "Requiem", "Defunctorum": return "requiem"
        case "Cord", "CordJesu", "Cordis": return "sacred-heart"
        case "Regis", "ChristiRegis", "Rex": return "christ-king"
        case "Communis", "Common": return "common"
        default: return nil // unknown code → fall through to common preface
        }
    }
}

struct OrdoEntry: Decodable {
    let temporal: String?
    let sanctoral: String?
    let winner: String
    let winnerKey: String
    let rank: Double
    let name: String
    let color: String
    let season: String
    let commemoration: String?
}
