import Foundation

struct MassProper: Identifiable, Decodable, Hashable {
    let slug: String
    let title: String
    let english: String
    let rank: Int
    let color: String
    let season: String?
    var introit: ProperText
    let collect: ProperText
    let epistle: ProperReading
    var gradual: ProperText?
    let alleluia: ProperText?
    let tract: ProperText?
    let sequence: ProperText?
    let gospel: ProperReading
    var offertory: ProperText
    let secret: ProperText
    var communion: ProperText
    let postcommunion: ProperText
    /// The Oratio super populum (Lenten ferias).
    var superPopulum: ProperText? = nil
    /// The lessons before the Epistle (Ember days …).
    var lessons: [MassLesson]? = nil
    let preface: String?
    // Optional rubric hints from DO data (rule.gloria, rule.credo).
    // When present, override the rank-based heuristic.
    var glorOverride: Bool? = nil
    var credoOverride: Bool? = nil
    var related: [RelatedLink]? = nil

    var id: String { slug }

    /// English feast/feria name, resolved lazily from the translation map.
    /// Falls back to the stored `english` field (which is the Latin title)
    /// if no translation exists.
    var englishTitle: String {
        ContentStore.shared.ordoNameEnglish(title) ?? english
    }
}

/// A lesson before the Epistle, with its chant and the collect after it.
struct MassLesson: Decodable, Hashable {
    let lesson: ProperReading
    let chant: ProperText?
    let hymn: Bool
    let collect: ProperText?
}

struct ProperText: Decodable, Hashable {
    let lat: String
    // `var` so the Spanish propers overlay can rewrite the vernacular side
    // in place (ContentStore.applyVernacularOverlay); lat and ref untouched.
    var eng: String
    var ref: String? = nil
}

struct ProperReading: Decodable, Hashable {
    let ref: String
    let lat: String
    let eng: String
}
