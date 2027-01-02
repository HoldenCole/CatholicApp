import SwiftUI

// The look of the Cella tab and its library, in the manner of the other tabs:
// the dark band of Hodie and the prayers over a page that is prayed or read,
// small capitals between gold rules over the parts of a list, and plain lines
// divided by hairlines, no cards. Android mirror: ui/cella/CellaUi.kt.

func cellaText(_ key: String, _ en: String) -> String { CellaDay.ui(key, en) }

enum CellaStyle {
    static let side: CGFloat = 28
    static var line: Color { Color.goldLeaf.opacity(0.4) }
    static var band: LinearGradient { LinearGradient(colors: [Color.walnut, Color.walnutHi], startPoint: .top, endPoint: .bottom) }
}

/// A scrolling list at a readable width on iPad.
struct CellaPageFrame<Content: View>: View {
    let title: String
    @ViewBuilder let content: Content

    var body: some View {
        ScrollView {
            LazyVStack(alignment: .leading, spacing: 0) { content }
                .cellaColumn()
                .padding(.bottom, 36)
        }
        .scrollDismissesKeyboard(.interactively)
        .background(Color.pageBackground.ignoresSafeArea())
        .cellaTitle(title)
    }
}

/// A page to read under its band. A text too short to fill the screen stands in the middle of it.
struct CellaBandPage<Head: View, Content: View>: View {
    @ViewBuilder let head: Head
    @ViewBuilder let content: Content
    /// The height of the head; the text has the rest.
    @State private var above: CGFloat?

    var body: some View {
        GeometryReader { geo in
            ScrollView {
                VStack(spacing: 0) {
                    VStack(spacing: 0) { head }
                        .onGeometryChange(for: CGFloat.self) { $0.size.height } action: { above = $0 }
                    LazyVStack(alignment: .leading, spacing: 0) { content }
                        .cellaColumn()
                        .padding(.top, 10).padding(.bottom, 28)
                        .frame(minHeight: max(geo.size.height - (above ?? 0), 0))
                        .opacity(above == nil ? 0 : 1)
                }
            }
        }
        .background(Color.pageBackground.ignoresSafeArea())
    }
}

/// The dark band at the head of a page, as on Hodie and over every prayer.
struct CellaBand: View {
    let title: String
    var sub = ""
    var numeral = ""

    /// A long title is set smaller, and so is one under its numeral.
    private var small: Bool { !numeral.isEmpty || title.count > 24 }

    var body: some View {
        VStack(spacing: 0) {
            if !numeral.isEmpty {
                Text(numeral).appFont(.pageTitle).foregroundStyle(Color.goldLeaf)
            }
            Text(title)
                .appFont(small ? Font.titleL.italic() : Font.pageTitle)
                .foregroundStyle(Color.ivory)
                .accessibilityAddTraits(.isHeader)
            if !sub.isBlank {
                Text(sub).appFont(.captionSm).foregroundStyle(Color.muted)
                    .textCase(.uppercase).tracking(2).padding(.top, 6)
            }
            Rectangle().fill(CellaStyle.line).frame(width: 60, height: 0.5).padding(.top, 14)
        }
        .multilineTextAlignment(.center)
        .padding(.horizontal, CellaStyle.side).padding(.top, 20).padding(.bottom, 18)
        .frame(maxWidth: .infinity)
        .background(CellaStyle.band)
    }
}

extension View {
    /// The side margins, and a readable width on iPad.
    func cellaColumn() -> some View {
        padding(.horizontal, CellaStyle.side).frame(maxWidth: 640).frame(maxWidth: .infinity)
    }

    /// On a page without a bar, what scrolls does not run under the clock.
    func clearOfTheClock() -> some View {
        overlay(alignment: .top) {
            GeometryReader { geo in
                Color.pageBackground.frame(height: geo.safeAreaInsets.top).offset(y: -geo.safeAreaInsets.top)
            }
            .allowsHitTesting(false)
            .accessibilityHidden(true)
        }
    }

    /// `over`: the title stands over a band that names the page itself.
    func cellaTitle(_ title: String, over band: Bool = false) -> some View { modifier(CellaTitle(title: title, band: band)) }
}

/// The name of a book over the band of its chapter.
struct CellaOverBand: View {
    let title: String
    var body: some View {
        Text(title).smallLabel(color: Color.goldLeaf).lineLimit(1).minimumScaleFactor(0.6)
    }
}

private struct CellaTitle: ViewModifier {
    let title: String
    let band: Bool
    @Environment(\.cellaClose) private var close

    func body(content: Content) -> some View {
        content
            .navigationTitle(title)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .principal) {
                    if band {
                        CellaOverBand(title: title)
                    } else {
                        Text(title)
                            .appFont(.titleM.italic())
                            .foregroundStyle(Color.primaryText)
                            .lineLimit(1).minimumScaleFactor(0.7)
                            .accessibilityAddTraits(.isHeader)
                    }
                }
                if let close {
                    ToolbarItem(placement: .navigationBarTrailing) {
                        Button(ui("common.done", "Done")) { close() }.foregroundStyle(Color.sanctuaryRed)
                    }
                }
            }
            .toolbarBackground(Color.pageBackground, for: .navigationBar)
            .toolbarBackground(.visible, for: .navigationBar)
    }
}

/// What a list is, over it: its Latin name, and a line about it.
struct CellaListHead: View {
    let latin: String
    var about = ""

    var body: some View {
        VStack(spacing: 4) {
            Text(latin).smallLabel(color: Color.sanctuaryRed)
            if !about.isBlank {
                Text(about).appFont(.bodySm.italic()).foregroundStyle(Color.secondaryText)
            }
        }
        .multilineTextAlignment(.center)
        .frame(maxWidth: .infinity)
        .padding(.top, 10).padding(.bottom, 14)
    }
}

/// The heading of a part of a list, between two rules.
struct CellaHead: View {
    let text: String
    init(_ text: String) { self.text = text }

    var body: some View {
        HStack(spacing: 12) {
            Hairline(color: CellaStyle.line).frame(minWidth: 24)
            Text(text).smallLabel(color: Color.sanctuaryRed)
                .multilineTextAlignment(.center)
                .layoutPriority(1)
                .accessibilityAddTraits(.isHeader)
            Hairline(color: CellaStyle.line).frame(minWidth: 24)
        }
        .frame(maxWidth: .infinity)
        .padding(.top, 28).padding(.bottom, 8)
    }
}

/// What a line of a list says: a title, and a quiet second line. `long`: the
/// second line is a text to read, not a name.
struct CellaLabel: View {
    let title: String
    var sub = ""
    var done = false
    var long = false

    var body: some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(title)
                .appFont(.titleM.italic())
                .foregroundStyle(done ? Color.tertiaryText : Color.primaryText)
            if !sub.isBlank {
                Text(sub).appFont(long ? Font.bodySm.italic() : Font.captionSm).foregroundStyle(Color.secondaryText)
            }
        }
        .multilineTextAlignment(.leading)
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}

/// A line of a list. With an action it is a button, with a gold mark at its end.
struct CellaRow: View {
    let title: String
    var sub = ""
    /// A word at the end in place of the gold mark ("Following").
    var mark: String? = nil
    var long = false
    var height: CGFloat = 56
    var action: (() -> Void)? = nil

    var body: some View {
        VStack(spacing: 0) {
            if let action {
                Button(action: action) { line }.buttonStyle(.plain)
            } else {
                line
            }
            Hairline(color: CellaStyle.line)
        }
    }

    private var line: some View {
        HStack(spacing: 12) {
            CellaLabel(title: title, sub: sub, long: long)
            if let mark {
                Text(mark).smallLabel(color: Color.sanctuaryRed)
            } else if action != nil {
                CellaChevron()
            }
        }
        .padding(.vertical, 10)
        .frame(minHeight: height)
        .contentShape(Rectangle())
    }
}

/// The gold mark at the end of a line that opens something.
struct CellaChevron: View {
    var body: some View {
        Text("›").appFont(.titleL).foregroundStyle(Color.goldLeaf).accessibilityHidden(true)
    }
}

/// A line with a round tick before it. `onToggle` nil: shown, but not for that day.
struct CellaTickRow: View {
    let title: String
    let sub: String
    let ticked: Bool
    /// A ticked line of the day is written in a quieter colour; an added devotion is not.
    var fades = true
    var hairline = true
    let onToggle: (() -> Void)?
    let onOpen: () -> Void

    var body: some View {
        VStack(spacing: 0) {
            HStack(spacing: 0) {
                Button { onToggle?() } label: { circle }
                    .buttonStyle(.plain)
                    .disabled(onToggle == nil)
                    .accessibilityLabel(title)
                    .accessibilityValue(ticked ? cellaText("done", "Done") : cellaText("not_done", "Not done"))
                Button(action: onOpen) {
                    CellaLabel(title: title, sub: sub, done: ticked && fades)
                        .padding(.vertical, 10)
                        .frame(minHeight: 56)
                        .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
            }
            if hairline { Hairline(color: CellaStyle.line) }
        }
    }

    private var circle: some View {
        ZStack {
            Circle().fill(ticked ? Color.goldLeaf : Color.clear)
            Circle().stroke(Color.goldLeaf.opacity(onToggle == nil ? 0.35 : 0.9), lineWidth: 1.2)
            if ticked {
                Image(systemName: "checkmark").font(.system(size: 12, weight: .bold)).foregroundStyle(Color.pageBackground)
            }
        }
        .frame(width: 24, height: 24)
        .frame(width: 44, height: 44, alignment: .leading)
        .contentShape(Rectangle())
    }
}

/// Words side by side, the chosen one underlined: the times of day, English and Latin.
struct CellaChoices: View {
    let options: [(id: String, label: String)]
    let chosen: String
    let onChoose: (String) -> Void

    var body: some View {
        HStack(alignment: .top, spacing: 8) {
            ForEach(options, id: \.id) { o in
                let on = o.id == chosen
                Button { onChoose(o.id) } label: {
                    VStack(spacing: 4) {
                        Text(o.label)
                            .appFont(.scaledSystem(16, weight: .medium, design: .serif).italic())
                            .foregroundStyle(on ? Color.sanctuaryRed : Color.secondaryText)
                            .lineLimit(1).minimumScaleFactor(0.6)
                        Rectangle().fill(on ? Color.sanctuaryRed : Color.clear).frame(width: 34, height: 1)
                    }
                    .frame(maxWidth: .infinity, minHeight: 44)
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .accessibilityAddTraits(on ? .isSelected : [])
            }
        }
    }
}

/// The wide red button that goes on, as in the Rosary; `quiet`, only its outline, as on a saint's page.
struct CellaButton: View {
    let title: String
    var quiet = false
    let action: () -> Void
    init(_ title: String, quiet: Bool = false, action: @escaping () -> Void) { self.title = title; self.quiet = quiet; self.action = action }

    var body: some View {
        Button(action: action) {
            Text(title)
                .smallLabel(color: quiet ? Color.sanctuaryRed : AppTheme.current() == .dark ? Color.walnut : Color.parchment,
                            tracking: title.count > 24 ? 1.5 : 3)   // a long one on one line
                .multilineTextAlignment(.center)
                .padding(.horizontal, 12).padding(.vertical, 14)
                .frame(maxWidth: .infinity, minHeight: 52)
                .background(quiet ? Color.clear : Color.sanctuaryRed)
                .overlay(Rectangle().stroke(Color.sanctuaryRed.opacity(0.6), lineWidth: 0.5))
                .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }
}

struct CellaLink: View {
    let title: String
    let color: Color
    let action: () -> Void
    init(_ title: String, color: Color = .sanctuaryRed, action: @escaping () -> Void) { self.title = title; self.color = color; self.action = action }

    var body: some View {
        Button(action: action) {
            Text(title).smallLabel(color: color)
                .multilineTextAlignment(.center)
                .frame(minHeight: 44).contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }
}

/// A quiet sentence in italics.
struct CellaQuiet: View {
    let text: String
    var align: TextAlignment = .leading
    init(_ text: String, align: TextAlignment = .leading) { self.text = text; self.align = align }

    var body: some View {
        Text(text).appFont(.bodySm.italic()).foregroundStyle(Color.secondaryText)
            .multilineTextAlignment(align)
            .frame(maxWidth: .infinity, alignment: align == .center ? .center : .leading)
    }
}

/// A long text. An empty paragraph marks a passage left out; one that begins with "_" names who speaks.
struct CellaParagraphs: View {
    let text: [String]
    init(_ text: [String]) { self.text = text }

    var body: some View {
        ForEach(Array(text.enumerated()), id: \.offset) { _, p in
            Group {
                if p.isBlank {
                    Text("[…]").appFont(.body).foregroundStyle(Color.tertiaryText).frame(maxWidth: .infinity)
                } else if p.hasPrefix("_") {
                    Text(p.dropFirst()).appFont(.bodyIt).foregroundStyle(Color.secondaryText)
                        .frame(maxWidth: .infinity, alignment: .leading).padding(.top, 6)
                } else {
                    Text(p).appFont(.body).foregroundStyle(Color.primaryText).frame(maxWidth: .infinity, alignment: .leading)
                }
            }
            .lineSpacing(5)
            .padding(.vertical, 6)
        }
    }
}
