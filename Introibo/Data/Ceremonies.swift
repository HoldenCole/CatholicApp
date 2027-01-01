import Foundation

/// Matches ceremonies.json: what is done on the days of Holy Week, and on the
/// Vigil of Pentecost before 1955, besides the Mass. `plan` gives, for each
/// rite and day of the season, the sections said in each place (`Slot`).
/// Android mirror: Ceremonies (data/model/Ceremonies.kt).
struct Ceremonies: Decodable {
    var plan: [String: [String: [String: [String]]]] = [:]
    var sections: [MissalSection] = []

    /// Where in the Mass of the day a ceremony stands.
    enum Slot: String {
        /// Before the Mass begins.
        case before
        /// After the Gospel.
        case gospel
        /// After the ablutions, before the Postcommunion.
        case postcommunion
        /// After the Mass.
        case after
    }
}
