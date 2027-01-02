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
    @AppStorage(SettingsKey.fontSize) private var fontScale = FontSizeScale.defaultValue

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
        .toolbarBackground(.visible, for: .navigationBar)
        .toolbar(.hidden, for: .tabBar)
        .onAppear(perform: read)
    }

    private func page(_ p: CellaPage, next: Int?) -> some View {
        VStack(spacing: 0) {
            if p.count > 1 {
                Segments(count: p.count, reached: p.index, done: Color.goldLeaf, current: Color.ivory, rest: Color.goldLeaf.opacity(0.3))
                    .cellaColumn()
                    .padding(.top, 14)
                    .background(Color.walnut, ignoresSafeAreaEdges: [])
                    .accessibilityHidden(true)
            }
            CellaBandPage {
                CellaBand(title: p.title, sub: p.sub, numeral: p.numeral)
                if p.blocks.contains(where: \.hasBoth) { CellaLanguage(latin: $latin) }
            } content: {
                if p.beads > 0 { CellaBeads(count: p.beads) }
                ForEach(Array(p.blocks.enumerated()), id: \.offset) { i, b in block(b, first: i == 0) }
            }
            .id(at)   // each page from its beginning
            Hairline(color: CellaStyle.line)
            HStack(spacing: 14) {
                if at > 0 {
                    Button { go(at - 1) } label: {
                        Text("‹").appFont(.titleL).foregroundStyle(Color.sanctuaryRed)
                            .frame(width: 52, height: 52)
                            .overlay(Rectangle().stroke(Color.sanctuaryRed.opacity(0.4), lineWidth: 0.5))
                            .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel(ui("common.back", "Back"))
                }
                CellaButton(!p.last ? cellaText("next", "Next")
                            : p.item.novena != nil && p.inDay ? cellaText("novena_done", "I have prayed this day")
                            : cellaText("done_button", "Done")) {
                    if p.last && p.inDay && date.dayKey <= Date().dayKey { UserProgress.tick(p.item, date, true) }
                    go(at + 1)
                }
            }
            .padding(.vertical, 12)
            .cellaColumn()
        }
        .toolbar {
            ToolbarItem(placement: .navigationBarLeading) {
                Button { dismiss() } label: { Image(systemName: "xmark") }
                    .foregroundStyle(Color.sanctuaryRed)
                    .accessibilityLabel(ui("common.close", "Close"))
            }
            ToolbarItem(placement: .principal) {
                // A prayer of one page carries its name in the band.
                CellaOverBand(title: p.count > 1 || p.title != p.item.title ? p.item.title : "")
            }
            if let next {
                ToolbarItem(placement: .navigationBarTrailing) {
                    Button(cellaText("skip", "Skip")) { go(next) }.foregroundStyle(Color.sanctuaryRed)
                }
            }
        }
    }

    @ViewBuilder
    private func block(_ b: CellaBlock, first: Bool) -> some View {
        switch b {
        case .heading(let t): CellaHead(t)
        case .note(let t):
            Text(t).appFont(.captionSm).foregroundStyle(Color.secondaryText)
                .multilineTextAlignment(.center).frame(maxWidth: .infinity).padding(.top, 2).padding(.bottom, 8)
        case .open(let link, let label): CellaLink(label) { open(link) }.frame(maxWidth: .infinity).padding(.vertical, 6)
        case .line(let lat, let eng): line(lat, eng, first: first).padding(.vertical, 6)
        case .text(let eng, let lat): CellaParagraphs((latin || eng.isEmpty) && !lat.isEmpty ? lat : eng)
        }
    }

    /// A prayer opens with the red letter it has in the Oratio tab.
    @ViewBuilder
    private func line(_ lat: String, _ eng: String, first: Bool) -> some View {
        let mode = LanguageMode(rawValue: languageRaw) ?? .both
        if lat.isBlank {
            Text(eng).appFont(.body).foregroundStyle(Color.primaryText).lineSpacing(5)
                .frame(maxWidth: .infinity, alignment: .leading)
        } else if first && mode != .vernacular && fontScale <= 1.4 && lat.first?.isLetter == true {
            DropCapLine(lat: lat, eng: mode == .both ? eng : "")
        } else {
            BilingualLine(lat: lat, eng: eng, sideBySide: true)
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
            .cellaColumn()
            .padding(.top, 12).padding(.bottom, 4)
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
