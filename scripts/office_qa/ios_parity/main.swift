import Foundation

// The iOS side of the Office parity dump: the same JSON the Android
// OfficeJsonDump test writes with OFFICE_JSON_FULL=1.
let env = ProcessInfo.processInfo.environment
let outDir = env["OFFICE_JSON_DIR"] ?? "/tmp/iosqa"
let fmt = DateFormatter()
fmt.calendar = Calendar.liturgical
fmt.locale = Locale(identifier: "en_US_POSIX")
fmt.timeZone = TimeZone.current
fmt.dateFormat = "yyyy-MM-dd"
let start = fmt.date(from: env["OFFICE_JSON_START"] ?? "2025-11-30")!
let end = fmt.date(from: env["OFFICE_JSON_END"] ?? "2026-11-28")!
let rites = (env["OFFICE_JSON_RITES"] ?? "1962,1955,pre1955").split(separator: ",").map { MissalRite(rawValue: String($0))! }
// OFFICE_JSON_DEAD=1 adds the Office of the Dead (the rite's book, the weekday's nocturn).
let hours = ["matutinum", "laudes", "prima", "tertia", "sexta", "nona", "vesperae", "completorium"]
    + (env["OFFICE_JSON_DEAD"] == "1" ? [DeadOffice.slug] : [])
// OFFICE_JSON_LANG=es (or fr) dumps the Spanish (French) office. A language
// the pickers offer is applied at load, from the setting; one this build
// does not offer yet is applied to the store directly, as the Android dump
// does.
let langCode = env["OFFICE_JSON_LANG"] ?? "en"
UserDefaults.standard.set(langCode, forKey: SettingsKey.vernacularLang)
let store = ContentStore.shared
if let lang = VernacularLanguage.allCases.first(where: { $0.rawValue == langCode }), store.vernacular != lang {
    store.applyVernacular(lang)
    // applyVernacular rebuilds the search index and the link graph in the
    // background; let both finish before the dump reads the store.
    _ = store.searchIndex
    _ = store.linkGraph
}

// CONTENT_AUDIT_OUT=file: instead of the Office, every string the store holds
// outside it (the prayers, the Rosary, the Stations, confession, the
// Ordinary, the saints, reference and course pages, the Martyrology, the
// feast names...), collection by collection, for the Android ContentAuditDump
// to be compared with (scripts/office_qa/ios_parity/diff_content.py).
if let out = env["CONTENT_AUDIT_OUT"] {
    func strings(_ v: Any, into acc: inout [String]) {
        if let s = v as? String { acc.append(s); return }
        let m = Mirror(reflecting: v)
        if m.displayStyle == .optional { if let c = m.children.first { strings(c.value, into: &acc) }; return }
        if m.displayStyle == .dictionary {
            for c in m.children { let kv = Mirror(reflecting: c.value).children.map { $0.value }; if kv.count == 2 { strings(kv[1], into: &acc) } }
            return
        }
        for c in m.children { strings(c.value, into: &acc) }
    }
    let wanted = ["prayers", "rosaryPrayers", "mysterySets", "stations", "examen", "confessionGuides", "missal",
                  "canonVariants", "marianAntiphons", "martyrology", "hours", "saints", "reference", "schola",
                  "dailyPsalmES", "ordoNamesEn", "uiStringsES"]
    var doc: [String: [String]] = [:]
    for c in Mirror(reflecting: store).children {
        guard let label = c.label?.replacingOccurrences(of: "_", with: ""), wanted.contains(label) else { continue }
        var acc: [String] = []
        strings(c.value, into: &acc)
        doc[label] = acc.sorted()
    }
    let data = try! JSONSerialization.data(withJSONObject: doc, options: [.sortedKeys])
    try! data.write(to: URL(fileURLWithPath: out))
    print("content:", doc.mapValues { $0.count })
    exit(0)
}

// CELLA_JSON_DIR=dir: instead of the Office, the Cella tab for every day (the
// rows, the pages they open and the quotes of the home page) as
// <dir>/<language>.jsonl, for diff_cella.py against the Android CellaJsonDump.
if let cellaDir = env["CELLA_JSON_DIR"] {
    func long(_ t: [String]) -> String {
        let s = t.joined(separator: "¶")
        return "\(s.utf16.count) " + String(decoding: Array(s.utf16.prefix(60)), as: UTF16.self)
    }
    var plan = CellaPlan()
    for s in [CellaPlan.psalm, CellaPlan.homily, CellaPlan.notes] { plan = plan.switched(s, on: true) }
    for s in store.spiritualities { plan = plan.following(s); for d in s.devotions { plan = plan.added(d.id, at: d.at) } }
    for d in store.devotions { plan = plan.added("devotion:\(d.slug)", at: d.at) }
    let rule = [(at: "morning", slugs: ["morning", "office-prima"]), (at: "midday", slugs: ["angelus"]), (at: "evening", slugs: ["litaniaeSanctaeFaciei"])]
    var rows: [String] = []
    var day = start
    while day <= end {
        for rite in rites {
            let latin = Calendar.liturgical.component(.day, from: day) % 7 == 0
            let items = CellaDay.items(day, plan: plan, rule: rule, followedSaint: "teresa", rite: rite, latinOnly: latin)
            let pages = CellaPages.of(items, date: day, plan: plan, rite: rite, latinOnly: latin).map { p -> String in
                let blocks = p.blocks.map { b -> String in
                    switch b {
                    case .heading(let t): return "h|" + t
                    case .line(let lat, let eng): return "l|" + lat + "|" + eng
                    case .text(let eng, let lat): return "t|" + long(eng) + "|" + long(lat)
                    case .note(let t): return "n|" + t
                    case .open(let link, let label): return "o|" + link + "|" + label
                    }
                }
                return ([p.item.id, "\(p.index)/\(p.count)", p.title, p.sub, p.numeral, "\(p.beads)"] + blocks).joined(separator: "\n")
            }
            let row: [String: [String]] = [
                "day": [fmt.string(from: day) + " " + rite.rawValue],
                "items": items.map { [$0.id, $0.at, "\($0.kind)", $0.title, $0.sub].joined(separator: "|") },
                "pages": pages,
                "quotes": DailyQuote.Choice.allCases.map { c -> String in
                    guard let q = DailyQuote.of(c, own: " Own words. ", date: day, rite: rite) else { return "-" }
                    return [q.label, q.ref, q.lat, q.eng, q.link ?? ""].joined(separator: "|")
                },
            ]
            rows.append(String(decoding: try! JSONEncoder().encode(row), as: UTF8.self))
        }
        // A novena goes forward every other day.
        if Calendar.liturgical.component(.day, from: day) % 2 == 0 {
            for d in store.devotions where d.isNovena { plan = plan.prayedNovena(d.slug, date: day, done: true) }
        }
        if Calendar.liturgical.component(.day, from: day) == 1 {
            for d in store.devotions where d.isNovena { plan = plan.removed("devotion:\(d.slug)").added("devotion:\(d.slug)", at: d.at) }
        }
        day = day.addingDays(1)
    }
    try! (rows.joined(separator: "\n") + "\n").write(toFile: cellaDir + "/" + langCode + ".jsonl", atomically: true, encoding: .utf8)
    print("cella:", rows.count, "days")
    exit(0)
}

// MASS_JSON_DIR=dir: instead of the Office, the assembled Mass (MassPlan)
// of every day, as <dir>/<rite>/<date>.json — for
// scripts/mass_qa/diff_parity.py against the Android MassAuditDump.
if let massDir = env["MASS_JSON_DIR"] {
    var day = start
    while day <= end {
        for rite in rites {
            let ctx = LiturgicalContext.for(date: day, rite: rite)
            var doc: [String: Any] = ["date": fmt.string(from: day)]
            if let proper = store.properForDate(day, rite: rite) ?? ctx.properSlug.flatMap({ store.proper(slug: $0) }) {
                doc["proper"] = proper.slug
                doc["steps"] = MassPlan.steps(proper: proper, ctx: ctx, rite: rite, showLeonine: true).map { step -> [String: Any] in
                    switch step {
                    case .ordinary(let s, let canon):
                        return ["kind": "ordinary", "title": s.title, "canon": canon,
                                "lat": s.body.map { $0.lat }, "eng": s.body.map { $0.eng }]
                    case .proper(let part, let t):
                        return ["kind": "proper", "part": "\(part)", "lat": t.lat, "eng": t.eng]
                    case .reading(let part, let r):
                        return ["kind": "reading", "part": "\(part)", "lat": r.lat, "eng": r.eng, "ref": r.ref]
                    case .added(let part, let a):
                        return ["kind": "added", "part": "\(part)", "lat": a.text.lat, "eng": a.text.eng,
                                "name": a.name.lat, "nameEng": a.name.eng, "link": "\(a.link)"]
                    }
                }
            }
            let dir = "\(massDir)/\(rite.rawValue)"
            try? FileManager.default.createDirectory(atPath: dir, withIntermediateDirectories: true)
            let data = try! JSONSerialization.data(withJSONObject: doc, options: [.sortedKeys])
            try! data.write(to: URL(fileURLWithPath: "\(dir)/\(fmt.string(from: day)).json"))
        }
        day = Calendar.liturgical.date(byAdding: .day, value: 1, to: day)!
    }
    print("mass dump done")
    exit(0)
}

func put(_ d: inout [String: Any], _ k: String, _ v: Any?) { if let v { d[k] = v } }
func partJSON(_ p: Hour.Part) -> [String: Any] {
    var d: [String: Any] = ["type": p.type]
    put(&d, "label", p.label); put(&d, "title", p.title); put(&d, "vk", p.variationKey); put(&d, "ref", p.ref)
    put(&d, "lat", p.lat); put(&d, "latR", p.latR)
    put(&d, "v1", p.v1Lat); put(&d, "r1", p.r1Lat); put(&d, "v2", p.v2Lat); put(&d, "r2", p.r2Lat)
    put(&d, "ant", p.antiphonLat)
    put(&d, "verses", p.verses?.map { $0.lat })
    put(&d, "eng", p.eng); put(&d, "engR", p.engR)
    put(&d, "v1e", p.v1Eng); put(&d, "r1e", p.r1Eng); put(&d, "v2e", p.v2Eng); put(&d, "r2e", p.r2Eng)
    put(&d, "ante", p.antiphonEng); put(&d, "engBody", p.engBody)
    put(&d, "versesE", p.verses?.map { $0.eng })
    put(&d, "intoned", p.antiphonIntoned); put(&d, "season", p.season)
    return d
}
func textJSON(_ t: ProperText?) -> Any? { t.map { ["lat": $0.lat, "eng": $0.eng] as [String: Any] } }

var d = start
var n = 0
while d <= end {
    let ds = fmt.string(from: d)
    for rite in rites {
        var doc: [String: Any] = ["date": ds, "rite": rite.rawValue]
        if let o = store.ordoForDate(d, rite: rite) {
            var od: [String: Any] = ["name": o.name, "winner": o.winner, "winnerKey": o.winnerKey, "rank": o.rank, "season": o.season]
            put(&od, "commemoration", o.commemoration)
            doc["ordo"] = od
        }
        var hs: [String: Any] = [:]
        for slug in hours {
            if let h = store.hourForDate(slug: slug, date: d, rite: rite) { hs[slug] = h.parts.map(partJSON) }
        }
        doc["hours"] = hs
        if let m = store.properForDate(d, rite: rite) {
            var md: [String: Any] = ["slug": m.slug, "title": m.title, "rank": m.rank, "color": m.color]
            put(&md, "introit", textJSON(m.introit)); put(&md, "collect", textJSON(m.collect))
            put(&md, "epistle", ["ref": m.epistle.ref, "lat": m.epistle.lat, "eng": m.epistle.eng])
            put(&md, "gradual", textJSON(m.gradual)); put(&md, "alleluia", textJSON(m.alleluia)); put(&md, "tract", textJSON(m.tract))
            put(&md, "sequence", textJSON(m.sequence))
            put(&md, "gospel", ["ref": m.gospel.ref, "lat": m.gospel.lat, "eng": m.gospel.eng])
            put(&md, "offertory", textJSON(m.offertory)); put(&md, "secret", textJSON(m.secret))
            put(&md, "communion", textJSON(m.communion)); put(&md, "postcommunion", textJSON(m.postcommunion))
            put(&md, "preface", m.preface); put(&md, "glor", m.glorOverride); put(&md, "credo", m.credoOverride)
            doc["mass"] = md
        }
        let dir = "\(outDir)/\(rite.rawValue)"
        try? FileManager.default.createDirectory(atPath: dir, withIntermediateDirectories: true)
        let data = try! JSONSerialization.data(withJSONObject: doc, options: [.sortedKeys])
        try! data.write(to: URL(fileURLWithPath: "\(dir)/\(ds).json"))
    }
    d = d.addingDays(1)
    n += 1
}
print("dumped \(n) days")
