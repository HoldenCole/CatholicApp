import SwiftUI

// Shared look of the Schola tab: the colours the mockups add on top of the
// app palette (card surface, right/wrong), the small markdown of the lesson
// file, Roman numerals, and the buttons. Android mirror: ui/learn/ScholaUi.kt.

enum ScholaColor {
    static var dark: Bool { AppTheme.current() == .dark }
    static var card: Color { dark ? Color.white.opacity(0.05) : Color.white.opacity(0.55) }
    static var cardLine: Color { Color.goldLeaf.opacity(dark ? 0.28 : 0.32) }
    static var rule: Color { Color.goldLeaf.opacity(dark ? 0.16 : 0.18) }
    static var highlight: Color { Color.goldLeaf.opacity(0.12) }
    static var right: Color { dark ? Color(hex: 0xA9C793) : Color(hex: 0x3E5530) }
    static var rightBg: Color { dark ? Color(hex: 0x26301F) : Color(hex: 0xEEF2E6) }
    static var rightLine: Color { dark ? Color(hex: 0x4F6B3D) : Color(hex: 0xB9C9A8) }
    static var wrong: Color { dark ? Color(hex: 0xE79A8E) : Color(hex: 0x7A2A20) }
    static var wrongBg: Color { dark ? Color(hex: 0x3A221F) : Color(hex: 0xF7E8E3) }
    static var wrongLine: Color { dark ? Color(hex: 0x8C3A2E) : Color(hex: 0xE0B5AA) }
    static let cardGold = Color(hex: 0xD9B97A)
    static let cardLight = Color(hex: 0xF7F1E5)
    static let cardSoft = Color(hex: 0xE6DAC2)
}

extension Color {
    init(hex: UInt32) {
        self.init(red: Double((hex >> 16) & 0xFF) / 255, green: Double((hex >> 8) & 0xFF) / 255, blue: Double(hex & 0xFF) / 255)
    }
}

func ui(_ key: String, _ fallback: String) -> String { ContentStore.shared.uiString(key, fallback) }

func roman(_ n: Int) -> String {
    let table: [(Int, String)] = [(1000, "M"), (900, "CM"), (500, "D"), (400, "CD"), (100, "C"), (90, "XC"),
                                  (50, "L"), (40, "XL"), (10, "X"), (9, "IX"), (5, "V"), (4, "IV"), (1, "I")]
    var x = n, out = ""
    for (v, s) in table { while x >= v { out += s; x -= v } }
    return out
}

/// The lesson file's markdown (`**bold**`, `*italic*`, blank-line paragraphs)
/// as one AttributedString per paragraph. Italic runs take `emphasis` when given.
func scholaParagraphs(_ md: String, emphasis: Color? = nil) -> [AttributedString] {
    md.trimmingCharacters(in: .whitespacesAndNewlines)
        .components(separatedBy: "\n\n")
        .map { $0.trimmingCharacters(in: .whitespacesAndNewlines).replacingOccurrences(of: "\n", with: " ") }
        .filter { !$0.isEmpty }
        .map { scholaInline($0, emphasis: emphasis) }
}

func scholaInline(_ text: String, emphasis: Color? = nil) -> AttributedString {
    // A marker counts only when it has a partner later on; a lone `*` (the
    // psalm asterisk) stays literal.
    let chars = Array(text)
    var boldAt = Set<Int>(), italicAt = Set<Int>()
    do {
        var i = 0, openBold = -1, openItalic = -1
        while i < chars.count {
            if chars[i] == "*" && i + 1 < chars.count && chars[i + 1] == "*" {
                if openBold < 0 { openBold = i } else { boldAt.insert(openBold); boldAt.insert(i); openBold = -1 }
                i += 2
            } else if chars[i] == "*" {
                if openItalic < 0 { openItalic = i } else { italicAt.insert(openItalic); italicAt.insert(i); openItalic = -1 }
                i += 1
            } else { i += 1 }
        }
    }
    var out = AttributedString()
    var bold = false, italic = false
    var buf = ""
    func flush() {
        guard !buf.isEmpty else { return }
        var run = AttributedString(buf)
        var intent: InlinePresentationIntent = []
        if bold { intent.insert(.stronglyEmphasized) }
        if italic { intent.insert(.emphasized) }
        if !intent.isEmpty { run.inlinePresentationIntent = intent }
        if italic, let e = emphasis { run.foregroundColor = e }
        out += run
        buf = ""
    }
    var i = 0
    while i < chars.count {
        if boldAt.contains(i) { flush(); bold.toggle(); i += 2 }
        else if italicAt.contains(i) { flush(); italic.toggle(); i += 1 }
        else if chars[i] == "*" && i + 1 < chars.count && chars[i + 1] == "*" { buf += "**"; i += 2 }
        else { buf.append(chars[i]); i += 1 }
    }
    flush()
    return out
}

/// A small capitals label, as in the mockups.
struct Cap: View {
    let text: String
    var color: Color = .sanctuaryRed
    var tracking: CGFloat = 2.4
    init(_ text: String, color: Color = .sanctuaryRed, tracking: CGFloat = 2.4) {
        self.text = text; self.color = color; self.tracking = tracking
    }
    var body: some View {
        Text(text).smallLabel(color: color, tracking: tracking)
    }
}

/// The gold rule with a diamond.
struct Ornament: View {
    var body: some View {
        HStack(spacing: 8) {
            Rectangle().fill(Color.goldLeaf).frame(width: 48, height: 0.75)
            Rectangle().fill(Color.goldLeaf).frame(width: 6, height: 6).rotationEffect(.degrees(45))
            Rectangle().fill(Color.goldLeaf).frame(width: 48, height: 0.75)
        }
        .accessibilityHidden(true)
    }
}

/// The wide maroon button at the foot of lesson pages.
struct PrimaryButton: View {
    let title: String
    var enabled: Bool = true
    let action: () -> Void
    var body: some View {
        Button(action: action) {
            Text(title)
                .font(.label)
                .textCase(.uppercase)
                .tracking(2)
                .multilineTextAlignment(.center)
                .foregroundStyle(ScholaColor.dark ? Color.walnut : Color.parchment)
                .padding(.horizontal, 20).padding(.vertical, 14)
                .frame(maxWidth: .infinity, minHeight: 52)
                .background(Capsule().fill(Color.sanctuaryRed.opacity(enabled ? 1 : 0.35)))
        }
        .buttonStyle(.plain)
        .disabled(!enabled)
    }
}

/// A quiet text button.
struct QuietButton: View {
    let title: String
    let action: () -> Void
    var body: some View {
        Button(action: action) {
            Text(title).appFont(.bodyIt).foregroundStyle(Color.sanctuaryRed)
                .frame(maxWidth: .infinity, minHeight: 48)
                .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }
}

/// A rounded card with the hairline border of the mockups.
struct ScholaCardBox<Content: View>: View {
    var background: Color? = nil
    @ViewBuilder let content: Content
    var body: some View {
        content
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(RoundedRectangle(cornerRadius: 12).fill(background ?? ScholaColor.card))
            .overlay(RoundedRectangle(cornerRadius: 12).stroke(ScholaColor.cardLine, lineWidth: 0.5))
            .clipShape(RoundedRectangle(cornerRadius: 12))
    }
}

/// Progress segments: done before `reached`, the current one, then the rest.
struct Segments: View {
    let count: Int
    let reached: Int
    let done: Color
    let current: Color
    let rest: Color
    var body: some View {
        HStack(spacing: 4) {
            ForEach(0..<max(count, 0), id: \.self) { i in
                Capsule().fill(i < reached ? done : (i == reached ? current : rest)).frame(height: 3)
            }
        }
    }
}

/// The small gold seal shown on passed lessons.
struct PassedSeal: View {
    var size: CGFloat = 26
    var body: some View {
        ZStack {
            Circle().fill(Color.goldLeaf)
            Circle().stroke(ScholaColor.cardLight, lineWidth: 0.8).padding(size * 3 / 26)
            Image(systemName: "checkmark").font(.system(size: size * 0.42, weight: .bold)).foregroundStyle(ScholaColor.cardLight)
        }
        .frame(width: size, height: size)
        .accessibilityLabel(ui("schola.passed", "Passed"))
    }
}

/// A rule line.
struct Hairline: View {
    var color: Color = ScholaColor.rule
    var height: CGFloat = 0.5
    var body: some View { Rectangle().fill(color).frame(height: height) }
}

/// A round close (or back) button for the lesson and review headers.
struct ScholaCloseButton: View {
    var systemImage = "xmark"
    let label: String
    let action: () -> Void
    var body: some View {
        Button(action: action) {
            Image(systemName: systemImage).font(.scaledSystem(16, weight: .medium)).foregroundStyle(Color.primaryText)
                .frame(width: 44, height: 44).contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel(label)
    }
}
