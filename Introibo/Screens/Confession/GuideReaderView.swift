import SwiftUI

// Reader for a single guided confession path (Liber I or Liber II).
// Shows the guide's name + title, subtitle (if any), then each step
// with Roman lower-case numeral, title, Latin phase, and body text.

struct GuideReaderView: View {
    let guide: ConfessionGuide
    @Environment(\.dismiss) private var dismiss
    @AppStorage(SettingsKey.theme) private var themeRaw = AppTheme.parchment.rawValue

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 0) {
                    header
                    VStack(alignment: .leading, spacing: 24) {
                        if let sub = guide.subtitle {
                            Text(sub)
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
                        ForEach(Array(guide.steps.enumerated()), id: \.offset) { _, step in
                            stepBlock(step)
                        }
                        if let prayer = guide.prayer {
                            prayerBlock(prayer)
                        }
                    }
                    .padding(.horizontal, 28)
                    .padding(.vertical, 24)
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
            Text("✠  \(guide.name)  ✠")
                .smallLabel(color: Color.goldLeaf)
                .padding(.top, 28)
            Text(guide.title)
                .appFont(.pageTitle)
                .foregroundStyle(Color.ivory)
                .multilineTextAlignment(.center)
            Text("Sacraméntum Pæniténtiæ")
                .appFont(.caption)
                .italic()
                .foregroundStyle(Color.muted)
                .textCase(.uppercase)
                .tracking(2.5)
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

    private func prayerBlock(_ prayer: ConfessionGuide.GuidePrayer) -> some View {
        VStack(alignment: .leading, spacing: 10) {
            Text(prayer.label)
                .smallLabel(color: Color.sanctuaryRed)
            Text(prayer.text)
                .appFont(.bodyIt)
                .foregroundStyle(Color.primaryText)
                .lineSpacing(4)
            if let attribution = prayer.attribution {
                Text(attribution)
                    .appFont(.captionSm)
                    .italic()
                    .foregroundStyle(Color.tertiaryText)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.top, 12)
    }

    private func stepBlock(_ step: ConfessionGuide.Step) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack(alignment: .firstTextBaseline, spacing: 12) {
                Text(step.num)
                    .appFont(.titleL)
                    .italic()
                    .foregroundStyle(Color.sanctuaryRed)
                    .frame(width: 44, alignment: .leading)
                VStack(alignment: .leading, spacing: 2) {
                    Text(step.title)
                        .appFont(.titleM)
                        .italic()
                        .foregroundStyle(Color.primaryText)
                    if let latin = step.latin {
                        Text(latin)
                            .appFont(.captionSm)
                            .italic()
                            .foregroundStyle(Color.secondaryText)
                    }
                }
            }
            Text(step.body)
                .appFont(.bodySm)
                .foregroundStyle(Color.secondaryText)
                .lineSpacing(3)
                .padding(.leading, 56)
        }
        .padding(.vertical, 4)
    }
}
