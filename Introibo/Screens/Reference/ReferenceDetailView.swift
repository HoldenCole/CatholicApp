import SwiftUI

// Detail sheet for a single reference entry. Shows a dark walnut header
// with category label, Latin + English titles, then sections for summary
// (with drop cap), history, practice, notes, and scripture (if present).

struct ReferenceDetailView: View {
    let entry: ReferenceEntry
    /// Deep-link scroll anchor. Reference/calendar index as whole documents
    /// (extractor emits position nil), so this is always nil today; accepted for
    /// a uniform detail-view signature and no-ops. Mirrors SearchExtractors.
    var initialAnchor: String? = nil
    @Environment(\.dismiss) private var dismiss
    @AppStorage(SettingsKey.language) private var languageRaw = LanguageMode.both.rawValue
    private var langMode: LanguageMode { LanguageMode(rawValue: languageRaw) ?? .both }
    @AppStorage(SettingsKey.theme) private var themeRaw = AppTheme.parchment.rawValue

    /// This entry's own deep-link target. Calendar entries (cat == "Calendarium")
    /// resolve as .calendar, all others as .reference — matching SearchExtractors
    /// and the LinkScanners reference scanner.
    private var ownTarget: DeepLinkTarget {
        DeepLinkTarget(type: entry.cat == "Calendarium" ? .calendar : .reference, id: entry.slug, position: nil)
    }

    var body: some View {
        NavigationStack {
            GeometryReader { geo in
                ScrollView(.vertical, showsIndicators: true) {
                    VStack(spacing: 0) {
                        header
                        VStack(alignment: .leading, spacing: 22) {
                            dropCapParagraph(entry.summary)
                            if let history = entry.history { section("Historia", body: history) }
                            if let practice = entry.practice { section("Praxis", body: practice) }
                            if let notes = entry.notes { section("Notandum", body: notes) }
                            if let scripture = entry.scripture { scriptureBlock(scripture) }
                            RelatedLinksSection(related: entry.related)
                            ReferencedBySection(sources: ContentStore.shared.linkGraph.referencedBy(ownTarget))
                        }
                        .padding(.horizontal, 28)
                        .padding(.vertical, 24)
                    }
                    .frame(width: geo.size.width)
                }
            }
            .background(Color.pageBackground.ignoresSafeArea())
            .toolbar {
                ToolbarItem(placement: .navigationBarLeading) {
                    Button(ContentStore.shared.uiString("common.done", "Done")) { dismiss() }
                        .foregroundStyle(Color.sanctuaryRed)
                }
            }
        }
    }

    private var header: some View {
        VStack(spacing: 8) {
            Text("✠  \(entry.cat)  ✠")
                .smallLabel(color: Color.goldLeaf)
                .padding(.top, 28)
            Text(entry.title)
                .appFont(.pageTitle)
                .foregroundStyle(Color.ivory)
                .multilineTextAlignment(.center)
            if let latin = entry.latin, langMode != .vernacular {
                Text(latin)
                    .appFont(.caption)
                    .italic()
                    .foregroundStyle(Color.muted)
                    .textCase(.uppercase)
                    .tracking(2.5)
            }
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

    private func dropCapParagraph(_ text: String) -> some View {
        // Through the inline-link parser, as every other detail view: a
        // `<link>` (Penance → Act of Contrition) is a tappable link, and a
        // link-free body reads exactly as `strippingEm`.
        return Text(ContextualLink.attributed(text))
            .appFont(.body)
            .foregroundStyle(Color.primaryText)
            .lineSpacing(4)
            .frame(maxWidth: .infinity, alignment: .leading)
    }

    private func section(_ title: String, body: String) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(title)
                .smallLabel(color: Color.sanctuaryRed)
            Text(ContextualLink.attributed(body))
                .appFont(.bodySm)
                .foregroundStyle(Color.secondaryText)
                .lineSpacing(3)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private func scriptureBlock(_ s: ReferenceEntry.Scripture) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            // Latin label, like Historia / Praxis / Notandum above.
            Text("Scriptura")
                .smallLabel(color: Color.sanctuaryRed)
            Text(s.ref)
                .appFont(.captionSm)
                .foregroundStyle(Color.goldLeaf)
            BilingualLine(lat: s.lat, eng: s.eng)
        }
        .padding(14)
        .frame(maxWidth: .infinity, alignment: .leading)
        .overlay(Rectangle().stroke(Color.frameLine, lineWidth: 0.5))
    }
}
