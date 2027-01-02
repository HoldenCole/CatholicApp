import XCTest

/// Walks the iPhone app in a simulator and takes pictures of its pages, for a
/// look at the screens without a device. Run by .github/workflows/ios-screenshots.yml.
/// A step whose button is not found is reported and the walk goes on.
final class Shots: XCTestCase {
    private var app: XCUIApplication!
    private let dir = URL(fileURLWithPath: ProcessInfo.processInfo.environment["SHOT_DIR"] ?? "/tmp/shots")

    private func launch(_ settings: [String: String] = [:]) {
        continueAfterFailure = true
        app = XCUIApplication()
        for k in ["hasCompletedOnboarding", "tutorial.mainCompleted", "tutorial.upgradePrompted"] { app.launchArguments += ["-" + k, "<true/>"] }
        for (k, v) in settings { app.launchArguments += ["-" + k, v] }
        app.launch()
        XCTAssertTrue(app.tabBars.firstMatch.waitForExistence(timeout: 40), "no tab bar")
    }

    private func shot(_ name: String) {
        Thread.sleep(forTimeInterval: 0.8)
        try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
        try? XCUIScreen.main.screenshot().pngRepresentation.write(to: dir.appendingPathComponent(name + ".png"))
    }

    private func find(_ text: String) -> XCUIElement {
        let p = NSPredicate(format: "label BEGINSWITH[c] %@", text)
        let button = app.buttons.matching(p).firstMatch
        return button.exists ? button : app.descendants(matching: .any).matching(p).firstMatch
    }

    /// Scrolls down until the text can be touched.
    @discardableResult
    private func reveal(_ text: String, _ swipes: Int = 14) -> XCUIElement {
        var e = find(text)
        _ = e.waitForExistence(timeout: 3)
        for _ in 0..<swipes where !(e.exists && e.isHittable) { app.swipeUp(velocity: .slow); e = find(text) }
        return e
    }

    private func tap(_ text: String, swipes: Int = 14, line: UInt = #line) {
        let e = reveal(text, swipes)
        if e.exists && e.isHittable { e.tap() } else { XCTFail("not found: \(text)", line: line) }
        Thread.sleep(forTimeInterval: 0.6)
    }
    private func tab(_ name: String) { app.tabBars.buttons[name].firstMatch.tap(); Thread.sleep(forTimeInterval: 0.6) }
    private func back() { app.navigationBars.buttons.element(boundBy: 0).tap(); Thread.sleep(forTimeInterval: 0.6) }

    func testHome() {
        launch()
        shot("01-home"); reveal("The Holy Bible"); shot("02-home-bible")
        tap("The Holy Bible"); shot("03-bible"); tap("New Testament"); shot("04-nt"); tap("St. Matthew"); shot("05-chapters")
        tap("5"); shot("06-matthew5"); tap("English"); shot("07-matthew5-english")
        tap("Done"); shot("08-home-after"); app.swipeUp(); shot("08-home-down"); app.swipeDown(); app.swipeDown()
        tap("Settings", swipes: 0); reveal("Your own words"); shot("09-settings-quote"); tap("Your own words"); shot("10-own")
    }

    func testCella() {
        launch()
        tab("Cella"); shot("20-cella"); reveal("Library"); shot("21-cella-foot")
        tap("Choose your spirituality"); shot("22-spiritualities"); tap("Carmelite"); shot("23-carmelite")
        tap("Follow this spirituality"); shot("24-following"); reveal("Feasts"); shot("25-carmelite-foot")
        back(); back(); shot("26-day"); tap("Customize", swipes: 0); shot("27-customize")
        tap("Add devotions"); shot("28-devotions"); tap("Chaplet of the Holy Face"); shot("29-chaplet")
        back(); back(); tap("Evening"); tap("Begin"); tap("Next"); tap("Next"); shot("30-chaplet-3")
    }

    /// The novena, and the pages of a book: short ones are to fill the screen.
    func testPages() {
        launch()
        tab("Cella"); tap("Customize", swipes: 0); tap("Add devotions"); tap("Novena to the Holy Face"); back(); back()
        tap("Morning"); tap("Begin"); shot("70-novena"); tap("Next"); shot("71-novena-2"); tap("Next"); shot("72-novena-3"); tap("Close", swipes: 0)
        tap("The Holy Bible"); tap("New Testament"); tap("Philippians"); shot("73-philippians"); tap("Philippians 4"); shot("74-philippians-4"); back(); back(); back()
        tap("The Imitation of Christ"); shot("75-imitation"); tap("2. "); shot("76-imitation-2")
    }

    func testReader() {
        launch()
        tab("Cella"); tap("Morning"); shot("31-morning"); tap("Begin"); shot("32-reader"); tap("Skip", swipes: 0); shot("33-reader-2"); tap("Close", swipes: 0)
        tap("Evening"); shot("34-evening"); tap("Begin"); shot("35-imitation"); tap("Close", swipes: 0)
        tap("The Liturgical Year"); shot("36-year"); tap("Advent"); shot("37-volume"); tap("The First Sunday"); shot("38-year-chapter")
    }

    func testLiber() {
        launch()
        tab("Schola"); reveal("Glossary"); shot("40-liber"); tap("References"); shot("41-references"); tap("Done", swipes: 0)
        tap("Propers"); shot("42-propers")
    }

    /// Nothing may overlap in large text.
    func testLarge() {
        launch(["settings.fontSize": "<real>1.8</real>"])
        tab("Cella"); shot("80-large"); tap("Begin"); shot("81-large-reader"); tap("Close", swipes: 0)
        app.swipeDown(); app.swipeDown(); tap("Customize", swipes: 0); tap("Add devotions"); shot("82-large-devotions")
    }

    /// Pages the 1.5 changes touch in passing.
    func testOthers() {
        launch()
        tab("Missa"); shot("60-missa"); reveal("Epístola", 6); shot("61-missa-epistle")
        tab("Oratio"); reveal("Occasiones"); shot("62-occasiones")
        tab("Hodie"); tap("Settings", swipes: 0); reveal("Bibliotheca", 25); shot("63-credits")
    }

    func testSpanishDark() {
        launch(["settings.vernacularLang": "es", "settings.theme": "dark"])
        shot("50-es-home"); tab("Cella"); shot("51-es-cella"); tap("Personalizar", swipes: 0); shot("52-es-customize")
        back(); tap("Empezar"); shot("53-es-reader"); tap("Cerrar", swipes: 0); app.swipeUp(); shot("54-es-down"); app.swipeDown(); app.swipeDown()
        tap("Personalizar", swipes: 0); tap("Espiritualidad"); tap("Carmelitana"); shot("55-es-carmel")
    }
}
