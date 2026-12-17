import Foundation

// Matches Introibo/Resources/confession_examen.json.
// Each commandment has its English commandment text, Latin form,
// and a short list of self-examination questions.

struct ExamenEntry: Identifiable, Decodable, Hashable {
    let num: String         // Roman numeral I...X
    var commandment: String
    let latin: String
    var questions: [String]

    var id: String { num }
}

// Matches Introibo/Resources/confession_guides.json.
// Two guided paths ("Liber I" guided, "Liber II" after St. Catherine).

struct ConfessionGuide: Identifiable, Decodable, Hashable {
    let slug: String
    let name: String
    var title: String
    let subtitle: String?
    var steps: [Step]
    /// A closing prayer (Liber II: St Catherine's), shown after the steps.
    var prayer: GuidePrayer? = nil

    var id: String { slug }

    struct GuidePrayer: Decodable, Hashable {
        var label: String
        var text: String
        var attribution: String?
    }

    struct Step: Decodable, Hashable {
        let num: String       // i, ii, iii, ...
        var title: String
        let latin: String?
        var body: String
    }
}
