import SwiftUI

// What the reader keeps in the Cella tab: the plan, the rows ticked each day,
// the notes, and the place in the Bible.
// Android mirror: UserProgressRepository (cella*) and ui/cella/CellaState.kt.

extension ProgressKey {
    static let cellaPlan = "cella.plan"   // JSON-encoded CellaPlan
    static let cellaDone = "cella.done"   // prefix: cella.done.<date>
    static let cellaNote = "cella.note"   // prefix: cella.note.<date>
    static let bibleLast = "cella.bible"  // "MAT:5"
}

/// Counts the changes to what the Cella pages show: a page that reads the count
/// is drawn again after each. (@AppStorage does not see every write made
/// straight to UserDefaults.)
@Observable
final class CellaChanges {
    static let shared = CellaChanges()
    private(set) var count = 0
    static func note() { shared.count += 1 }
}

extension UserProgress {
    private static var store: UserDefaults { .standard }

    static func cellaPlan() -> CellaPlan {
        store.data(forKey: ProgressKey.cellaPlan).flatMap { try? JSONDecoder().decode(CellaPlan.self, from: $0) } ?? CellaPlan()
    }

    static func updateCella(_ change: (CellaPlan) -> CellaPlan) {
        guard let data = try? JSONEncoder().encode(change(cellaPlan())) else { return }
        store.set(data, forKey: ProgressKey.cellaPlan)
        CellaChanges.note()
    }

    static func cellaDone(_ date: Date) -> Set<String> {
        Set(store.stringArray(forKey: "\(ProgressKey.cellaDone).\(date.dayKey)") ?? [])
    }

    static func setCellaDone(_ id: String, _ date: Date, _ done: Bool) {
        var now = cellaDone(date)
        if done { now.insert(id) } else { now.remove(id) }
        store.set(now.sorted(), forKey: "\(ProgressKey.cellaDone).\(date.dayKey)")
        CellaChanges.note()
    }

    static func cellaNote(_ date: Date) -> String { store.string(forKey: "\(ProgressKey.cellaNote).\(date.dayKey)") ?? "" }

    static func setCellaNote(_ text: String, _ date: Date) {
        let key = "\(ProgressKey.cellaNote).\(date.dayKey)"
        if text.isBlank { store.removeObject(forKey: key) } else { store.set(text, forKey: key) }
    }

    /// Where the Bible was last read ("MAT:5"), or nil.
    static func bibleLast() -> String? { store.string(forKey: ProgressKey.bibleLast) }

    static func setBibleLast(_ book: String, _ chapter: Int) {
        store.set("\(book):\(chapter)", forKey: ProgressKey.bibleLast)
        CellaChanges.note()
    }

    /// Adds `id` at `at`, or moves it there. A prayer with a time of day belongs to the prayer rule.
    static func keep(_ id: String, at: String) {
        guard id.hasPrefix("prayer:") else { return updateCella { $0.added(id, at: at) } }
        let slug = String(id.dropFirst(7))
        removeFromRule(slug)
        if at == "allday" {
            updateCella { $0.added(id, at: at) }
        } else {
            updateCella { $0.removed(id) }
            addToRule(slug, period: at)
        }
    }

    static func drop(_ id: String) {
        if id.hasPrefix("prayer:") { removeFromRule(String(id.dropFirst(7))) }
        updateCella { $0.removed(id) }
    }

    /// Whether `item` was ticked on `date`, wherever its tick is kept.
    static func isDone(_ item: CellaItem, _ date: Date, plan: CellaPlan) -> Bool {
        if let prayer = item.prayer { return completedPrayers(for: date).contains(prayer) }
        if let novena = item.novena { return plan.novenaPrayed(novena, date: date) }
        if cellaDone(date).contains(item.id) { return true }
        return item.id == "open:rosary" && rosaryLastDate()?.dayKey == date.dayKey
    }

    /// Ticks `item` on `date`, or takes the tick away.
    static func tick(_ item: CellaItem, _ date: Date, _ done: Bool) {
        if let prayer = item.prayer {
            if completedPrayers(for: date).contains(prayer) != done { togglePrayer(prayer, for: date) }
        } else if let novena = item.novena {
            updateCella { $0.prayedNovena(novena, date: date, done: done) }
        } else {
            setCellaDone(item.id, date, done)
        }
    }
}

/// The reader's plan and prayer rule together: a devotion may be kept in either.
struct Kept: Equatable {
    var plan: CellaPlan
    var rule: UserProgress.PrayerRule

    /// As it stands; a view that reads it is drawn again when it changes.
    static var now: Kept {
        _ = CellaChanges.shared.count
        return Kept(plan: UserProgress.cellaPlan(), rule: UserProgress.prayerRule())
    }

    /// When `id` is prayed, or nil when it has not been added.
    func timeOf(_ id: String) -> String? {
        if id.hasPrefix("prayer:") {
            let slug = String(id.dropFirst(7))
            if let p = rule.byTime.first(where: { $0.slugs.contains(slug) }) { return p.at }
        }
        return plan.items.first { $0.id == id }?.at
    }

    var isEmpty: Bool { rule.isEmpty && plan.items.isEmpty && plan.spirituality == nil }
}
