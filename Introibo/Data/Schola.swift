import Foundation

// The Schola Latina course (schola.json; schola_es.json / schola_fr.json for
// the vernaculars, same structure). Format: docs/schola-format.md.
// Pages and exercises are flat records keyed by `type` / `kind`.
// Android mirror: data/model/Schola.kt and data/schola/ScholaProgress.kt.

struct ScholaCourse: Decodable {
    var version: Int = 1
    var chapters: [ScholaChapter] = []
    var lessons: [ScholaLesson] = []
    var words: [ScholaWord] = []

    func lesson(_ id: String) -> ScholaLesson? { lessons.first { $0.id == id } }
    func word(_ id: String) -> ScholaWord? { words.first { $0.id == id } }
    func lessons(in chapter: String) -> [ScholaLesson] { lessons.filter { $0.chapter == chapter } }
}

struct ScholaChapter: Decodable, Identifiable {
    let id: String
    let num: Int
    let latin: String
    let title: String
    let blurb: String
}

struct ScholaWord: Decodable, Identifiable, Hashable {
    let id: String
    let lat: String
    let phon: String
    let eng: String
    let note: String?
}

struct ScholaLesson: Decodable, Identifiable {
    let id: String
    let chapter: String
    let num: Int
    let title: String
    let latin: String
    let summary: String
    let words: [String]
    let pages: [ScholaPage]
    let check: [ScholaPage]

    /// Right answers needed to pass the check: 80%, rounded up.
    var passMark: Int { (check.count * 4 + 4) / 5 }

    enum CodingKeys: String, CodingKey { case id, chapter, num, title, latin, summary, words, pages, check }
    init(from d: Decoder) throws {
        let c = try d.container(keyedBy: CodingKeys.self)
        id = try c.decode(String.self, forKey: .id)
        chapter = try c.decode(String.self, forKey: .chapter)
        num = try c.decode(Int.self, forKey: .num)
        title = try c.decode(String.self, forKey: .title)
        latin = try c.decode(String.self, forKey: .latin)
        summary = try c.decode(String.self, forKey: .summary)
        words = try c.decodeIfPresent([String].self, forKey: .words) ?? []
        pages = try c.decodeIfPresent([ScholaPage].self, forKey: .pages) ?? []
        check = try c.decodeIfPresent([ScholaPage].self, forKey: .check) ?? []
    }
}

/// A page (teach, reading) or an exercise (type "exercise", or a check item).
struct ScholaPage: Decodable {
    var type: String = "exercise"
    var title: String?
    var body: String?
    var example: ScholaExample?
    var table: ScholaTable?
    var note: String?
    var lines: [ScholaLine]?
    // exercise
    var kind: String?
    var prompt: String?
    var explain: String?
    var options: [String]?
    var answer: Int?
    var pairs: [[String]]?
    var tiles: [String]?
    var extra: [String]?
    var before: String?
    var after: String?
    var eng: String?
    var side: String?

    var isExercise: Bool { type == "exercise" }

    enum CodingKeys: String, CodingKey {
        case type, title, body, example, table, note, lines, kind, prompt, explain, options, answer, pairs, tiles, extra, before, after, eng, side
    }
    init(from d: Decoder) throws {
        let c = try d.container(keyedBy: CodingKeys.self)
        type = try c.decodeIfPresent(String.self, forKey: .type) ?? "exercise"
        title = try c.decodeIfPresent(String.self, forKey: .title)
        body = try c.decodeIfPresent(String.self, forKey: .body)
        example = try c.decodeIfPresent(ScholaExample.self, forKey: .example)
        table = try c.decodeIfPresent(ScholaTable.self, forKey: .table)
        note = try c.decodeIfPresent(String.self, forKey: .note)
        lines = try c.decodeIfPresent([ScholaLine].self, forKey: .lines)
        kind = try c.decodeIfPresent(String.self, forKey: .kind)
        prompt = try c.decodeIfPresent(String.self, forKey: .prompt)
        explain = try c.decodeIfPresent(String.self, forKey: .explain)
        options = try c.decodeIfPresent([String].self, forKey: .options)
        answer = try c.decodeIfPresent(Int.self, forKey: .answer)
        pairs = try c.decodeIfPresent([[String]].self, forKey: .pairs)
        tiles = try c.decodeIfPresent([String].self, forKey: .tiles)
        extra = try c.decodeIfPresent([String].self, forKey: .extra)
        before = try c.decodeIfPresent(String.self, forKey: .before)
        after = try c.decodeIfPresent(String.self, forKey: .after)
        eng = try c.decodeIfPresent(String.self, forKey: .eng)
        side = try c.decodeIfPresent(String.self, forKey: .side)
    }
}

struct ScholaExample: Decodable {
    let lat: String
    let eng: String
    let gloss: [ScholaGloss]

    enum CodingKeys: String, CodingKey { case lat, eng, gloss }
    init(from d: Decoder) throws {
        let c = try d.container(keyedBy: CodingKeys.self)
        lat = try c.decode(String.self, forKey: .lat)
        eng = try c.decode(String.self, forKey: .eng)
        gloss = try c.decodeIfPresent([ScholaGloss].self, forKey: .gloss) ?? []
    }
}

struct ScholaGloss: Decodable {
    let lat: String
    let eng: String
    let mark: Bool

    enum CodingKeys: String, CodingKey { case lat, eng, mark }
    init(from d: Decoder) throws {
        let c = try d.container(keyedBy: CodingKeys.self)
        lat = try c.decode(String.self, forKey: .lat)
        eng = try c.decode(String.self, forKey: .eng)
        mark = try c.decodeIfPresent(Bool.self, forKey: .mark) ?? false
    }
}

struct ScholaTable: Decodable {
    let caption: String?
    let head: [String]?
    let rows: [[String]]
}

struct ScholaLine: Decodable {
    let lat: String
    let eng: String
    let phon: String?
}

// MARK: - Progress

/// What the reader has done in the Schola tab, kept as one JSON record
/// (UserDefaults key "schola.progress"; the same shape on Android). Pure
/// values: every change returns a new record. Nothing here is shown outside
/// the Schola tab, and there are no streaks.
struct ScholaProgress: Codable, Equatable {
    struct LessonState: Codable, Equatable {
        var page: Int = 0
        var passed: Bool = false
        var best: Int = 0

        init(page: Int = 0, passed: Bool = false, best: Int = 0) { self.page = page; self.passed = passed; self.best = best }
        init(from d: Decoder) throws {
            let c = try d.container(keyedBy: CodingKeys.self)
            page = try c.decodeIfPresent(Int.self, forKey: .page) ?? 0
            passed = try c.decodeIfPresent(Bool.self, forKey: .passed) ?? false
            best = try c.decodeIfPresent(Int.self, forKey: .best) ?? 0
        }
    }
    /// A word in review: its box (0–5) and the day it is next due (yyyy-mm-dd).
    struct WordState: Codable, Equatable {
        var box: Int = 0
        var due: String

        init(box: Int = 0, due: String) { self.box = box; self.due = due }
        init(from d: Decoder) throws {
            let c = try d.container(keyedBy: CodingKeys.self)
            box = try c.decodeIfPresent(Int.self, forKey: .box) ?? 0
            due = try c.decode(String.self, forKey: .due)
        }
    }

    var lessons: [String: LessonState] = [:]
    var words: [String: WordState] = [:]
    /// The lesson last opened, for the Continue card.
    var current: String? = nil

    /// Days until a word is due again, by box.
    static let intervals = [1, 2, 4, 8, 16, 32]

    init() {}
    init(from d: Decoder) throws {
        let c = try d.container(keyedBy: CodingKeys.self)
        lessons = try c.decodeIfPresent([String: LessonState].self, forKey: .lessons) ?? [:]
        words = try c.decodeIfPresent([String: WordState].self, forKey: .words) ?? [:]
        current = try c.decodeIfPresent(String.self, forKey: .current)
    }

    func state(_ lesson: String) -> LessonState { lessons[lesson] ?? LessonState() }
    func passed(_ lesson: String) -> Bool { lessons[lesson]?.passed == true }

    /// The reader opened `lesson` and reached `page`.
    func reached(_ lesson: String, page: Int) -> ScholaProgress {
        var p = self
        var s = state(lesson)
        s.page = max(s.page, page)
        p.lessons[lesson] = s
        p.current = lesson
        return p
    }

    /// The check of `lesson` was finished with `score` right; passing puts its words into review, due tomorrow.
    func finishedCheck(_ lesson: ScholaLesson, score: Int, today: Date) -> ScholaProgress {
        var p = self
        var s = state(lesson.id)
        let pass = score >= lesson.passMark
        s.passed = s.passed || pass
        s.best = max(s.best, score)
        s.page = lesson.pages.count
        p.lessons[lesson.id] = s
        if pass {
            let due = ScholaProgress.day(today, plus: 1)
            for id in lesson.words where p.words[id] == nil { p.words[id] = WordState(box: 0, due: due) }
        }
        return p
    }

    /// The lesson the Continue card offers: the one in progress, else the first not passed.
    func continueWith(_ course: ScholaCourse) -> ScholaLesson? {
        if let id = current, let l = course.lesson(id), !passed(l.id) { return l }
        return course.lessons.first { !passed($0.id) }
    }

    func dueWords(_ course: ScholaCourse, today: Date) -> [ScholaWord] {
        let t = ScholaProgress.day(today, plus: 0)
        return course.words.filter { w in words[w.id].map { $0.due <= t } ?? false }
    }

    /// The words met so far: those of every passed lesson, in course order.
    func knownWords(_ course: ScholaCourse) -> [ScholaWord] {
        course.lessons.filter { passed($0.id) }.flatMap { $0.words }.compactMap { course.word($0) }
    }

    /// A review answer: right moves the word up a box, wrong sends it back to box 0, due tomorrow.
    func reviewed(_ word: String, right: Bool, today: Date) -> ScholaProgress {
        guard let s = words[word] else { return self }
        var p = self
        let box = right ? min(s.box + 1, ScholaProgress.intervals.count - 1) : 0
        let days = right ? ScholaProgress.intervals[box] : 1
        p.words[word] = WordState(box: box, due: ScholaProgress.day(today, plus: days))
        return p
    }

    /// yyyy-mm-dd of `date` + `plus` days, in the local calendar.
    static func day(_ date: Date, plus: Int) -> String {
        let cal = Calendar(identifier: .gregorian)
        let d = cal.date(byAdding: .day, value: plus, to: date) ?? date
        let c = cal.dateComponents(in: TimeZone.current, from: d)
        return String(format: "%04d-%02d-%02d", c.year ?? 0, c.month ?? 0, c.day ?? 0)
    }

    static func date(_ day: String) -> Date? {
        let f = DateFormatter()
        f.calendar = Calendar(identifier: .gregorian)
        f.locale = Locale(identifier: "en_US_POSIX")
        f.timeZone = .current
        f.dateFormat = "yyyy-MM-dd"
        return f.date(from: day)
    }
}

/// Marking one exercise. Shared by the lesson pages, the check and review.
enum ScholaGrading {
    static func option(_ page: ScholaPage, picked: Int) -> Bool { page.answer == picked }
    static func build(_ page: ScholaPage, placed: [String]) -> Bool { placed == (page.tiles ?? []) }
    static func match(_ page: ScholaPage, chosen: [String: String]) -> Bool {
        (page.pairs ?? []).allSatisfy { $0.count == 2 && chosen[$0[0]] == $0[1] }
    }
}

/// A review question for one word. Forward: its Latin is shown and its meaning
/// picked from up to four; `reverse`: the meaning is shown and the Latin picked.
struct ReviewQuestion {
    let word: ScholaWord
    let options: [String]
    let answer: Int
    let reverse: Bool
}

enum ScholaReview {
    /// The meanings in a gloss ("to grant, to bestow" → to grant, to bestow): a distractor may share none.
    static func senses(_ w: ScholaWord) -> Set<String> {
        Set(w.eng.lowercased().split(whereSeparator: { ",;/".contains($0) })
            .map { $0.trimmingCharacters(in: .whitespaces).trimmingCharacters(in: CharacterSet(charactersIn: "()")) }
            .filter { !$0.isEmpty })
    }

    static func questions(due: [ScholaWord], known: [ScholaWord], limit: Int = 20) -> [ReviewQuestion] {
        due.shuffled().prefix(limit).enumerated().map { i, w in
            let reverse = i % 3 == 2
            let face: (ScholaWord) -> String = reverse ? { $0.lat } : { $0.eng }
            var seen = Set<String>()
            let mine = senses(w)
            let others = known.filter { $0.id != w.id && face($0) != face(w) && senses($0).isDisjoint(with: mine) }.map(face)
                .filter { seen.insert($0).inserted }.shuffled().prefix(3)
            let options = (Array(others) + [face(w)]).shuffled()
            return ReviewQuestion(word: w, options: options, answer: options.firstIndex(of: face(w)) ?? 0, reverse: reverse)
        }
    }
}
