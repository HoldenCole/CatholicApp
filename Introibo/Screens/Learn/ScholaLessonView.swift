import SwiftUI

// A lesson: its pages in order, then the check (one item at a time, scored),
// then the seal (passed) or a "not yet" page. A passed lesson opens at its
// first page again for re-reading; an unfinished one where it was left.
// Android mirror: ui/learn/ScholaLesson.kt.

struct LessonView: View {
    let course: ScholaCourse
    let lesson: ScholaLesson
    let progress: ScholaProgress
    let onReached: (Int) -> Void
    let onCheckDone: (Int) -> Void
    let onOpen: (String) -> Void
    let onClose: () -> Void

    @State private var page: Int
    @State private var checkIndex = 0
    @State private var score = 0
    @State private var attempt = 0
    @State private var finished = false
    @State private var answered = false

    init(course: ScholaCourse, lesson: ScholaLesson, progress: ScholaProgress,
         onReached: @escaping (Int) -> Void, onCheckDone: @escaping (Int) -> Void,
         onOpen: @escaping (String) -> Void, onClose: @escaping () -> Void) {
        self.course = course; self.lesson = lesson; self.progress = progress
        self.onReached = onReached; self.onCheckDone = onCheckDone; self.onOpen = onOpen; self.onClose = onClose
        let st = progress.state(lesson.id)
        _page = State(initialValue: st.passed ? 0 : min(max(st.page, 0), lesson.pages.count))
    }

    private var n: Int { lesson.pages.count }
    private var inCheck: Bool { page >= n }
    private var item: ScholaPage? {
        inCheck ? (lesson.check.indices.contains(checkIndex) ? lesson.check[checkIndex] : nil) : lesson.pages[page]
    }
    private var stepKey: String { "\(lesson.id):\(inCheck ? "c\(checkIndex).\(attempt)" : "p\(page)")" }

    var body: some View {
        if finished {
            let next = course.lessons.first { $0.num == lesson.num + 1 }
            if score >= lesson.passMark {
                SealPage(lesson: lesson, score: score, next: next, onNext: { if let next { onOpen(next.id) } }, onClose: onClose)
            } else {
                NotYetPage(lesson: lesson, score: score,
                           onRetry: { restartCheck() },
                           onReread: { restartCheck(); page = 0 },
                           onClose: onClose)
            }
        } else {
            pages
        }
    }

    private func restartCheck() {
        finished = false; checkIndex = 0; score = 0; attempt += 1; answered = false
    }

    private var pages: some View {
        VStack(spacing: 0) {
            HStack(spacing: 8) {
                ScholaCloseButton(label: ui("schola.close", "Close lesson"), action: onClose)
                Segments(count: n + 1, reached: min(page, n), done: .sanctuaryRed, current: .goldLeaf, rest: ScholaColor.rule)
                    .accessibilityElement()
                    .accessibilityLabel(ui("schola.page_of", "Page {0} of {1}").replacingOccurrences(of: "{0}", with: "\(min(page, n) + 1)").replacingOccurrences(of: "{1}", with: "\(n + 1)"))
                Color.clear.frame(width: 36, height: 1)
            }
            .padding(.leading, 6).padding(.trailing, 12).padding(.vertical, 6)

            ScrollViewReader { proxy in
                ScrollView {
                    VStack(spacing: 16) {
                        Color.clear.frame(height: 0).id("top")
                        if inCheck {
                            Cap(ui("schola.check", "Probatio · {0} of {1}").replacingOccurrences(of: "{0}", with: "\(checkIndex + 1)").replacingOccurrences(of: "{1}", with: "\(lesson.check.count)"))
                                .frame(maxWidth: .infinity)
                        }
                        if let item {
                            if item.isExercise || inCheck {
                                ExerciseView(page: item, seed: stepKey) { right in
                                    answered = true
                                    if inCheck && right { score += 1 }
                                }
                                .id(stepKey)
                            } else if item.type == "reading" {
                                ReadingPage(lesson: lesson, page: item)
                            } else {
                                TeachPage(lesson: lesson, page: item)
                            }
                        }
                    }
                    .padding(.horizontal, 26).padding(.vertical, 8)
                    .frame(maxWidth: 600)
                    .frame(maxWidth: .infinity)
                }
                .onChange(of: stepKey) { _, _ in proxy.scrollTo("top", anchor: .top) }
            }

            let needsAnswer = item?.isExercise == true || inCheck
            PrimaryButton(title: !inCheck && page == n - 1 ? ui("schola.to_check", "To the check") : ui("schola.next", "Continue"),
                          enabled: !needsAnswer || answered) { advance() }
                .frame(maxWidth: 560)
                .padding(.horizontal, 20).padding(.top, 14).padding(.bottom, 22)
        }
        .background(Color.pageBackground)
    }

    private func advance() {
        answered = false
        if !inCheck {
            page += 1
            onReached(page)
        } else if checkIndex + 1 < lesson.check.count {
            checkIndex += 1
        } else {
            onCheckDone(score)
            finished = true
        }
    }
}

private struct LessonCap: View {
    let lesson: ScholaLesson
    var body: some View {
        Cap(ui("schola.lesson", "Lectio") + " " + roman(lesson.num) + " · " + lesson.title)
            .multilineTextAlignment(.center)
            .frame(maxWidth: .infinity)
    }
}

private struct TeachPage: View {
    let lesson: ScholaLesson
    let page: ScholaPage
    var body: some View {
        VStack(alignment: .leading, spacing: 16) {
            LessonCap(lesson: lesson)
            if let title = page.title {
                Text(scholaInline(title, emphasis: .sanctuaryRed))
                    .appFont(.titleXL)
                    .foregroundStyle(Color.primaryText)
                    .multilineTextAlignment(.center)
                    .frame(maxWidth: .infinity)
                    .accessibilityAddTraits(.isHeader)
            }
            if let body = page.body {
                ForEach(Array(scholaParagraphs(body).enumerated()), id: \.offset) { _, p in
                    Text(p)
                        .font(.system(size: a11y(18), design: .serif))
                        .lineSpacing(4)
                        .foregroundStyle(Color.primaryText)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
            if let ex = page.example { ExampleBox(example: ex) }
            if let t = page.table { TableBlock(table: t) }
            if let note = page.note {
                ForEach(Array(scholaParagraphs(note).enumerated()), id: \.offset) { _, p in
                    Text(p).font(.system(size: a11y(15), design: .serif).italic()).foregroundStyle(Color.secondaryText)
                }
            }
        }
    }
}

private struct ExampleBox: View {
    let example: ScholaExample
    var body: some View {
        ScholaCardBox {
            VStack(spacing: 10) {
                if example.gloss.isEmpty {
                    Text(example.lat).font(.system(size: a11y(22), design: .serif).italic()).foregroundStyle(Color.primaryText).multilineTextAlignment(.center)
                } else {
                    FlowLayout(spacing: 14) {
                        ForEach(Array(example.gloss.enumerated()), id: \.offset) { _, g in
                            VStack(spacing: 2) {
                                Text(g.lat).font(.system(size: a11y(21), design: .serif).italic())
                                    .foregroundStyle(g.mark ? Color.sanctuaryRed : Color.primaryText)
                                if g.mark { Rectangle().fill(Color.goldLeaf).frame(width: 40, height: 1.5) }
                                Text(g.eng).appFont(.bodySm.italic()).foregroundStyle(Color.secondaryText).multilineTextAlignment(.center)
                            }
                        }
                    }
                    Hairline()
                }
                Text(example.eng).appFont(.bodyIt).foregroundStyle(Color.secondaryText).multilineTextAlignment(.center)
            }
            .frame(maxWidth: .infinity)
            .padding(.horizontal, 14).padding(.vertical, 16)
        }
    }
}

private struct TableBlock: View {
    let table: ScholaTable
    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            if let caption = table.caption { Cap(caption) }
            VStack(spacing: 0) {
                Hairline(color: .goldLeaf, height: 0.75)
                if let head = table.head {
                    HStack(alignment: .top, spacing: 10) {
                        ForEach(Array(head.enumerated()), id: \.offset) { _, h in
                            Cap(h, color: .tertiaryText).frame(maxWidth: .infinity, alignment: .leading)
                        }
                    }
                    .padding(.vertical, 7).padding(.horizontal, 2)
                    Hairline()
                }
                ForEach(Array(table.rows.enumerated()), id: \.offset) { _, row in
                    HStack(alignment: .top, spacing: 10) {
                        ForEach(Array(row.enumerated()), id: \.offset) { i, cell in
                            Text(scholaInline(cell))
                                .font(.system(size: a11y(i == 0 ? 18 : 16), design: .serif))
                                .italic(i == 0)
                                .foregroundStyle(i == 0 ? Color.primaryText : Color.secondaryText)
                                .frame(maxWidth: .infinity, alignment: .leading)
                        }
                    }
                    .padding(.vertical, 9).padding(.horizontal, 2)
                    Hairline()
                }
            }
        }
    }
}

private struct ReadingPage: View {
    let lesson: ScholaLesson
    let page: ScholaPage
    var body: some View {
        VStack(alignment: .leading, spacing: 16) {
            LessonCap(lesson: lesson)
            if let title = page.title {
                Text(title).appFont(.titleXL).foregroundStyle(Color.primaryText)
                    .multilineTextAlignment(.center).frame(maxWidth: .infinity)
                    .accessibilityAddTraits(.isHeader)
            }
            VStack(alignment: .leading, spacing: 0) {
                Hairline(color: .goldLeaf, height: 0.75)
                ForEach(Array((page.lines ?? []).enumerated()), id: \.offset) { _, line in
                    VStack(alignment: .leading, spacing: 2) {
                        Text(line.lat).font(.system(size: a11y(18, relativeTo: .headline), design: .serif).italic()).foregroundStyle(Color.primaryText)
                        if let phon = line.phon { Text(phon).appFont(.captionSm).foregroundStyle(Color.tertiaryText) }
                        Text(line.eng).appFont(.body).foregroundStyle(Color.secondaryText)
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(.vertical, 10)
                    .accessibilityElement(children: .combine)
                    Hairline()
                }
            }
        }
    }
}

// MARK: - Results

private struct Seal: View {
    var body: some View {
        Canvas { ctx, size in
                let u = size.width / 150
                func poly(_ pts: [CGFloat]) -> Path {
                    var p = Path()
                    p.move(to: CGPoint(x: pts[0] * u, y: pts[1] * u))
                    var i = 2
                    while i < pts.count { p.addLine(to: CGPoint(x: pts[i] * u, y: pts[i + 1] * u)); i += 2 }
                    p.closeSubpath()
                    return p
                }
                let ribbon = Color(hex: 0x8C1B25), gold = Color(hex: 0xC49E5C), cream = Color(hex: 0xE9CF96)
                ctx.fill(poly([30, 120, 20, 144, 36, 138, 45, 151, 54, 127]), with: .color(ribbon))
                ctx.fill(poly([120, 120, 130, 144, 114, 138, 105, 151, 96, 127]), with: .color(ribbon))
                ctx.fill(Path(ellipseIn: CGRect(x: 5 * u, y: 5 * u, width: 140 * u, height: 140 * u)), with: .color(Color(hex: 0x68121A)))
                ctx.stroke(Path(ellipseIn: CGRect(x: 14 * u, y: 14 * u, width: 122 * u, height: 122 * u)), with: .color(gold), lineWidth: 1.2 * u)
                ctx.stroke(Path(ellipseIn: CGRect(x: 19 * u, y: 19 * u, width: 112 * u, height: 112 * u)), with: .color(gold),
                           style: StrokeStyle(lineWidth: 0.6 * u, dash: [2 * u, 4 * u]))
                var cross = Path()
                cross.move(to: CGPoint(x: 75 * u, y: 46 * u)); cross.addLine(to: CGPoint(x: 75 * u, y: 104 * u))
                cross.move(to: CGPoint(x: 57 * u, y: 62 * u)); cross.addLine(to: CGPoint(x: 93 * u, y: 62 * u))
                ctx.stroke(cross, with: .color(cream), style: StrokeStyle(lineWidth: 5 * u, lineCap: .round))
        }
        .frame(width: 150, height: 150)
        .accessibilityElement()
        .accessibilityLabel(ui("schola.sealed_a11y", "Lesson sealed"))
    }
}

private struct ResultFrame<Content: View, Buttons: View>: View {
    @ViewBuilder let content: Content
    @ViewBuilder let buttons: Buttons
    var body: some View {
        VStack(spacing: 0) {
            ScrollView {
                VStack(spacing: 18) { content }
                    .multilineTextAlignment(.center)
                    .padding(.horizontal, 28).padding(.top, 56)
                    .frame(maxWidth: 560)
                    .frame(maxWidth: .infinity)
            }
            VStack(spacing: 10) { buttons }
                .padding(.horizontal, 28).padding(.vertical, 22)
                .frame(maxWidth: 560)
        }
        .background(Color.pageBackground)
    }
}

private struct ResultRow: View {
    let label: String
    let value: String
    var body: some View {
        HStack(alignment: .firstTextBaseline) {
            Text(label).appFont(.body).foregroundStyle(Color.primaryText)
            Spacer(minLength: 12)
            Text(value).appFont(.bodyIt).foregroundStyle(Color.secondaryText).multilineTextAlignment(.trailing)
        }
        .padding(.horizontal, 16).padding(.vertical, 12)
    }
}

private struct SealPage: View {
    let lesson: ScholaLesson
    let score: Int
    let next: ScholaLesson?
    let onNext: () -> Void
    let onClose: () -> Void
    var body: some View {
        ResultFrame {
            Seal()
            Cap(ui("schola.lesson", "Lectio") + " " + roman(lesson.num) + " · " + ui("schola.sealed", "sigillata"))
            Text(lesson.title).appFont(.titleXL.weight(.bold)).foregroundStyle(Color.primaryText)
            Text(ui("schola.passed_score", "You passed the check, {0} of {1}.").replacingOccurrences(of: "{0}", with: "\(score)").replacingOccurrences(of: "{1}", with: "\(lesson.check.count)"))
                .font(.system(size: a11y(18), design: .serif).italic()).foregroundStyle(Color.secondaryText)
            Ornament()
            ScholaCardBox {
                VStack(spacing: 0) {
                    ResultRow(label: ui("schola.you_learned", "You learned"), value: lesson.summary)
                    Hairline()
                    ResultRow(label: ui("schola.added_review", "Added to Repetitio"),
                              value: ui("schola.n_words", "{0} words").replacingOccurrences(of: "{0}", with: "\(lesson.words.count)"))
                }
            }
        } buttons: {
            if let next {
                PrimaryButton(title: ui("schola.next_lesson", "Next · {0}").replacingOccurrences(of: "{0}", with: next.title), action: onNext)
            }
            QuietButton(title: ui("schola.back", "Back to Schola"), action: onClose)
        }
    }
}

private struct NotYetPage: View {
    let lesson: ScholaLesson
    let score: Int
    let onRetry: () -> Void
    let onReread: () -> Void
    let onClose: () -> Void
    var body: some View {
        ResultFrame {
            Text(roman(lesson.num))
                .font(.system(size: a11y(34, relativeTo: .largeTitle), design: .serif).italic())
                .foregroundStyle(Color.sanctuaryRed)
                .frame(width: 96, height: 96)
                .overlay(Circle().stroke(Color.goldLeaf, lineWidth: 1))
            Cap(ui("schola.not_yet", "Nondum · Not yet"))
            Text(lesson.title).appFont(.titleXL.weight(.bold)).foregroundStyle(Color.primaryText)
            Text(ui("schola.not_yet_score", "{0} of {1} right. The seal needs {2}.")
                    .replacingOccurrences(of: "{0}", with: "\(score)")
                    .replacingOccurrences(of: "{1}", with: "\(lesson.check.count)")
                    .replacingOccurrences(of: "{2}", with: "\(lesson.passMark)"))
                .font(.system(size: a11y(18), design: .serif).italic()).foregroundStyle(Color.secondaryText)
            Ornament()
            Text(ui("schola.not_yet_sub", "Look over the pages again, or try the check once more. Nothing is lost."))
                .appFont(.body).foregroundStyle(Color.secondaryText)
        } buttons: {
            PrimaryButton(title: ui("schola.retry", "Try the check again"), action: onRetry)
            QuietButton(title: ui("schola.reread", "Read the lesson again"), action: onReread)
            QuietButton(title: ui("schola.back", "Back to Schola"), action: onClose)
        }
    }
}

// MARK: - Review

/// Repetitio: the words that are due, one question each. The set is drawn
/// once when the screen opens, so answering does not reshuffle it.
struct ReviewView: View {
    let course: ScholaCourse
    let progress: ScholaProgress
    let onAnswer: (String, Bool) -> Void
    let onClose: () -> Void

    @State private var questions: [ReviewQuestion]
    @State private var index = 0
    @State private var picked = -1
    @State private var right = 0

    init(course: ScholaCourse, progress: ScholaProgress, onAnswer: @escaping (String, Bool) -> Void, onClose: @escaping () -> Void) {
        self.course = course; self.progress = progress; self.onAnswer = onAnswer; self.onClose = onClose
        _questions = State(initialValue: ScholaReview.questions(due: progress.dueWords(course, today: Date()), known: progress.knownWords(course)))
    }

    var body: some View {
        VStack(spacing: 0) {
            HStack(spacing: 8) {
                ScholaCloseButton(label: ui("schola.close_review", "Close review"), action: onClose)
                if !questions.isEmpty {
                    Segments(count: questions.count, reached: index, done: .sanctuaryRed, current: .goldLeaf, rest: ScholaColor.rule)
                } else { Spacer() }
                Color.clear.frame(width: 36, height: 1)
            }
            .padding(.leading, 6).padding(.trailing, 12).padding(.vertical, 6)

            if index >= questions.count {
                VStack(spacing: 16) {
                    Spacer()
                    Cap(ui("schola.review", "Repetitio · Review"))
                    Text(questions.isEmpty ? ui("schola.review_none", "Nothing to review today")
                         : ui("schola.review_done", "{0} of {1} right").replacingOccurrences(of: "{0}", with: "\(right)").replacingOccurrences(of: "{1}", with: "\(questions.count)"))
                        .appFont(.titleXL).foregroundStyle(Color.primaryText)
                    Ornament()
                    if !questions.isEmpty {
                        Text(ui("schola.review_done_sub", "The words you knew come back later; the ones you missed, tomorrow."))
                            .appFont(.bodyIt).foregroundStyle(Color.secondaryText)
                    }
                    Spacer()
                }
                .multilineTextAlignment(.center)
                .padding(.horizontal, 28)
                PrimaryButton(title: ui("schola.back", "Back to Schola"), action: onClose)
                    .frame(maxWidth: 560).padding(.horizontal, 20).padding(.vertical, 22)
            } else {
                let q = questions[index]
                ScrollView {
                    VStack(spacing: 14) {
                        Cap(q.reverse ? ui("schola.review_q_latin", "Which is the Latin?") : ui("schola.review_q_meaning", "What does it mean?"))
                            .padding(.bottom, 6)
                        if q.reverse {
                            Text(q.word.eng).appFont(.titleXL.weight(.medium)).foregroundStyle(Color.primaryText)
                        } else {
                            Text(q.word.lat).font(.system(size: a11y(36, relativeTo: .largeTitle), design: .serif).italic()).foregroundStyle(Color.primaryText)
                            Text("[\(q.word.phon)]").appFont(.bodySm).foregroundStyle(Color.secondaryText)
                        }
                        Spacer().frame(height: 10)
                        ForEach(Array(q.options.enumerated()), id: \.offset) { i, opt in
                            OptionRow(text: opt, latin: q.reverse, state: state(i, q)) {
                                picked = i
                                let ok = i == q.answer
                                if ok { right += 1 }
                                onAnswer(q.word.id, ok)
                            }
                        }
                        if picked >= 0 {
                            if let note = q.word.note { Text(note).appFont(.bodySm.italic()).foregroundStyle(Color.secondaryText) }
                            if q.reverse { Text("\(q.word.lat) [\(q.word.phon)]").appFont(.bodySm).foregroundStyle(Color.secondaryText) }
                        }
                    }
                    .multilineTextAlignment(.center)
                    .padding(.horizontal, 26).padding(.vertical, 18)
                    .frame(maxWidth: 600)
                    .frame(maxWidth: .infinity)
                }
                PrimaryButton(title: ui("schola.next", "Continue"), enabled: picked >= 0) { index += 1; picked = -1 }
                    .frame(maxWidth: 560).padding(.horizontal, 20).padding(.top, 14).padding(.bottom, 22)
            }
        }
        .background(Color.pageBackground)
    }

    private func state(_ i: Int, _ q: ReviewQuestion) -> Int {
        if picked < 0 { return 0 }
        if i == q.answer { return 1 }
        if i == picked { return 2 }
        return 3
    }
}

private struct OptionRow: View {
    let text: String
    let latin: Bool
    let state: Int
    let action: () -> Void
    var body: some View {
        let bg = state == 1 ? ScholaColor.rightBg : state == 2 ? ScholaColor.wrongBg : ScholaColor.card
        let line = state == 1 ? ScholaColor.right : state == 2 ? ScholaColor.wrong : ScholaColor.cardLine
        let fg = state == 1 ? ScholaColor.right : state == 2 ? ScholaColor.wrong : Color.primaryText
        Button(action: action) {
            Text(text)
                .font(.system(size: a11y(18, relativeTo: .headline), design: .serif))
                .italic(latin)
                .foregroundStyle(fg)
                .padding(.horizontal, 18).padding(.vertical, 12)
                .frame(maxWidth: .infinity, minHeight: 52)
                .background(RoundedRectangle(cornerRadius: 12).fill(bg))
                .overlay(RoundedRectangle(cornerRadius: 12).stroke(line, lineWidth: state == 1 || state == 2 ? 1 : 0.75))
                .opacity(state == 3 ? 0.45 : 1)
                .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .disabled(state != 0)
    }
}

// MARK: - Vocabulary

/// Vocabularium: the words of every passed lesson, by lesson.
struct VocabularyView: View {
    let course: ScholaCourse
    let progress: ScholaProgress
    let onClose: () -> Void

    var body: some View {
        let passed = course.lessons.filter { progress.passed($0.id) }
        VStack(spacing: 0) {
            HStack {
                ScholaCloseButton(systemImage: "chevron.left", label: ui("schola.back", "Back to Schola"), action: onClose)
                Spacer()
                Text(ui("schola.vocab", "Vocabularium")).appFont(.titleM.italic()).foregroundStyle(Color.primaryText)
                    .accessibilityAddTraits(.isHeader)
                Spacer()
                Color.clear.frame(width: 44, height: 1)
            }
            .padding(.horizontal, 6).padding(.vertical, 6)
            Hairline(color: ScholaColor.cardLine)
            if passed.isEmpty {
                Spacer()
                Text(ui("schola.vocab_empty", "Seal a lesson and its words gather here, ready for review."))
                    .appFont(.bodyIt).foregroundStyle(Color.secondaryText).multilineTextAlignment(.center).padding(32)
                Spacer()
            } else {
                ScrollView {
                    LazyVStack(alignment: .leading, spacing: 8) {
                        ForEach(passed) { l in
                            Cap(ui("schola.lesson", "Lectio") + " " + roman(l.num) + " · " + l.title).padding(.top, 16)
                            ScholaCardBox {
                                let ws = l.words.compactMap { course.word($0) }
                                VStack(spacing: 0) {
                                    ForEach(Array(ws.enumerated()), id: \.element.id) { i, w in
                                        HStack(alignment: .top) {
                                            VStack(alignment: .leading, spacing: 1) {
                                                Text(w.lat).font(.system(size: a11y(18), design: .serif).italic()).foregroundStyle(Color.primaryText)
                                                Text("[\(w.phon)]").appFont(.captionSm).foregroundStyle(Color.tertiaryText)
                                            }
                                            Spacer(minLength: 12)
                                            VStack(alignment: .trailing, spacing: 1) {
                                                Text(w.eng).appFont(.body).foregroundStyle(Color.secondaryText).multilineTextAlignment(.trailing)
                                                if let note = w.note { Text(note).appFont(.captionSm).foregroundStyle(Color.tertiaryText).multilineTextAlignment(.trailing) }
                                            }
                                        }
                                        .padding(.horizontal, 16).padding(.vertical, 10)
                                        .accessibilityElement(children: .combine)
                                        if i < ws.count - 1 { Hairline() }
                                    }
                                }
                            }
                        }
                    }
                    .padding(.horizontal, 20).padding(.bottom, 40)
                    .frame(maxWidth: 600)
                    .frame(maxWidth: .infinity)
                }
            }
        }
        .background(Color.pageBackground)
    }
}
