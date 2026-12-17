import SwiftUI

// One exercise (choose, match, build, fill). Answers once: `onResult` fires
// with right or wrong, and the feedback panel appears with `explain`. The
// view is rebuilt (by .id) for each exercise, so its state starts fresh.
// Android mirror: ui/learn/ScholaExercise.kt.

struct ExerciseView: View {
    let page: ScholaPage
    let seed: String
    let onResult: (Bool) -> Void
    @State private var result: Bool?

    var body: some View {
        VStack(spacing: 20) {
            Cap(ui("schola.exercise", "Exercitium") + " · " + kindName)
                .frame(maxWidth: .infinity)
                .multilineTextAlignment(.center)
            switch page.kind {
            case "match": MatchExercise(page: page, seed: seed, done: result != nil, answer: answer)
            case "build": BuildExercise(page: page, seed: seed, result: result, answer: answer)
            case "fill":  OptionsExercise(page: page, seed: seed, fill: true, result: result, answer: answer)
            default:      OptionsExercise(page: page, seed: seed, fill: false, result: result, answer: answer)
            }
            if let result {
                Feedback(right: result, page: page)
                    .transition(.opacity.combined(with: .move(edge: .bottom)))
            }
        }
        .animation(.easeOut(duration: 0.2), value: result)
    }

    private var kindName: String {
        switch page.kind {
        case "match": return ui("schola.kind.match", "Match")
        case "build": return ui("schola.kind.build", "Build the phrase")
        case "fill":  return ui("schola.kind.fill", "Fill the gap")
        default:      return ui("schola.kind.choose", "Choose")
        }
    }

    private func answer(_ right: Bool) {
        guard result == nil else { return }
        result = right
        onResult(right)
    }
}

/// A shuffle that is the same every time for the same seed text.
func seededShuffle<T>(_ items: [T], seed: String) -> [T] {
    var state = UInt64(truncatingIfNeeded: seed.unicodeScalars.reduce(5381) { ($0 &* 33) &+ Int($1.value) })
    var out = items
    guard out.count > 1 else { return out }
    for i in stride(from: out.count - 1, to: 0, by: -1) {
        state = state &* 6364136223846793005 &+ 1442695040888963407
        let j = Int((state >> 33) % UInt64(i + 1))
        out.swapAt(i, j)
    }
    return out
}

private struct Prompt: View {
    let md: String
    var italic = false
    var body: some View {
        VStack(spacing: 4) {
            ForEach(Array(scholaParagraphs(md, emphasis: .sanctuaryRed).enumerated()), id: \.offset) { _, p in
                Text(p)
                    .font(.system(size: a11y(22, relativeTo: .title2), weight: .medium, design: .serif))
                    .italic(italic)
                    .foregroundStyle(Color.primaryText)
                    .multilineTextAlignment(.center)
            }
        }
        .frame(maxWidth: .infinity)
    }
}

private enum OptionState { case idle, right, wrong, faded }

private struct OptionButton: View {
    let text: String
    let latin: Bool
    let state: OptionState
    let action: () -> Void
    var body: some View {
        let (bg, line, fg): (Color, Color, Color) = {
            switch state {
            case .right: return (ScholaColor.rightBg, ScholaColor.right, ScholaColor.right)
            case .wrong: return (ScholaColor.wrongBg, ScholaColor.wrong, ScholaColor.wrong)
            default:     return (ScholaColor.card, ScholaColor.cardLine, Color.primaryText)
            }
        }()
        Button(action: action) {
            Text(text)
                .font(.system(size: a11y(18, relativeTo: .headline), design: .serif))
                .italic(latin)
                .foregroundStyle(fg)
                .multilineTextAlignment(.center)
                .padding(.horizontal, 18).padding(.vertical, 12)
                .frame(maxWidth: .infinity, minHeight: 52)
                .background(RoundedRectangle(cornerRadius: 12).fill(bg))
                .overlay(RoundedRectangle(cornerRadius: 12).stroke(line, lineWidth: state == .right || state == .wrong ? 1 : 0.75))
                .opacity(state == .faded ? 0.45 : 1)
                .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .disabled(state != .idle)
        .accessibilityAddTraits(state == .right || state == .wrong ? .isSelected : [])
    }
}

// MARK: - choose / fill

private struct OptionsExercise: View {
    let page: ScholaPage
    let seed: String
    let fill: Bool
    let result: Bool?
    let answer: (Bool) -> Void
    @State private var picked = -1

    var body: some View {
        let options = page.options ?? []
        let latin = (page.side ?? (fill ? "lat" : "eng")) == "lat"
        VStack(spacing: 20) {
            if fill {
                Prompt(md: page.prompt ?? ui("schola.fill_prompt", "Choose the missing word"))
                ScholaCardBox {
                    VStack(spacing: 6) {
                        (Text(page.before ?? "") + Text(picked >= 0 ? options[picked] : "＿＿＿")
                            .foregroundColor(result == true ? ScholaColor.right : result == false ? ScholaColor.wrong : .sanctuaryRed)
                            .fontWeight(.semibold) + Text(page.after ?? ""))
                            .font(.system(size: a11y(22, relativeTo: .title2), design: .serif).italic())
                            .foregroundStyle(Color.primaryText)
                            .multilineTextAlignment(.center)
                        if let eng = page.eng {
                            Text(eng).appFont(.bodySm.italic()).foregroundStyle(Color.secondaryText).multilineTextAlignment(.center)
                        }
                    }
                    .frame(maxWidth: .infinity)
                    .padding(.horizontal, 16).padding(.vertical, 18)
                }
            } else if let prompt = page.prompt {
                Prompt(md: prompt)
            }
            VStack(spacing: 10) {
                ForEach(seededShuffle(Array(options.indices), seed: seed), id: \.self) { i in
                    OptionButton(text: options[i], latin: latin, state: state(i)) {
                        picked = i
                        answer(ScholaGrading.option(page, picked: i))
                    }
                }
            }
        }
    }

    private func state(_ i: Int) -> OptionState {
        guard result != nil else { return .idle }
        if i == page.answer { return .right }
        if i == picked { return .wrong }
        return .faded
    }
}

// MARK: - match

private struct MatchExercise: View {
    let page: ScholaPage
    let seed: String
    let done: Bool
    let answer: (Bool) -> Void
    @State private var selected = -1
    @State private var matched: Set<Int> = []
    @State private var mistakes = 0
    @State private var flash = -1

    var body: some View {
        let pairs = (page.pairs ?? []).filter { $0.count == 2 }
        VStack(spacing: 20) {
            Prompt(md: page.prompt ?? ui("schola.match_prompt", "Match each word to its meaning."))
            HStack(alignment: .top, spacing: 12) {
                VStack(spacing: 10) {
                    ForEach(pairs.indices, id: \.self) { i in
                        cell(pairs[i][0], latin: true, right: matched.contains(i), wrong: false, chosen: selected == i,
                             enabled: !done && !matched.contains(i)) {
                            selected = selected == i ? -1 : i; flash = -1
                        }
                    }
                }
                VStack(spacing: 10) {
                    ForEach(seededShuffle(Array(pairs.indices), seed: seed), id: \.self) { j in
                        cell(pairs[j][1], latin: false, right: matched.contains(j), wrong: flash == j, chosen: false,
                             enabled: !done && !matched.contains(j) && selected >= 0) {
                            if selected == j {
                                matched.insert(j); selected = -1; flash = -1
                                if matched.count == pairs.count { answer(mistakes == 0) }
                            } else {
                                mistakes += 1; flash = j
                            }
                        }
                    }
                }
            }
        }
    }

    private func cell(_ text: String, latin: Bool, right: Bool, wrong: Bool, chosen: Bool, enabled: Bool, action: @escaping () -> Void) -> some View {
        let bg = right ? ScholaColor.rightBg : wrong ? ScholaColor.wrongBg : chosen ? ScholaColor.highlight : ScholaColor.card
        let line = right ? ScholaColor.rightLine : wrong ? ScholaColor.wrong : chosen ? Color.sanctuaryRed : ScholaColor.cardLine
        let fg = right ? ScholaColor.right : wrong ? ScholaColor.wrong : Color.primaryText
        return Button(action: action) {
            Text(text)
                .font(.system(size: a11y(latin ? 18 : 16), design: .serif))
                .italic(latin)
                .foregroundStyle(fg)
                .multilineTextAlignment(.center)
                .padding(10)
                .frame(maxWidth: .infinity, minHeight: 52)
                .background(RoundedRectangle(cornerRadius: 10).fill(bg))
                .overlay(RoundedRectangle(cornerRadius: 10).stroke(line, lineWidth: chosen ? 1.5 : 0.75))
                .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .disabled(!enabled)
        .accessibilityAddTraits(chosen ? .isSelected : [])
    }
}

// MARK: - build

private struct BuildExercise: View {
    let page: ScholaPage
    let seed: String
    let result: Bool?
    let answer: (Bool) -> Void
    @State private var placed: [Int] = []

    var body: some View {
        let target = page.tiles ?? []
        let bank = seededShuffle(target + (page.extra ?? []), seed: seed)
        VStack(spacing: 20) {
            VStack(spacing: 6) {
                Text(ui("schola.build_prompt", "Put the Latin in order:")).appFont(.body).foregroundStyle(Color.secondaryText)
                Prompt(md: page.prompt ?? "", italic: true)
            }
            FlowLayout(spacing: 10) {
                ForEach(placed, id: \.self) { bi in
                    Tile(text: bank[bi], tone: result == true ? ScholaColor.right : result == false ? ScholaColor.wrong : nil) {
                        if result == nil { placed.removeAll { $0 == bi } }
                    }
                }
            }
            .frame(maxWidth: .infinity, minHeight: 76)
            .padding(.vertical, 18)
            .overlay(alignment: .top) { Hairline(color: .goldLeaf, height: 0.75) }
            .overlay(alignment: .bottom) { Hairline(color: .goldLeaf, height: 0.75) }
            FlowLayout(spacing: 10) {
                ForEach(bank.indices, id: \.self) { bi in
                    let used = placed.contains(bi)
                    Tile(text: bank[bi], tone: nil) {
                        guard !used, result == nil else { return }
                        placed.append(bi)
                        if placed.count == target.count {
                            answer(ScholaGrading.build(page, placed: placed.map { bank[$0] }))
                        }
                    }
                    .opacity(used || result != nil ? 0.35 : 1)
                    .disabled(used || result != nil)
                }
            }
            .frame(maxWidth: .infinity)
        }
    }
}

private struct Tile: View {
    let text: String
    let tone: Color?
    let action: () -> Void
    var body: some View {
        Button(action: action) {
            Text(text)
                .font(.system(size: a11y(20, relativeTo: .headline), design: .serif).italic())
                .foregroundStyle(tone ?? Color.primaryText)
                .padding(.horizontal, 16).padding(.vertical, 8)
                .frame(minHeight: 44)
                .background(RoundedRectangle(cornerRadius: 10).fill(ScholaColor.card))
                .overlay(RoundedRectangle(cornerRadius: 10).stroke(tone ?? ScholaColor.cardLine, lineWidth: tone == nil ? 0.75 : 1))
        }
        .buttonStyle(.plain)
    }
}

/// Centred, wrapping rows of tiles.
struct FlowLayout: Layout {
    var spacing: CGFloat = 10

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let rows = arrange(width: proposal.width ?? .infinity, subviews: subviews)
        let h = rows.reduce(0) { $0 + $1.height } + spacing * CGFloat(max(rows.count - 1, 0))
        let w = rows.map(\.width).max() ?? 0
        return CGSize(width: proposal.width ?? w, height: h)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        var y = bounds.minY
        for row in arrange(width: bounds.width, subviews: subviews) {
            var x = bounds.minX + (bounds.width - row.width) / 2
            for i in row.items {
                let s = subviews[i].sizeThatFits(.unspecified)
                subviews[i].place(at: CGPoint(x: x, y: y + (row.height - s.height) / 2), proposal: ProposedViewSize(s))
                x += s.width + spacing
            }
            y += row.height + spacing
        }
    }

    private struct Row { var items: [Int] = []; var width: CGFloat = 0; var height: CGFloat = 0 }

    private func arrange(width: CGFloat, subviews: Subviews) -> [Row] {
        var rows: [Row] = []
        var row = Row()
        for (i, v) in subviews.enumerated() {
            let s = v.sizeThatFits(.unspecified)
            let w = row.items.isEmpty ? s.width : row.width + spacing + s.width
            if w > width && !row.items.isEmpty {
                rows.append(row); row = Row(items: [i], width: s.width, height: s.height)
            } else {
                row.items.append(i); row.width = w; row.height = max(row.height, s.height)
            }
        }
        if !row.items.isEmpty { rows.append(row) }
        return rows
    }
}

// MARK: - feedback

private struct Feedback: View {
    let right: Bool
    let page: ScholaPage
    var body: some View {
        let tone = right ? ScholaColor.right : ScholaColor.wrong
        let correct: String? = right ? nil : {
            switch page.kind {
            case "build": return (page.tiles ?? []).joined(separator: " ")
            case "match": return nil
            default: return page.answer.flatMap { a in page.options.flatMap { $0.indices.contains(a) ? $0[a] : nil } }
            }
        }()
        HStack(alignment: .top, spacing: 12) {
            Image(systemName: right ? "checkmark.circle.fill" : "xmark.circle.fill")
                .font(.scaledSystem(22)).foregroundStyle(tone).padding(.top, 2)
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 2) {
                Text(right ? ui("schola.right", "Recte!") : ui("schola.wrong", "Non recte"))
                    .font(.system(size: a11y(18, relativeTo: .headline), weight: .bold, design: .serif))
                    .foregroundStyle(tone)
                if let correct {
                    Text(scholaInline(ui("schola.answer_was", "The answer: {0}").replacingOccurrences(of: "{0}", with: "*\(correct)*")))
                        .appFont(.body).foregroundStyle(tone)
                }
                if let md = page.explain {
                    ForEach(Array(scholaParagraphs(md).enumerated()), id: \.offset) { _, p in
                        Text(p).appFont(.body).foregroundStyle(tone)
                    }
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        .padding(.horizontal, 16).padding(.vertical, 14)
        .background(RoundedRectangle(cornerRadius: 12).fill(right ? ScholaColor.rightBg : ScholaColor.wrongBg))
        .overlay(RoundedRectangle(cornerRadius: 12).stroke(right ? ScholaColor.rightLine : ScholaColor.wrongLine, lineWidth: 0.5))
        .accessibilityElement(children: .combine)
    }
}
