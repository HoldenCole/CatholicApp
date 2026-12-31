import Foundation

/// A place in the Bible: a book id of bible_index.json, a chapter and the verses named (1-based).
struct BibleRef: Hashable {
    let book: String
    let chapter: Int
    var verse: Int? = nil
    var lastVerse: Int? = nil
    var link: String { "bible:\(book):\(chapter)" + (verse.map { ":\($0)" } ?? "") }
}

/// The books read from the Cella tab and the home page: the Vulgate and
/// Douay-Rheims Bible, the Imitation of Christ, and Dom Guéranger's Liturgical
/// Year. They are large, so each is read from the bundle when first opened.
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
    static let imitation: Imitation = read("imitation", as: Imitation.self) ?? Imitation()
    static let year: [YearChapter] = read("gueranger_index", as: [YearChapter].self) ?? []

    /// The book and the volume last opened. Screens read them off the main
    /// thread, so the lock keeps the two caches whole.
    private final class Opened: @unchecked Sendable {
        private let lock = NSLock()
        private var book: (id: String, text: BibleBook)?
        private var volume: (n: Int, text: [String: [String]])?

        func book(_ id: String) -> BibleBook? {
            lock.lock(); defer { lock.unlock() }
            if let b = book, b.id == id { return b.text }
            guard let text = read("bible_\(id.lowercased())", as: BibleBook.self) else { return nil }
            book = (id, text)
            return text
        }

        func volume(_ n: Int) -> [String: [String]] {
            lock.lock(); defer { lock.unlock() }
            if let v = volume, v.n == n { return v.text }
            let text = read(String(format: "gueranger_%02d", n), as: [String: [String]].self) ?? [:]
            volume = (n, text)
            return text
        }
    }
    private static let opened = Opened()

    /// The text of a book; the last one opened is kept.
    static func book(_ id: String) -> BibleBook? { opened.book(id) }

    /// The paragraphs of a chapter of the Liturgical Year; an empty one marks a passage left out.
    static func yearText(_ c: YearChapter) -> [String] { opened.volume(c.vol)["\(c.id)"] ?? [] }

    static func info(_ id: String) -> BibleBookInfo? { bible.first { $0.id == id } }

    /// The library's English texts are shown to English readers only; the others read the Latin.
    static var hasVernacular: Bool { ContentStore.shared.vernacular == .english }

    static func name(_ b: BibleBookInfo) -> String {
        switch ContentStore.shared.vernacular {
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
