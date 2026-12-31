import SwiftUI

/// The Cella tab: the reader's own prayers, devotions, practices and readings
/// for a day, in one list. Android mirror: ui/cella/CellaScreen.kt.
struct CellaView: View {
    @AppStorage(SettingsKey.theme) private var themeRaw = AppTheme.parchment.rawValue
    @AppStorage(SettingsKey.language) private var languageRaw = LanguageMode.both.rawValue
    @AppStorage(SettingsKey.vernacularLang) private var vernacularRaw = VernacularLanguage.english.rawValue

    var body: some View {
        CellaStack { CellaDayPage() }
            .id("\(themeRaw) \(languageRaw) \(vernacularRaw)")   // built anew in other colours or another language
    }
}

private struct CellaDayPage: View {
    @AppStorage(SettingsKey.rite) private var riteRaw = MissalRite.rite1962.rawValue
    @AppStorage(SettingsKey.language) private var languageRaw = LanguageMode.both.rawValue
    @Environment(\.scenePhase) private var phase
    @Environment(\.cellaOpen) private var open
    /// The day shown, and the day it was chosen on: the next morning opens on the new day.
    @State private var date = Date()
    @State private var today = Date()
    @State private var time = Self.timeNow()
    @State private var rows = CellaRows()

    private var rite: MissalRite { MissalRite(rawValue: riteRaw) ?? .rite1962 }
    private var latin: Bool { languageRaw == LanguageMode.latinOnly.rawValue }

    static func timeNow() -> String {
        let h = Calendar.liturgical.component(.hour, from: Date())
        return h < 12 ? "morning" : h < 17 ? "midday" : "evening"
    }

    private func refresh() {
        let now = Date()
        if now.dayKey != today.dayKey { today = now; date = now; time = Self.timeNow() }
        CellaChanges.note()   // what other tabs have changed
    }

    var body: some View {
        let kept = Kept.now
        let items = rows.of(date, kept: kept, saint: UserProgress.followedSaint(), rite: rite, latin: latin)
        CellaPageFrame(title: "Cella") {
            CellaWeek(date: date, today: today) { date = $0 }
            heading
            if kept.plan.arrange == "kind" {
                byKind(items, kept.plan)
            } else {
                byTime(items, kept.plan)
            }
            if kept.plan.shows(CellaPlan.notes) {
                CellaHead(cellaText("notes", "Notes"))
                CellaNote(date: date).id(date.dayKey)
            }
            if kept.isEmpty {
                CellaRow(title: cellaText("choose", "Choose your spirituality"),
                         sub: cellaText("choose_sub", "Carmelite, Benedictine, Dominican and others")) { open(.spiritualities) }
                    .padding(.top, 18)
            }
            CellaHead(cellaText("library", "Library"))
            CellaRow(title: cellaText("bible", "The Holy Bible"), sub: Library.place(UserProgress.bibleLast())) { open("bible:") }
            CellaRow(title: cellaText("imitation", "The Imitation of Christ"), sub: "Thomas a Kempis") { open("imitation:") }
            if Library.hasVernacular {
                CellaRow(title: cellaText("year", "The Liturgical Year"), sub: "Dom Prosper Guéranger") { open("year:") }
            }
        }
        .toolbar {
            ToolbarItem(placement: .navigationBarTrailing) {
                Button(cellaText("customize", "Customize")) { open(.customize) }.foregroundStyle(Color.sanctuaryRed)
            }
        }
        .onAppear(perform: refresh)
        .onChange(of: phase) { _, now in if now == .active { refresh() } }
    }

    private var heading: some View {
        VStack(spacing: 2) {
            let day = VernacularDates.weekdayLongDate(date)
            Text(day.prefix(1).uppercased() + day.dropFirst()).appFont(.body).foregroundStyle(Color.primaryText)
            Text(CellaDay.dayName(date, rite: rite, latinOnly: latin)).appFont(.bodySm.italic()).foregroundStyle(Color.secondaryText)
            if date.dayKey != today.dayKey {
                CellaLink(cellaText("today", "Back to today")) { date = today }
            }
        }
        .multilineTextAlignment(.center)
        .frame(maxWidth: .infinity)
        .padding(.bottom, 6)
    }

    private func isDone(_ i: CellaItem, _ plan: CellaPlan) -> Bool { UserProgress.isDone(i, date, plan: plan) }

    private func list(_ items: [CellaItem], _ plan: CellaPlan) -> some View {
        ForEach(items) { i in
            let ticked = isDone(i, plan)
            CellaTickRow(title: i.title, sub: i.sub, ticked: ticked,
                         onToggle: date.dayKey > today.dayKey ? nil : { UserProgress.tick(i, date, !ticked) },
                         onOpen: { if i.opensElsewhere { open(i.id) } else { open(.read(date, [i.id])) } })
        }
    }

    /// The button under a list; it opens what is not yet done.
    @ViewBuilder
    private func begin(_ items: [CellaItem], _ plan: CellaPlan, _ label: String) -> some View {
        let left = items.filter { !isDone($0, plan) }
        if !left.isEmpty {
            CellaButton(label) { open(.read(date, left.map(\.id))) }.padding(.top, 20)
        }
    }

    @ViewBuilder
    private func byKind(_ items: [CellaItem], _ plan: CellaPlan) -> some View {
        let kinds: [(kind: CellaItem.Kind, name: String)] = [
            (.devotion, cellaText("devotions", "Devotions")),
            (.practice, cellaText("practices", "Practices")),
            (.reading, cellaText("readings", "Readings")),
        ]
        ForEach(kinds, id: \.name) { k in
            let of = items.filter { $0.kind == k.kind }
            if !of.isEmpty {
                CellaHead(k.name)
                list(of, plan)
            }
        }
        begin(items.filter { $0.at != "allday" }, plan, cellaText("begin", "Begin"))
    }

    @ViewBuilder
    private func byTime(_ items: [CellaItem], _ plan: CellaPlan) -> some View {
        CellaChoices(options: ["morning", "midday", "evening"].map { ($0, Self.timeName($0)) }, chosen: time) { time = $0 }
            .padding(.top, 4)
        Hairline(color: CellaStyle.line)
        let now = items.filter { $0.at == time }
        list(now, plan)
        if now.isEmpty {
            CellaQuiet(cellaText("empty", "Nothing is set for this time of day."), align: .center).padding(.vertical, 22)
        }
        begin(now, plan, time == "morning" ? cellaText("begin_morning", "Begin morning prayer")
              : time == "midday" ? cellaText("begin_midday", "Begin midday prayer")
              : cellaText("begin_evening", "Begin evening prayer"))
        let all = items.filter { $0.at == "allday" }
        if !all.isEmpty {
            CellaHead(Self.timeName("allday"))
            list(all, plan)
        }
    }

    static func timeName(_ at: String) -> String {
        switch at {
        case "morning": return cellaText("morning", "Morning")
        case "midday": return cellaText("midday", "Midday")
        case "evening": return cellaText("evening", "Evening")
        default: return cellaText("allday", "All day")
        }
    }
}

func cellaTimes(_ times: [String] = CellaPlan.times) -> [(id: String, label: String)] {
    times.map { ($0, CellaDayPage.timeName($0)) }
}

private extension CellaItem {
    /// Its own screen is opened at once, with nothing of ours to read first.
    var opensElsewhere: Bool { ["prayer:office-", "open:", "saint:"].contains { id.hasPrefix($0) } }
}

extension Library {
    /// "Continue at Matthew 5", or what the Bible is.
    static func place(_ last: String?) -> String {
        let at = (last ?? "").cut(":")
        guard info(at.0) != nil, let chapter = Int(at.1) else {
            return hasVernacular ? "Douay-Rheims · Vulgata" : "Biblia Sacra Vulgata"
        }
        return cellaText("continue_at", "Continue at {0}").replacingOccurrences(of: "{0}", with: title(BibleRef(book: at.0, chapter: chapter)))
    }
}

/// The rows of the day, worked out again only when something they depend on changes.
private final class CellaRows {
    private struct Key: Equatable {
        let day: String, kept: Kept, saint: String?, rite: MissalRite, latin: Bool, language: VernacularLanguage
    }
    private var key: Key?
    private var items: [CellaItem] = []

    func of(_ date: Date, kept: Kept, saint: String?, rite: MissalRite, latin: Bool) -> [CellaItem] {
        let k = Key(day: date.dayKey, kept: kept, saint: saint, rite: rite, latin: latin, language: ContentStore.shared.vernacular)
        if k != key {
            key = k
            items = CellaDay.items(date, plan: kept.plan, rule: kept.rule.byTime, followedSaint: saint, rite: rite, latinOnly: latin)
        }
        return items
    }
}

private struct CellaWeek: View {
    let date: Date
    let today: Date
    let onPick: (Date) -> Void

    private func day(_ n: Int, from d: Date) -> Date { Calendar.liturgical.date(byAdding: .day, value: n, to: d) ?? d }

    var body: some View {
        let sunday = day(1 - Calendar.liturgical.component(.weekday, from: date), from: date)
        HStack(spacing: 0) {
            arrow("chevron.left", cellaText("week_before", "The week before"), -7)
            ForEach(0..<7, id: \.self) { i in
                let d = day(i, from: sunday)
                let on = d.dayKey == date.dayKey
                let now = d.dayKey == today.dayKey
                Button { onPick(d) } label: {
                    VStack(spacing: 2) {
                        Text(LiturgicalNames.weekdayAbbrev(i).prefix(1).uppercased())
                            .appFont(.scaledSystem(12, design: .serif)).foregroundStyle(Color.secondaryText)
                        Text("\(Calendar.liturgical.component(.day, from: d))")
                            .appFont(.scaledSystem(16, weight: on || now ? .semibold : .regular, design: .serif))
                            .foregroundStyle(on ? Color.pageBackground : now ? Color.sanctuaryRed : Color.primaryText)
                            .lineLimit(1).minimumScaleFactor(0.6)
                            .frame(width: 32, height: 32)
                            .background(Circle().fill(on ? Color.sanctuaryRed : Color.clear))
                    }
                    .frame(maxWidth: .infinity, minHeight: 52)
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .accessibilityElement(children: .ignore)
                .accessibilityLabel(VernacularDates.weekdayDayMonth(d))
                .accessibilityAddTraits(on ? [.isButton, .isSelected] : .isButton)
            }
            arrow("chevron.right", cellaText("week_after", "The week after"), 7)
        }
        .padding(.top, 10).padding(.bottom, 8)
    }

    private func arrow(_ image: String, _ label: String, _ days: Int) -> some View {
        Button { onPick(day(days, from: date)) } label: {
            Image(systemName: image).appFont(.scaledSystem(13)).foregroundStyle(Color.goldLeaf)
                .frame(width: 28, height: 52).contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel(label)
    }
}

/// The day's notes, saved as they are written.
private struct CellaNote: View {
    let date: Date
    @State private var text: String

    init(date: Date) {
        self.date = date
        _text = State(initialValue: UserProgress.cellaNote(date))
    }

    var body: some View {
        VStack(spacing: 0) {
            TextField("", text: $text, prompt: Text(cellaText("note_hint", "Write here")).italic(), axis: .vertical)
                .lineLimit(3...)
                .appFont(.scaledSystem(17, design: .serif))
                .foregroundStyle(Color.primaryText)
                .padding(.vertical, 8)
                .accessibilityLabel(cellaText("notes", "Notes"))
                .onChange(of: text) { _, t in UserProgress.setCellaNote(t, date) }
            Hairline(color: CellaStyle.line)
        }
    }
}
