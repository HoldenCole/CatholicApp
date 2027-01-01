import SwiftUI

struct MissalView: View {
    @State private var store = ContentStore.shared
    @AppStorage(SettingsKey.rite) private var riteRaw = MissalRite.rite1962.rawValue
    @AppStorage(SettingsKey.theme) private var themeRaw = AppTheme.parchment.rawValue
    @AppStorage(SettingsKey.language) private var languageRaw = LanguageMode.both.rawValue
    @AppStorage(SettingsKey.fontSize) private var fontScale = FontSizeScale.defaultValue
    @AppStorage(SettingsKey.showLeoninePrayers) private var showLeoninePrayers = true

    @State private var pdfURL: URL?
    @State private var showShareSheet = false

    private var rite: MissalRite { MissalRite(rawValue: riteRaw) ?? .rite1962 }
    private var mode: LanguageMode { LanguageMode(rawValue: languageRaw) ?? .both }
    private var ctx: LiturgicalContext { .current() }

    private func sectionLabel(_ latin: String, _ english: String) -> String {
        switch mode {
        case .latinOnly: return latin
        case .vernacular: return english
        case .both: return "\(latin)\n\(english)"
        }
    }

    private var todayProper: MassProper? {
        if let proper = store.properForDate(Date(), rite: rite) { return proper }
        guard let slug = ctx.properSlug else { return nil }
        return store.proper(slug: slug)
    }

    var body: some View {
        NavigationStack {
            GeometryReader { geo in
                ScrollViewReader { scroll in
                    ScrollView(.vertical, showsIndicators: true) {
                        VStack(spacing: 24) {
                            if let proper = todayProper {
                                interleavedMass(proper, scroll)
                            } else {
                                ordinaryOnly
                            }
                        }
                        .padding(.horizontal, 20)
                        .padding(.top, 24)
                        .padding(.bottom, 40)
                        .frame(width: geo.size.width)
                    }
                }
            }
            .background(Color.pageBackground.ignoresSafeArea())
            .navigationTitle("Ordo Missæ")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .principal) {
                    VStack(spacing: 2) {
                        Text(todayProper?.englishTitle ?? "Ordo Missæ")
                            .appFont(.titleM)
                            .italic()
                            .foregroundStyle(Color.primaryText)
                        Text(rite.short)
                            .smallLabel(color: Color.goldLeaf, tracking: 2)
                    }
                }
                ToolbarItem(placement: .navigationBarTrailing) {
                    Menu {
                        Button {
                            let t = massShareTitle
                            if let url = PDFExporter.writePDF(from: fullMassHTML(), title: t.latin) {
                                pdfURL = url
                                showShareSheet = true
                            }
                        } label: {
                            Label(ContentStore.shared.uiString("share.pdf", "Share as PDF"), systemImage: "doc.richtext")
                        }
                        ShareLink(item: fullMassText()) {
                            Label(ContentStore.shared.uiString("share.text", "Share as Text"), systemImage: "doc.plaintext")
                        }
                    } label: {
                        Image(systemName: "square.and.arrow.up")
                            .foregroundStyle(Color.sanctuaryRed)
                    }
                }
            }
            .sheet(isPresented: $showShareSheet) {
                if let url = pdfURL {
                    ShareSheet(items: [url])
                }
            }
        }
    }

    // MARK: - Interleaved Mass (Ordinary + Propers)

    /// The Latin half of a proper section's label. Android mirror: latinLabel.
    static func latinLabel(_ part: MassPart) -> String {
        switch part {
        case .introit: return "Introitus"
        case .collect: return "Orátio"
        case .lesson, .epistle: return "Léctio"
        case .gradual: return "Graduále"
        case .alleluia: return "Allelúja"
        case .tract: return "Tractus"
        case .sequence: return "Sequéntia"
        case .gospel: return "Evangélium"
        case .offertory: return "Offertórium"
        case .secret: return "Secréta"
        case .communion: return "Commúnio"
        case .postcommunion: return "Postcommúnio"
        case .superPopulum: return "Orátio super pópulum"
        case .hymn: return "Hymnus"
        }
    }

    /// The vernacular half of a proper section's label.
    static func partName(_ part: MassPart) -> String {
        switch part {
        case .introit: return MassPartName.introit
        case .collect: return MassPartName.collect
        case .lesson: return MassPartName.lesson
        case .epistle: return MassPartName.epistle
        case .gradual: return MassPartName.gradual
        case .alleluia: return MassPartName.alleluia
        case .tract: return MassPartName.tract
        case .sequence: return MassPartName.sequence
        case .gospel: return MassPartName.gospel
        case .offertory: return MassPartName.offertory
        case .secret: return MassPartName.secret
        case .communion: return MassPartName.communion
        case .postcommunion: return MassPartName.postcommunion
        case .superPopulum: return MassPartName.superPopulum
        case .hymn: return MassPartName.hymn
        }
    }

    /// The day's Mass, Ordinary and propers interleaved. The order and every
    /// rubric (Psalm 42, Glória, Credo, preface, Canon, dismissal, Last
    /// Gospel, the Triduum) live in MassPlan, shared with the share/PDF walk.
    @ViewBuilder
    private func interleavedMass(_ proper: MassProper, _ scroll: ScrollViewProxy) -> some View {
        let steps = MassPlan.steps(proper: proper, ctx: ctx, rite: rite, showLeonine: showLeoninePrayers)
        let parts = MassPlan.contents(steps)
        if !parts.isEmpty { partsList(parts, scroll) }
        ForEach(Array(steps.enumerated()), id: \.offset) { i, step in
            massStepView(step).id("step-\(i)")
        }
    }

    /// The names of the day's parts, one to a line; a tap goes to the part.
    private func partsList(_ parts: [(name: String, step: Int)], _ scroll: ScrollViewProxy) -> some View {
        VStack(alignment: .leading, spacing: 0) {
            ForEach(parts, id: \.step) { part in
                Button {
                    withAnimation { scroll.scrollTo("step-\(part.step)", anchor: .top) }
                } label: {
                    Text(part.name)
                        .appFont(.titleM)
                        .foregroundStyle(Color.sanctuaryRed)
                        .multilineTextAlignment(.leading)
                        .padding(.vertical, 8)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
            }
        }
    }

    @ViewBuilder
    private func massStepView(_ step: MassStep) -> some View {
        switch step {
        case .ordinary(let section, _):
            ordinarySectionBlock(section)
        case .proper(let part, let text):
            properSection(Self.latinLabel(part), subtitle: Self.partName(part), text: text)
        case .reading(let part, let reading):
            readingSection(Self.latinLabel(part), subtitle: Self.partName(part), reading: reading)
        case .added(_, let prayer):
            addedPrayerSection(prayer)
        }
    }

    // MARK: - Export full Mass as text

    private enum MassShareItem {
        case ordinary(title: String, english: String?, lines: [(lat: String, eng: String)])
        case properText(label: String, lat: String, eng: String, ref: String?)
    }

    /// The single source of truth for the interleave walk — both the text
    /// share and the PDF render from these items, so they can never drift.
    private func fullMassItems() -> [MassShareItem] {
        guard let proper = todayProper else {
            return MassPlan.ordinaryOnly().map { section -> MassShareItem in
                let lines = section.body.map { line -> (lat: String, eng: String) in
                    let l = MassPlan.withJosephClause(line, rite: rite)
                    return (lat: l.lat.strippingEm, eng: l.eng.strippingEm)
                }
                return MassShareItem.ordinary(title: section.title, english: section.english, lines: lines)
            }
        }
        let steps = MassPlan.steps(proper: proper, ctx: ctx, rite: rite, showLeonine: showLeoninePrayers)
        return steps.map { step -> MassShareItem in
            switch step {
            case .ordinary(let section, _):
                let lines = section.body.map { line -> (lat: String, eng: String) in
                    (lat: line.lat.strippingEm, eng: line.eng.strippingEm)
                }
                return MassShareItem.ordinary(title: section.title, english: section.english, lines: lines)
            case .proper(let part, let text):
                let label = part == .alleluia ? Self.latinLabel(part) : "\(Self.latinLabel(part)) · \(Self.partName(part))"
                return MassShareItem.properText(label: label, lat: text.lat.strippingEm, eng: text.eng.strippingEm, ref: nil)
            case .reading(let part, let reading):
                return MassShareItem.properText(label: "\(Self.latinLabel(part)) · \(Self.partName(part))",
                                                lat: reading.lat.strippingEm, eng: reading.eng.strippingEm, ref: reading.ref)
            case .added(_, let prayer):
                let h = MassPartName.heading(prayer)
                return MassShareItem.properText(label: "\(h.lat)  ·  \(h.eng)",
                                                lat: prayer.text.lat.strippingEm, eng: prayer.text.eng.strippingEm,
                                                ref: MassPartName.underHeading(prayer).map { "\($0.lat) · \($0.eng)" }.joined(separator: "; "))
            }
        }
    }

    private var massShareTitle: (latin: String, english: String) {
        if let p = todayProper { return (p.title.strippingEm, p.englishTitle) }
        return ("Ordo Missæ", rite.short)
    }

    private func fullMassText() -> String {
        var s = ""
        if let proper = todayProper {
            s += "✠ \(proper.title.strippingEm)\n"
            s += "  \(proper.englishTitle)\n"
            s += "  \(rite.short)\n"
        } else {
            s += "✠ Ordo Missæ\n"
            s += "  \(rite.short)\n"
        }
        s += "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━\n\n"

        for item in fullMassItems() {
            switch item {
            case .ordinary(let title, let english, let lines):
                s += "══ \(title.uppercased())"
                if let english { s += " · \(english)" }
                s += " ══\n\n"
                for line in lines {
                    s += "\(line.lat)\n"
                    s += "\(line.eng)\n\n"
                }
            case .properText(let label, let lat, let eng, let ref):
                s += "┌ \(label.uppercased())\n"
                if let ref, !ref.isEmpty { s += "│ \(ref)\n" }
                s += "│\n"
                for line in lat.components(separatedBy: "\n") where !line.isEmpty {
                    s += "│  \(line)\n"
                }
                s += "│\n"
                for line in eng.components(separatedBy: "\n") where !line.isEmpty {
                    s += "│  \(line)\n"
                }
                s += "└─────\n\n"
            }
        }

        s += "— Introibo (app.introibo) —"
        return s
    }

    private func fullMassHTML() -> String {
        let sections = fullMassItems().map { item -> (label: String, lat: String, eng: String, ref: String?) in
            switch item {
            case .ordinary(let title, let english, let lines):
                let label = english.map { "\(title)  ·  \($0)" } ?? title
                return (label: label,
                        lat: lines.map { $0.lat }.joined(separator: "\n"),
                        eng: lines.map { $0.eng }.joined(separator: "\n"),
                        ref: nil)
            case .properText(let label, let lat, let eng, let ref):
                return (label: label, lat: lat, eng: eng, ref: ref)
            }
        }
        let t = massShareTitle
        return MassHTMLExporter.massHTML(title: t.latin, englishTitle: t.english, sections: sections)
    }

    // MARK: - Ordinary-only fallback

    private var ordinaryOnly: some View {
        ForEach(MassPlan.ordinaryOnly()) { section in
            ordinarySectionBlock(section)
        }
    }

    // MARK: - Ordinary section by slug

    @ViewBuilder
    private func ordinarySection(_ slug: String) -> some View {
        if let section = store.missal.first(where: { $0.slug == slug }) {
            ordinarySectionBlock(section)
        }
    }

    private func ordinarySectionBlock(_ section: MissalSection) -> some View {
        VStack(alignment: .leading, spacing: 12) {
            if let label = section.label {
                HStack(spacing: 10) {
                    Rectangle().fill(Color.goldLeaf.opacity(0.4)).frame(height: 0.5)
                    Text(label)
                        .smallLabel(color: Color.sanctuaryRed)
                        .lineLimit(2)
                    .minimumScaleFactor(0.7)
                    Rectangle().fill(Color.goldLeaf.opacity(0.4)).frame(height: 0.5)
                }
            }
            VStack(alignment: .leading, spacing: 2) {
                Text(section.title)
                    .appFont(.titleL)
                    .italic()
                    .foregroundStyle(Color.primaryText)
                if let english = section.english {
                    Text(english)
                        .appFont(.captionSm)
                        .italic()
                        .foregroundStyle(Color.secondaryText)
                }
            }
            VStack(alignment: .leading, spacing: 16) {
                ForEach(Array(section.body.enumerated()), id: \.offset) { _, line in
                    VStack(alignment: .leading, spacing: 4) {
                        if let rubric = line.rubric {
                            Text(rubric)
                                .appFont(.captionSm)
                                .italic()
                                .foregroundStyle(Color.sanctuaryRed)
                        }
                        BilingualLine(lat: line.lat, eng: line.eng, sideBySide: true)
                    }
                }
            }
            .padding(.top, 4)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    // MARK: - Proper sections

    private func properSection(_ latin: String, subtitle: String, text: ProperText) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack(spacing: 10) {
                Rectangle().fill(Color.sanctuaryRed.opacity(0.5)).frame(height: 1)
                Text(sectionLabel(latin, subtitle))
                    .smallLabel(color: Color.sanctuaryRed)
                    .lineLimit(2)
                    .minimumScaleFactor(0.7)
                    .layoutPriority(1)
                Rectangle().fill(Color.sanctuaryRed.opacity(0.5)).frame(height: 1)
            }
            BilingualLine(lat: text.lat, eng: text.eng, sideBySide: true)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.vertical, 4)
        .padding(.leading, 4)
        .overlay(
            Rectangle()
                .fill(Color.sanctuaryRed.opacity(0.15))
                .frame(width: 2)
            , alignment: .leading
        )
    }

    /// A commemoration or other second prayer, under the Collect, Secret or Postcommunion.
    private func addedPrayerSection(_ prayer: AddedPrayer) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(oneLine(MassPartName.heading(prayer)))
                .smallLabel(color: Color.sanctuaryRed)
            ForEach(Array(MassPartName.underHeading(prayer).enumerated()), id: \.offset) { _, line in
                Text(oneLine(line))
                    .appFont(.captionSm)
                    .italic()
                    .foregroundStyle(Color.secondaryText)
            }
            BilingualLine(lat: prayer.text.lat, eng: prayer.text.eng, sideBySide: true)
                .padding(.top, 4)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.vertical, 4)
        .padding(.leading, 4)
        .overlay(
            Rectangle()
                .fill(Color.sanctuaryRed.opacity(0.15))
                .frame(width: 2)
            , alignment: .leading
        )
    }

    private func oneLine(_ t: (lat: String, eng: String)) -> String {
        switch mode {
        case .latinOnly: return t.lat
        case .vernacular: return t.eng
        case .both: return "\(t.lat) · \(t.eng)"
        }
    }

    private func readingSection(_ latin: String, subtitle: String, reading: ProperReading) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack(spacing: 10) {
                Rectangle().fill(Color.sanctuaryRed.opacity(0.5)).frame(height: 1)
                Text(sectionLabel(latin, subtitle))
                    .smallLabel(color: Color.sanctuaryRed)
                    .lineLimit(2)
                    .minimumScaleFactor(0.7)
                    .layoutPriority(1)
                Rectangle().fill(Color.sanctuaryRed.opacity(0.5)).frame(height: 1)
            }
            if !reading.ref.isEmpty {
                Text(reading.ref)
                    .appFont(.captionSm)
                    .foregroundStyle(Color.goldLeaf)
            }
            BilingualLine(lat: reading.lat, eng: reading.eng, sideBySide: true)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.vertical, 4)
        .padding(.leading, 4)
        .overlay(
            Rectangle()
                .fill(Color.sanctuaryRed.opacity(0.15))
                .frame(width: 2)
            , alignment: .leading
        )
    }
}

#Preview { MissalView() }
