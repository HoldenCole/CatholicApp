import SwiftUI

// The screens of the Cella tab and its library, and the one way to open them:
// a link such as "bible:MAT:5", "imitation:1-3", "prayer:salve" or
// "open:rosary", as the content files write them.
// Android mirror: ui/cella/CellaNav.kt.

enum CellaRoute: Hashable {
    case customize, devotions, spiritualities, spirituality(String)
    case read(Date, [String])
    case bible, bibleBook(String), bibleChapter(String, Int, verse: Int)
    case imitation, imitationChapter(String)
    case year, yearVolume(Int), yearChapter(Int)
    case rosary, stations, confession

    /// The screen a link opens, or nil when it opens a sheet (`sheet`) or names nothing.
    static func of(_ link: String) -> CellaRoute? {
        let (type, rest) = link.cut(":")
        switch type {
        case "devotion": return .read(Date(), [link])
        case "open":
            switch rest {
            case "rosary": return .rosary
            case "stations": return .stations
            case "confession": return .confession
            default: return nil
            }
        case "bible":
            let p = rest.split(separator: ":").map(String.init)
            guard let book = p.first else { return .bible }
            guard Library.info(book) != nil else { return nil }
            guard p.count > 1, let chapter = Int(p[1]) else { return .bibleBook(book) }
            return .bibleChapter(book, chapter, verse: p.count > 2 ? Int(p[2]) ?? 0 : 0)
        case "imitation": return rest.isEmpty ? .imitation : .imitationChapter(rest)
        case "year": return rest.isEmpty ? .year : Int(rest).map { .yearChapter($0) }
        default: return nil
        }
    }

    /// The prayer, article, saint or hour a link opens in a sheet.
    static func sheet(_ link: String) -> DeepLinkResolved? {
        let (type, rest) = link.cut(":")
        let target: DeepLinkTarget
        switch type {
        case "prayer":
            target = rest.hasPrefix("office-")
                ? DeepLinkTarget(type: .office, id: String(rest.dropFirst(7)), position: nil)
                : DeepLinkTarget(type: .prayer, id: rest, position: nil)
        case "reference": target = DeepLinkTarget(type: .reference, id: rest, position: nil)
        case "saint": target = DeepLinkTarget(type: .saint, id: rest, position: nil)
        default: return nil
        }
        return DeepLinkRouter.resolve(target, store: .shared)
    }
}

/// Opens a link, or a screen, in the stack it is used in.
struct CellaOpener {
    var link: (String) -> Void = { _ in }
    var route: (CellaRoute) -> Void = { _ in }
    func callAsFunction(_ link: String) { self.link(link) }
    func callAsFunction(_ route: CellaRoute) { self.route(route) }
}

private struct CellaOpenKey: EnvironmentKey { static let defaultValue = CellaOpener() }
private struct CellaCloseKey: EnvironmentKey { static let defaultValue: (() -> Void)? = nil }

extension EnvironmentValues {
    var cellaOpen: CellaOpener {
        get { self[CellaOpenKey.self] }
        set { self[CellaOpenKey.self] = newValue }
    }
    /// Closes the library when it was opened over another tab.
    var cellaClose: (() -> Void)? {
        get { self[CellaCloseKey.self] }
        set { self[CellaCloseKey.self] = newValue }
    }
}

/// A navigation stack that knows the Cella screens.
struct CellaStack<Root: View>: View {
    @State private var path: [CellaRoute]
    @State private var sheet: DeepLinkResolved?
    private let root: Root

    init(path: [CellaRoute] = [], @ViewBuilder root: () -> Root) {
        _path = State(initialValue: path)
        self.root = root()
    }

    var body: some View {
        NavigationStack(path: $path) {
            root.navigationDestination(for: CellaRoute.self) { CellaDestination(route: $0) }
        }
        .tint(Color.sanctuaryRed)
        .environment(\.cellaOpen, CellaOpener(
            link: { link in
                if let route = CellaRoute.of(link) { path.append(route) } else { sheet = CellaRoute.sheet(link) }
            },
            route: { path.append($0) }
        ))
        .yieldsToDeepLinks($sheet)
        .sheet(item: $sheet) { DeepLinkDestination(resolved: $0) }
    }
}

private struct CellaDestination: View {
    let route: CellaRoute

    var body: some View {
        switch route {
        case .customize: CustomizeView()
        case .devotions: CellaDevotionsView()
        case .spiritualities: SpiritualityListView()
        case .spirituality(let id): SpiritualityView(id: id)
        case .read(let date, let ids): CellaReader(date: date, ids: ids)
        case .bible: BibleView()
        case .bibleBook(let id): BibleBookView(id: id)
        case .bibleChapter(let id, let chapter, let verse): BibleChapterView(book: id, chapter: chapter, verse: verse)
        case .imitation: ImitationView()
        case .imitationChapter(let id): ImitationChapterView(id: id)
        case .year: YearView()
        case .yearVolume(let n): YearVolumeView(volume: n)
        case .yearChapter(let id): YearChapterView(id: id)
        case .rosary: RosaryView()
        case .stations: StationsView()
        case .confession: ConfessionView()
        }
    }
}

/// A place of the library opened over the home page, over the list it belongs to.
struct LibraryCover: View {
    let route: CellaRoute
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        Group {
            switch route {
            case .bible: CellaStack { BibleView() }
            case .imitationChapter: CellaStack(path: [route]) { ImitationView() }
            default: CellaStack(path: [route]) { BibleView() }
            }
        }
        .environment(\.cellaClose, { dismiss() })
    }
}

extension CellaRoute: Identifiable {
    var id: Self { self }
}
