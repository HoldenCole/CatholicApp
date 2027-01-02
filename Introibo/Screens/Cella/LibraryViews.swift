import SwiftUI

// The Holy Bible, the Imitation of Christ and the Liturgical Year.
// Android mirror: ui/cella/LibraryScreens.kt.

/// A chapter under its band, with the one before and the one after at its foot.
private struct ChapterPage<Head: View, Content: View>: View {
    /// The book, over the band.
    let title: String
    /// The chapter shown, between them.
    let place: String
    /// A new chapter begins from its first line.
    let key: String
    let before: (() -> Void)?
    let after: (() -> Void)?
    @ViewBuilder let head: Head
    @ViewBuilder let content: Content

    var body: some View {
        VStack(spacing: 0) {
            CellaBandPage { head } content: { content }.id(key)
            Hairline(color: CellaStyle.line)
            HStack(spacing: 10) {
                HStack { if let before { CellaLink(cellaText("before", "Previous"), action: before) } }
                    .frame(maxWidth: .infinity, alignment: .leading)
                Text(place).appFont(.captionSm).foregroundStyle(Color.secondaryText).multilineTextAlignment(.center)
                HStack { if let after { CellaLink(cellaText("next", "Next"), action: after) } }
                    .frame(maxWidth: .infinity, alignment: .trailing)
            }
            .padding(.vertical, 4)
            .cellaColumn()
        }
        .background(Color.pageBackground.ignoresSafeArea())
        .cellaTitle(title, over: true)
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
            CellaListHead(latin: "Bíblia Sacra", about: Library.bibleSource)
            if let last { CellaRow(title: Library.place(last)) { open("bible:\(last)") } }
            CellaChoices(options: [("ot", cellaText("old_testament", "Old Testament")), ("nt", cellaText("new_testament", "New Testament"))], chosen: shown) { part = $0 }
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
    @AppStorage(SettingsKey.language) private var languageRaw = LanguageMode.both.rawValue
    /// The first verse of each chapter of a short book.
    @State private var verses: [String] = []

    var body: some View {
        if let b = Library.info(id) {
            // A short book names its chapters by their first verse; the numbers of the
            // others spread over the page, and a long book scrolls.
            let short = b.chapters <= 8
            let across = b.chapters <= 15 ? 3 : b.chapters <= 24 ? 4 : b.chapters <= 40 ? 5 : 6
            let rows = short ? b.chapters : (b.chapters + across - 1) / across
            GeometryReader { geo in
                let height = min(max((geo.size.height - 100) / CGFloat(rows), short ? 56 : 54), 112)
                CellaPageFrame(title: Library.name(b)) {
                    CellaListHead(latin: b.lat)
                    if short {
                        ForEach(1...b.chapters, id: \.self) { n in
                            CellaRow(title: Library.title(BibleRef(book: id, chapter: n)), sub: verses.indices.contains(n - 1) ? verses[n - 1] : "",
                                     long: true, height: height) { open("bible:\(id):\(n)") }
                        }
                    } else {
                        ForEach(0..<rows, id: \.self) { r in
                            HStack(spacing: 0) {
                                ForEach(1...across, id: \.self) { i in number(r * across + i, of: b, height) }
                            }
                            Hairline(color: CellaStyle.line)
                        }
                    }
                }
            }
            .task(id: id) {
                guard short else { return }
                let book = id, language = ContentStore.shared.vernacular, latin = languageRaw == LanguageMode.latinOnly.rawValue
                let text = await Task.detached(operation: { Library.book(book, in: language) }).value
                verses = (latin ? text?.lat : text?.eng)?.map { $0.first ?? "" } ?? []
            }
        }
    }

    @ViewBuilder
    private func number(_ n: Int, of b: BibleBookInfo, _ height: CGFloat) -> some View {
        if n <= b.chapters {
            Button { open("bible:\(id):\(n)") } label: {
                Text("\(n)").appFont(.scaledSystem(20, weight: .medium, design: .serif).italic()).foregroundStyle(Color.primaryText)
                    .lineLimit(1).minimumScaleFactor(0.6)
                    .frame(maxWidth: .infinity, minHeight: height).contentShape(Rectangle())
            }
            .buttonStyle(.plain)
        } else {
            Color.clear.frame(maxWidth: .infinity, minHeight: height, maxHeight: height)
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
                let place = Library.title(BibleRef(book: book, chapter: n))
                ChapterPage(title: cellaText("bible", "The Holy Bible"), place: place, key: place,
                            before: first ? nil : { turn(-1, info, n) }, after: last ? nil : { turn(1, info, n) }) {
                    CellaBand(title: place, sub: info.lat)
                    CellaChoices(options: CellaLanguage.options + [("both", cellaText("both", "Both"))], chosen: show) { picked = $0 }
                        .cellaColumn()
                        .padding(.top, 12).padding(.bottom, 4)
                } content: {
                    if let text, text.id == book {
                        verses(text.book, n)
                    }
                }
                .task(id: book) {
                    let id = book, language = ContentStore.shared.vernacular
                    if let read = await Task.detached(operation: { Library.book(id, in: language) }).value, id == book { text = (id, read) }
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
                        .appFont(.body)
                        .foregroundStyle(Color.primaryText)
                        .lineSpacing(5)
                    if show == "both" {
                        Text(lat[v - 1]).appFont(.bodyIt).foregroundStyle(Color.secondaryText).lineSpacing(3)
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
        let latin = languageRaw == LanguageMode.latinOnly.rawValue
        let books = Library.imitation.books
        CellaPageFrame(title: cellaText("imitation", "The Imitation of Christ")) {
            CellaListHead(latin: "De imitatióne Christi", about: "Thomas a Kempis")
            CellaChoices(options: books.indices.map { ("\($0 + 1)", CellaDay.romanNumeral($0 + 1)) }, chosen: "\(book)") { book = Int($0) ?? 1 }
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
            let ids = CellaDay.imitationIds
            let i = ids.firstIndex(of: at) ?? 0
            let id = at.cut("-")
            ChapterPage(title: cellaText("imitation", "The Imitation of Christ"), place: "\(CellaDay.romanNumeral(Int(id.0) ?? 0)), \(id.1)", key: at,
                        before: i > 0 ? { at = ids[i - 1] } : nil, after: i + 1 < ids.count ? { at = ids[i + 1] } : nil) {
                CellaBand(title: latin ? ch.lat : ch.eng, sub: CellaPages.bookAndChapter(at))
                CellaLanguage(latin: $latin)
            } content: {
                CellaParagraphs(latin ? ch.l : ch.e)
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
            CellaListHead(latin: "Annus litúrgicus", about: "Dom Prosper Guéranger")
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
            CellaListHead(latin: "Annus litúrgicus", about: "Dom Prosper Guéranger")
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
            ChapterPage(title: cellaText("year", "The Liturgical Year"), place: ch.volTitle, key: "\(at)",
                        before: i > 0 ? { at = year[i - 1].id } : nil, after: i + 1 < year.count ? { at = year[i + 1].id } : nil) {
                CellaBand(title: ch.title, sub: ch.volTitle).padding(.bottom, 14)
            } content: {
                if let text, text.id == at { CellaParagraphs(text.paragraphs) }
            }
            .task(id: at) {
                let language = ContentStore.shared.vernacular
                let read = await Task.detached(operation: { Library.yearText(ch, in: language) }).value
                if ch.id == at { text = (ch.id, read) }
            }
        }
    }
}
