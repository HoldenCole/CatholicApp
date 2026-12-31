import Foundation

// The content files of the Cella tab and its library (devotions.json,
// spiritualities.json, bible_*.json, imitation.json, gueranger_*.json).
// Android mirror: data/model/Cella.kt.

/// A devotion prayed in steps: a novena (nine days) or a chaplet (one).
struct Devotion: Decodable, Hashable, Identifiable {
    let slug: String
    let title: String
    let sub: String
    /// "novena" or "steps".
    let kind: String
    let at: String
    let note: String
    let source: String
    let days: [Day]

    struct Day: Decodable, Hashable {
        let title: String
        let steps: [Step]
    }

    struct Step: Decodable, Hashable {
        let h: String
        /// "I", "II" for the points of a meditation; "Six small beads" on a chaplet.
        let n: String?
        /// Said this many times, on as many beads.
        let times: Int?
        let lines: [Line]
    }

    struct Line: Decodable, Hashable {
        let eng: String
        let lat: String?
    }

    var id: String { slug }
    var isNovena: Bool { kind == "novena" }
}

/// A school of spirituality, with what it recommends.
struct Spirituality: Decodable, Hashable, Identifiable {
    let id: String
    let name: String
    let sub: String
    let lat: String
    let eng: String
    let ref: String
    let about: String
    let devotions: [Item]
    let practices: [Practice]
    let saints: [String]
    let reading: [Reading]
    let feasts: [Feast]

    struct Item: Decodable, Hashable { let id: String; let at: String }

    struct Practice: Decodable, Hashable, Identifiable {
        let id: String
        let t: String
        let d: String
        let at: String
        let link: String?
    }

    struct Reading: Decodable, Hashable { let t: String; let d: String; let link: String }

    /// A feast of the order, on `md` ("MM-dd").
    struct Feast: Decodable, Hashable { let md: String; let name: String }
}

struct BibleBookInfo: Decodable, Hashable, Identifiable {
    let id: String
    let nt: Bool
    let chapters: Int
    let lat: String
    let eng: String
    let es: String
    let fr: String
}

/// One book: chapters of verses, the same count in Latin and in the reader's language (`eng`).
struct BibleBook: Decodable {
    let lat: [[String]]
    var eng: [[String]]
}

/// The Imitation of Christ. `Chapter.eng` and `Chapter.e` are in the reader's language. A paragraph that
/// begins with "_" names who speaks, or a prayer.
struct Imitation: Decodable {
    var books: [Book] = []

    struct Book: Decodable {
        let lat: String
        var eng: String
        var chapters: [Chapter]
    }

    struct Chapter: Decodable, Hashable {
        var eng: String
        let lat: String
        var e: [String]
        let l: [String]
    }
}

/// A book of the Imitation in Spanish or French (imitation_es.json, imitation_fr.json).
struct ImitationTranslation: Decodable {
    let title: String
    let chapters: [Chapter]

    struct Chapter: Decodable {
        let title: String
        let text: [String]
    }
}

/// A chapter of Dom Guéranger's Liturgical Year. `key` says when it is read (GuerangerYear).
/// Library.year gives `title` and `volTitle` in the reader's language.
struct YearChapter: Decodable, Hashable, Identifiable {
    let id: Int
    let key: String
    var title: String
    let vol: Int
    var volTitle: String
    let es: String
    let fr: String
    let volEs: String
    let volFr: String
}
