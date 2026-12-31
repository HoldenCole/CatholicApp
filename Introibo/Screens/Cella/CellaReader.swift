import SwiftUI

/// Prays or reads the given rows of a day one after another. A novena and a
/// chaplet go step by step; the last button of each row ticks it.
/// Android mirror: ui/cella/CellaReader.kt.
struct CellaReader: View {
    let date: Date
    let ids: [String]
    @Environment(\.dismiss) private var dismiss
    @Environment(\.cellaOpen) private var open
    @AppStorage(SettingsKey.rite) private var riteRaw = MissalRite.rite1962.rawValue
    @AppStorage(SettingsKey.language) private var languageRaw = LanguageMode.both.rawValue
    /// Read once: ticking a novena's day must not turn the page to the next day.
    @State private var pages: [CellaPage]?
    @State private var at = 0
    @State private var latin = LanguageMode.current() == .latinOnly

    private func read() {
        guard pages == nil else { return }
        let kept = Kept.now
        let rite = MissalRite(rawValue: riteRaw) ?? .rite1962
        let latinOnly = languageRaw == LanguageMode.latinOnly.rawValue
        let day = CellaDay.items(date, plan: kept.plan, rule: kept.rule.byTime, followedSaint: UserProgress.followedSaint(), rite: rite, latinOnly: latinOnly)
        let items = ids.compactMap { id in day.first { $0.id == id } ?? CellaDay.fromLibrary(id, date: date, latinOnly: latinOnly) }
        pages = CellaPages.of(items, date: date, plan: kept.plan, rite: rite, latinOnly: latinOnly)
        if pages?.isEmpty == true { dismiss() }
    }

    private func go(_ to: Int?) {
        guard let to, let pages, pages.indices.contains(to) else { return dismiss() }
        at = to
    }

    var body: some View {
        Group {
            if let pages, pages.indices.contains(at) {
                page(pages[at], next: pages.indices.first { $0 > at && pages[$0].item.id != pages[at].item.id })
            } else {
                Color.clear
            }
        }
        .background(Color.pageBackground.ignoresSafeArea())
        .navigationBarBackButtonHidden()
        .navigationBarTitleDisplayMode(.inline)
        .toolbarBackground(Color.pageBackground, for: .navigationBar)
        .toolbar(.hidden, for: .tabBar)
        .onAppear(perform: read)
    }

    private func page(_ p: CellaPage, next: Int?) -> some View {
        VStack(spacing: 0) {
            if p.count > 1 {
                Segments(count: p.count, reached: p.index, done: Color.goldLeaf, current: Color.sanctuaryRed, rest: Color.goldLeaf.opacity(0.3))
                    .cellaColumn()
                    .padding(.top, 6)
                    .accessibilityHidden(true)
            }
            ScrollView {
                LazyVStack(alignment: .leading, spacing: 0) {
                    head(p)
                    if p.blocks.contains(where: \.hasBoth) { CellaLanguage(latin: $latin) }
                    if p.beads > 0 { CellaBeads(count: p.beads) }
                    ForEach(Array(p.blocks.enumerated()), id: \.offset) { _, b in block(b) }
                }
                .cellaColumn()
                .padding(.bottom, 28)
            }
            .id(at)   // each page from its beginning
            Hairline(color: CellaStyle.line)
            HStack(spacing: 16) {
                if at > 0 { CellaLink(ui("common.back", "Back")) { go(at - 1) } }
                CellaButton(!p.last ? cellaText("next", "Next")
                            : p.item.novena != nil && p.inDay ? cellaText("novena_done", "I have prayed this day")
                            : cellaText("done_button", "Done")) {
                    if p.last && p.inDay && date.dayKey <= Date().dayKey { UserProgress.tick(p.item, date, true) }
                    go(at + 1)
                }
            }
            .padding(.vertical, 10)
            .cellaColumn()
        }
        .toolbar {
            ToolbarItem(placement: .navigationBarLeading) {
                Button { dismiss() } label: { Image(systemName: "xmark") }
                    .foregroundStyle(Color.sanctuaryRed)
                    .accessibilityLabel(ui("common.close", "Close"))
            }
            ToolbarItem(placement: .principal) {
                Text(p.count > 1 || p.title != p.item.title ? p.item.title : "")
                    .appFont(.bodySm.italic()).foregroundStyle(Color.secondaryText).lineLimit(1)
            }
            if let next {
                ToolbarItem(placement: .navigationBarTrailing) {
                    Button(cellaText("skip", "Skip")) { go(next) }.foregroundStyle(Color.sanctuaryRed)
                }
            }
        }
    }

    private func head(_ p: CellaPage) -> some View {
        VStack(spacing: 4) {
            if !p.numeral.isEmpty {
                Text(p.numeral).appFont(.scaledSystem(40, design: .serif)).foregroundStyle(Color.sanctuaryRed)
            }
            Text(p.title).appFont(.scaledSystem(26, design: .serif).italic()).foregroundStyle(Color.primaryText)
                .accessibilityAddTraits(.isHeader)
            if !p.sub.isEmpty {
                Text(p.sub).appFont(.bodySm.italic()).foregroundStyle(Color.secondaryText)
            }
        }
        .multilineTextAlignment(.center)
        .frame(maxWidth: .infinity)
        .padding(.top, 18).padding(.bottom, 10)
    }

    @ViewBuilder
    private func block(_ b: CellaBlock) -> some View {
        switch b {
        case .heading(let t): CellaHead(t)
        case .note(let t): CellaQuiet(t).padding(.vertical, 4)
        case .open(let link, let label): CellaLink(label) { open(link) }.padding(.vertical, 6)
        case .line(let lat, let eng): BilingualLine(lat: lat, eng: eng, sideBySide: true).padding(.vertical, 6)
        case .text(let eng, let lat): CellaParagraphs((latin || eng.isEmpty) && !lat.isEmpty ? lat : eng)
        }
    }
}

private extension CellaPage {
    /// False for a devotion opened from the library without having been added: nothing is ticked.
    var inDay: Bool { !item.at.isEmpty }
}

private extension CellaBlock {
    var hasBoth: Bool {
        if case .text(let eng, let lat) = self { return !eng.isEmpty && !lat.isEmpty }
        return false
    }
}

struct CellaLanguage: View {
    @Binding var latin: Bool

    /// The two languages a long text is read in, by name.
    static var options: [(id: String, label: String)] { [("eng", ContentStore.shared.vernacular.displayName), ("lat", cellaText("latin", "Latin"))] }

    var body: some View {
        CellaChoices(options: Self.options, chosen: latin ? "lat" : "eng") { latin = $0 == "lat" }
            .padding(.bottom, 4)
    }
}

/// The beads of a repeated prayer: a tap anywhere on them counts the next.
private struct CellaBeads: View {
    let count: Int
    @State private var said = 0

    var body: some View {
        let label = cellaText("beads", "{0} of {1}").replacingOccurrences(of: "{0}", with: "\(said)").replacingOccurrences(of: "{1}", with: "\(count)")
        Button { said = said == count ? 0 : said + 1 } label: {
            VStack(spacing: 10) {
                ForEach(Array(stride(from: 0, to: count, by: 10)), id: \.self) { row in
                    HStack(spacing: 9) {
                        ForEach(row..<min(row + 10, count), id: \.self) { i in
                            Circle().fill(i < said ? Color.goldLeaf : Color.clear)
                                .overlay(Circle().stroke(Color.goldLeaf, lineWidth: 1.2))
                                .frame(width: 22, height: 22)
                        }
                    }
                }
                Text(label).appFont(.captionSm).foregroundStyle(Color.secondaryText)
            }
            .frame(maxWidth: .infinity)
            .padding(.vertical, 8)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(label)
        .accessibilityAddTraits(.isButton)
        .sensoryFeedback(.selection, trigger: said)
    }
}
