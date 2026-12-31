import SwiftUI

struct ContentView: View {
    @AppStorage(SettingsKey.theme) private var themeRaw = AppTheme.parchment.rawValue
    private var tutorialManager: TutorialManager { TutorialManager.shared }

    private var theme: AppTheme { AppTheme(rawValue: themeRaw) ?? .parchment }

    @State private var spotlightFrames: [String: CGRect] = [:]
    @State private var selectedTab = 0
    @State private var router = DeepLinkRouter.shared

    var body: some View {
        ZStack {
            TabView(selection: $selectedTab) {
                TodayView()
                    .tabItem { Label("Hodie", systemImage: "sun.horizon") }
                    .tag(0)

                MissalView()
                    .tabItem { Label("Missa", systemImage: "book.closed") }
                    .tag(1)

                PrayersView()
                    .tabItem { Label("Oratio", systemImage: "book.pages") }
                    .tag(2)

                LearnView()
                    .tabItem { Label("Schola", systemImage: "graduationcap") }
                    .tag(3)

                CellaView()
                    .tabItem { Label("Cella", systemImage: "flame") }
                    .tag(4)
            }
            .tint(Color.sanctuaryRed)
            .onPreferenceChange(SpotlightFrameKey.self) { frames in
                // Only the tutorial reads these; an unchanged value is not
                // stored again (a store re-renders the whole app).
                guard tutorialManager.isShowingTutorial, frames != spotlightFrames else { return }
                spotlightFrames = frames
            }

            TutorialOverlay(
                manager: tutorialManager,
                spotlightFrames: spotlightFrames
            )
        }
        .onAppear { updateTabBar() }
        .onChange(of: themeRaw) { _, _ in updateTabBar() }
        .onChange(of: tutorialManager.targetTabIndex) { _, newTab in
            if let tab = newTab {
                withAnimation { selectedTab = tab }
            }
        }
        // Deep-link navigation (Phase 3): when the router stages a resolved
        // target, switch to the owning tab and present the detail at the root.
        // Cold launch: a widget tap can stage requestedTab BEFORE this view
        // exists, and onChange never reports the value present at mount.
        .onAppear {
            if let tab = router.requestedTab { selectedTab = tab }
        }
        .onChange(of: router.requestedTab) { _, newTab in
            if let tab = newTab { selectedTab = tab }
        }
        .sheet(item: Binding(
            get: { router.resolved },
            set: { if $0 == nil { router.consume() } }
        )) { resolved in
            DeepLinkDestination(resolved: resolved)
        }
        // URL entry (contextual links + widget taps) is attached at the App
        // root (IntroiboApp) so cold launches during the splash are not lost;
        // the router stages the navigation and this view presents it above.
    }

    private func updateTabBar() {
        let appearance = UITabBarAppearance()
        appearance.configureWithOpaqueBackground()
        switch theme {
        case .parchment:
            appearance.backgroundColor = UIColor(Color.parchment)
        case .white:
            appearance.backgroundColor = UIColor(.white)
        case .dark:
            appearance.backgroundColor = UIColor(Color.walnut)
        }
        UITabBar.appearance().standardAppearance = appearance
        UITabBar.appearance().scrollEdgeAppearance = appearance
    }
}

/// The detail view of a resolved deep link, threading the scroll anchor.
struct DeepLinkDestination: View {
    let resolved: DeepLinkResolved

    var body: some View {
        switch resolved {
        case .prayer(let p, let anchor):
            PrayerDetailView(prayer: p, initialAnchor: anchor)
        case .proper(let mp, let anchor):
            ProperView(proper: mp, initialAnchor: anchor)
        case .missalSection(let mp, let anchor):
            ProperView(proper: mp, initialAnchor: anchor)
        case .hour(let h, let anchor):
            HourView(hour: h, initialAnchor: anchor)
        case .reference(let e, let anchor):
            ReferenceDetailView(entry: e, initialAnchor: anchor)
        case .saint(let s, let anchor):
            SaintDetailView(saint: s, initialAnchor: anchor)
        }
    }
}

#Preview { ContentView() }
