import SwiftUI

struct HourView: View {
    let hour: Hour
    /// Deep-link scroll anchor: "part:<index>" into `hour.parts`, matching the
    /// office extractor. nil = no scroll. Mirrors SearchExtractors.hours.
    var initialAnchor: String? = nil
    @Environment(\.dismiss) private var dismiss
    @AppStorage(SettingsKey.theme) private var themeRaw = AppTheme.parchment.rawValue
    @AppStorage(SettingsKey.language) private var languageRaw = LanguageMode.both.rawValue
    @AppStorage(SettingsKey.fontSize) private var fontScale = FontSizeScale.defaultValue
    @State private var showNotification = false
    @State private var showAddToRule = false
    @State private var hasNotification = false

    /// The antiphon repeated after the last psalm of each run, by part index.
    private var antiphonRepeats: [Int: AntiphonPlacement.Repeat] { AntiphonPlacement.repeats(hour.parts) }

    private func refreshNotificationState() {
        hasNotification = NotificationStore.schedule(for: "office.\(hour.slug)")?.isEnabled ?? false
    }

    var body: some View {
        NavigationStack {
            GeometryReader { geo in
                ScrollViewReader { proxy in
                    ScrollView(.vertical, showsIndicators: true) {
                        VStack(alignment: .leading, spacing: 0) {
                            header
                                .frame(width: geo.size.width)
                            VStack(alignment: .leading, spacing: 22) {
                                intro
                                ForEach(Array(hour.parts.enumerated()), id: \.offset) { offset, part in
                                    VStack(alignment: .leading, spacing: 14) {
                                        partView(part)
                                        // The antiphon said again, whole, after the last psalm it covers.
                                        if let rep = antiphonRepeats[offset] {
                                            antiphonRepeatBlock(lat: rep.lat, eng: rep.eng)
                                        }
                                    }
                                    .id("part:\(offset)")
                                }
                                RelatedLinksSection(related: hour.related)
                                ReferencedBySection(sources: ContentStore.shared.linkGraph.referencedBy(
                                    DeepLinkTarget(type: .office, id: hour.slug, position: nil)
                                ))
                            }
                            .padding(.vertical, 24)
                            // Concrete column width = viewport minus the 20pt
                            // gutters. Giving the parts column an EXPLICIT width
                            // (not maxWidth:.infinity) forces every BilingualLine
                            // HStack to receive a bounded proposal and wrap, so a
                            // long Matins lesson can never widen the column and
                            // centre-clip the whole hour.
                            .frame(width: max(geo.size.width - 40, 0), alignment: .leading)
                            .padding(.horizontal, 20)
                        }
                    }
                    .onAppear { scrollToAnchor(proxy) }
                }
            }
            .background(Color.pageBackground.ignoresSafeArea())
            .toolbar {
                ToolbarItem(placement: .navigationBarLeading) {
                    Button(ContentStore.shared.uiString("common.done", "Done")) { dismiss() }
                        .foregroundStyle(Color.sanctuaryRed)
                }
                ToolbarItem(placement: .navigationBarTrailing) {
                    HStack(spacing: 16) {
                        Button { showAddToRule = true } label: {
                            Image(systemName: isInRule ? "bookmark.fill" : "bookmark")
                                .foregroundStyle(Color.sanctuaryRed)
                        }
                        Button { showNotification = true } label: {
                            Image(systemName: hasNotification ? "bell.fill" : "bell")
                                .foregroundStyle(Color.sanctuaryRed)
                        }
                    }
                }
            }
            // Presented from the navigation content, not the toolbar item:
            // a .sheet attached inside ToolbarContent is silently dropped.
            .sheet(isPresented: $showNotification, onDismiss: refreshNotificationState) {
                NotificationScheduleSheet(
                    scheduleId: "office.\(hour.slug)",
                    title: hour.name,
                    subtitle: "\(hour.eng) — \(hour.time)"
                )
            }
            .onAppear(perform: refreshNotificationState)
            .confirmationDialog(ContentStore.shared.uiString("office.add_to_rule", "Add to Prayer Rule"), isPresented: $showAddToRule) {
                Button(ContentStore.shared.uiString("common.morning", "Morning")) { addToRule("morning") }
                Button(ContentStore.shared.uiString("common.midday", "Midday")) { addToRule("midday") }
                Button(ContentStore.shared.uiString("common.evening", "Evening")) { addToRule("evening") }
                if isInRule {
                    Button(ContentStore.shared.uiString("office.remove_from_rule", "Remove from Rule"), role: .destructive) { removeFromRule() }
                }
                Button(ContentStore.shared.uiString("common.cancel", "Cancel"), role: .cancel) { }
            } message: {
                Text(ContentStore.shared.uiString("office.add_to_rule_msg", "Add {0} to your prayer rule").replacingOccurrences(of: "{0}", with: "\(hour.eng)"))
            }
        }
    }

    /// Scrolls to the deep-link anchor ("part:<index>") on appear. The index
    /// matches the position into `hour.parts` produced by the office extractor;
    /// scrollTo to a missing id is a safe no-op.
    private func scrollToAnchor(_ proxy: ScrollViewProxy) {
        guard let anchor = initialAnchor else { return }
        proxy.scrollTo(anchor, anchor: .top)
    }

    private var ruleSlug: String { "office-\(hour.slug)" }

    private var isInRule: Bool {
        let rule = UserProgress.prayerRule()
        return rule.allSlugs.contains(ruleSlug)
    }

    private func addToRule(_ period: String) {
        UserProgress.addToRule(ruleSlug, period: period)
    }

    private func removeFromRule() {
        UserProgress.removeFromRule(ruleSlug)
    }

    private var header: some View {
        VStack(spacing: 8) {
            Text("✠  Hora \(romanOrder())  ✠")
                .smallLabel(color: Color.goldLeaf)
                .padding(.top, 28)
            Text(hour.name)
                .appFont(.pageTitle)
                .foregroundStyle(Color.ivory)
            Text(hour.eng)
                .appFont(.caption)
                .italic()
                .foregroundStyle(Color.muted)
                .textCase(.uppercase)
                .tracking(2.5)
            Text(hour.time)
                .appFont(.captionSm)
                .italic()
                .foregroundStyle(Color.muted)
                .padding(.top, 2)
            Rectangle()
                .fill(Color.goldLeaf.opacity(0.4))
                .frame(width: 60, height: 0.5)
                .padding(.vertical, 14)
        }
        .frame(maxWidth: .infinity)
        .background(
            LinearGradient(colors: [Color.walnut, Color.walnutHi], startPoint: .top, endPoint: .bottom)
        )
    }

    private func romanOrder() -> String {
        let numerals = ["","I","II","III","IV","V","VI","VII","VIII"]
        return hour.order < numerals.count ? numerals[hour.order] : "\(hour.order)"
    }

    private var intro: some View {
        Text(hour.intro)
            .appFont(.bodyIt)
            .foregroundStyle(Color.secondaryText)
            .lineSpacing(4)
            .padding(.leading, 14)
            .frame(maxWidth: .infinity, alignment: .leading)
            .overlay(
                Rectangle()
                    .fill(Color.sanctuaryRed.opacity(0.4))
                    .frame(width: 1)
                , alignment: .leading
            )
    }

    @ViewBuilder
    private func partView(_ p: Hour.Part) -> some View {
        switch p.type {
        case "vr":        vrBlock(p)
        case "hymn":      hymnBlock(p)
        case "antiphon":  simpleBlock(p.antiphonIntoned == true ? AntiphonPlacement.intonedPart(p) : p, labelFallback: "Antíphona")
        case "psalm":     psalmBlock(p)
        case "capitulum": capitulumBlock(p)
        case "canticle":  psalmBlock(p)
        case "pater":     pateInlineBlock(p)
        case "collect":   simpleBlock(p, labelFallback: "Collécta")
        case "closing":   simpleBlock(p, labelFallback: "Conclúsio")
        case "confiteor": confiteorBlock(p)
        case "responsory": responsoryBlock(p)
        case "marian":    marianBlock(p)
        case "heading":   headingBlock(p)
        case "reading":   readingBlock(p)
        case "lectio":    readingBlock(p)
        case "preces":    precesBlock(p)
        case "invitatory": invitatoryBlock(p)
        case "responsory_breve": responsoryBreveBlock(p)
        case "text":      textBlock(p)
        case "rubric":    rubricBlock(p)
        case "suppressed": EmptyView()
        default: EmptyView()
        }
    }

    private func vrBlock(_ p: Hour.Part) -> some View {
        let m = VersicleMarks.of(p)
        return VStack(alignment: .leading, spacing: 6) {
            Text(OfficeLabels.display(p.label) ?? "Versus")
                .smallLabel(color: Color.sanctuaryRed)
            if let lat = m.lat, let eng = m.eng {
                BilingualLine(lat: lat, eng: eng, sideBySide: true)
            }
            if let latR = m.latR, let engR = m.engR {
                BilingualLine(lat: latR, eng: engR, sideBySide: true)
                    .padding(.top, 4)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private func hymnBlock(_ p: Hour.Part) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            HStack(spacing: 10) {
                Rectangle().fill(Color.goldLeaf.opacity(0.4)).frame(height: 0.5)
                Text(OfficeLabels.display(p.label) ?? "Hymnus")
                    .smallLabel(color: Color.sanctuaryRed)
                    .lineLimit(2)
                    .minimumScaleFactor(0.7)
                    .layoutPriority(1)
                Rectangle().fill(Color.goldLeaf.opacity(0.4)).frame(height: 0.5)
            }
            if let title = p.title {
                Text(title)
                    .appFont(.titleM)
                    .italic()
                    .foregroundStyle(Color.primaryText)
            }
            if let lat = p.lat, let eng = p.eng {
                let stanzas = OfficeLines.stanzas(lat, eng)
                VStack(alignment: .leading, spacing: 14) {
                    ForEach(0..<stanzas.count, id: \.self) { i in
                        let pair = stanzas[i]
                        // DO's "!" line inside a hymn is a rubric ("the following stanza is said kneeling")
                        if pair.0.hasPrefix("!") {
                            rubricBlock(stanzaRubric(pair.0, pair.1))
                        } else {
                            BilingualLine(lat: pair.0, eng: pair.1, sideBySide: true)
                        }
                    }
                }
            }
        }
    }

    /// A hymn's "!" stanza as a rubric part.
    private func stanzaRubric(_ lat: String, _ eng: String) -> Hour.Part {
        var r = Hour.Part(type: "rubric")
        r.lat = String(lat.dropFirst()).trimmingCharacters(in: .whitespaces)
        let e = (eng.hasPrefix("!") ? String(eng.dropFirst()) : eng).trimmingCharacters(in: .whitespaces)
        r.eng = e.isEmpty ? nil : e
        return r
    }

    private func simpleBlock(_ p: Hour.Part, labelFallback: String) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(OfficeLabels.display(p.label) ?? labelFallback)
                .smallLabel(color: Color.sanctuaryRed)
            if let ref = p.ref {
                Text(ref)
                    .appFont(.captionSm)
                    .foregroundStyle(Color.goldLeaf)
            }
            if let lat = p.lat, let eng = p.eng {
                BilingualLine(lat: lat, eng: eng, sideBySide: true)
            } else {
                if let lat = p.lat {
                    Text(lat.strippingEm).appFont(.body).foregroundStyle(Color.primaryText).lineSpacing(3)
                }
                if let eng = p.eng {
                    Text(eng.strippingEm).appFont(.bodySm).italic().foregroundStyle(Color.secondaryText).lineSpacing(2)
                }
            }
        }
    }

    /// Running text with an optional label (the Monastic Breviary's prayers and paragraphs).
    private func textBlock(_ p: Hour.Part) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            if let label = p.label {
                Text(OfficeLabels.display(label) ?? label)
                    .smallLabel(color: Color.sanctuaryRed)
            }
            if let lat = p.lat {
                BilingualLine(lat: lat, eng: p.eng ?? "", sideBySide: true)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    /// A rubric: the book's instruction in red, its vernacular beneath.
    private func rubricBlock(_ p: Hour.Part) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            if let lat = p.lat {
                Text(lat).appFont(.captionSm).italic().foregroundStyle(Color.sanctuaryRed)
            }
            if let eng = p.eng, !eng.isEmpty, eng != p.lat {   // "": DO prints none beside it
                Text(eng).appFont(.captionSm).italic().foregroundStyle(Color.secondaryText)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    /// "Ant." and the whole antiphon, printed after the last psalm it covers.
    private func antiphonRepeatBlock(lat: String, eng: String?) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            Text("Ant.")
                .smallLabel(color: Color.sanctuaryRed)
            BilingualLine(lat: lat, eng: eng ?? "", sideBySide: true)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private func psalmBlock(_ p: Hour.Part) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            if let antLat = p.antiphonLat, !antLat.isEmpty {
                // Intoned only (older books, below double rank): the incipit up to the asterisk.
                let intoned = p.antiphonIntoned == true
                Text("Ant.")
                    .smallLabel(color: Color.sanctuaryRed)
                BilingualLine(
                    lat: intoned ? AntiphonPlacement.intoned(antLat) : antLat,
                    eng: intoned ? AntiphonPlacement.intoned(p.antiphonEng ?? "") : (p.antiphonEng ?? ""),
                    sideBySide: true
                )
                .padding(.bottom, 4)
            }
            HStack(spacing: 10) {
                Rectangle().fill(Color.goldLeaf.opacity(0.4)).frame(height: 0.5)
                Text(OfficeLabels.display(p.label) ?? "Psalmus")
                    .smallLabel(color: Color.sanctuaryRed)
                    .lineLimit(2)
                    .minimumScaleFactor(0.7)
                    .layoutPriority(1)
                if let ref = p.ref {
                    Text(ref)
                        .appFont(.captionSm)
                        .foregroundStyle(Color.goldLeaf)
                        .lineLimit(1)
                        .minimumScaleFactor(0.7)
                        .layoutPriority(1)
                }
                Rectangle().fill(Color.goldLeaf.opacity(0.4)).frame(height: 0.5)
            }
            if let verses = p.verses {
                VStack(alignment: .leading, spacing: 12) {
                    ForEach(Array(verses.enumerated()), id: \.offset) { _, v in
                        BilingualLine(lat: v.lat, eng: v.eng, sideBySide: true)
                    }
                }
            }
        }
    }

    private func pateInlineBlock(_ p: Hour.Part) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(OfficeLabels.display(p.label) ?? "Pater Noster")
                .smallLabel(color: Color.sanctuaryRed)
            if let lat = p.lat, let eng = p.eng {
                let latParts = lat.components(separatedBy: "\n\n")
                let engParts = eng.components(separatedBy: "\n\n")
                let count = max(latParts.count, engParts.count)
                VStack(alignment: .leading, spacing: 12) {
                    ForEach(0..<count, id: \.self) { i in
                        BilingualLine(
                            lat: i < latParts.count ? latParts[i] : "",
                            eng: i < engParts.count ? engParts[i] : "",
                            sideBySide: true
                        )
                    }
                }
            }
        }
    }

    private func confiteorBlock(_ p: Hour.Part) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(OfficeLabels.display(p.label) ?? "Confíteor")
                .smallLabel(color: Color.sanctuaryRed)
            if let lat = p.lat, let eng = p.eng {
                let latParts = lat.components(separatedBy: "\n\n")
                let engParts = eng.components(separatedBy: "\n\n")
                let count = max(latParts.count, engParts.count)
                VStack(alignment: .leading, spacing: 12) {
                    ForEach(0..<count, id: \.self) { i in
                        BilingualLine(
                            lat: i < latParts.count ? latParts[i] : "",
                            eng: i < engParts.count ? engParts[i] : "",
                            sideBySide: true
                        )
                    }
                }
            }
        }
    }

    private func responsoryBlock(_ p: Hour.Part) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(OfficeLabels.display(p.label) ?? "Respons\u{00f3}rium")
                .smallLabel(color: Color.sanctuaryRed)
            if let ref = p.ref {
                Text(ref).appFont(.captionSm).foregroundStyle(Color.goldLeaf)
            }
            // Full Matins responsory (v1/r1/v2/r2 fields)
            if p.v1Lat != nil {
                if let lat = p.v1Lat, let eng = p.v1Eng {
                    responsoryLine(lat: lat, eng: eng, indent: false)
                }
                if let lat = p.r1Lat, let eng = p.r1Eng {
                    responsoryLine(lat: lat, eng: eng, indent: true)
                        .padding(.top, 4)
                }
                if let lat = p.v2Lat, let eng = p.v2Eng {
                    responsoryLine(lat: lat, eng: eng, indent: true)
                        .padding(.top, 6)
                }
                if let lat = p.r2Lat, let eng = p.r2Eng {
                    responsoryLine(lat: lat, eng: eng, indent: false)
                        .padding(.top, 4)
                }
            }
            // Short / Breve responsory (lat/eng inline with R./V. lines), paired by
            // their ℟./℣. marks so a line the translation breaks in two cannot shift the rest
            else if let lat = p.lat, let eng = p.eng {
                let lines = OfficeLines.responsory(lat, eng)
                VStack(alignment: .leading, spacing: 6) {
                    ForEach(0..<lines.count, id: \.self) { i in
                        responsoryLine(
                            lat: lines[i].0,
                            eng: lines[i].1,
                            indent: lines[i].0.hasPrefix("\u{2123}") || lines[i].0.hasPrefix("V.")
                        )
                    }
                }
            }
        }
    }

    /// Renders a single responsory line with optional indentation for versicles.
    private func responsoryLine(lat: String, eng: String, indent: Bool) -> some View {
        BilingualLine(lat: lat, eng: eng, sideBySide: true)
            .padding(.leading, indent ? 16 : 0)
    }

    /// Dedicated capitulum (short chapter) rendering with scripture reference
    /// displayed in italic below the label.
    private func capitulumBlock(_ p: Hour.Part) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(OfficeLabels.display(p.label) ?? "Cap\u{00ed}tulum")
                .smallLabel(color: Color.sanctuaryRed)
            if let ref = p.ref {
                Text(ref)
                    .appFont(.captionSm)
                    .italic()
                    .foregroundStyle(Color.goldLeaf)
            }
            if let lat = p.lat, let eng = p.eng {
                BilingualLine(lat: lat, eng: eng, sideBySide: true)
            } else {
                if let lat = p.lat {
                    Text(lat.strippingEm).appFont(.body).foregroundStyle(Color.primaryText).lineSpacing(3)
                }
                if let eng = p.eng {
                    Text(eng.strippingEm).appFont(.bodySm).italic().foregroundStyle(Color.secondaryText).lineSpacing(2)
                }
            }
        }
    }

    /// Preces Feriales rendering. Handles three sub-formats produced by the
    /// assembler: simple lat/eng text (Kyrie, Pater Noster, Psalm), and
    /// verse-based intercession versicles.
    private func precesBlock(_ p: Hour.Part) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(OfficeLabels.display(p.label) ?? "Preces")
                .smallLabel(color: Color.sanctuaryRed)
            if let verses = p.verses {
                // Versicle-based preces (intercessions, concluding versicles)
                VStack(alignment: .leading, spacing: 10) {
                    ForEach(Array(verses.enumerated()), id: \.offset) { _, v in
                        BilingualLine(lat: v.lat, eng: v.eng, sideBySide: true)
                    }
                }
            } else if let lat = p.lat, let eng = p.eng {
                // Prose preces (Kyrie, Pater Noster, Psalm text)
                let latParts = lat.components(separatedBy: "\n")
                let engParts = eng.components(separatedBy: "\n")
                let count = max(latParts.count, engParts.count)
                VStack(alignment: .leading, spacing: 4) {
                    ForEach(0..<count, id: \.self) { i in
                        let latLine = i < latParts.count ? latParts[i] : ""
                        let engLine = i < engParts.count ? engParts[i] : ""
                        if !latLine.isEmpty || !engLine.isEmpty {
                            BilingualLine(lat: latLine, eng: engLine, sideBySide: true)
                        }
                    }
                }
            }
        }
    }

    /// Invitatory rendering: antiphon + Psalm 94 with the invitatory antiphon
    /// woven between psalm sections. Falls back to simpleBlock if the part
    /// lacks the expected structure.
    private func invitatoryBlock(_ p: Hour.Part) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(OfficeLabels.display(p.label) ?? "Invitatorium")
                .smallLabel(color: Color.sanctuaryRed)
            if let lat = p.lat, let eng = p.eng {
                BilingualLine(lat: lat, eng: eng, sideBySide: true)
                    .padding(.leading, 10)
            }
            if let verses = p.verses {
                VStack(alignment: .leading, spacing: 12) {
                    ForEach(Array(verses.enumerated()), id: \.offset) { _, v in
                        BilingualLine(lat: v.lat, eng: v.eng, sideBySide: true)
                    }
                }
            }
        }
    }

    /// Short responsory (responsory_breve) at small hours. Compact R/V format
    /// with indented versicles.
    private func responsoryBreveBlock(_ p: Hour.Part) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(OfficeLabels.display(p.label) ?? "Resp. Breve")
                .smallLabel(color: Color.sanctuaryRed)
            if let lat = p.lat, let eng = p.eng {
                let lines = OfficeLines.responsory(lat, eng)
                VStack(alignment: .leading, spacing: 6) {
                    ForEach(0..<lines.count, id: \.self) { i in
                        BilingualLine(lat: lines[i].0, eng: lines[i].1, sideBySide: true)
                            .padding(.leading, lines[i].0.hasPrefix("\u{2123}") || lines[i].0.hasPrefix("V.") ? 16 : 0)
                    }
                }
            }
        }
    }

    private func marianBlock(_ p: Hour.Part) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            HStack(spacing: 10) {
                Rectangle().fill(Color.goldLeaf.opacity(0.4)).frame(height: 0.5)
                Text(p.title ?? "Antíphona Mariana")
                    .smallLabel(color: Color.sanctuaryRed)
                    .lineLimit(1)
                if let season = p.season {
                    Text("(\(season))")
                        .appFont(.captionSm)
                        .italic()
                        .foregroundStyle(Color.tertiaryText)
                }
                Rectangle().fill(Color.goldLeaf.opacity(0.4)).frame(height: 0.5)
            }
            if let lat = p.lat {
                let eng = p.engBody ?? p.eng ?? ""
                BilingualLine(lat: lat, eng: eng, sideBySide: true)
            }
        }
    }

    private func headingBlock(_ p: Hour.Part) -> some View {
        VStack(spacing: 4) {
            HStack(spacing: 10) {
                Rectangle().fill(Color.sanctuaryRed.opacity(0.3)).frame(height: 0.5)
                // wraps: a heading may be a long rubric, never truncated
                Text(OfficeLabels.display(p.label) ?? "")
                    .appFont(.titleM)
                    .italic()
                    .foregroundStyle(Color.sanctuaryRed)
                    .multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
                    .layoutPriority(1)
                Rectangle().fill(Color.sanctuaryRed.opacity(0.3)).frame(height: 0.5)
            }
            // The commemorated office's name ("S. Bibiánæ Vírginis et Mártyris")
            if let title = p.title, !title.trimmingCharacters(in: .whitespaces).isEmpty {
                Text(title)
                    .appFont(.bodyIt)
                    .foregroundStyle(Color.sanctuaryRed)
                    .multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
                    .frame(maxWidth: .infinity)
            }
        }
        .padding(.top, 10)
    }

    private func readingBlock(_ p: Hour.Part) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(OfficeLabels.display(p.label) ?? "Léctio")
                .smallLabel(color: Color.goldLeaf)
            if let ref = p.ref {
                Text(ref)
                    .appFont(.captionSm)
                    .foregroundStyle(Color.goldLeaf)
            }
            if let lat = p.lat, let eng = p.eng {
                // Multi-paragraph readings (the Martyrology) pair paragraph
                // with paragraph so the columns stay aligned.
                let latLines = lat.components(separatedBy: "\n")
                let engLines = eng.components(separatedBy: "\n")
                if latLines.count > 1, latLines.count == engLines.count {
                    VStack(alignment: .leading, spacing: 10) {
                        ForEach(Array(zip(latLines, engLines).enumerated()), id: \.offset) { _, pair in
                            BilingualLine(lat: pair.0, eng: pair.1, sideBySide: true)
                        }
                    }
                } else {
                    BilingualLine(lat: lat, eng: eng, sideBySide: true)
                }
            } else {
                if let lat = p.lat {
                    Text(lat.strippingEm).appFont(.body).foregroundStyle(Color.primaryText).lineSpacing(3)
                }
                if let eng = p.eng {
                    Text(eng.strippingEm).appFont(.bodySm).italic().foregroundStyle(Color.secondaryText).lineSpacing(2)
                }
            }
        }
    }
}
