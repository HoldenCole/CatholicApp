import Foundation

/// A place in the Bible: a book id of bible_index.json, a chapter and the verses named (1-based).
struct BibleRef: Hashable {
    let book: String
    let chapter: Int
    var verse: Int? = nil
    var lastVerse: Int? = nil
    var link: String { "bible:\(book):\(chapter)" + (verse.map { ":\($0)" } ?? "") }
}

/// The books read from the Cella tab and the home page: the Bible (the Vulgate
/// beside the Douay-Rheims, Torres Amat or Fillion), the Imitation of Christ, and
/// Dom Guéranger's Liturgical Year, in the reader's language. They are large, so
/// each is read from the bundle when first opened. The English (and the Latin) is
/// in the file without an ending, the translations in *_es.json and *_fr.json.
/// Android mirror: data/cella/Library.kt.
enum Library {
    private static func read<T: Decodable>(_ name: String, as type: T.Type) -> T? {
        guard let url = Bundle.main.url(forResource: name, withExtension: "json") else {
            assertionFailure("\(name).json missing from bundle")
            return nil
        }
        do { return try JSONDecoder().decode(T.self, from: Data(contentsOf: url)) } catch {
            assertionFailure("Failed to decode \(name).json: \(error)")
            return nil
        }
    }

    static let bible: [BibleBookInfo] = read("bible_index", as: [BibleBookInfo].self) ?? []
    private static let yearIndex: [YearChapter] = read("gueranger_index", as: [YearChapter].self) ?? []

    private static var language: VernacularLanguage { ContentStore.shared.vernacular }

    /// How the names of the translated files end.
    private static func ending(_ l: VernacularLanguage) -> String { l == .english ? "" : "_\(l.rawValue)" }

    /// What was last opened, with the language it was read in. Screens read the
    /// long texts off the main thread, so the lock keeps the caches whole.
    private final class Opened: @unchecked Sendable {
        private let lock = NSLock()
        private var imitation: (end: String, text: Imitation)?
        private var year: (language: VernacularLanguage, index: [YearChapter])?
        private var book: (file: String, text: BibleBook)?
        private var volume: (file: String, text: [String: [String]])?

        func imitation(_ l: VernacularLanguage) -> Imitation {
            lock.lock(); defer { lock.unlock() }
            let end = ending(l)
            if let i = imitation, i.end == end { return i.text }
            guard var text = read("imitation", as: Imitation.self) else { return Imitation() }
            if !end.isEmpty, let t = read("imitation\(end)", as: [ImitationTranslation].self) {
                for (b, x) in zip(text.books.indices, t) {
                    text.books[b].eng = x.title
                    for (c, y) in zip(text.books[b].chapters.indices, x.chapters) {
                        text.books[b].chapters[c].eng = y.title
                        text.books[b].chapters[c].e = y.text
                    }
                }
            }
            imitation = (end, text)
            return text
        }

        func year(_ l: VernacularLanguage) -> [YearChapter] {
            lock.lock(); defer { lock.unlock() }
            if let y = year, y.language == l { return y.index }
            let index = l == .english ? yearIndex : yearIndex.map { c in
                var c = c
                c.title = l == .spanish ? c.es : c.fr
                c.volTitle = l == .spanish ? c.volEs : c.volFr
                return c
            }
            year = (l, index)
            return index
        }

        func book(_ id: String, _ l: VernacularLanguage) -> BibleBook? {
            lock.lock(); defer { lock.unlock() }
            let name = "bible_\(id.lowercased())", file = name + ending(l)
            if let b = book, b.file == file { return b.text }
            guard var text = read(name, as: BibleBook.self) else { return nil }
            if file != name, let t = read(file, as: [[String]].self) { text.eng = t }
            book = (file, text)
            return text
        }

        func volume(_ n: Int, _ l: VernacularLanguage) -> [String: [String]] {
            lock.lock(); defer { lock.unlock() }
            let file = String(format: "gueranger_%02d", n) + ending(l)
            if let v = volume, v.file == file { return v.text }
            let text = read(file, as: [String: [String]].self) ?? [:]
            volume = (file, text)
            return text
        }
    }
    private static let opened = Opened()

    static var imitation: Imitation { opened.imitation(language) }
    static var year: [YearChapter] { opened.year(language) }

    /// The text of a book; the last one opened is kept.
    static func book(_ id: String, in language: VernacularLanguage? = nil) -> BibleBook? { opened.book(id, language ?? self.language) }

    /// The paragraphs of a chapter of the Liturgical Year; an empty one marks a passage left out.
    static func yearText(_ c: YearChapter, in language: VernacularLanguage? = nil) -> [String] {
        opened.volume(c.vol, language ?? self.language)["\(c.id)"] ?? []
    }

    static func info(_ id: String) -> BibleBookInfo? { bible.first { $0.id == id } }

    /// The Bible's two texts by name.
    static var bibleSource: String {
        let name: String
        switch language {
        case .spanish: name = "Torres Amat"
        case .french: name = "Fillion"
        case .english: name = "Douay-Rheims"
        }
        return name + " · Vulgata"
    }

    static func name(_ b: BibleBookInfo) -> String {
        switch language {
        case .spanish: return b.es
        case .french: return b.fr
        case .english: return b.eng
        }
    }

    // Psalms 115 and 147 go on with the verses of the psalm before, as in the Vulgate: 10–19 and 12–20.
    private static let resumed = [115: 9, 147: 11]

    /// The number printed at a verse (`verse` counts from 1 in the chapter).
    static func verseNumber(_ book: String, _ chapter: Int, _ verse: Int) -> Int {
        verse + (book == "PSA" ? resumed[chapter] ?? 0 : 0)
    }

    /// "Matthew 5" in the reader's language.
    static func title(_ ref: BibleRef) -> String { (info(ref.book).map { name($0) } ?? ref.book) + " \(ref.chapter)" }

    // The Missal's and the Office's own abbreviations, as Divinum Officium writes them.
    private static let abbreviations: [String: String] = {
        let table = """
            GEN gen; EXO ex exod; LEV lev; NUM num; DEU deut; JOS jos; JDG jud judic; RUT ruth; 1SA 1reg; 2SA 2reg;
            1KI 3reg; 2KI 4reg; 1CH 1par; 2CH 2par; EZR 1esdr; NEH neh 2esdr; TOB tob; JDT judith jdt; EST esth;
            JOB job; PSA ps; PRO prov; ECC eccl eccle; SNG cant; WIS sap; SIR eccli; ISA is isa isai; JER jer; LAM thren lam;
            BAR bar; EZK ezech; DAN dan; HOS osee os; JOL joel; AMO amos; OBA abd; JON jon jonae; MIC mich; NAM nah;
            HAB hab; ZEP soph; HAG agg; ZEC zach; MAL mal malach; 1MA 1mach; 2MA 2mach;
            MAT matt; MRK marc; LUK luc; JHN joann joannes joh ioannes; ACT act acts; ROM rom; 1CO 1cor; 2CO 2cor; GAL gal;
            EPH eph ephes; PHP phil philipp; COL col; 1TH 1thess; 2TH 2thess; 1TI 1tim; 2TI 2tim; TIT tit; PHM philem;
            HEB heb hebr; JAS jac jas jc; 1PE 1pet 1petri; 2PE 2pet 2petri; 1JN 1joann 1joannes 1joannnes 1ioannnes 1john;
            2JN 2joann; 3JN 3joann; JUD judae; REV apoc
            """
        var out: [String: String] = [:]
        for row in table.split(separator: ";") {
            let w = row.split(whereSeparator: \.isWhitespace).map(String.init)
            for a in w.dropFirst() { out[a] = w[0] }
        }
        return out
    }()

    /// The place a reference of the Missal names ("Luc 21:25-33", "1 Pet 3:8-15"), or nil.
    static func parse(_ ref: String) -> BibleRef? {
        let s = ref.trimmingCharacters(in: .whitespacesAndNewlines)
        guard let m = s.groups(#"^((?:\d\.? ?)?\p{L}+)\.? ?(\d+)(?:[:,. ]+(\d+)(?:-(\d+))?)?"#), let chapter = Int(m[2]) else { return nil }
        let key = m[1].lowercased().replacingOccurrences(of: "æ", with: "ae")
            .folding(options: .diacriticInsensitive, locale: Locale(identifier: "en_US_POSIX"))
            .filter { $0.isLetter || $0.isNumber }
        // "Jud 1:17": St. Jude has one chapter; Judges is cited as "Judic".
        guard let id = key == "jud" && chapter == 1 ? "JUD" : abbreviations[key], let b = info(id),
              chapter >= 1, chapter <= b.chapters else { return nil }
        func verse(_ s: String) -> Int? {
            guard let v = Int(s) else { return nil }
            let shift = verseNumber(id, chapter, v) - v
            return v - shift > 0 ? v - shift : v
        }
        return BibleRef(book: id, chapter: chapter, verse: verse(m[3]), lastVerse: verse(m[4]))
    }
}

extension String {
    /// The groups of the first match (empty strings for those that took no part), or nil.
    func groups(_ pattern: String) -> [String]? { allGroups(pattern).first }

    func allGroups(_ pattern: String) -> [[String]] {
        guard let re = try? NSRegularExpression(pattern: pattern) else { return [] }
        let ns = self as NSString
        return re.matches(in: self, range: NSRange(location: 0, length: ns.length)).map { m in
            (0..<m.numberOfRanges).map { i in
                let r = m.range(at: i)
                return r.location == NSNotFound ? "" : ns.substring(with: r)
            }
        }
    }

    /// The text before and after the first `mark`; the whole and "" when it is not there.
    func cut(_ mark: Character) -> (String, String) {
        guard let i = firstIndex(of: mark) else { return (self, "") }
        return (String(self[..<i]), String(self[index(after: i)...]))
    }
}
