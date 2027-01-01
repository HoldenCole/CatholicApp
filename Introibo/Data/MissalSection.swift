import Foundation

// Matches Introibo/Resources/missal.json.
// 13 sections of the Ordinary of the Mass, in order.

struct MissalSection: Identifiable, Decodable, Hashable {
    let slug: String
    let label: String?
    let title: String
    // Vernacular fields are `var` so the Spanish overlay can rewrite them
    // in place (ContentStore.applyVernacularOverlay).
    var english: String?
    var body: [Line]
    /// A ceremony's name in the list of the day's parts, where it opens one.
    var contents: String? = nil

    var id: String { slug }

    /// The Prayers at the Foot of the Altar as said in Passiontide and at
    /// Requiems: Psalm 42 (Júdica me … Sicut erat) and the antiphon repeated
    /// after it are left out; the sign of the cross, the antiphon Introíbo
    /// said once and the Adjutórium remain. Any other section is unchanged.
    /// Android mirror: MissalSection.withoutPsalm42().
    func withoutPsalm42() -> MissalSection {
        guard slug == "preces",
              let start = body.firstIndex(where: { $0.lat.contains("Júdica me, Deus") }),
              let end = body.firstIndex(where: { $0.lat.contains("Adjutórium nostrum") }),
              start < end else { return self }
        var s = self
        s.body = Array(body[..<start]) + Array(body[end...])
        for i in s.body.indices where (s.body[i].rubric ?? "").contains("42") { s.body[i].rubric = nil }
        return s
    }

    struct Line: Decodable, Hashable {
        var lat: String
        var eng: String
        var rubric: String? = nil
    }
}
