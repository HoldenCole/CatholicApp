import SwiftUI

struct SettingsView: View {
    @AppStorage(SettingsKey.rite) private var riteRaw = MissalRite.rite1962.rawValue
    @AppStorage(SettingsKey.officeForm) private var officeFormRaw = OfficeForm.roman.rawValue
    @AppStorage(SettingsKey.penance) private var penanceRaw = PenanceDiscipline.discipline1962.rawValue
    @AppStorage(SettingsKey.theme) private var themeRaw = AppTheme.parchment.rawValue
    @AppStorage(SettingsKey.language) private var languageRaw = LanguageMode.both.rawValue
    @AppStorage(SettingsKey.fontSize) private var fontScale = FontSizeScale.defaultValue
    @AppStorage(SettingsKey.fontRange) private var fontRangeRaw = FontRange.normal.rawValue
    @AppStorage(SettingsKey.showLeoninePrayers) private var showLeoninePrayers = true
    @AppStorage(SettingsKey.showUpcomingFeasts) private var showUpcomingFeasts = false
    @AppStorage(SettingsKey.primeMartyrology) private var primeMartyrology = true
    @AppStorage(SettingsKey.vernacularLang) private var vernacularRaw = VernacularLanguage.english.rawValue
    @State private var showResetConfirm = false

    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            List {
                riteSection
                officeSection
                leonineSection
                primeSection
                homeSection
                quoteSection
                penanceSection
                languageSection
                vernacularSection
                displaySection
                fontSizeSection
                widgetSection
                tutorialSection
                feedbackSection
                resetSection
                aboutSection
                creditsSection   // always last
            }
            .listStyle(.insetGrouped)
            .scrollContentBackground(.hidden)
            .background(Color.pageBackground.ignoresSafeArea())
            .navigationTitle(ContentStore.shared.uiString("settings.title", "Settings"))
            .navigationBarTitleDisplayMode(.inline)
            // The widget snapshot bakes in the rite and language — rebuild it
            // the moment either changes so the widgets follow immediately.
            .onChange(of: riteRaw) { _, _ in
                DispatchQueue.global(qos: .utility).async { WidgetSnapshotWriter.refresh() }
            }
            .onChange(of: languageRaw) { _, _ in
                DispatchQueue.global(qos: .utility).async { WidgetSnapshotWriter.refresh() }
            }
            .onChange(of: vernacularRaw) { _, _ in
                DispatchQueue.global(qos: .utility).async { WidgetSnapshotWriter.refresh() }
            }
            .toolbar {
                ToolbarItem(placement: .navigationBarTrailing) {
                    Button(ContentStore.shared.uiString("common.done", "Done")) { dismiss() }
                        .foregroundStyle(Color.sanctuaryRed)
                }
            }
        }
    }

    // MARK: - Rite

    private var riteSection: some View {
        Section {
            ForEach(MissalRite.allCases) { r in
                HStack {
                    Text(r.label)
                        .foregroundStyle(Color.primaryText)
                    Spacer()
                    if riteRaw == r.rawValue {
                        Image(systemName: "checkmark")
                            .foregroundStyle(Color.sanctuaryRed)
                    }
                }
                .contentShape(Rectangle())
                .onTapGesture { riteRaw = r.rawValue }
                .listRowBackground(Color.pageBackground)
            }
        } header: {
            Text("Ritus · " + ContentStore.shared.uiString("settings.header.rite", "Missal Rite"))
        } footer: {
            Text(ContentStore.shared.uiString("settings.rite.footer", "Controls the rubrics displayed in the Missal. Most traditional parishes use the 1962 Missal."))
        }
    }

    // MARK: - Divine Office

    private var officeSection: some View {
        Section {
            ForEach(OfficeForm.allCases) { f in
                HStack {
                    Text(f.label)
                        .foregroundStyle(Color.primaryText)
                    Spacer()
                    if officeFormRaw == f.rawValue {
                        Image(systemName: "checkmark")
                            .foregroundStyle(Color.sanctuaryRed)
                    }
                }
                .contentShape(Rectangle())
                .onTapGesture { officeFormRaw = f.rawValue }
                .listRowBackground(Color.pageBackground)
            }
        } header: {
            Text("Officium · " + ContentStore.shared.uiString("settings.header.office", "Divine Office"))
        } footer: {
            Text(ContentStore.shared.uiString("settings.office.footer", "The Monastic Breviary follows the Rule of St Benedict, as printed in 1963, through 2030; outside those dates the Roman Office is shown."))
        }
    }

    // MARK: - Leonine Prayers

    private var leonineSection: some View {
        Section {
            Toggle(isOn: $showLeoninePrayers) {
                VStack(alignment: .leading, spacing: 2) {
                    Text(ContentStore.shared.uiString("settings.leonine.row", "Leonine Prayers"))
                        .foregroundStyle(Color.primaryText)
                    Text(ContentStore.shared.uiString("settings.leonine.sub", "Prayers after Low Mass (Leo XIII, 1884)"))
                        .appFont(.caption)
                        .foregroundStyle(Color.secondaryText)
                }
            }
            .tint(Color.sanctuaryRed)
            .listRowBackground(Color.pageBackground)
        } header: {
            Text("Preces Leoninae · " + ContentStore.shared.uiString("settings.header.leonine", "Leonine Prayers"))
        } footer: {
            Text(ContentStore.shared.uiString("settings.leonine.footer", "The Leonine Prayers were instituted by Leo XIII in 1884 and suppressed by Inter Oecumenici in 1964. Enable for strict 1962 observance; disable for post-1964 practice."))
        }
    }

    // MARK: - Prime

    private var primeSection: some View {
        Section {
            Toggle(isOn: $primeMartyrology) {
                VStack(alignment: .leading, spacing: 2) {
                    Text(ContentStore.shared.uiString("settings.prime.martyrology", "Read the Martyrology at Prime"))
                        .foregroundStyle(Color.primaryText)
                    Text(ContentStore.shared.uiString("settings.prime.martyrology_sub", "The Roman Martyrology for the morrow, with the Luna"))
                        .appFont(.caption)
                        .foregroundStyle(Color.secondaryText)
                }
            }
            .tint(Color.sanctuaryRed)
            .listRowBackground(Color.pageBackground)
        } header: {
            Text("Prima · " + ContentStore.shared.uiString("settings.header.prime", "Prime"))
        } footer: {
            Text(ContentStore.shared.uiString("settings.prime.footer", "Prime's second part (the Chapter Office) opens with the Martyrology. It may be omitted in private recitation; the Pretiósa, the blessing for the day's work and the short lesson are always said."))
        }
    }

    // MARK: - Home screen

    private var homeSection: some View {
        Section {
            Toggle(isOn: $showUpcomingFeasts) {
                VStack(alignment: .leading, spacing: 2) {
                    Text(ContentStore.shared.uiString("settings.home.upcoming", "Show Upcoming Feasts on Home"))
                        .foregroundStyle(Color.primaryText)
                    Text(ContentStore.shared.uiString("settings.home.upcoming_sub", "The next fortnight's feasts, vigils, and Ember days"))
                        .appFont(.caption)
                        .foregroundStyle(Color.secondaryText)
                }
            }
            .tint(Color.sanctuaryRed)
            .listRowBackground(Color.pageBackground)
        } header: {
            Text("Hodie · " + ContentStore.shared.uiString("settings.header.home", "Home Screen"))
        } footer: {
            Text(ContentStore.shared.uiString("settings.home.footer", "The full list always remains available on the Calendar."))
        }
    }

    // MARK: - The quote on the home page

    @AppStorage(SettingsKey.homeQuote) private var homeQuoteRaw = DailyQuote.Choice.psalm.rawValue
    @AppStorage(SettingsKey.homeQuoteOwn) private var homeQuoteOwn = ""

    private var quoteSection: some View {
        Section {
            ForEach(DailyQuote.Choice.allCases) { q in
                HStack {
                    Text(q.label)
                        .foregroundStyle(Color.primaryText)
                    Spacer()
                    if homeQuoteRaw == q.rawValue {
                        Image(systemName: "checkmark")
                            .foregroundStyle(Color.sanctuaryRed)
                    }
                }
                .contentShape(Rectangle())
                .onTapGesture { homeQuoteRaw = q.rawValue }
                .accessibilityElement(children: .combine)
                .accessibilityAddTraits(homeQuoteRaw == q.rawValue ? [.isButton, .isSelected] : .isButton)
                .listRowBackground(Color.pageBackground)
            }
            if homeQuoteRaw == DailyQuote.Choice.own.rawValue {
                TextField(ContentStore.shared.uiString("settings.quote.own_hint", "Write or paste the words here"), text: $homeQuoteOwn, axis: .vertical)
                    .lineLimit(2...)
                    .foregroundStyle(Color.primaryText)
                    .listRowBackground(Color.pageBackground)
            }
        } header: {
            Text(ContentStore.shared.uiString("settings.header.quote", "The Quote on the Home Screen"))
        }
    }

    // MARK: - Penance

    private var penanceSection: some View {
        Section {
            ForEach(PenanceDiscipline.allCases) { d in
                HStack {
                    Text(d.label)
                        .foregroundStyle(Color.primaryText)
                    Spacer()
                    if penanceRaw == d.rawValue {
                        Image(systemName: "checkmark")
                            .foregroundStyle(Color.sanctuaryRed)
                    }
                }
                .contentShape(Rectangle())
                .onTapGesture { penanceRaw = d.rawValue }
                .listRowBackground(Color.pageBackground)
            }
        } header: {
            Text("Paenitentia · " + ContentStore.shared.uiString("settings.header.penance", "Penance Discipline"))
        } footer: {
            Text(ContentStore.shared.uiString("settings.penance.footer", "Determines which fasting and abstinence obligations appear on the Today screen."))
        }
    }

    // MARK: - Language

    private var languageSection: some View {
        Section {
            ForEach(LanguageMode.allCases) { l in
                HStack {
                    Text(l.label)
                        .foregroundStyle(Color.primaryText)
                    Spacer()
                    if languageRaw == l.rawValue {
                        Image(systemName: "checkmark")
                            .foregroundStyle(Color.sanctuaryRed)
                    }
                }
                .contentShape(Rectangle())
                .onTapGesture { languageRaw = l.rawValue }
                .listRowBackground(Color.pageBackground)
            }
        } header: {
            Text("Lingua · " + ContentStore.shared.uiString("settings.header.language", "Language"))
        } footer: {
            Text(ContentStore.shared.uiString("settings.language.footer", "Choose which text to display in prayers, the Missal, and the Divine Office."))
        }
    }

    // MARK: - Vernacular

    private var vernacularSection: some View {
        Section {
            ForEach(VernacularLanguage.selectable) { v in
                HStack {
                    Text(v.displayName)
                        .foregroundStyle(Color.primaryText)
                    Spacer()
                    if vernacularRaw == v.rawValue {
                        Image(systemName: "checkmark")
                            .foregroundStyle(Color.sanctuaryRed)
                    }
                }
                .contentShape(Rectangle())
                .onTapGesture {
                    guard vernacularRaw != v.rawValue else { return }
                    vernacularRaw = v.rawValue
                    ContentStore.shared.applyVernacular(v)
                }
                .listRowBackground(Color.pageBackground)
            }
        } header: {
            Text("Sermo Vulgáris · " + ContentStore.shared.uiString("settings.header.vernacular", "Vernacular"))
        } footer: {
            Text(ContentStore.shared.uiString("settings.vernacular.footer", "Español covers the prayers, the Marian antiphons, the complete Ordinary of the Mass, the feast names of the calendar, the Office hour introductions, and a growing set of seasonal Mass propers; everything not yet covered falls back to English."))
        }
    }

    // MARK: - Display

    private var displaySection: some View {
        Section {
            ForEach(AppTheme.allCases) { t in
                HStack {
                    Text(t.label)
                        .foregroundStyle(Color.primaryText)
                    Spacer()
                    if themeRaw == t.rawValue {
                        Image(systemName: "checkmark")
                            .foregroundStyle(Color.sanctuaryRed)
                    }
                }
                .contentShape(Rectangle())
                .onTapGesture { themeRaw = t.rawValue }
                .listRowBackground(Color.pageBackground)
            }
        } header: {
            Text("Apparitus · " + ContentStore.shared.uiString("settings.header.appearance", "Appearance"))
        } footer: {
            Text(ContentStore.shared.uiString("settings.appearance.footer", "Parchment: warm vellum background. Clean White: modern white with walnut tab bar. Dark: deep walnut for low light."))
        }
    }

    // MARK: - Font Size

    private var currentRange: FontRange {
        FontRange(rawValue: fontRangeRaw) ?? .normal
    }

    private var fontSizeSection: some View {
        Section {
            VStack(spacing: 12) {
                Text("Introibo ad altare Dei")
                    // Slider preview: apply the slider value directly (NOT
                    // .scaledSystem, which would apply it a second time).
                    .font(.system(size: 16 * fontScale, design: .serif))
                    .italic()
                    .foregroundStyle(Color.primaryText)
                    .frame(maxWidth: .infinity)
                HStack {
                    Text("A")
                        .appFont(.scaledSystem(10, design: .serif))
                        .foregroundStyle(Color.tertiaryText)
                    Slider(
                        value: $fontScale,
                        in: currentRange.min...currentRange.max,
                        step: 0.05
                    )
                    .tint(Color.sanctuaryRed)
                    Text("A")
                        .appFont(.scaledSystem(24, design: .serif))
                        .foregroundStyle(Color.tertiaryText)
                }
            }
            .padding(.vertical, 4)
            .listRowBackground(Color.pageBackground)

            HStack {
                ForEach(FontRange.allCases) { r in
                    Button {
                        fontRangeRaw = r.rawValue
                        if fontScale < r.min || fontScale > r.max {
                            fontScale = r.defaultVal
                        }
                    } label: {
                        Text(r.label)
                            .appFont(.captionSm)
                            .foregroundStyle(fontRangeRaw == r.rawValue ? Color.sanctuaryRed : Color.tertiaryText)
                            .padding(.vertical, 8)
                            .frame(maxWidth: .infinity)
                            .background(fontRangeRaw == r.rawValue ? Color.sanctuaryRed.opacity(0.08) : Color.clear)
                            .cornerRadius(6)
                    }
                    .buttonStyle(.plain)
                }
            }
            .listRowBackground(Color.pageBackground)
        } header: {
            Text("Littera · " + ContentStore.shared.uiString("settings.header.text_size", "Text Size"))
        } footer: {
            Text(ContentStore.shared.uiString("settings.text_size.footer", "Choose a scale range, then adjust the slider. Smaller for compact reading, Bigger for accessibility."))
        }
    }

    // MARK: - Widget

    private var widgetSection: some View {
        Section {
            NavigationLink {
                WidgetSettingsView()
            } label: {
                Label(ContentStore.shared.uiString("settings.widget", "Home Screen Widget"), systemImage: "square.grid.2x2")
                    .foregroundStyle(Color.primaryText)
            }
            .listRowBackground(Color.pageBackground)
        } header: {
            Text(ContentStore.shared.uiString("settings.header.widget", "Widget"))
        }
    }

    // MARK: - Tutorial

    @State private var showTutorials = false

    private var tutorialSection: some View {
        Section {
            Button { showTutorials = true } label: {
                HStack {
                    Label(ContentStore.shared.uiString("settings.tutorials", "Tutorials"), systemImage: "questionmark.circle")
                        .foregroundStyle(Color.primaryText)
                    Spacer()
                    Text("\(FeatureTutorial.allCases.count)")
                        .appFont(.captionSm)
                        .foregroundStyle(Color.tertiaryText)
                    Image(systemName: "chevron.right")
                        .appFont(.scaledSystem(12))
                        .foregroundStyle(Color.tertiaryText)
                }
            }
            .buttonStyle(.plain)
            .listRowBackground(Color.pageBackground)
            .sheet(isPresented: $showTutorials) {
                // Close BOTH sheets (tutorials list + Settings) before the
                // tour starts, or the spotlight plays underneath Settings and
                // the user just lands back on this screen.
                TutorialsListView(onStart: { feature in
                    showTutorials = false
                    dismiss()
                    DispatchQueue.main.asyncAfter(deadline: .now() + 0.6) {
                        TutorialManager.shared.startFeatureTutorial(feature)
                    }
                })
            }
        } header: {
            Text(ContentStore.shared.uiString("settings.tutorials", "Tutorials"))
        }
    }

    // MARK: - Feedback

    private var feedbackSection: some View {
        Section {
            Link(destination: URL(string: "mailto:contact@lampstandhq.com?subject=Introibo%20Feedback") ?? URL(string: "mailto:")!) {
                HStack {
                    Label(ContentStore.shared.uiString("settings.feedback.send", "Send Feedback"), systemImage: "envelope")
                        .foregroundStyle(Color.primaryText)
                    Spacer()
                    Image(systemName: "arrow.up.right")
                        .appFont(.captionSm)
                        .foregroundStyle(Color.tertiaryText)
                }
            }
            .listRowBackground(Color.pageBackground)
        } header: {
            Text("Opinor · " + ContentStore.shared.uiString("settings.header.feedback", "Feedback"))
        } footer: {
            Text(ContentStore.shared.uiString("settings.feedback.footer", "Report issues, suggest features, or share your experience."))
        }
    }

    // MARK: - Reset

    private var resetSection: some View {
        Section {
            Button(role: .destructive) {
                showResetConfirm = true
            } label: {
                Label(ContentStore.shared.uiString("settings.reset_all", "Reset All Progress"), systemImage: "arrow.counterclockwise")
            }
            .listRowBackground(Color.pageBackground)
            .confirmationDialog(ContentStore.shared.uiString("settings.reset_confirm", "Clear all local progress?"), isPresented: $showResetConfirm) {
                Button(ContentStore.shared.uiString("settings.reset_short", "Reset"), role: .destructive) {
                    UserProgress.resetAll()
                }
                Button(ContentStore.shared.uiString("common.cancel", "Cancel"), role: .cancel) {}
            } message: {
                Text(ContentStore.shared.uiString("settings.reset_confirm_sub", "This will clear your followed saint, streaks, rosary history, and Schola progress. Settings are preserved."))
            }
        } footer: {
            Text(ContentStore.shared.uiString("settings.reset_footer", "Clears all local progress. Settings (rite, penance, theme) are not affected."))
        }
    }

    // MARK: - Credits (the last section of Settings)

    private var creditsSection: some View {
        Section {
            VStack(alignment: .leading, spacing: 10) {
                Text("Divinum Officium")
                    .appFont(.subheadline)
                    .fontWeight(.semibold)
                    .foregroundStyle(Color.primaryText)
                Text(ContentStore.shared.uiString("settings.license.do", "Liturgical texts for the Divine Office and Holy Mass are sourced from the Divinum Officium project (divinumofficium.com)."))
                    .appFont(.caption)
                    .foregroundStyle(Color.secondaryText)
                Text(ContentStore.shared.uiString("settings.license.mit", "Licensed under the MIT License."))
                    .appFont(.caption)
                    .italic()
                    .foregroundStyle(Color.tertiaryText)
            }
            .listRowBackground(Color.pageBackground)
            VStack(alignment: .leading, spacing: 10) {
                Text("Abbaye Sainte-Madeleine du Barroux")
                    .appFont(.subheadline)
                    .fontWeight(.semibold)
                    .foregroundStyle(Color.primaryText)
                // The abbey's own wording, as it asked (December 2026).
                Text(ContentStore.shared.uiString("settings.license.barroux", "French translation of the Proper © Sainte-Madeleine du Barroux Abbey, with its kind permission. All rights reserved."))
                    .appFont(.caption)
                    .foregroundStyle(Color.secondaryText)
                Text(ContentStore.shared.uiString("settings.license.fr_sources", "Other French texts, through Divinum Officium: the Scripture of Fillion and Crampon, the Bréviaire romain latin-français (Labergerie, 1956), introibo.fr and sanctamissa.org; the Rule of St Benedict in the translation of 1689."))
                    .appFont(.caption)
                    .italic()
                    .foregroundStyle(Color.tertiaryText)
            }
            .listRowBackground(Color.pageBackground)
            VStack(alignment: .leading, spacing: 10) {
                Text("Bibliotheca")
                    .appFont(.subheadline)
                    .fontWeight(.semibold)
                    .foregroundStyle(Color.primaryText)
                Text(ContentStore.shared.uiString("settings.license.library", "The Holy Bible: the Douay-Rheims version as revised by Bishop Challoner, and the Clementine Vulgate. The Imitation of Christ: the translation of Aloysius Croft and Harold Bolton (Milwaukee, 1940), and the Latin. The Liturgical Year: Dom Prosper Guéranger, completed by Dom Lucien Fromage, in the English of Dom Laurence Shepherd and the Benedictines of Stanbrook. The mark […] stands for a text of the Mass or Office, a note, or lines that could not be read in the scan. The novena of the Holy Face: Manual of the Archconfraternity of the Holy Face, Tours, 1887. The chaplet of the Holy Face: with ecclesiastical approval, Diocese of Wichita, 2025. St. Thérèse’s Act of Oblation: the translation of T. N. Taylor (1912). St. Teresa’s poem: the Benedictines of Stanbrook (1913)."))
                    .appFont(.caption)
                    .foregroundStyle(Color.secondaryText)
            }
            .listRowBackground(Color.pageBackground)
        } header: {
            Text("Gratiae · " + ContentStore.shared.uiString("settings.header.credits", "Credits"))
        } footer: {
            Text(ContentStore.shared.uiString("settings.license.note", "Introibo uses open-source liturgical data to ensure accuracy."))
        }
    }

    // MARK: - About

    /// The version the app shows here, and the one kept on record
    /// (docs/version-history.md). The store numbers (MARKETING_VERSION,
    /// Android's versionName) follow their own trains. Android mirror: APP_VERSION.
    static let appVersion = "1.5"

    private var aboutSection: some View {
        Section {
            LabeledContent("App") {
                Text("Introibo")
                    .italic()
            }
            .listRowBackground(Color.pageBackground)
            LabeledContent(ContentStore.shared.uiString("settings.version", "Version")) {
                Text(Self.appVersion)
                    .foregroundStyle(Color.secondaryText)
            }
            .listRowBackground(Color.pageBackground)
            LabeledContent("") {
                Text("Ad altare Dei")
                    .appFont(.caption)
                    .italic()
                    .foregroundStyle(Color.secondaryText)
            }
            .listRowBackground(Color.pageBackground)
            Text(ContentStore.shared.uiString("settings.about.tagline", "A prayer companion for the traditional Catholic life. Ad free. Works offline."))
                .appFont(.caption)
                .foregroundStyle(Color.secondaryText)
                .listRowBackground(Color.pageBackground)
        } header: {
            Text(ContentStore.shared.uiString("settings.header.about", "About"))
        } footer: {
            Text(ContentStore.shared.uiString("settings.about.built", "Built by Lampstand"))
                .frame(maxWidth: .infinity)
                .padding(.top, 12)
        }
    }
}

#Preview { SettingsView() }
