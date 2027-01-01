import Foundation

/// mass_commemorations.json: the prayers said after the Mass's own Collect,
/// Secret and Postcommunion, by book and date (scripts/mass_qa/build_commemorations.py).
/// Android mirror: MassCommemorations (data/model/MassCommemorations.kt).
struct MassCommemorations: Decodable {
    /// The endings of the prayers ("per" → Per Dóminum nostrum …).
    var conclusions: [String: ProperText] = [:]
    var prayers: [String: SecondPrayers] = [:]
    /// Book → date → the ids of the day, in order, parted by spaces. Signs before
    /// an id: "&" under one conclusion with the prayer before it, "|" or this one
    /// instead, "?" at the priest's choice.
    var days: [String: [String: String]] = [:]
    /// Before 1955: date → the id of the commemoration whose Gospel is the last
    /// one in place of St John's Prologue, and the Mass that has that Gospel.
    var lastGospels: [String: String] = [:]

    enum CodingKeys: String, CodingKey {
        case conclusions, prayers, days
        case lastGospels = "last_gospels"
    }
}

/// One commemoration (or other added prayer) with its Collect, Secret and Postcommunion.
struct SecondPrayers: Decodable {
    var name: ProperText
    /// Not a commemoration, but a prayer of the season or for a need.
    var common: Bool?
    var oratio: SecondPrayer
    var secreta: SecondPrayer
    var postcommunio: SecondPrayer
}

/// A prayer without its ending; `end` names the ending it takes when it is the last.
struct SecondPrayer: Decodable {
    let lat: String
    var eng: String
    let end: String
}

/// mass_commemorations_es.json, _fr.json.
struct MassCommemorationsES: Decodable {
    let conclusions: [String: String]
    let prayers: [String: [String: String]]
}

extension MassCommemorations {
    /// The same prayers with another language in place of the English.
    func overlaid(with es: MassCommemorationsES) -> MassCommemorations {
        var out = self
        for (k, t) in es.conclusions { out.conclusions[k]?.eng = t }
        for (k, t) in es.prayers {
            if let v = t["name"] { out.prayers[k]?.name.eng = v }
            if let v = t["oratio"] { out.prayers[k]?.oratio.eng = v }
            if let v = t["secreta"] { out.prayers[k]?.secreta.eng = v }
            if let v = t["postcommunio"] { out.prayers[k]?.postcommunio.eng = v }
        }
        return out
    }
}

/// A second prayer as it stands in the Mass of the day, its ending already settled.
struct AddedPrayer {
    enum Link {
        case none
        /// Said under one conclusion with the prayer before it.
        case oneConclusion
        /// Or this one instead of the prayer before it.
        case or
        /// The third prayer, which the priest chooses.
        case adLibitum
    }
    let name: ProperText
    let text: ProperText
    let common: Bool
    let link: Link
}
