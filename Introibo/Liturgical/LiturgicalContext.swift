import Foundation

// Liturgical context for a given date. Mirrors prototype/lit-context.js
// so that the Swift app and the web prototype always agree on what day
// it is in the traditional calendar.

enum LiturgicalSeason: String {
    case advent
    case christmas
    case lent
    case passion
    case pentecost
    case easter
    case perAnnum  // Time after Pentecost / Time after Epiphany
    case septuagesima  // Septuagesima to the day before Ash Wednesday (violet; not Lent)
}

enum MysterySet: String {
    case joyful, sorrowful, glorious

    var latinName: String {
        switch self {
        case .joyful:    return "Mystéria Gaudiósa"
        case .sorrowful: return "Mystéria Dolorósa"
        case .glorious:  return "Mystéria Gloriósa"
        }
    }

    var englishName: String {
        switch self {
        case .joyful:    return ContentStore.shared.uiString("rosary.set.joyful", "Joyful Mysteries")
        case .sorrowful: return ContentStore.shared.uiString("rosary.set.sorrowful", "Sorrowful Mysteries")
        case .glorious:  return ContentStore.shared.uiString("rosary.set.glorious", "Glorious Mysteries")
        }
    }
}

enum MarianAntiphon: String {
    case alma, ave, regina, salve, suppressed

    var title: String {
        switch self {
        case .alma:       return "Alma Redemptóris Mater"
        case .ave:        return "Ave Regína Cælórum"
        case .regina:     return "Regína Cæli"
        case .salve:      return "Salve Regína"
        case .suppressed: return ""
        }
    }

    /// Whether the antiphon should be displayed. During Triduum, no Marian
    /// antiphon is said at Compline.
    var isSuppressed: Bool { self == .suppressed }
}

struct Penance {
    let title: String
    let latin: String
    let desc: String
    let rubric: String
    let strict: Bool

    /// A holy day of precept or a solemnity, on which the law of abstinence
    /// ceases even on a Friday ("next obligation" must skip it).
    var liftsAbstinence: Bool { latin == "Festum de Præcépto" || latin == "Sollémnitas" }
}

struct LiturgicalContext {
    let date: Date
    let season: LiturgicalSeason
    let colour: LiturgicalColour
    let latinName: String
    let englishName: String
    let feriaLatin: String
    let feriaEnglish: String
    let dayOfWeek: Int  // 0 = Sunday … 6 = Saturday
    let isSunday: Bool
    let isFriday: Bool
    let isLent: Bool
    let marian: MarianAntiphon
    let mystery: MysterySet
    let penance: Penance

    let properSlug: String?
    let temporalKey: String?

    // Key dates of the liturgical year — useful for other views.
    let easter: Date
    let ashWednesday: Date
    let pentecost: Date
    let trinitySunday: Date
    let firstAdvent: Date
    /// The rite the context was built for (the Ember-day reckoning differs).
    let rite: MissalRite

    static func current() -> LiturgicalContext {
        let riteRaw = UserDefaults.standard.string(forKey: SettingsKey.rite) ?? MissalRite.rite1962.rawValue
        let rite = MissalRite(rawValue: riteRaw) ?? .rite1962
        let discRaw = UserDefaults.standard.string(forKey: SettingsKey.penance) ?? PenanceDiscipline.discipline1962.rawValue
        let disc = PenanceDiscipline(rawValue: discRaw) ?? .discipline1962
        return .for(date: Date(), rite: rite, discipline: disc)
    }

    static func `for`(date now: Date, rite: MissalRite = .rite1962, discipline: PenanceDiscipline = .discipline1962) -> LiturgicalContext {
        let cal = Calendar.liturgical
        let year = cal.component(.year, from: now)

        // Feast anchors.
        let easter = Computus.easterSunday(year: year)
        let ashWed = easter.addingDays(-46)
        let passionStart = easter.addingDays(-14)   // Passion Sunday
        let holyWed = easter.addingDays(-4)
        let pentecost = easter.addingDays(49)
        let trinity = easter.addingDays(56)
        let firstAdvent = Computus.firstSundayOfAdvent(year: year)
        var chrMsComps = DateComponents(); chrMsComps.year = year; chrMsComps.month = 12; chrMsComps.day = 25
        let christmas = cal.date(from: chrMsComps)!
        var candleComps = DateComponents(); candleComps.year = year; candleComps.month = 2; candleComps.day = 2
        let candlemas = cal.date(from: candleComps)!
        // 1960 rubrics: Christmastide runs to 13 January (the Baptism of the
        // Lord); Septuagesima begins nine weeks before Easter.
        var endComps = DateComponents(); endComps.year = year; endComps.month = 1; endComps.day = 13
        let christmastideEnd = cal.date(from: endComps)!
        let septuagesima = easter.addingDays(-63)

        // ---- Season detection ----
        let season: LiturgicalSeason
        let colour: LiturgicalColour
        let latinName: String
        let englishName: String

        if now.isSameOrAfter(firstAdvent) && now.isSameOrBefore(christmas.addingDays(-1)) {
            season = .advent
            colour = .violet
            latinName = "Tempus Advéntus"
            englishName = ContentStore.shared.uiString("calendar.season.advent", "Advent")
        } else if now.isSameOrAfter(christmas) || now.isSameOrBefore(christmastideEnd) {
            season = .christmas
            colour = .white
            latinName = "Tempus Nativitátis"
            englishName = ContentStore.shared.uiString("calendar.season.christmastide", "Christmastide")
        } else if now.isSameOrAfter(ashWed) && now.isSameOrBefore(easter.addingDays(-1)) {
            if now.isSameOrAfter(passionStart) {
                season = .passion
                colour = .violet
                latinName = "Tempus Passiónis"
                englishName = ContentStore.shared.uiString("calendar.season.passiontide", "Passiontide")
            } else {
                season = .lent
                colour = .violet
                latinName = "Quadragésima"
                englishName = ContentStore.shared.uiString("calendar.season.lent", "Lent")
            }
        } else if now.isSameOrAfter(septuagesima) && now.isSameOrBefore(ashWed.addingDays(-1)) {
            season = .septuagesima
            colour = .violet
            latinName = "Tempus Septuagésimæ"
            englishName = ContentStore.shared.uiString("calendar.season.septuagesima", "Septuagesima")
        } else if now.isSameDay(as: pentecost) {
            season = .pentecost
            colour = .red
            latinName = "Pentecóste"
            englishName = ContentStore.shared.uiString("calendar.season.pentecost", "Pentecost")
        } else if now.isSameOrAfter(easter) && now.isSameOrBefore(trinity.addingDays(-1)) {
            season = .easter
            colour = .white
            latinName = "Tempus Paschále"
            englishName = ContentStore.shared.uiString("calendar.season.eastertide", "Eastertide")
        } else if now.isSameOrAfter(trinity) {
            season = .perAnnum
            colour = .green
            latinName = "Tempus post Pentecósten"
            englishName = ContentStore.shared.uiString("calendar.season.time_after_pentecost", "Time after Pentecost")
        } else {
            season = .perAnnum
            colour = .green
            latinName = "Tempus post Epiphaníam"
            englishName = ContentStore.shared.uiString("calendar.season.time_after_epiphany", "Time after Epiphany")
        }

        // ---- Day-of-week ----
        // Calendar.weekday is 1..7 (Sun..Sat); convert to 0..6.
        let dow = cal.component(.weekday, from: now) - 1
        let isSunday = dow == 0
        let isFriday = dow == 5
        let isLent = (season == .lent || season == .passion)

        // ---- Marian antiphon ----
        // Boundary rules (Breviary of Pius V, 1569; 1962 rubrics):
        //  - Alma: from First Vespers of Advent I (= Saturday before Advent I)
        //    through Compline of Feb 1. Feb 2 (Candlemas) belongs to Ave.
        //  - Ave: from Compline of Feb 2 through Compline of Holy Wednesday.
        //  - Triduum (Maundy Thu / Good Fri / Holy Sat): no Marian antiphon
        //    is said at Compline (suppressed).
        //  - Regina Caeli: Easter Sunday through the day before Trinity Sunday.
        //  - Salve: Trinity Sunday through Friday before Advent I.
        let marian: MarianAntiphon
        let triduumStart = easter.addingDays(-3)   // Maundy Thursday
        let triduumEnd = easter.addingDays(-1)     // Holy Saturday
        let almaStart = firstAdvent.addingDays(-1) // Saturday before Advent I (First Vespers)
        if now.isSameOrAfter(triduumStart) && now.isSameOrBefore(triduumEnd) {
            marian = .suppressed   // Triduum: no Marian antiphon at Compline
        } else if now.isSameOrAfter(almaStart) || now.isSameOrBefore(candlemas.addingDays(-1)) {
            marian = .alma
        } else if now.isSameOrAfter(candlemas) && now.isSameOrBefore(holyWed) {
            marian = .ave
        } else if now.isSameOrAfter(easter) && now.isSameOrBefore(trinity.addingDays(-1)) {
            marian = .regina
        } else {
            marian = .salve
        }

        // ---- Rosary mystery for today ----
        // Traditional schedule (no Luminous):
        //   Sun/Wed/Sat: Glorious   Mon/Thu: Joyful   Tue/Fri: Sorrowful
        // With seasonal overrides on Sunday:
        //   Advent Sunday    → Joyful
        //   Lent/Passion Sun → Sorrowful
        let byDow: [MysterySet] = [.glorious, .joyful, .sorrowful, .glorious, .joyful, .sorrowful, .glorious]
        var mystery = byDow[dow]
        if isSunday && season == .advent { mystery = .joyful }
        if isSunday && isLent { mystery = .sorrowful }

        // ---- Penance (discipline-aware) ----
        let penance = Self.computePenance(
            discipline: discipline, season: season,
            dow: dow, isSunday: isSunday, isFriday: isFriday, isLent: isLent,
            date: now, easter: easter, pentecost: pentecost,
            firstAdvent: firstAdvent, cal: cal, rite: rite
        )

        let temporal = Self.computeTemporalKey(
            date: now, easter: easter, ashWed: ashWed,
            pentecost: pentecost, trinity: trinity,
            firstAdvent: firstAdvent, christmas: christmas,
            cal: cal
        )

        return LiturgicalContext(
            date: now,
            season: season,
            colour: colour,
            latinName: latinName,
            englishName: englishName,
            feriaLatin: Self.feriaLatin[dow],
            feriaEnglish: Self.feriaEnglish[dow],
            dayOfWeek: dow,
            isSunday: isSunday,
            isFriday: isFriday,
            isLent: isLent,
            marian: marian,
            mystery: mystery,
            penance: penance,
            properSlug: ProperCalendar.properSlug(for: now, rite: rite),
            temporalKey: temporal,
            easter: easter,
            ashWednesday: ashWed,
            pentecost: pentecost,
            trinitySunday: trinity,
            firstAdvent: firstAdvent,
            rite: rite
        )
    }

    /// Computes the DivinumOfficium-style temporal key for the given date.
    /// Maps the liturgical calendar position to codes like "pasc5-4" (Ascension),
    /// "adv1-0" (1st Sunday of Advent), "quad3-3" (Wednesday of Lent week 3), etc.
    private static func computeTemporalKey(
        date: Date, easter: Date, ashWed: Date,
        pentecost: Date, trinity: Date,
        firstAdvent: Date, christmas: Date,
        cal: Calendar
    ) -> String? {
        let today = cal.startOfDay(for: date)

        // Easter season: Pasc{week}-{dow}  (Easter Sunday = Pasc0-0)
        if today >= cal.startOfDay(for: easter) && today < cal.startOfDay(for: pentecost.addingDays(7)) {
            let days = cal.dateComponents([.day], from: cal.startOfDay(for: easter), to: today).day ?? 0
            return "pasc\(days / 7)-\(days % 7)"
        }

        // Pre-Lent (Septuagesima) through Lent
        // DO numbering: Quadp1-0 = Septuagesima Sunday,
        // Quad1-0 = 1st Sunday of Lent, Ash Wed = Quadp3-3
        let septuagesima = ashWed.addingDays(-17)
        let firstSunLent = ashWed.addingDays(4) // Ash Wed is always a Wednesday

        if today >= cal.startOfDay(for: firstSunLent) && today < cal.startOfDay(for: easter) {
            let days = cal.dateComponents([.day], from: cal.startOfDay(for: firstSunLent), to: today).day ?? 0
            return "quad\(days / 7 + 1)-\(days % 7)"
        }

        if today >= cal.startOfDay(for: septuagesima) && today < cal.startOfDay(for: firstSunLent) {
            let days = cal.dateComponents([.day], from: cal.startOfDay(for: septuagesima), to: today).day ?? 0
            return "quadp\(days / 7 + 1)-\(days % 7)"
        }

        // Advent: Adv{week}-{dow} (1st Sunday of Advent = Adv1-0)
        if today >= cal.startOfDay(for: firstAdvent) && today < cal.startOfDay(for: christmas) {
            let days = cal.dateComponents([.day], from: cal.startOfDay(for: firstAdvent), to: today).day ?? 0
            let week = (days / 7) + 1
            let day = days % 7
            return "adv\(week)-\(day)"
        }

        // After Pentecost: Pent{week:02d}-{dow}
        if today >= cal.startOfDay(for: trinity) && today < cal.startOfDay(for: firstAdvent) {
            let days = cal.dateComponents([.day], from: cal.startOfDay(for: trinity), to: today).day ?? 0
            let week = (days / 7) + 1
            let day = days % 7
            return String(format: "pent%02d-%d", week, day)
        }

        // After Epiphany
        var epiComps = DateComponents()
        epiComps.year = cal.component(.year, from: date)
        epiComps.month = 1; epiComps.day = 6
        let epiphany = cal.date(from: epiComps)!
        let epi1Sun = Self.nextSunday(after: epiphany, cal: cal)
        if today >= cal.startOfDay(for: epi1Sun) && today < cal.startOfDay(for: septuagesima) {
            let days = cal.dateComponents([.day], from: cal.startOfDay(for: epi1Sun), to: today).day ?? 0
            let week = (days / 7) + 1
            let day = days % 7
            return "epi\(week)-\(day)"
        }

        // Christmas to Epiphany
        if today >= cal.startOfDay(for: christmas) || today < cal.startOfDay(for: epi1Sun) {
            let christmasDay = cal.startOfDay(for: christmas)
            if today >= christmasDay {
                let days = cal.dateComponents([.day], from: christmasDay, to: today).day ?? 0
                return "nat\(days)"
            }
        }

        return nil
    }

    private static func nextSunday(after date: Date, cal: Calendar) -> Date {
        var d = date
        while cal.component(.weekday, from: d) != 1 {
            d = d.addingDays(1)
        }
        return d
    }

    // MARK: - Discipline-aware penance computation
    //
    // Three supported disciplines:
    //  .discipline1962 — CIC 1983 / Paenitemini 1966 as applied in traditionalist
    //     practice: Friday abstinence year-round; Lenten fast on weekdays
    //     (ages 21–59 fasting, 14+ abstinence).
    //  .discipline1917 — 1917 Code of Canon Law (canons 1250–1254): adds
    //     Ember-day fast+abstinence; Saturday abstinence in Lent; vigil fasts
    //     (Christmas Eve, Pentecost vigil, Assumption vigil, All Saints vigil);
    //     Advent Fridays+Saturdays are abstinence days.
    //  .strict — Pre-Pius XII (pre-1953): everything in 1917, plus Advent
    //     Wednesdays & Fridays are fast+abstinence days; no upper age limit
    //     on the fast.

    private static func computePenance(
        discipline: PenanceDiscipline,
        season: LiturgicalSeason,
        dow: Int, isSunday: Bool, isFriday: Bool, isLent: Bool,
        date: Date, easter: Date, pentecost: Date,
        firstAdvent: Date, cal: Calendar, rite: MissalRite
    ) -> Penance {
        let isSaturday = dow == 6
        let isWednesday = dow == 3

        // Sundays: never a day of obligatory penance in any discipline.
        if isSunday {
            return Penance(
                title: ContentStore.shared.uiString("penance.sunday.title", "Day of the Lord"), latin: "Dies Domínica",
                desc: ContentStore.shared.uiString("penance.sunday.desc", "No obligation of fasting or abstinence. Rest in the Lord and attend Holy Mass."),
                rubric: "℟. Domínica", strict: false
            )
        }

        // Holy days of precept (CIC 1917 c.1247 §1): abstinence and fast cease
        // outside Lent (c.1252 §4). Under the "1962" setting's later rule
        // (CIC 1983 c.1251) abstinence ceases on any solemnity, Lent included;
        // a Lenten one keeps the Lenten fast card below.
        let feast = Self.feastLiftingAbstinence(date: date, easter: easter, discipline: discipline, cal: cal)
        if let feast, !isLent {
            return feast == .precept
                ? Penance(
                    title: ContentStore.shared.uiString("penance.precept.title", "Holy Day of Obligation"),
                    latin: "Festum de Præcépto",
                    desc: ContentStore.shared.uiString("penance.precept.desc", "Attend Holy Mass. The law of abstinence does not bind today, even on a Friday."),
                    rubric: "℟. Festum de Præcépto", strict: false)
                : Penance(
                    title: ContentStore.shared.uiString("penance.solemnity.title", "Solemnity"),
                    latin: "Sollémnitas",
                    desc: ContentStore.shared.uiString("penance.solemnity.desc", "The law of abstinence does not bind on a solemnity, even on a Friday."),
                    rubric: "℟. Sollémnitas", strict: false)
        }

        // Ember days: fast + abstinence under 1917/strict (Wed/Fri/Sat of Ember weeks)
        // Under 1962 they are penitential but not obligatory fast days.
        if discipline != .discipline1962 {
            if isEmberDate(date: date, easter: easter, pentecost: pentecost,
                           firstAdvent: firstAdvent, cal: cal, dow: dow, rite: rite) {
                return Penance(
                    title: ContentStore.shared.uiString("penance.ember.title", "Ember Day: Fast & Abstinence"),
                    latin: "Quattuor Témporum",
                    desc: discipline == .strict
                        ? ContentStore.shared.uiString("penance.ember.desc_strict", "Fast (one full meal, no upper age limit) and complete abstinence from flesh-meat.")
                        : ContentStore.shared.uiString("penance.ember.desc_1917", "Fast (one full meal and two collations, ages 21–59) and abstinence from flesh-meat."),
                    rubric: "℟. Quattuor Témporum",
                    strict: true
                )
            }
        }

        // Vigils: fast days under 1917/strict
        if discipline != .discipline1962 {
            if isVigilFast(date: date, easter: easter, pentecost: pentecost, cal: cal) {
                return Penance(
                    title: ContentStore.shared.uiString("penance.vigil.title", "Vigil: Fast & Abstinence"),
                    latin: "Vigília: Ieiúnium",
                    desc: discipline == .strict
                        ? ContentStore.shared.uiString("penance.vigil.desc_strict", "Fast (one full meal, no upper age limit) and abstinence.")
                        : ContentStore.shared.uiString("penance.vigil.desc_1917", "Fast (one full meal and two collations, ages 21–59) and abstinence."),
                    rubric: "℟. Vigília",
                    strict: true
                )
            }
        }

        // Lent
        if isLent {
            let fastDesc = discipline == .strict
                ? ContentStore.shared.uiString("penance.lent.fast_strict", "Fast: one full meal (no upper age limit). Two small collations permitted.")
                : ContentStore.shared.uiString("penance.lent.fast_1917", "Fast: one full meal and two small collations (ages 21–59).")
            // Ash Wednesday: fast and abstinence in every discipline.
            if cal.isDate(date, inSameDayAs: easter.addingDays(-46)) {
                return Penance(
                    title: ContentStore.shared.uiString("penance.ash_wednesday.title", "Ash Wednesday: Fast & Abstinence"),
                    latin: "Feria Quarta Cínerum",
                    desc: ContentStore.shared.uiString("penance.lent_friday.desc", "{0} Complete abstinence from flesh-meat.", fastDesc),
                    rubric: "℟. Feria Quarta Cínerum",
                    strict: true
                )
            }
            if isFriday && !(discipline == .discipline1962 && feast != nil) {
                return Penance(
                    title: ContentStore.shared.uiString("penance.lent_friday.title", "Lenten Friday: Fast & Abstinence"),
                    latin: "Feria Sexta in Quadragésima",
                    desc: ContentStore.shared.uiString("penance.lent_friday.desc", "{0} Complete abstinence from flesh-meat.", fastDesc),
                    rubric: "℟. Quadragésima · Feria Sexta",
                    strict: true
                )
            }
            // 1917/strict: Saturdays in Lent are days of abstinence (in addition to fast)
            if isSaturday && discipline != .discipline1962 {
                return Penance(
                    title: ContentStore.shared.uiString("penance.lent_saturday.title", "Lenten Saturday: Fast & Abstinence"),
                    latin: "Sábbato in Quadragésima",
                    desc: ContentStore.shared.uiString("penance.lent_saturday.desc", "{0} Abstinence from flesh-meat (Saturday Lenten abstinence, 1917 Code).", fastDesc),
                    rubric: "℟. Quadragésima · Sábbato",
                    strict: true
                )
            }
            // All other Lenten weekdays: fast
            return Penance(
                title: ContentStore.shared.uiString("penance.lent_fast.title", "Lenten Fast"),
                latin: "Ieiúnium Quadragesimále",
                desc: ContentStore.shared.uiString("penance.lent_fast.desc", "{0}", fastDesc),
                rubric: "℟. \(feriaLatin[dow]) in Quadragésima",
                strict: true
            )
        }

        // Advent
        if season == .advent {
            // Strict: Wednesdays & Fridays are fast + abstinence
            if discipline == .strict && (isWednesday || isFriday) {
                return Penance(
                    title: ContentStore.shared.uiString("penance.advent_fast.title", "Advent Fast & Abstinence"),
                    latin: "Ieiúnium et Abstinéntia in Advéntu",
                    desc: ContentStore.shared.uiString("penance.advent_fast.desc", "Fast (one full meal, no upper age limit) and abstinence from flesh-meat (pre-1953 Advent discipline)."),
                    rubric: "℟. \(feriaLatin[dow]) in Advéntu",
                    strict: true
                )
            }
            // 1917 and 1962: Advent binds only on its Fridays (CIC 1917 c.1252
            // §1 has no Advent Saturday abstinence).
            if isFriday {
                return Penance(
                    title: ContentStore.shared.uiString("penance.friday.title", "Friday Abstinence"),
                    latin: "Feria Sexta",
                    desc: ContentStore.shared.uiString("penance.friday.desc", "Abstain from the flesh of warm-blooded animals, in memory of the Passion of Our Lord."),
                    rubric: "℟. Feria Sexta",
                    strict: false
                )
            }
            return Penance(
                title: ContentStore.shared.uiString("penance.advent_season.title", "Advent: Penitential Season"),
                latin: "Tempus Advéntus",
                desc: ContentStore.shared.uiString("penance.advent_season.desc", "A penitential season. Offer voluntary fasts and almsgiving as you prepare for the coming of the Lord."),
                rubric: "℟. \(feriaLatin[dow]) in Advéntu",
                strict: false
            )
        }

        // Year-round Friday abstinence (all three disciplines)
        if isFriday {
            return Penance(
                title: ContentStore.shared.uiString("penance.friday.title", "Friday Abstinence"),
                latin: "Feria Sexta",
                desc: ContentStore.shared.uiString("penance.friday.desc", "Abstain from the flesh of warm-blooded animals, in memory of the Passion of Our Lord."),
                rubric: "℟. Feria Sexta",
                strict: false
            )
        }

        // No obligatory penance
        return Penance(
            title: ContentStore.shared.uiString("penance.none.title", "No obligatory penance"),
            latin: "Nulla pænitentia obligatória",
            desc: ContentStore.shared.uiString("penance.none.desc", "A free day. Voluntary mortifications are always meritorious; choose a small sacrifice as your daily offering."),
            rubric: "℟. \(feriaLatin[dow])",
            strict: false
        )
    }

    enum AbstinenceFeast { case precept, solemnity }

    /// The universal holy days of precept of CIC 1917 c.1247 §1 that can fall
    /// on a weekday (Christmas, the Circumcision, the Epiphany, St Joseph, the
    /// Ascension, Corpus Christi, Sts Peter and Paul, the Assumption, All
    /// Saints, the Immaculate Conception), and, under the "1962" setting's
    /// CIC 1983 rule, the other solemnities that can fall on a Friday (the
    /// Annunciation, St John the Baptist, the Sacred Heart).
    static func feastLiftingAbstinence(date: Date, easter: Date, discipline: PenanceDiscipline, cal: Calendar) -> AbstinenceFeast? {
        let m = cal.component(.month, from: date), d = cal.component(.day, from: date)
        let fixed: Set<Int> = [1225, 101, 106, 319, 629, 815, 1101, 1208]
        if fixed.contains(m * 100 + d)
            || cal.isDate(date, inSameDayAs: easter.addingDays(39))
            || cal.isDate(date, inSameDayAs: easter.addingDays(60)) { return .precept }
        if discipline == .discipline1962,
           [325, 624].contains(m * 100 + d) || cal.isDate(date, inSameDayAs: easter.addingDays(68)) { return .solemnity }
        return nil
    }

    /// The September Ember Wednesday: the Wednesday after the third Sunday
    /// of September. The 1960 code counts the Sundays of the month from the
    /// first that falls in it (Sept 1-7); the older books from the Sunday
    /// nearest Sept 1 (Aug 29 - Sept 4), which keeps the Ember days in the
    /// week after the Exaltation of the Cross. Mirrors Divinum Officium.
    static func septemberEmberWednesday(year: Int, rite: MissalRite, cal: Calendar) -> Date? {
        var c = DateComponents()
        c.year = year; c.month = rite == .rite1962 ? 9 : 8; c.day = rite == .rite1962 ? 1 : 29
        guard var d = cal.date(from: c) else { return nil }
        while cal.component(.weekday, from: d) != 1 { d = d.addingDays(1) }
        return d.addingDays(17)
    }

    /// Wed/Fri/Sat of the September Ember week under `rite`.
    static func isSeptemberEmber(_ date: Date, rite: MissalRite, cal: Calendar) -> Bool {
        guard let wed = septemberEmberWednesday(year: cal.component(.year, from: date), rite: rite, cal: cal),
              let diff = cal.dateComponents([.day], from: cal.startOfDay(for: wed), to: cal.startOfDay(for: date)).day
        else { return false }
        return diff == 0 || diff == 2 || diff == 3
    }

    /// Ember days: Wed/Fri/Sat of the four Ember weeks.
    private static func isEmberDate(date: Date, easter: Date, pentecost: Date,
                                     firstAdvent: Date, cal: Calendar, dow: Int, rite: MissalRite) -> Bool {
        guard dow == 3 || dow == 5 || dow == 6 else { return false }
        let week = cal.component(.weekOfYear, from: date)
        // Advent Ember: 3rd week of Advent
        let adv1Week = cal.component(.weekOfYear, from: firstAdvent)
        if week == adv1Week + 2 { return true }
        // Lent Ember: the week after the first Sunday of Lent, i.e. the week of
        // Ash Wednesday + 7 (Ash Wednesday = Easter - 46). Not Ash Wednesday's
        // own week, which belongs to Quinquagesima.
        let lentEmberWed = easter.addingDays(-39)
        if week == cal.component(.weekOfYear, from: lentEmberWed) { return true }
        // Pentecost Ember: Wed/Fri/Sat within the octave of Pentecost
        // (same week as Pentecost Sunday in a Sunday-start calendar)
        let pentWeek = cal.component(.weekOfYear, from: pentecost)
        if week == pentWeek { return true }
        // September Ember: after the third Sunday of September, reckoned per rite.
        return isSeptemberEmber(date, rite: rite, cal: cal)
    }

    /// Vigil fast days under the 1917 Code: Christmas Eve, Pentecost vigil,
    /// Assumption vigil (Aug 14), All Saints vigil (Oct 31).
    private static func isVigilFast(date: Date, easter: Date, pentecost: Date, cal: Calendar) -> Bool {
        let m = cal.component(.month, from: date)
        let d = cal.component(.day, from: date)
        if m == 12 && d == 24 { return true }    // Christmas Eve
        if m == 8  && d == 14 { return true }    // Assumption Vigil
        if m == 10 && d == 31 { return true }    // All Saints Vigil
        // Pentecost vigil (Saturday before Pentecost)
        if date.isSameDay(as: pentecost.addingDays(-1)) { return true }
        return false
    }

    private static let feriaLatin = [
        "Domínica", "Feria Secúnda", "Feria Tértia", "Feria Quarta",
        "Feria Quinta", "Feria Sexta", "Sábbato"
    ]
    private static var feriaEnglish: [String] { (0..<7).map { LiturgicalNames.weekday($0) } }
}

// Format a Date as "the twenty-eighth of March" — matches the
// formatLongDate() helper from lit-context.js.
enum LongDateFormatter {
    static func format(_ date: Date) -> String {
        let cal = Calendar.liturgical
        let day = cal.component(.day, from: date)
        let month = cal.component(.month, from: date)
        let months = ["January","February","March","April","May","June",
                      "July","August","September","October","November","December"]
        let ordinals = [
            "","first","second","third","fourth","fifth","sixth","seventh","eighth","ninth",
            "tenth","eleventh","twelfth","thirteenth","fourteenth","fifteenth","sixteenth",
            "seventeenth","eighteenth","nineteenth","twentieth","twenty-first","twenty-second",
            "twenty-third","twenty-fourth","twenty-fifth","twenty-sixth","twenty-seventh",
            "twenty-eighth","twenty-ninth","thirtieth","thirty-first"
        ]
        if ContentStore.shared.vernacular == .french {
            // "le premier mars", "le 28 mars"
            return "le \(day == 1 ? "premier" : "\(day)") \(LiturgicalNames.month(month))"
        }
        if ContentStore.shared.vernacular == .spanish {
            // Spanish counts the day (cardinal) except the first: "el
            // primero de marzo", "el veintiocho de marzo".
            let monthES = LiturgicalNames.month(month)
            return day == 1
                ? ContentStore.shared.uiString("calendar.long_date.first", "the first of {0}", monthES)
                : ContentStore.shared.uiString("calendar.long_date", "the {0} of {1}", String(day), monthES)
        }
        return "the \(ordinals[day]) of \(months[month - 1])"
    }
}

// Seasonal countdown and contextual flags for the Today screen.
extension LiturgicalContext {
    var seasonalNote: String? {
        let cal = Calendar.liturgical
        let today = cal.startOfDay(for: date)

        // Lent/Passion countdown to Easter
        if season == .lent || season == .passion {
            let days = cal.dateComponents([.day], from: today, to: cal.startOfDay(for: easter)).day ?? 0
            if days == 0 { return nil }
            return ContentStore.shared.uiString("today.countdown.easter", "{0} {1} until Easter Sunday", String(days), dayWord(days))
        }

        // Advent countdown to Christmas
        if season == .advent {
            var comps = DateComponents()
            comps.year = cal.component(.year, from: date)
            comps.month = 12; comps.day = 25
            let christmas = cal.date(from: comps)!
            let days = cal.dateComponents([.day], from: today, to: cal.startOfDay(for: christmas)).day ?? 0
            if days == 0 { return ContentStore.shared.uiString("today.countdown.christmas_day", "Christmas Day") }
            return ContentStore.shared.uiString("today.countdown.christmas", "{0} {1} until Christmas", String(days), dayWord(days))
        }

        // Easter octave
        if season == .easter {
            let daysSinceEaster = cal.dateComponents([.day], from: cal.startOfDay(for: easter), to: today).day ?? 0
            if daysSinceEaster >= 0 && daysSinceEaster <= 7 {
                return ContentStore.shared.uiString("today.countdown.octave", "Octave of Easter, Day {0}", String(daysSinceEaster + 1))
            }
            let daysToPentecost = cal.dateComponents([.day], from: today, to: cal.startOfDay(for: pentecost)).day ?? 0
            if daysToPentecost > 0 && daysToPentecost <= 10 {
                return ContentStore.shared.uiString("today.countdown.pentecost", "{0} {1} until Pentecost", String(daysToPentecost), dayWord(daysToPentecost))
            }
        }

        return nil
    }

    /// "day" / "days" in the vernacular for the countdown notes.
    private func dayWord(_ n: Int) -> String {
        ContentStore.shared.isSingularCount(n) ? ContentStore.shared.uiString("calendar.day", "day")
               : ContentStore.shared.uiString("calendar.days", "days")
    }

    var isFirstFriday: Bool {
        let cal = Calendar.liturgical
        guard cal.component(.weekday, from: date) == 6 else { return false }
        return cal.component(.day, from: date) <= 7
    }

    var isFirstSaturday: Bool {
        let cal = Calendar.liturgical
        guard cal.component(.weekday, from: date) == 7 else { return false }
        return cal.component(.day, from: date) <= 7
    }

    var isEmberDay: Bool {
        // Simplified: Ember days fall on Wed/Fri/Sat of the Ember weeks
        // (after 3rd Sunday of Advent, after Ash Wed, after Pentecost, after Sept 14)
        let dow = dayOfWeek
        guard dow == 3 || dow == 5 || dow == 6 else { return false }
        let cal = Calendar.liturgical
        let weekOfYear = cal.component(.weekOfYear, from: date)

        // Advent ember: 3rd week of Advent
        if season == .advent {
            let advent1Week = cal.component(.weekOfYear, from: firstAdvent)
            if weekOfYear == advent1Week + 2 { return true }
        }

        // Lent ember: the week after the first Sunday of Lent (Ash Wednesday + 7)
        if season == .lent {
            let emberWeek = cal.component(.weekOfYear, from: ashWednesday.addingDays(7))
            if weekOfYear == emberWeek { return true }
        }

        // Pentecost ember: week after Pentecost
        let pentecostWeek = cal.component(.weekOfYear, from: pentecost)
        if weekOfYear == pentecostWeek { return true }

        // September ember: after the third Sunday of September, reckoned per rite.
        return Self.isSeptemberEmber(date, rite: rite, cal: cal)
    }
}
