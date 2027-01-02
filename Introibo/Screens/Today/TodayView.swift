import SwiftUI

// The Hódie tab — the app's home screen.
// Shows today's liturgical date, penance, devotions, rosary card,
// followed-saint card. Mirrors prototype/today.html.

struct TodayView: View {
    /// The day's liturgical context, computed once per day, rite, discipline
    /// and language (TodayCache), not on each of the ~25 reads in a render.
    private var ctx: LiturgicalContext { TodayCache.context(rite: rite, discipline: discipline) }
    @AppStorage(SettingsKey.rite) private var riteRaw = MissalRite.rite1962.rawValue
    @AppStorage(SettingsKey.penance) private var penanceRaw = PenanceDiscipline.discipline1962.rawValue
    @AppStorage(SettingsKey.theme) private var themeRaw = AppTheme.parchment.rawValue
    @AppStorage(SettingsKey.language) private var languageRaw = LanguageMode.both.rawValue
    private var langMode: LanguageMode { LanguageMode(rawValue: languageRaw) ?? .both }
    @State private var showSettings = false
    @State private var showSearch = false
    @State private var showCalendar = false
    @State private var offeringTapped = false
    @State private var showProper = false
    @AppStorage(SettingsKey.homeQuote) private var homeQuoteRaw = DailyQuote.Choice.psalm.rawValue
    @AppStorage(SettingsKey.homeQuoteOwn) private var homeQuoteOwn = ""
    /// The page of the library, or the saint, the quote or the Bible row opens.
    @State private var library: CellaRoute?
    @State private var quoteSource: DeepLinkResolved?
    @State private var tutorialNavTarget: String? = nil
    private var tutorial: TutorialManager { TutorialManager.shared }

    private var rite: MissalRite { MissalRite(rawValue: riteRaw) ?? .rite1962 }
    private var discipline: PenanceDiscipline { PenanceDiscipline(rawValue: penanceRaw) ?? .discipline1962 }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 0) {
                    header
                    mainContent
                }
            }
            .navigationDestination(item: $tutorialNavTarget) { target in
                switch target {
                case "office":     OfficeView()
                case "stations":   StationsView()
                case "rosary":     RosaryView()
                case "confession": ConfessionView()
                case "saints":     SaintsView()
                default:           EmptyView()
                }
            }
            .onChange(of: tutorial.targetSubScreen) { _, newTarget in
                if let target = newTarget {
                    DispatchQueue.main.asyncAfter(deadline: .now() + 0.3) {
                        tutorialNavTarget = target
                    }
                }
            }
            .background(Color.pageBackground.ignoresSafeArea())
            .clearOfTheClock()
            .sheet(isPresented: $showSettings) {
                SettingsView()
            }
            .yieldsToDeepLinks($showSearch)
            .fullScreenCover(isPresented: $showSearch) {
                SearchView()
            }
            .yieldsToDeepLinks($showCalendar)
            .fullScreenCover(isPresented: $showCalendar) {
                CalendarView()
            }
            .yieldsToDeepLinks($library)
            .fullScreenCover(item: $library) { LibraryCover(route: $0) }
            .yieldsToDeepLinks($quoteSource)
            .sheet(item: $quoteSource) { DeepLinkDestination(resolved: $0) }
            .yieldsToDeepLinks($offeringTapped)
            .sheet(isPresented: $offeringTapped) {
                if let prayer = ContentStore.shared.prayer(slug: offeringSlug()) {
                    PrayerDetailView(prayer: prayer)
                }
            }
            .yieldsToDeepLinks($showProper)
            .sheet(isPresented: $showProper) {
                if let proper = ContentStore.shared.properForDate(ctx.date, rite: rite) {
                    ProperView(proper: proper)
                } else if let slug = ctx.properSlug,
                          let proper = ContentStore.shared.proper(slug: slug) {
                    ProperView(proper: proper)
                }
            }
        }
    }

    // MARK: - Dark walnut header

    private var header: some View {
        VStack(spacing: 6) {
            HStack(spacing: 18) {
                Spacer()
                Button { showCalendar = true } label: {
                    Image(systemName: "calendar")
                        .foregroundStyle(Color.goldLeaf)
                        .appFont(.scaledSystem(16))
                }
                .accessibilityLabel(ContentStore.shared.uiString("today.calendar_a11y", "Calendar"))
                .spotlightAnchor("calendarButton")
                Button { showSearch = true } label: {
                    Image(systemName: "magnifyingglass")
                        .foregroundStyle(Color.goldLeaf)
                        .appFont(.scaledSystem(16))
                }
                .accessibilityLabel(ContentStore.shared.uiString("common.search", "Search"))
                .spotlightAnchor("searchButton")
                Button { showSettings = true } label: {
                    Image(systemName: "gearshape")
                        .foregroundStyle(Color.goldLeaf)
                        .appFont(.scaledSystem(16))
                }
                .accessibilityLabel(ContentStore.shared.uiString("common.settings", "Settings"))
                .spotlightAnchor("settingsButton")
            }
            .padding(.top, 12)
            .padding(.trailing, 6)

            // Liturgical colour pip + season
            HStack(spacing: 8) {
                Circle()
                    .fill(ctx.colour.swiftUIColor)
                    .frame(width: 8, height: 8)
                // The big title below already names the weekday — the caps line
                // carries only the season, so it reads as one quiet line
                // instead of three crowded ones.
                LanguageAwareText(latin: ctx.latinName, english: ctx.englishName)
                    .smallLabel(color: Color.goldLeaf)
            }
            .padding(.top, 4)

            Text(langMode == .latinOnly ? ctx.feriaLatin : ctx.feriaEnglish)
                .appFont(.pageTitle)
                .foregroundStyle(Color.ivory)

            Text(LongDateFormatter.format(ctx.date))
                .appFont(.bodySm)
                .italic()
                .foregroundStyle(Color.muted)

            riteLabel
                .padding(.top, 8)

            // Seasonal note (countdown, octave, etc)
            if let note = ctx.seasonalNote {
                Text(note)
                    .appFont(.captionSm)
                    .italic()
                    .foregroundStyle(Color.goldLeaf)
                    .padding(.top, 6)
            }

            // Marian antiphon (suppressed during Triduum)
            if !ctx.marian.isSuppressed {
                Text(ctx.marian.title)
                    .appFont(.captionSm)
                    .italic()
                    .foregroundStyle(Color.muted)
                    .padding(.top, 2)
            }

            // First Friday / First Saturday / Ember day flags
            if ctx.isFirstFriday || ctx.isFirstSaturday || ctx.isEmberDay {
                HStack(spacing: 12) {
                    if ctx.isFirstFriday {
                        Text(ContentStore.shared.uiString("flag.first_friday", "First Friday"))
                            .appFont(.captionSm)
                            .italic()
                            .foregroundStyle(Color.sanctuaryRed)
                    }
                    if ctx.isFirstSaturday {
                        Text(ContentStore.shared.uiString("flag.first_saturday", "First Saturday"))
                            .appFont(.captionSm)
                            .italic()
                            .foregroundStyle(Color.sanctuaryRed)
                    }
                    if ctx.isEmberDay {
                        Text(ContentStore.shared.uiString("flag.ember_day", "Ember Day"))
                            .appFont(.captionSm)
                            .italic()
                            .foregroundStyle(Color.sanctuaryRed)
                    }
                }
                .padding(.top, 4)
            }

            // Liturgical colour bar
            Rectangle()
                .fill(ctx.colour.swiftUIColor.opacity(0.5))
                .frame(height: 2)
                .padding(.horizontal, 60)
                .padding(.top, 14)
        }
        .padding(.horizontal, 28)
        .padding(.bottom, 22)
        .frame(maxWidth: .infinity)
        .background(
            LinearGradient(colors: [Color.walnut, Color.walnutHi], startPoint: .top, endPoint: .bottom)
        )
    }

    private var riteLabel: some View {
        Button { showSettings = true } label: {
            HStack(spacing: 6) {
                Text("Ritus  ·  \(rite.short)")
                    .smallLabel(color: Color.goldLeaf, tracking: 2)
                Text("›")
                    .appFont(.scaledSystem(8))
                    .foregroundStyle(Color.goldLeaf)
            }
        }
        .buttonStyle(.plain)
    }

    // MARK: - Main content

    private var mainContent: some View {
        VStack(spacing: 24) {
            upcomingFeastsCard
            quoteCard
            bibleRow
            propersCard
            penanceCard
            saintCard
            prayerRuleCard
            devotionsSection
            rosaryCard
        }
        .padding(.horizontal, 28)
        .padding(.top, 24)
        .padding(.bottom, 40)
    }

    // MARK: - Upcoming feasts (next 14 days)

    @AppStorage(SettingsKey.showUpcomingFeasts) private var showUpcomingFeasts = false

    @ViewBuilder
    private var upcomingFeastsCard: some View {
        let upcoming = showUpcomingFeasts
            ? LiturgicalYearModel.upcoming(rite: rite, store: ContentStore.shared)
            : []
        if !upcoming.isEmpty {
            Button { showCalendar = true } label: {
                VStack(alignment: .leading, spacing: 10) {
                    HStack {
                        Text("VENTURA \u{00B7} " + ContentStore.shared.uiString("today.upcoming", "Upcoming").uppercased())
                            .appFont(.scaledSystem(10, weight: .semibold))
                            .tracking(2)
                            .foregroundStyle(Color.tertiaryText)
                        Spacer()
                        Image(systemName: "chevron.right")
                            .appFont(.scaledSystem(11))
                            .foregroundStyle(Color.tertiaryText)
                    }
                    ForEach(upcoming.prefix(4), id: \.date) { day in
                        HStack(spacing: 10) {
                            Circle()
                                .fill((day.colour?.swiftUIColor ?? Color.frameLine).opacity(0.85))
                                .frame(width: 6, height: 6)
                            Text(VernacularDates.weekdayDayMonthAbbrev(day.date))
                                .appFont(.scaledSystem(12, design: .serif))
                                .foregroundStyle(Color.tertiaryText)
                                .frame(width: 52, alignment: .leading)
                            Text(langMode == .latinOnly
                                 ? (day.label ?? day.weekdayName)
                                 : (day.englishName ?? day.label ?? day.weekdayName))
                                .appFont(.scaledSystem(14, design: .serif))
                                .foregroundStyle(Color.primaryText)
                                .lineLimit(1)
                            Spacer(minLength: 0)
                            DayMarkerPips(day: day)
                        }
                    }
                }
                .padding(16)
                .overlay(Rectangle().stroke(Color.frameLine, lineWidth: 0.5))
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
        }
    }

    // MARK: - Prayer Rule Card

    @ViewBuilder
    private var prayerRuleCard: some View {
        if !UserProgress.prayerRule().isEmpty {
            NavigationLink(destination: PrayersView()) {
                HStack(spacing: 14) {
                    let rule = UserProgress.prayerRule()
                    let done = UserProgress.completedPrayers().intersection(Set(rule.allSlugs)).count
                    let total = rule.totalCount
                    let progress = total > 0 ? Double(done) / Double(total) : 0

                    ZStack {
                        Circle()
                            .stroke(Color.frameLine, lineWidth: 3)
                            .frame(width: 44, height: 44)
                        Circle()
                            .trim(from: 0, to: progress)
                            .stroke(progress >= 1.0 ? Color.goldLeaf : Color.sanctuaryRed, style: StrokeStyle(lineWidth: 3, lineCap: .round))
                            .frame(width: 44, height: 44)
                            .rotationEffect(.degrees(-90))
                        Text("\(done)")
                            .appFont(.titleM)
                            .foregroundStyle(Color.primaryText)
                    }

                    VStack(alignment: .leading, spacing: 3) {
                        Text(ContentStore.shared.uiString("today.prayer_rule", "Prayer Rule"))
                            .appFont(.titleM)
                            .italic()
                            .foregroundStyle(Color.primaryText)
                        Text(progress >= 1.0 ? ContentStore.shared.uiString("today.prayer_rule.done", "All prayers complete") : ContentStore.shared.uiPlural("today.prayer_rule.progress", total, one: "{done} of {total} prayer today", other: "{done} of {total} prayers today").replacingOccurrences(of: "{done}", with: "\(done)").replacingOccurrences(of: "{total}", with: "\(total)"))
                            .appFont(.captionSm)
                            .foregroundStyle(progress >= 1.0 ? Color.goldLeaf : Color.secondaryText)
                    }

                    Spacer()

                    Text(ContentStore.shared.uiString("common.open", "Open"))
                        .appFont(.captionSm)
                        .foregroundStyle(Color.sanctuaryRed)
                }
                .padding(14)
                .overlay(Rectangle().stroke(Color.frameLine, lineWidth: 0.5))
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
        }
    }

    // MARK: - The quote of the day

    /// The quote chosen in Settings. A tap opens the place it comes from.
    @ViewBuilder
    private var quoteCard: some View {
        if let quote = TodayCache.quote(DailyQuote.Choice(rawValue: homeQuoteRaw) ?? .psalm, own: homeQuoteOwn, date: ctx.date, rite: rite) {
            let card = VStack(alignment: .leading, spacing: 8) {
                if !quote.label.isEmpty {
                    Text(quote.label).smallLabel(color: Color.sanctuaryRed)
                    Text(quote.ref).appFont(.captionSm).foregroundStyle(Color.goldLeaf)
                }
                BilingualLine(lat: quote.lat, eng: quote.eng).lineSpacing(3)
            }
            .multilineTextAlignment(.leading)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(16)
            .overlay(Rectangle().stroke(Color.frameLine, lineWidth: 0.5))
            .contentShape(Rectangle())
            if let link = quote.link {
                Button { open(link) } label: { card }.buttonStyle(.plain)
            } else {
                card
            }
        }
    }

    private func open(_ link: String) {
        if let route = CellaRoute.of(link) { library = route } else { quoteSource = CellaRoute.sheet(link) }
    }

    // MARK: - The Holy Bible

    /// Opened where the reader left it.
    private var bibleRow: some View {
        let _ = CellaChanges.shared.count
        let last = UserProgress.bibleLast()
        return Button { open("bible:" + (last ?? "")) } label: {
            VStack(spacing: 12) {
                HStack {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(ContentStore.shared.uiString("cella.bible", "The Holy Bible"))
                            .appFont(.titleM).italic().foregroundStyle(Color.primaryText)
                        Text(Library.place(last)).appFont(.captionSm).foregroundStyle(Color.secondaryText)
                    }
                    Spacer()
                    CellaChevron()
                }
                Rectangle().fill(Color.frameLine).frame(height: 0.5)
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }

    // MARK: - Propers of the Day

    @ViewBuilder
    private var propersCard: some View {
        if let proper = ContentStore.shared.properForDate(ctx.date, rite: rite) ?? (ctx.properSlug.flatMap { ContentStore.shared.proper(slug: $0) }) {
            Button { showProper = true } label: {
                VStack(alignment: .leading, spacing: 8) {
                    LanguageAwareText(latin: "Próprium Missæ", english: ContentStore.shared.uiString("today.propers", "Today\u{2019}s Propers"))
                        .smallLabel(color: Color.goldLeaf)
                    Text(proper.title)
                        .appFont(.titleM)
                        .italic()
                        .foregroundStyle(Color.primaryText)
                    // Subtitle: the vernacular feast name. DO sanctoral
                    // imports carry the Latin officium in `english` too, so
                    // prefer the ordo-name translation and drop the line
                    // entirely rather than repeat the Latin.
                    let subtitle = ContentStore.shared.ordoNameEnglish(proper.title)
                        ?? proper.english
                    if subtitle != proper.title {
                        Text(subtitle)
                            .appFont(.captionSm)
                            .italic()
                            .foregroundStyle(Color.secondaryText)
                    }

                    if !proper.epistle.ref.isEmpty || !proper.gospel.ref.isEmpty {
                        HStack(spacing: 12) {
                            if !proper.epistle.ref.isEmpty {
                                HStack(spacing: 4) {
                                    Text("Ep.")
                                        .appFont(.captionSm)
                                        .foregroundStyle(Color.sanctuaryRed)
                                    Text(proper.epistle.ref)
                                        .appFont(.captionSm)
                                        .foregroundStyle(Color.tertiaryText)
                                }
                            }
                            if !proper.gospel.ref.isEmpty {
                                HStack(spacing: 4) {
                                    Text("Ev.")
                                        .appFont(.captionSm)
                                        .foregroundStyle(Color.sanctuaryRed)
                                    Text(proper.gospel.ref)
                                        .appFont(.captionSm)
                                        .foregroundStyle(Color.tertiaryText)
                                }
                            }
                        }
                        .padding(.top, 2)
                    }

                    HStack {
                        Spacer()
                        Text(ContentStore.shared.uiString("today.lectio", "Léctio Hodiérna  ✠  Read"))
                            .smallLabel(color: Color.sanctuaryRed)
                    }
                    .padding(.top, 4)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(16)
                .overlay(Rectangle().stroke(Color.frameLine, lineWidth: 0.5))
            }
            .buttonStyle(.plain)
            .spotlightAnchor("propersCard")
        }
    }

    // MARK: - Penance card

    @State private var showPenanceSheet = false

    private var penanceCard: some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack {
                Text("Pæniténtia")
                    .smallLabel(color: Color.sanctuaryRed)
                Spacer()
                Button { showSettings = true } label: {
                    Text(discipline.short)
                        .smallLabel(color: Color.goldLeaf)
                }
                .buttonStyle(.plain)
            }
            Text(ctx.penance.rubric)
                .appFont(.captionSm)
                .foregroundStyle(Color.tertiaryText)

            Text(ctx.penance.title)
                .appFont(.titleM)
                .italic()
                .foregroundStyle(Color.primaryText)
                .padding(.top, 4)

            Text(ctx.penance.desc)
                .appFont(.bodySm)
                .foregroundStyle(Color.secondaryText)
                .lineSpacing(3)

            // Saint-specific penance
            if let slug = UserProgress.followedSaint(),
               let saint = ContentStore.shared.saints.first(where: { $0.slug == slug }),
               let saintPenance = saint.penance {
                VStack(alignment: .leading, spacing: 4) {
                    HStack(spacing: 6) {
                        Text(saint.penanceLatin ?? "Praxis Sancti")
                            .smallLabel(color: Color.goldLeaf)
                        Text("·")
                            .foregroundStyle(Color.tertiaryText)
                        Text(saint.name)
                            .appFont(.captionSm)
                            .italic()
                            .foregroundStyle(Color.secondaryText)
                    }
                    Text(saintPenance)
                        .appFont(.bodySm)
                        .italic()
                        .foregroundStyle(Color.primaryText)
                        .lineSpacing(3)
                }
                .padding(.top, 8)
            }

            // Next obligation
            if let next = TodayCache.nextObligation(rite: rite, discipline: discipline, compute: nextObligationDay) {
                HStack(spacing: 6) {
                    Image(systemName: "arrow.right.circle")
                        .appFont(.scaledSystem(11))
                        .foregroundStyle(Color.sanctuaryRed)
                    Text(ContentStore.shared.uiString("today.next_obligation", "Next obligation: {0}").replacingOccurrences(of: "{0}", with: "\(next)"))
                        .appFont(.captionSm)
                        .italic()
                        .foregroundStyle(Color.secondaryText)
                }
                .padding(.top, 6)
            }

            // Optional penances
            let selected = OptionalPenances.selected()
            if !selected.isEmpty {
                VStack(alignment: .leading, spacing: 4) {
                    Text("Pæniténtiæ Voluntáriæ")
                        .smallLabel(color: Color.goldLeaf)
                        .padding(.top, 4)
                    ForEach(selected) { p in
                        Text("· \(p.title)")
                            .appFont(.captionSm)
                            .italic()
                            .foregroundStyle(Color.primaryText)
                    }
                }
            }

            Button { showPenanceSheet = true } label: {
                Text(selected.isEmpty ? ContentStore.shared.uiString("today.penance.choose", "Choose optional penances") : ContentStore.shared.uiString("today.penance.edit", "Edit penances"))
                    .appFont(.captionSm)
                    .italic()
                    .foregroundStyle(Color.sanctuaryRed)
                    .padding(.top, 6)
            }
            .buttonStyle(.plain)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .sheet(isPresented: $showPenanceSheet) {
            OptionalPenanceSheet()
        }
    }

    // MARK: - Devotions

    private var devotionsSection: some View {
        VStack(alignment: .leading, spacing: 14) {
            sectionLabel("Devotiónes Hodiérnæ", subtitle: ContentStore.shared.uiString("today.devotions.sub", "Today's devotions"))

            NavigationLink(destination: OfficeView()) {
                devotionRow(ContentStore.shared.uiString("today.devotion.office", "The Divine Office"),
                            latin: "Officium Divínum, VIII Horæ Canónicæ")
            }
            .buttonStyle(.plain)

            NavigationLink(destination: StationsView()) {
                devotionRow(ContentStore.shared.uiString("today.devotion.stations", "Stations of the Cross"),
                            latin: "Via Crucis, XIV statiónes")
            }
            .buttonStyle(.plain)

            NavigationLink(destination: ConfessionView()) {
                devotionRow(ContentStore.shared.uiString("today.devotion.confession", "Confession Guide"),
                            latin: "De Confessióne")
            }
            .buttonStyle(.plain)

            Button {
                offeringTapped = true
            } label: {
                devotionRow(offeringTitle(), latin: offeringLatin())
            }
            .buttonStyle(.plain)
        }
        .spotlightAnchor("devotionsSection")
    }

    private func offeringSlug() -> String {
        let hour = Calendar.current.component(.hour, from: Date())
        if hour < 12 { return "morning" }
        if hour < 18 { return "salve" }
        return "suscipe"
    }

    private func offeringTitle() -> String {
        let hour = Calendar.current.component(.hour, from: Date())
        if hour < 12 { return ContentStore.shared.uiString("today.offering.morning", "Morning Offering") }
        if hour < 18 { return ContentStore.shared.uiString("today.offering.afternoon", "Afternoon Prayer") }
        return ContentStore.shared.uiString("today.offering.night", "Night Prayer")
    }

    private func offeringLatin() -> String {
        let hour = Calendar.current.component(.hour, from: Date())
        if hour < 12 { return "Oblátio Matutína" }
        if hour < 18 { return "Salve Regína" }
        return "Súscipe, Dómine"
    }

    private func devotionRow(_ title: String, latin: String) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(title)
                .appFont(.titleM)
                .foregroundStyle(Color.primaryText)
            Text(latin)
                .appFont(.captionSm)
                .italic()
                .foregroundStyle(Color.secondaryText)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.vertical, 4)
        .contentShape(Rectangle())
    }

    // MARK: - Rosary

    private var rosaryCard: some View {
        NavigationLink(destination: RosaryView()) {
            VStack(alignment: .leading, spacing: 8) {
                sectionLabel("Sacratíssimum Rosárium", subtitle: ContentStore.shared.uiString("today.rosary.sub", "of the Rosary"))

                if langMode != .vernacular {
                    Text(ctx.mystery.latinName)
                        .appFont(.titleM)
                        .italic()
                        .foregroundStyle(Color.primaryText)
                }
                if langMode != .latinOnly {
                    Text(ctx.mystery.englishName)
                        .appFont(langMode == .vernacular ? .titleM : .captionSm)
                        .italic()
                        .foregroundStyle(langMode == .vernacular ? Color.primaryText : Color.secondaryText)
                }

                if let lastDate = UserProgress.rosaryLastDate() {
                    Text(ContentStore.shared.uiString("today.last_prayed", "Last prayed: {0}").replacingOccurrences(of: "{0}", with: VernacularDates.longDayMonth(lastDate)))
                        .appFont(.captionSm)
                        .foregroundStyle(Color.tertiaryText)
                        .padding(.top, 4)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }

    // MARK: - Saint

    @State private var showSaintDetail = false

    private var saintCard: some View {
        Group {
            if let slug = UserProgress.followedSaint(),
               let saint = ContentStore.shared.saints.first(where: { $0.slug == slug }) {
                Button { showSaintDetail = true } label: {
                    saintCardFollowing(saint)
                }
                .buttonStyle(.plain)
                .yieldsToDeepLinks($showSaintDetail)
                .sheet(isPresented: $showSaintDetail) {
                    SaintDetailView(saint: saint)
                }
            } else {
                NavigationLink(destination: SaintsView()) {
                    saintCardEmpty
                }
                .buttonStyle(.plain)
            }
        }
    }

    private func saintCardFollowing(_ saint: Saint) -> some View {
        let streak = UserProgress.saintStreak(slug: saint.slug)
        let total = saint.sections.flatMap { $0.practices }.count
        let done = UserProgress.completedPractices().count
        let progress = total > 0 ? Double(done) / Double(total) : 0

        return HStack(spacing: 16) {
            ZStack {
                Circle()
                    .stroke(Color.frameLine, lineWidth: 4)
                    .frame(width: 56, height: 56)
                Circle()
                    .trim(from: 0, to: progress)
                    .stroke(progress >= 1.0 ? Color.goldLeaf : Color.sanctuaryRed, style: StrokeStyle(lineWidth: 4, lineCap: .round))
                    .frame(width: 56, height: 56)
                    .rotationEffect(.degrees(-90))
                Text("\(done)")
                    .appFont(.titleL)
                    .foregroundStyle(Color.primaryText)
            }

            VStack(alignment: .leading, spacing: 4) {
                Text(saint.name)
                    .appFont(.titleL)
                    .italic()
                    .foregroundStyle(Color.primaryText)
                Text(progress >= 1.0 ? ContentStore.shared.uiString("today.practices.done", "All practices complete")
                                     : ContentStore.shared.uiPlural("today.practices.progress", total, one: "{0} of {1} practice today", other: "{0} of {1} practices today").replacingOccurrences(of: "{0}", with: String(done)).replacingOccurrences(of: "{1}", with: String(total)))
                    .appFont(.captionSm)
                    .foregroundStyle(progress >= 1.0 ? Color.goldLeaf : Color.secondaryText)
                if streak > 0 {
                    Text(ContentStore.shared.uiPlural("saints.streak", streak, one: "{0} day streak", other: "{0} day streak").replacingOccurrences(of: "{0}", with: "\(streak)"))
                        .appFont(.captionSm)
                        .foregroundStyle(Color.goldLeaf)
                }
            }

            Spacer()

            Text(ContentStore.shared.uiString("common.open", "Open"))
                .appFont(.captionSm)
                .foregroundStyle(Color.sanctuaryRed)
        }
        .padding(16)
        .frame(maxWidth: .infinity)
        .overlay(Rectangle().stroke(Color.sanctuaryRed.opacity(0.3), lineWidth: 1))
        .contentShape(Rectangle())
    }

    private var saintCardEmpty: some View {
        VStack(spacing: 8) {
            Text("✠")
                .appFont(.titleL)
                .foregroundStyle(Color.sanctuaryRed)
            Text(ContentStore.shared.uiString("today.saints.follow", "Follow a Saint"))
                .appFont(.titleM)
                .italic()
                .foregroundStyle(Color.primaryText)
            Text(ContentStore.shared.uiString("today.saints_sub", "Choose a patron saint and track daily practices"))
                .appFont(.captionSm)
                .italic()
                .foregroundStyle(Color.secondaryText)
                .multilineTextAlignment(.center)
            Text(ContentStore.shared.uiString("today.saints.begin", "Begin"))
                .smallLabel(color: Color.sanctuaryRed)
                .padding(.top, 4)
        }
        .frame(maxWidth: .infinity)
        .padding(16)
        .overlay(Rectangle().stroke(Color.sanctuaryRed.opacity(0.3), lineWidth: 1))
        .contentShape(Rectangle())
    }

    // MARK: - Next obligation

    private func nextObligationDay() -> String? {
        let cal = Calendar.liturgical
        var d = Date().addingDays(1)
        for _ in 0..<60 {
            let c = LiturgicalContext.for(date: d, rite: rite, discipline: discipline)
            if c.penance.strict || (c.isFriday && !c.isSunday && !c.penance.liftsAbstinence) {
                let label = VernacularDates.weekdayLongDate(d)
                let kind = c.penance.title
                return "\(label) (\(kind))"
            }
            d = d.addingDays(1)
        }
        return nil
    }

    // MARK: - Helpers

    private func sectionLabel(_ title: String, subtitle: String) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(title)
                .smallLabel(color: Color.sanctuaryRed)
            Text(subtitle)
                .appFont(.captionSm)
                .italic()
                .foregroundStyle(Color.tertiaryText)
        }
    }
}

#Preview { TodayView() }

/// Memoises what the Today screen derives from the date: the day's
/// LiturgicalContext (a full calendar resolution) and the next day of
/// obligation (up to 60 of them). Keyed by the calendar day, the rite, the
/// penance discipline and the vernacular, so it is never stale; main-thread
/// only, like the views that read it.
@MainActor
enum TodayCache {
    private static var contextKey = ""
    private static var contextValue: LiturgicalContext?
    private static var quoteKey = ""
    private static var quoteValue: DailyQuote??
    private static var obligationKey = ""
    private static var obligationValue: String??

    private static func key(_ rite: MissalRite, _ discipline: PenanceDiscipline) -> String {
        let c = Calendar.liturgical.dateComponents([.year, .month, .day], from: Date())
        return "\(c.year ?? 0)-\(c.month ?? 0)-\(c.day ?? 0)|\(rite.rawValue)|\(discipline.rawValue)|\(ContentStore.shared.vernacular.rawValue)"
    }

    static func context(rite: MissalRite, discipline: PenanceDiscipline) -> LiturgicalContext {
        let k = key(rite, discipline)
        if k == contextKey, let v = contextValue { return v }
        let v = LiturgicalContext.for(date: Date(), rite: rite, discipline: discipline)
        contextKey = k
        contextValue = v
        return v
    }

    /// Looking up the day's Gospel reads a book of the Bible; once a day is enough.
    static func quote(_ choice: DailyQuote.Choice, own: String, date: Date, rite: MissalRite) -> DailyQuote? {
        let k = "\(date.dayKey)|\(choice.rawValue)|\(rite.rawValue)|\(ContentStore.shared.vernacular.rawValue)|\(own)"
        if k == quoteKey, let v = quoteValue { return v }
        let v = DailyQuote.of(choice, own: own, date: date, rite: rite)
        quoteKey = k
        quoteValue = .some(v)
        return v
    }

    static func nextObligation(rite: MissalRite, discipline: PenanceDiscipline, compute: () -> String?) -> String? {
        let k = key(rite, discipline)
        if k == obligationKey, let v = obligationValue { return v }
        let v = compute()
        obligationKey = k
        obligationValue = .some(v)
        return v
    }
}
