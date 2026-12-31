import SwiftUI

// The Holy Bible, the Imitation of Christ and the Liturgical Year.
// Android mirror: ui/cella/LibraryScreens.kt.

/// A chapter, with the one before and the one after at its foot.
private struct ChapterPage<Content: View>: View {
    let title: String
    /// The chapter shown: a new one begins from its first line.
    let place: String
    let before: (() -> Void)?
    let after: (() -> Void)?
    @ViewBuilder let content: Content

    var body: some View {
        VStack(spacing: 0) {
            CellaPageFrame(title: title) { content }.id(place)
            Hairline(color: CellaStyle.line)
            HStack {
                if let before { CellaLink(cellaText("before", "Previous"), action: before) }
                Spacer()
                if let after { CellaLink(cellaText("next", "Next"), action: after) }
            }
            .padding(.vertical, 4)
            .cellaColumn()
        }
        .background(Color.pageBackground.ignoresSafeArea())
    }
}

private struct ChapterTitle: View {
    let text: String
    init(_ text: String) { self.text = text }
    var body: some View {
        Text(text).appFont(.titleL.italic()).foregroundStyle(Color.primaryText)
            .multilineTextAlignment(.center).frame(maxWidth: .infinity)
            .padding(.top, 20).padding(.bottom, 8)
            .accessibilityAddTraits(.isHeader)
    }
}

// MARK: - The Holy Bible

struct BibleView: View {
    @Environment(\.cellaOpen) private var open
    @State private var part: String?

    var body: some View {
        let _ = CellaChanges.shared.count
        let last = UserProgress.bibleLast()
        let shown = part ?? (Library.info((last ?? "").cut(":").0)?.nt == true ? "nt" : "ot")
        CellaPageFrame(title: cellaText("bible", "The Holy Bible")) {
            if let last { CellaRow(title: Library.place(last)) { open("bible:\(last)") } }
            if !Library.hasVernacular {
                CellaQuiet(cellaText("latin_note", "The text is in Latin: the Clementine Vulgate.")).padding(.top, 14)
            }
            CellaChoices(options: [("ot", cellaText("old_testament", "Old Testament")), ("nt", cellaText("new_testament", "New Testament"))], chosen: shown) { part = $0 }
                .padding(.top, 6)
            Hairline(color: CellaStyle.line)
            ForEach(Library.bible.filter { $0.nt == (shown == "nt") }) { b in
                CellaRow(title: Library.name(b), sub: b.lat) { open(b.chapters == 1 ? "bible:\(b.id):1" : "bible:\(b.id)") }
            }
        }
    }
}

struct BibleBookView: View {
    let id: String
    @Environment(\.cellaOpen) private var open

    var body: some View {
        if let b = Library.info(id) {
            CellaPageFrame(title: Library.name(b)) {
                CellaQuiet(b.lat, align: .center).padding(.top, 14).padding(.bottom, 6)
                LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 0), count: 6), spacing: 0) {
                    ForEach(1...b.chapters, id: \.self) { n in
                        Button { open("bible:\(id):\(n)") } label: {
                            Text("\(n)").appFont(.scaledSystem(19, design: .serif)).foregroundStyle(Color.primaryText)
                                .frame(maxWidth: .infinity, minHeight: 50).contentShape(Rectangle())
                        }
                        .buttonStyle(.plain)
                    }
                }
            }
        }
    }
}

struct BibleChapterView: View {
    /// The verse the link named; it is shown first, once.
    let verse: Int
    @State private var book: String
    @State private var chapter: Int
    @State private var text: (id: String, book: BibleBook)?
    @State private var picked: String?
    @State private var sought = false
    @AppStorage(SettingsKey.language) private var languageRaw = LanguageMode.both.rawValue
    @AppStorage(SettingsKey.fontSize) private var fontScale = FontSizeScale.defaultValue

    init(book: String, chapter: Int, verse: Int) {
        self.verse = verse
        _book = State(initialValue: book)
        _chapter = State(initialValue: chapter)
    }

    private var show: String {
        if !Library.hasVernacular { return "lat" }
        if let picked { return picked }
        switch LanguageMode(rawValue: languageRaw) ?? .both {
        case .latinOnly: return "lat"
        case .vernacular: return "eng"
        case .both: return "both"
        }
    }

    private func turn(_ by: Int, _ info: BibleBookInfo, _ n: Int) {
        if (1...info.chapters).contains(n + by) { chapter = n + by; return }
        guard let i = Library.bible.firstIndex(of: info), Library.bible.indices.contains(i + by) else { return }
        let next = Library.bible[i + by]
        chapter = by > 0 ? 1 : next.chapters
        book = next.id
    }

    var body: some View {
        if let info = Library.info(book) {
            let n = min(max(chapter, 1), info.chapters)
            let first = Library.bible.first == info && n == 1
            let last = Library.bible.last == info && n == info.chapters
            ScrollViewReader { proxy in
                ChapterPage(title: Library.title(BibleRef(book: book, chapter: n)), place: "\(book):\(n)",
                            before: first ? nil : { turn(-1, info, n) }, after: last ? nil : { turn(1, info, n) }) {
                    if Library.hasVernacular {
                        CellaChoices(options: [("eng", "English"), ("lat", "Latin"), ("both", cellaText("both", "Both"))], chosen: show) { picked = $0 }
                            .padding(.top, 4)
                    }
                    if let text, text.id == book {
                        verses(text.book, n)
                    }
                }
                .task(id: book) {
                    let id = book
                    if let read = await Task.detached(operation: { Library.book(id) }).value, id == book { text = (id, read) }
                    if !sought && verse > 1 {
                        try? await Task.sleep(for: .milliseconds(50))   // the verses are laid out first
                        proxy.scrollTo(verse, anchor: .top)
                    }
                    sought = true
                }
            }
            .onChange(of: "\(book):\(n)", initial: true) { _, _ in UserProgress.setBibleLast(book, n) }
        }
    }

    private func verses(_ b: BibleBook, _ n: Int) -> some View {
        let _ = fontScale
        let lat = b.lat.indices.contains(n - 1) ? b.lat[n - 1] : []
        let eng = b.eng.indices.contains(n - 1) ? b.eng[n - 1] : []
        return ForEach(1...max(lat.count, 1), id: \.self) { v in
            if v <= lat.count {
                VStack(alignment: .leading, spacing: 2) {
                    (Text("\(Library.verseNumber(book, n, v))  ").font(.scaledSystem(13, design: .serif)).foregroundStyle(Color.sanctuaryRed)
                        + Text(show == "lat" || v > eng.count ? lat[v - 1] : eng[v - 1]))
                        .appFont(.scaledSystem(18, design: .serif))
                        .foregroundStyle(Color.primaryText)
                        .lineSpacing(5)
                    if show == "both" {
                        Text(lat[v - 1]).appFont(.body.italic()).foregroundStyle(Color.secondaryText).lineSpacing(3)
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(.vertical, 5)
            }
        }
    }
}

// MARK: - The Imitation of Christ

struct ImitationView: View {
    @Environment(\.cellaOpen) private var open
    @AppStorage(SettingsKey.language) private var languageRaw = LanguageMode.both.rawValue
    @State private var book = 1

    var body: some View {
        let latin = languageRaw == LanguageMode.latinOnly.rawValue || !Library.hasVernacular
        let books = Library.imitation.books
        CellaPageFrame(title: cellaText("imitation", "The Imitation of Christ")) {
            if !Library.hasVernacular { CellaQuiet(cellaText("latin_only", "The text is in Latin.")).padding(.top, 14) }
            CellaChoices(options: books.indices.map { ("\($0 + 1)", CellaDay.romanNumeral($0 + 1)) }, chosen: "\(book)") { book = Int($0) ?? 1 }
                .padding(.top, 6)
            Hairline(color: CellaStyle.line)
            if books.indices.contains(book - 1) {
                let b = books[book - 1]
                CellaQuiet(latin ? b.lat : b.eng, align: .center).padding(.vertical, 12)
                ForEach(b.chapters.indices, id: \.self) { i in
                    CellaRow(title: "\(i + 1). " + (latin ? b.chapters[i].lat : b.chapters[i].eng)) { open("imitation:\(book)-\(i + 1)") }
                }
                .id(book)
            }
        }
    }
}

struct ImitationChapterView: View {
    @State private var at: String
    @State private var latin = LanguageMode.current() == .latinOnly

    init(id: String) { _at = State(initialValue: id) }

    var body: some View {
        if let ch = CellaDay.imitationChapter(at) {
            let shown = latin || !Library.hasVernacular
            let ids = CellaDay.imitationIds
            let i = ids.firstIndex(of: at) ?? 0
            ChapterPage(title: CellaPages.bookAndChapter(at), place: at,
                        before: i > 0 ? { at = ids[i - 1] } : nil, after: i + 1 < ids.count ? { at = ids[i + 1] } : nil) {
                ChapterTitle(shown ? ch.lat : ch.eng)
                if Library.hasVernacular { CellaLanguage(latin: $latin) }
                CellaParagraphs(shown ? ch.l : ch.e)
            }
        }
    }
}

// MARK: - The Liturgical Year

struct YearView: View {
    @Environment(\.cellaOpen) private var open

    private var volumes: [YearChapter] {
        var seen = Set<Int>()
        return Library.year.filter { seen.insert($0.vol).inserted }
    }

    var body: some View {
        let today = GuerangerYear.chapters(Date(), index: Library.year)
        CellaPageFrame(title: cellaText("year", "The Liturgical Year")) {
            if !today.isEmpty {
                CellaHead(cellaText("today_heading", "Today"))
                ForEach(today) { c in CellaRow(title: c.title, sub: c.volTitle) { open(.yearChapter(c.id)) } }
            }
            CellaHead(cellaText("volumes", "Volumes"))
            ForEach(volumes, id: \.vol) { v in CellaRow(title: v.volTitle) { open(.yearVolume(v.vol)) } }
        }
    }
}

struct YearVolumeView: View {
    let volume: Int
    @Environment(\.cellaOpen) private var open

    var body: some View {
        let chapters = Library.year.filter { $0.vol == volume }
        CellaPageFrame(title: chapters.first?.volTitle ?? "") {
            ForEach(chapters) { c in CellaRow(title: c.title) { open(.yearChapter(c.id)) } }
        }
    }
}

struct YearChapterView: View {
    @State private var at: Int
    @State private var text: (id: Int, paragraphs: [String])?

    init(id: Int) { _at = State(initialValue: id) }

    var body: some View {
        let year = Library.year
        if let i = year.firstIndex(where: { $0.id == at }) {
            let ch = year[i]
            ChapterPage(title: ch.volTitle, place: "\(at)",
                        before: i > 0 ? { at = year[i - 1].id } : nil, after: i + 1 < year.count ? { at = year[i + 1].id } : nil) {
                ChapterTitle(ch.title)
                if let text, text.id == at { CellaParagraphs(text.paragraphs) }
            }
            .task(id: at) {
                let read = await Task.detached(operation: { Library.yearText(ch) }).value
                if ch.id == at { text = (ch.id, read) }
            }
        }
    }
}
