import Foundation

// MARK: - OfficeFinish
//
// The last touches on an assembled hour, after the vernacular overlay (so
// they see the reader's language), each one a text Divinum Officium prints
// that the layers before leave out or leave raw:
//
//  - DO's "_" line (a pause) is never text: a blank line between a hymn's
//    stanzas, dropped elsewhere (the collects of St Peter and St Paul);
//  - an antiphon part left without text (the psalms of the Triduum and the
//    Easter octave have none) is not drawn as an empty heading;
//  - "$ant" in Psalm 94 as a nocturn psalm (the Epiphany) is its antiphon;
//  - Vexilla Regis' "O Crux, ave" stanza takes DO's seasonal line
//    ("Hoc Passiónis témpore" in Passiontide, "Paschále quæ fers gáudium"
//    in Paschaltide) in place of the Exaltation's "In hac triúmphi glória";
//  - the kneeling rubric DO prints before Ave maris stella and Veni Creátor,
//    and the reverences and the kneeling of the Te Deum;
//  - "Jube, Dómine, benedícere" under the 1960 rubrics (DO's Jube domne), at
//    Matins and Compline as already at Prime;
//  - Compline's "Custódi nos" with its Paschal alleluias, and not at all in
//    the Easter octave (Hæc dies stands in its place);
//  - in Paschaltide every antiphon ends with an alleluia (DO postprocess_ant:
//    the canticles', the psalms', the invitatory's), but Hæc dies;
//  - the Office of Our Lady on Saturday takes Commune C10's absolution and
//    blessings at Matins (DO specmatins), not the weekday's;
//  - the older books' rubric on "Jube, Dómine" in private recitation, once
//    before the hour's first "Jube, domne" (DO prints it at each).
//
// The vernacular texts are DO's own (its English, Spanish and French
// columns); a language DO has no text for keeps what the overlay gave.
// Kotlin mirror: android/.../data/content/OfficeFinish.kt

enum OfficeFinish {

    static func apply(_ parts: [Hour.Part], hourSlug: String, rite: MissalRite, office: OfficeRubrics.Office?, lang: String) -> [Hour.Part] {
        let dayName = office?.dayName ?? ""
        let key = (office?.temporal ?? false) ? (office?.key.lowercased() ?? "") : ""
        let paschal: Bool = {
            guard let o = office, dayName.hasPrefix("Pasc") else { return false }
            return !o.ruleHas("C9|C12") && o.communeKey != "C9" && o.communeKey != "C12"
        }()
        var out: [Hour.Part] = []
        out.reserveCapacity(parts.count + 2)
        // DO: a winner from Commune C10 (Our Lady on Saturday, in all its seasonal forms C10a, C10b...)
        let c10 = hourSlug == "matutinum" && ((office?.isC10 ?? false) || (office?.communeKey?.hasPrefix("C10") ?? false))
        var blessing = 0
        var extraChorumDue = rite == .pre1955
        for p0 in parts {
            var p = stanzaMarks(p0)
            if p.type == "antiphon" && (p.lat ?? "").trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
                && (p.eng ?? "").trimmingCharacters(in: .whitespacesAndNewlines).isEmpty { continue }
            if p.type == "psalm" || p.type == "canticle" { p = antInPsalm(teDeum(p, lang)) }
            if paschal { p = paschalAntiphon(p, lang) }
            if p.type == "hymn" {
                p = vexilla(p, dayName, lang)
                if let r = kneel(p, lang), out.last?.lat != r.lat { out.append(r) }
            }
            if p.type == "vr" && c10 {
                if p.label == "Absolutio" { p.lat = c10Texts[0][0]; p.eng = c10Text(0, lang) }
                else if (p.label ?? "").hasPrefix("Blessing before") && blessing < 3 {
                    blessing += 1
                    p.lat = c10Texts[blessing][0]; p.eng = c10Text(blessing, lang)
                }
            }
            if extraChorumDue && (p.lat ?? "").contains("Jube, domne, benedícere") {
                var r = Hour.Part(type: "rubric")
                r.lat = extraChorum
                out.append(r)
                extraChorumDue = false
            }
            if p.type == "vr" {
                p = jube(p, hourSlug, rite)
                if hourSlug == "completorium", (p.lat ?? "").hasPrefix("Custódi nos") {
                    if key.hasPrefix("pasc0") || key.hasPrefix("quad6-6") { continue }
                    if dayName.hasPrefix("Pasc") { p = alleluia(p, lang) }
                }
            }
            out.append(p)
        }
        return out
    }

    // MARK: Commune C10 (DO Commune/C10.txt [Benedictio], in each language)

    private static let c10Texts: [[String]] = [
        ["Précibus et méritis beátæ Maríæ semper Vírginis et ómnium Sanctórum, perdúcat nos Dóminus ad regna cælórum.",
         "May the prayers and merits of blessed Mary ever Virgin and all the Saints bring us to the kingdom of heaven.",
         "Por las preces y los méritos de la Bienaventurada siempre Virgen María y de todos los Santos, el Señor nos conduzca a la unión de su divino Hijo.",
         "Que par les prières et les mérites de la bienheureuse Marie toujours Vierge et de tous les saints, le Seigneur nous conduise au royaume des Cieux."],
        ["Nos cum prole pia benedícat Virgo María.", "May the Virgin Mary with her Loving Offspring bless us.",
         "La bienaventurada Virgen María nos bendiga en unión de su divino Hijo.", "Que la Vierge Marie nous obtienne la bénédiction de Son divin Fils."],
        ["Ipsa Virgo Vírginum intercédat pro nobis ad Dóminum.", "May the Virgin of virgins, intercede for us to the Lord.",
         "La Virgen de las vírgenes interceda por nosotros delante del Señor.", "Que la Vierge des vierges Elle-même, intercède pour nous auprès du Seigneur."],
        ["Per Vírginem matrem concédat nobis Dóminus salútem et pacem.", "Through the Virgin Mother, the Lord grant us salvation and peace.",
         "Por la Virgen Madre nos conceda el Señor la salud y la paz.", "Par la Vierge Mère, donnez-nous Seigneur, le salut et la paix."],
    ]

    private static func c10Text(_ i: Int, _ lang: String) -> String {
        switch lang {
        case "es": return c10Texts[i][2]
        case "fr": return c10Texts[i][3]
        default: return c10Texts[i][1]
        }
    }

    /// DO Psalterium/Common/Rubricae [Jube] (its Latin column only).
    private static let extraChorum = "Extra Chorum, quando ab uno tantum recitatur Officium dicitur: «Jube, Dómine, benedícere;» et subjungitur congruens Benedictio."

    // MARK: DO's "_"

    private static func marks(_ t: String?, _ hymn: Bool) -> String? {
        guard let t, t.contains("_") else { return t }
        let ls = t.components(separatedBy: "\n")
        guard ls.contains(where: { $0.trimmingCharacters(in: .whitespaces) == "_" }) else { return t }
        if hymn {
            var r = ls.map { $0.trimmingCharacters(in: .whitespaces) == "_" ? "" : $0 }.joined(separator: "\n")
            r = r.replacingOccurrences(of: "\n{3,}", with: "\n\n", options: .regularExpression)
            return r.trimmingCharacters(in: CharacterSet(charactersIn: "\n"))
        }
        return ls.filter { $0.trimmingCharacters(in: .whitespaces) != "_" }.joined(separator: "\n")
    }

    private static func stanzaMarks(_ p: Hour.Part) -> Hour.Part {
        let h = p.type == "hymn"
        let fields = [p.lat, p.eng, p.latR, p.engR, p.antiphonLat, p.antiphonEng]
        guard fields.contains(where: { $0?.contains("_") ?? false }) else { return p }
        var q = p
        q.lat = marks(p.lat, h); q.eng = marks(p.eng, h); q.latR = marks(p.latR, h); q.engR = marks(p.engR, h)
        q.antiphonLat = marks(p.antiphonLat, h); q.antiphonEng = marks(p.antiphonEng, h)
        return q
    }

    // MARK: "$ant"

    private static func antInPsalm(_ p: Hour.Part) -> Hour.Part {
        guard let vs = p.verses, vs.contains(where: { $0.lat.trimmingCharacters(in: .whitespaces) == "$ant" }) else { return p }
        var q = p
        guard let a = p.antiphonLat else {
            q.verses = vs.filter { $0.lat.trimmingCharacters(in: .whitespaces) != "$ant" }
            return q
        }
        let e = p.antiphonEng ?? a
        q.verses = vs.map { $0.lat.trimmingCharacters(in: .whitespaces) == "$ant" ? Hour.Part.Verse(lat: "Ant. \(a)", eng: "Ant. \(e)") : $0 }
        return q
    }

    // MARK: Vexilla Regis

    private static let oCrux = "O Crux, ave, spes única,"
    private static let triumphi = "In hac triúmphi glória"

    private static func vexilla(_ p: Hour.Part, _ dayName: String, _ lang: String) -> Hour.Part {
        guard let lat = p.lat, lat.contains("\(oCrux)\n\(triumphi)") else { return p }
        let passion = dayName.range(of: "^Quad[56]", options: .regularExpression) != nil
        let pasch = dayName.hasPrefix("Pasc")
        guard passion || pasch else { return p }
        var q = p
        q.lat = lat.replacingOccurrences(of: "\(oCrux)\n\(triumphi)", with: oCrux + "\n" + (passion ? "Hoc Passiónis témpore" : "Paschále quæ fers gáudium"))
        // DO's English and French columns carry the same three lines (its Spanish has one form only)
        let swaps: (String, String)?
        switch lang {
        case "en": swaps = ("On this triumphant day avail", passion ? "This holy Passiontide avail" : "Thou joy of Eastertide, avail")
        case "fr": swaps = ("En ce jour triomphant,", passion ? "En ce temps de la Passion," : "En ce temps de la joie Pascale,")
        default: swaps = nil
        }
        if let s = swaps { q.eng = p.eng?.replacingOccurrences(of: s.0, with: s.1) }
        return q
    }

    // MARK: Kneeling and reverences

    private static func kneel(_ p: Hour.Part, _ lang: String) -> Hour.Part? {
        guard let lat = p.lat else { return nil }
        let l: String, v: String
        if lat.hasPrefix("Ave maris stella") {
            l = "Prima stropha sequentis hymni dicitur flexis genibus."
            switch lang {
            case "es": v = "La primera estrofa de este himno se dice de rodillas."
            case "fr": v = "La première strophe de l’Hymne suivante est dite à genoux."
            default: v = "The first verse of the following hymn is said genuflecting."
            }
        } else if lat.hasPrefix("Veni Creátor Spíritus") {
            l = "Prima stropha hymni sequentis dicitur flexis genibus."
            switch lang {
            case "es": v = "La primera estrofa del himno se dice de rodillas."
            case "fr": v = "La première strophe de l’hymne suivant est dite à genoux."
            default: v = "The first verse of the following hymn is said genuflecting."
            }
        } else {
            return nil
        }
        var r = Hour.Part(type: "rubric")
        r.lat = l; r.eng = v
        return r
    }

    /// The Te Deum's reverences and its kneeling verse, as DO prints them (Psalterium/Common/Prayers [Te Deum]).
    private static func teDeum(_ p: Hour.Part, _ lang: String) -> Hour.Part {
        guard (p.label ?? "").contains("Te Deum") || p.variationKey == "matutinum.canticle", let vs = p.verses else { return p }
        let latMarks = ["(Fit reverentia)", "(Fit reverentia)", "(Sequens versus dicitur flexis genibus)", "(Fit reverentia, secundum consuetudinem)"]
        let verMarks: [String]
        switch lang {
        case "es": verMarks = ["(Reverencia)", "(Reverencia)", "(El siguiente verso se dice de rodillas.)", "(Reverencia, como es costumbre)"]
        case "fr": verMarks = ["(On s’incline)", "(On s’incline)", "(Le verset suivant se dit à genoux)", "(On s’incline selon la coutume)"]
        default: verMarks = ["(bow head)", "(During the following verse all make a profound bow)", "(Kneel for the following verse)", "(During the following verse, by local custom, all make a profound bow)"]
        }
        let starts = ["Sanctus, Sanctus, Sanctus", "Tu, ad liberándum", "Te ergo quǽsumus", "Et laudámus nomen tuum"]
        var changed = false
        let nv: [Hour.Part.Verse] = vs.map { v in
            guard let i = starts.firstIndex(where: { v.lat.hasPrefix($0) }) else { return v }
            changed = true
            let eng = v.eng.trimmingCharacters(in: .whitespaces).isEmpty ? v.eng : "\(verMarks[i]) \(v.eng)"
            return Hour.Part.Verse(lat: "\(latMarks[i]) \(v.lat)", eng: eng)
        }
        guard changed else { return p }
        var q = p
        q.verses = nv
        return q
    }

    // MARK: Jube, Dómine

    private static func jube(_ p: Hour.Part, _ hourSlug: String, _ rite: MissalRite) -> Hour.Part {
        guard let lat = p.lat, hourSlug == "matutinum" || hourSlug == "completorium" else { return p }
        let t = lat.trimmingCharacters(in: .whitespaces)
        guard t == "Jube, domne, benedícere." || t == "Iube, dómne, benedícere." else { return p }
        var q = p
        if rite != .rite1962 {
            q.lat = "Jube, domne, benedícere."
            return q
        }
        q.lat = "Jube, Dómine, benedícere."
        switch p.eng?.trimmingCharacters(in: .whitespaces) {
        case "Pray, sir, a blessing.": q.eng = "Pray, Lord, a blessing."
        case "Veuillez, père, bénir.": q.eng = "Veuillez, Seigneur, bénir."
        default: break
        }
        return q
    }

    // MARK: Paschal alleluias (DO ensure_single_alleluia)

    private static func single(_ t: String?, _ word: String) -> String? {
        guard let t, !t.trimmingCharacters(in: .whitespaces).isEmpty else { return t }
        if String(t.suffix(14)).range(of: "allel[uú][ij]a|aleluya|alléluia", options: [.regularExpression, .caseInsensitive]) != nil { return t }
        var s = t
        while let c = s.last, c == " " || c == "\t" || c == "\n" { s.removeLast() }
        while let c = s.last, ".,;:".contains(c) { s.removeLast() }
        return s + ", \(word)."
    }

    private static func word(_ lang: String) -> String {
        switch lang {
        case "es": return "aleluya"
        case "fr": return "alléluia"
        default: return "alleluia"
        }
    }

    private static func paschalAntiphon(_ p: Hour.Part, _ lang: String) -> Hour.Part {
        let w = word(lang)
        func skip(_ t: String?) -> Bool { t == nil || t!.trimmingCharacters(in: .whitespaces).hasPrefix("Hæc dies") }
        var q = p
        if p.type == "antiphon", let l = p.lat, !l.trimmingCharacters(in: .whitespaces).isEmpty, !skip(l) {
            q.lat = single(p.lat, "allelúja"); q.eng = single(p.eng, w)
        } else if p.type == "psalm" || p.type == "canticle", let a = p.antiphonLat, !a.trimmingCharacters(in: .whitespaces).isEmpty, !skip(a) {
            q.antiphonLat = single(p.antiphonLat, "allelúja"); q.antiphonEng = single(p.antiphonEng, w)
        }
        return q
    }

    private static func alleluia(_ p: Hour.Part, _ lang: String) -> Hour.Part {
        let w: String
        switch lang {
        case "es": w = "aleluya"
        case "fr": w = "alléluia"
        default: w = "alleluia"
        }
        var q = p
        q.lat = single(p.lat, "allelúja"); q.latR = single(p.latR, "allelúja")
        q.eng = single(p.eng, w); q.engR = single(p.engR, w)
        return q
    }
}
