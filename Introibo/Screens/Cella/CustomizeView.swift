import SwiftUI

/// What Cella shows, how it is arranged, and what the reader has added.
/// Android mirror: ui/cella/CustomizeScreen.kt.
struct CustomizeView: View {
    @Environment(\.cellaOpen) private var open
    @State private var editRule = false

    private var switches: [(id: String, name: String)] {
        [
            (CellaPlan.devotions, cellaText("devotions", "Devotions")),
            (CellaPlan.practices, cellaText("practices", "Practices")),
            (CellaPlan.daily, cellaText("daily", "Daily readings")),
            (CellaPlan.saint, cellaText("saint", "Saint of the day")),
            (CellaPlan.psalm, cellaText("psalm", "Psalm of the day")),
            (CellaPlan.year, cellaText("year", "The Liturgical Year")),
            (CellaPlan.imitation, cellaText("imitation", "The Imitation of Christ")),
            (CellaPlan.homily, cellaText("homily", "Homily from Matins")),
            (CellaPlan.notes, cellaText("notes", "Notes")),
        ]
    }

    var body: some View {
        let plan = Kept.now.plan
        CellaPageFrame(title: cellaText("customize", "Customize")) {
            ForEach(switches, id: \.id) { s in
                Toggle(isOn: Binding(get: { plan.shows(s.id) }, set: { on in UserProgress.updateCella { $0.switched(s.id, on: on) } })) {
                    CellaLabel(title: s.name)
                }
                .tint(Color.sanctuaryRed)
                .padding(.vertical, 10)
                .frame(minHeight: 56)
                Hairline(color: CellaStyle.line)
            }
            CellaHead(cellaText("arrange", "Arrange by"))
            CellaChoices(options: [("time", cellaText("by_time", "Time of day")), ("kind", cellaText("by_kind", "Kind"))], chosen: plan.arrange) { by in
                UserProgress.updateCella { $0.arranged(by: by) }
            }
            Hairline(color: CellaStyle.line)
            CellaRow(title: cellaText("spirituality", "Spirituality"),
                     sub: ContentStore.shared.spirituality(plan.spirituality ?? "")?.name ?? cellaText("none_chosen", "None chosen")) { open(.spiritualities) }
            CellaRow(title: cellaText("add_devotions", "Add devotions"), sub: cellaText("add_devotions_sub", "Novenas, chaplets, litanies")) { open(.devotions) }
            CellaRow(title: cellaText("add_prayers", "Add prayers"), sub: cellaText("add_prayers_sub", "Your rule for morning, midday and evening")) { editRule = true }
        }
        .sheet(isPresented: $editRule) { PrayerRuleEditor() }
    }
}

/// A devotion that can be added; once added, a line to choose its time.
struct CellaDevotionRow: View {
    let id: String
    let at: String
    let kept: Kept
    @Environment(\.cellaOpen) private var open
    @AppStorage(SettingsKey.language) private var languageRaw = LanguageMode.both.rawValue

    private var devotion: Devotion? { id.hasPrefix("devotion:") ? ContentStore.shared.devotion(String(id.dropFirst(9))) : nil }

    /// The name and second line, whether or not it has been added.
    private var naming: (title: String, sub: String)? {
        if let d = devotion { return (d.title, d.sub) }
        return CellaDay.item(id, at: "allday", plan: kept.plan, date: Date(), latinOnly: languageRaw == LanguageMode.latinOnly.rawValue)
            .map { ($0.title, $0.sub) }
    }

    var body: some View {
        if let naming {
            let time = kept.timeOf(id)
            let finished = time != nil && devotion.map { $0.isNovena && kept.plan.novenaDay($0, date: Date()) == nil } == true
            VStack(alignment: .leading, spacing: 0) {
                CellaTickRow(title: naming.title, sub: finished ? cellaText("finished", "Finished") : naming.sub,
                             ticked: time != nil, fades: false,
                             onToggle: { if time != nil { UserProgress.drop(id) } else { UserProgress.keep(id, at: at) } },
                             onOpen: { open(id) })
                if let time {
                    if finished {
                        CellaLink(cellaText("again", "Begin again")) { UserProgress.drop(id); UserProgress.keep(id, at: time) }
                    } else {
                        CellaChoices(options: cellaTimes(), chosen: time) { UserProgress.keep(id, at: $0) }
                    }
                    Hairline(color: CellaStyle.line)
                }
            }
        }
    }
}

struct CellaDevotionsView: View {
    /// Every devotion the app offers, then those the reader keeps besides.
    private func all(_ kept: Kept) -> [(id: String, at: String)] {
        let store = ContentStore.shared
        var out: [(id: String, at: String)] = store.devotions.map { ("devotion:\($0.slug)", $0.at) }
        out += [("open:rosary", "evening"), ("open:stations", "evening"), ("open:confession", "evening")]
        out += store.spiritualities.flatMap { $0.devotions.map { ($0.id, $0.at) } }
        out += kept.plan.items.filter { !$0.id.hasPrefix("practice:") }.map { ($0.id, $0.at) }
        var seen = Set<String>()
        return out.filter { seen.insert($0.id).inserted }
    }

    var body: some View {
        let kept = Kept.now
        CellaPageFrame(title: cellaText("add_devotions", "Add devotions")) {
            CellaListHead(latin: "Devotiónes", about: cellaText("tick_to_add", "Tick a devotion to add it to Cella."))
            ForEach(all(kept), id: \.id) { CellaDevotionRow(id: $0.id, at: $0.at, kept: kept) }
        }
    }
}

struct SpiritualityListView: View {
    @Environment(\.cellaOpen) private var open

    var body: some View {
        let plan = Kept.now.plan
        let all = ContentStore.shared.spiritualities
        GeometryReader { geo in
            // Few enough to share the whole page between them.
            let height = min(max((geo.size.height - 150) / CGFloat(max(all.count, 1)), 56), 104)
            CellaPageFrame(title: cellaText("spirituality", "Spirituality")) {
                CellaListHead(latin: "Vita spirituális", about: cellaText("spirituality_note", "Each recommends its own devotions and practices. This is optional, and can be changed at any time."))
                Hairline(color: CellaStyle.line)
                ForEach(all) { s in
                    CellaRow(title: s.name, sub: s.sub, mark: plan.spirituality == s.id ? cellaText("following", "Following") : nil, height: height) { open(.spirituality(s.id)) }
                }
            }
        }
    }
}

struct SpiritualityView: View {
    let id: String
    @Environment(\.cellaOpen) private var open

    var body: some View {
        if let s = ContentStore.shared.spirituality(id) {
            let kept = Kept.now
            CellaBandPage {
                CellaBand(title: s.name, sub: s.sub)
            } content: {
                VStack(alignment: .leading, spacing: 4) {
                    BilingualLine(lat: s.lat, eng: s.eng)
                    Text(s.ref).appFont(.captionSm).foregroundStyle(Color.goldLeaf)
                    Text(s.about).appFont(.body).foregroundStyle(Color.primaryText).lineSpacing(5).padding(.top, 12)
                }
                .padding(.top, 22).padding(.bottom, 22)
                if kept.plan.spirituality == id {
                    CellaQuiet(cellaText("you_follow", "You follow this spirituality. Its practices are in Cella."), align: .center)
                    CellaLink(cellaText("stop", "Stop following"), color: Color.secondaryText) { UserProgress.updateCella { $0.following(nil) } }
                        .frame(maxWidth: .infinity)
                } else {
                    CellaButton(cellaText("follow", "Follow this spirituality"), quiet: true) { UserProgress.updateCella { $0.following(s) } }
                }
                CellaHead(cellaText("practices", "Practices"))
                ForEach(s.practices) { p in
                    CellaRow(title: p.t, sub: p.d, long: true, action: p.link.map { link in { open(link) } })
                }
                CellaHead(cellaText("devotions", "Devotions"))
                CellaQuiet(cellaText("tick_to_add", "Tick a devotion to add it to Cella."), align: .center).padding(.bottom, 6)
                ForEach(s.devotions, id: \.id) { CellaDevotionRow(id: $0.id, at: $0.at, kept: kept) }
                CellaHead(cellaText("readings", "Readings"))
                ForEach(s.reading, id: \.link) { r in
                    CellaRow(title: r.t, sub: r.d.isEmpty ? CellaPages.linkTitle(r.link) : r.d) { open(r.link) }
                }
                more(s)
            }
            .cellaTitle(cellaText("spirituality", "Spirituality"), over: true)
        }
    }

    @ViewBuilder
    private func more(_ s: Spirituality) -> some View {
        let saints = s.saints.compactMap { ContentStore.shared.saint(slug: $0) }
        if !saints.isEmpty {
            CellaHead(cellaText("saints", "Saints"))
            ForEach(saints, id: \.slug) { x in CellaRow(title: x.name, sub: x.title) { open("saint:\(x.slug)") } }
        }
        if !s.feasts.isEmpty {
            CellaHead(cellaText("feasts", "Feasts"))
            ForEach(s.feasts, id: \.self) { f in CellaRow(title: f.name, sub: Self.day(f.md)) }
        }
    }

    /// "October 15" for "10-15".
    private static func day(_ md: String) -> String {
        let at = md.cut("-")
        let date = Calendar.liturgical.date(from: DateComponents(year: 2028, month: Int(at.0), day: Int(at.1)))
        return date.map(VernacularDates.longDayMonth) ?? ""
    }
}
