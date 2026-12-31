import SwiftUI

// The look of the Cella tab and its library: plain lists divided by
// hairlines, no cards. Android mirror: ui/cella/CellaUi.kt.

func cellaText(_ key: String, _ en: String) -> String { CellaDay.ui(key, en) }

enum CellaStyle {
    static let side: CGFloat = 22
    static var line: Color { Color.goldLeaf.opacity(0.45) }
}

/// A scrolling page at a readable width on iPad.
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

extension View {
    /// The side margins, and a readable width on iPad.
    func cellaColumn() -> some View {
        padding(.horizontal, CellaStyle.side).frame(maxWidth: 640).frame(maxWidth: .infinity)
    }

    func cellaTitle(_ title: String) -> some View { modifier(CellaTitle(title: title)) }
}

private struct CellaTitle: ViewModifier {
    let title: String
    @Environment(\.cellaClose) private var close

    func body(content: Content) -> some View {
        content
            .navigationTitle(title)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .principal) {
                    Text(title)
                        .appFont(.titleM.italic())
                        .foregroundStyle(Color.primaryText)
                        .lineLimit(1).minimumScaleFactor(0.7)
                        .accessibilityAddTraits(.isHeader)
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

/// The heading of a part of a list.
struct CellaHead: View {
    let text: String
    init(_ text: String) { self.text = text }

    var body: some View {
        Text(text)
            .appFont(.titleM.italic())
            .foregroundStyle(Color.sanctuaryRed)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.top, 26).padding(.bottom, 6)
            .accessibilityAddTraits(.isHeader)
    }
}

/// What a line of a list says: a title, and a quiet second line.
struct CellaLabel: View {
    let title: String
    var sub = ""
    var done = false

    var body: some View {
        VStack(alignment: .leading, spacing: 1) {
            Text(title)
                .appFont(.scaledSystem(18, design: .serif))
                .foregroundStyle(done ? Color.tertiaryText : Color.primaryText)
            if !sub.isBlank {
                Text(sub).appFont(.bodySm.italic()).foregroundStyle(Color.secondaryText)
            }
        }
        .multilineTextAlignment(.leading)
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}

/// A line of a list. With an action it is a button, with a chevron at its end.
struct CellaRow: View {
    let title: String
    var sub = ""
    /// A word at the end in place of the chevron ("Following").
    var mark: String? = nil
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
        HStack(spacing: 10) {
            CellaLabel(title: title, sub: sub)
            if let mark {
                Text(mark).appFont(.bodySm).foregroundStyle(Color.sanctuaryRed)
            } else if action != nil {
                CellaChevron()
            }
        }
        .padding(.vertical, 10)
        .frame(minHeight: 52)
        .contentShape(Rectangle())
    }
}

struct CellaChevron: View {
    var body: some View {
        Image(systemName: "chevron.right").appFont(.scaledSystem(13)).foregroundStyle(Color.goldLeaf).accessibilityHidden(true)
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
                        .frame(minHeight: 52)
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
                    VStack(spacing: 3) {
                        Text(o.label)
                            .appFont(.scaledSystem(17, weight: on ? .semibold : .regular, design: .serif))
                            .foregroundStyle(on ? Color.sanctuaryRed : Color.secondaryText)
                            .lineLimit(1).minimumScaleFactor(0.6)
                        Rectangle().fill(on ? Color.sanctuaryRed : Color.clear).frame(width: 34, height: 2)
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

/// The wide red button.
struct CellaButton: View {
    let title: String
    let action: () -> Void
    init(_ title: String, action: @escaping () -> Void) { self.title = title; self.action = action }

    var body: some View {
        Button(action: action) {
            Text(title)
                .appFont(.scaledSystem(18, design: .serif))
                .foregroundStyle(AppTheme.current() == .dark ? Color.walnut : Color.parchment)
                .multilineTextAlignment(.center)
                .padding(.horizontal, 18).padding(.vertical, 13)
                .frame(maxWidth: .infinity, minHeight: 52)
                .background(Capsule().fill(Color.sanctuaryRed))
        }
        .buttonStyle(.plain)
    }
}

struct CellaLink: View {
    let title: String
    let action: () -> Void
    init(_ title: String, action: @escaping () -> Void) { self.title = title; self.action = action }

    var body: some View {
        Button(action: action) {
            Text(title).appFont(.scaledSystem(16, design: .serif)).foregroundStyle(Color.sanctuaryRed)
                .multilineTextAlignment(.leading)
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
                    Text("[…]").foregroundStyle(Color.tertiaryText).frame(maxWidth: .infinity)
                } else if p.hasPrefix("_") {
                    Text(p.dropFirst()).appFont(.body.italic()).foregroundStyle(Color.secondaryText)
                        .frame(maxWidth: .infinity, alignment: .leading).padding(.top, 6)
                } else {
                    Text(p).foregroundStyle(Color.primaryText).frame(maxWidth: .infinity, alignment: .leading)
                }
            }
            .appFont(.scaledSystem(18, design: .serif))
            .lineSpacing(5)
            .padding(.vertical, 6)
        }
    }
}
