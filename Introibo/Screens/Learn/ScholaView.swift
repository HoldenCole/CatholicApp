import SwiftUI

// The Schola Latina tab (1.5): the hub, a lesson, the word review and the
// vocabulary list. Everything it records stays inside this tab; there are
// no streaks. Android mirror: ui/learn/ScholaScreen.kt and ScholaHub.kt.

enum ScholaRoute: Equatable {
    case hub, lesson(String), review, vocab
}

struct LearnView: View {
    @State private var progress = UserProgress.schola()
    @State private var route: ScholaRoute = .hub

    private var course: ScholaCourse { ContentStore.shared.schola }

    private func update(_ change: (ScholaProgress) -> ScholaProgress) {
        progress = change(progress)
        UserProgress.setSchola(progress)
    }

    var body: some View {
        ZStack {
            Color.pageBackground.ignoresSafeArea()
            switch route {
            case .lesson(let id):
                if let lesson = course.lesson(id) {
                    LessonView(
                        course: course, lesson: lesson, progress: progress,
                        onReached: { page in update { $0.reached(lesson.id, page: page) } },
                        onCheckDone: { score in update { $0.finishedCheck(lesson, score: score, today: Date()) } },
                        onOpen: { next in update { $0.reached(next, page: 0) }; route = .lesson(next) },
                        onClose: { route = .hub }
                    )
                    .id(id)
                    .transition(.opacity)
                }
            case .review:
                ReviewView(course: course, progress: progress,
                           onAnswer: { w, right in update { $0.reviewed(w, right: right, today: Date()) } },
                           onClose: { route = .hub })
                .transition(.opacity)
            case .vocab:
                VocabularyView(course: course, progress: progress, onClose: { route = .hub })
                    .transition(.opacity)
            case .hub:
                ScholaHub(course: course, progress: progress,
                          onOpen: { id in update { $0.reached(id, page: 0) }; route = .lesson(id) },
                          onReview: { route = .review },
                          onVocabulary: { route = .vocab })
                .transition(.opacity)
            }
        }
        .animation(.easeInOut(duration: 0.2), value: route)
        .onAppear { progress = UserProgress.schola() }
    }
}

// MARK: - Hub

struct ScholaHub: View {
    let course: ScholaCourse
    let progress: ScholaProgress
    let onOpen: (String) -> Void
    let onReview: () -> Void
    let onVocabulary: () -> Void
    @State private var expanded: Set<String> = []

    var body: some View {
        let next = progress.continueWith(course)
        ScrollViewReader { page in
            VStack(spacing: 0) {
                // Liber sits below the whole course, so the title bar has a way down to it.
                Text("Schola Latina")
                    .appFont(.titleM.italic())
                    .foregroundStyle(Color.primaryText)
                    .lineLimit(1).minimumScaleFactor(0.7)
                    .accessibilityAddTraits(.isHeader)
                    .padding(.horizontal, 72)
                    .frame(maxWidth: .infinity, minHeight: 48)
                    .overlay(alignment: .trailing) {
                        CellaLink("Liber") { withAnimation { page.scrollTo("liber", anchor: .top) } }
                            .padding(.trailing, 20)
                    }
                Hairline(color: ScholaColor.cardLine)
                ScrollView {
                    VStack(spacing: 0) {
                        ContinueCard(course: course, progress: progress, next: next, onOpen: onOpen)
                            .padding(.top, 20)
                        if !progress.words.isEmpty {
                            ReviewCard(course: course, progress: progress, onReview: onReview).padding(.top, 16)
                        }
                        ForEach(groups(next: next), id: \.self) { g in
                            if isOpen(g[0], next: next) {
                                let ch = course.chapters.first { $0.id == g[0] }!
                                ChapterSection(chapter: ch, lessons: course.lessons(in: ch.id), progress: progress, next: next, onOpen: onOpen)
                                    .padding(.top, 22)
                            } else {
                                HStack(alignment: .top, spacing: 12) {
                                    ForEach(g, id: \.self) { id in
                                        let ch = course.chapters.first { $0.id == id }!
                                        ChapterTile(chapter: ch, count: course.lessons(in: id).count) { expanded.insert(id) }
                                    }
                                    if g.count == 1 { Color.clear.frame(maxWidth: .infinity, maxHeight: 1) }
                                }
                                .padding(.top, 22)
                            }
                        }
                        if !course.words.isEmpty {
                            WordOfTheDay(course: course).padding(.top, 22)
                        }
                        VocabularyLink(known: progress.knownWords(course).count, onTap: onVocabulary).padding(.top, 22)
                        LiberSection().id("liber")
                    }
                    .padding(.horizontal, 20)
                    .padding(.bottom, 40)
                    .frame(maxWidth: 600)
                    .frame(maxWidth: .infinity)
                }
            }
        }
        .background(Color.pageBackground)
    }

    /// A chapter is open when started, holding the next lesson, or tapped open.
    private func isOpen(_ id: String, next: ScholaLesson?) -> Bool {
        expanded.contains(id) || next?.chapter == id || course.lessons(in: id).contains { progress.lessons[$0.id] != nil }
    }

    /// Open chapters alone; closed ones two to a row.
    private func groups(next: ScholaLesson?) -> [[String]] {
        var out: [[String]] = []
        for ch in course.chapters {
            if !isOpen(ch.id, next: next), let last = out.last, !isOpen(last[0], next: next), last.count < 2 {
                out[out.count - 1].append(ch.id)
            } else {
                out.append([ch.id])
            }
        }
        return out
    }
}

private struct ContinueCard: View {
    let course: ScholaCourse
    let progress: ScholaProgress
    let next: ScholaLesson?
    let onOpen: (String) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            if let next {
                let st = progress.state(next.id)
                let total = next.pages.count + 1
                let page = min(max(st.page, 0), next.pages.count)
                Cap(progress.lessons.isEmpty ? ui("schola.start", "Incipe · Begin") : ui("schola.continue", "Perge · Continue"), color: ScholaColor.cardGold)
                HStack(alignment: .center, spacing: 14) {
                    Text(roman(next.num))
                        .font(.system(size: a11y(40, relativeTo: .largeTitle), weight: .regular, design: .serif).italic())
                        .foregroundStyle(ScholaColor.cardGold)
                    VStack(alignment: .leading, spacing: 2) {
                        Text(next.title).appFont(.titleL).foregroundStyle(ScholaColor.cardLight)
                        Text(next.latin).appFont(.bodyIt).foregroundStyle(ScholaColor.cardSoft)
                    }
                }
                Segments(count: total, reached: page, done: ScholaColor.cardGold, current: ScholaColor.cardGold.opacity(0.55), rest: ScholaColor.cardLight.opacity(0.22))
                    .padding(.top, 6)
                HStack(alignment: .center) {
                    Text(ui("schola.page_of", "Page {0} of {1}").replacingOccurrences(of: "{0}", with: "\(page + 1)").replacingOccurrences(of: "{1}", with: "\(total)") + " · " + next.summary)
                        .appFont(.bodySm.italic())
                        .foregroundStyle(ScholaColor.cardSoft)
                        .frame(maxWidth: .infinity, alignment: .leading)
                    Text(ui("schola.perge", "Perge"))
                        .font(.label).textCase(.uppercase).tracking(1.5)
                        .foregroundStyle(Color(hex: 0x2E211C))
                        .padding(.horizontal, 22).frame(minHeight: 44)
                        .background(Capsule().fill(Color(hex: 0xF2E3BE)))
                }
                .padding(.top, 4)
            } else {
                Cap(ui("schola.done_label", "Omnia sigillata"), color: ScholaColor.cardGold)
                Text(ui("schola.done_title", "Every lesson is sealed")).appFont(.titleL).foregroundStyle(ScholaColor.cardLight)
                Text(ui("schola.done_sub", "Keep the words fresh in Repetitio, and read the Mass in Latin.")).appFont(.bodyIt).foregroundStyle(ScholaColor.cardSoft)
            }
        }
        .padding(.horizontal, 22).padding(.top, 22).padding(.bottom, 20)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(RoundedRectangle(cornerRadius: 14).fill(LinearGradient(colors: [Color(hex: 0x2E211C), Color(hex: 0x3B2A23)], startPoint: .top, endPoint: .bottom)))
        .contentShape(Rectangle())
        .onTapGesture { if let next { onOpen(next.id) } }
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(next != nil ? .isButton : [])
    }
}

private struct ReviewCard: View {
    let course: ScholaCourse
    let progress: ScholaProgress
    let onReview: () -> Void

    var body: some View {
        let due = progress.dueWords(course, today: Date()).count
        if due > 0 {
            Button(action: onReview) { card(due) }.buttonStyle(.plain)
        } else {
            card(due).accessibilityElement(children: .combine)
        }
    }

    private func card(_ due: Int) -> some View {
            ScholaCardBox {
                HStack(spacing: 14) {
                    Image(systemName: "arrow.counterclockwise.circle")
                        .font(.scaledSystem(30, weight: .light))
                        .foregroundStyle(Color.sanctuaryRed)
                        .accessibilityHidden(true)
                    VStack(alignment: .leading, spacing: 1) {
                        Cap(ui("schola.review", "Repetitio · Review"))
                        Text(line(due)).appFont(.body).foregroundStyle(Color.primaryText)
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    if due > 0 {
                        Text(ui("schola.review_begin", "Begin"))
                            .font(.label).textCase(.uppercase).tracking(1.2)
                            .foregroundStyle(Color.sanctuaryRed)
                            .padding(.horizontal, 16).frame(minHeight: 44)
                            .overlay(Capsule().stroke(Color.sanctuaryRed, lineWidth: 0.75))
                    }
                }
                .padding(.horizontal, 16).padding(.vertical, 14)
            }
    }

    private func line(_ due: Int) -> String {
        if due == 1 { return ui("schola.review_due_one", "1 word is ready to review") }
        if due > 1 { return ui("schola.review_due", "{0} words are ready to review").replacingOccurrences(of: "{0}", with: "\(due)") }
        guard let next = progress.words.values.map(\.due).min(), let d = ScholaProgress.date(next) else {
            return ui("schola.review_none", "Nothing to review today")
        }
        return ui("schola.review_next", "Nothing due · next on {0}")
            .replacingOccurrences(of: "{0}", with: d.formatted(date: .abbreviated, time: .omitted))
    }
}

private struct ChapterHeader: View {
    let chapter: ScholaChapter
    var body: some View {
        VStack(spacing: 3) {
            Text(roman(chapter.num))
                .font(.system(size: a11y(28, relativeTo: .title1), design: .serif).italic())
                .foregroundStyle(Color.sanctuaryRed)
            Cap(chapter.latin, tracking: 3.5)
            Text(chapter.blurb).appFont(.bodySm.italic()).foregroundStyle(Color.secondaryText).multilineTextAlignment(.center)
            Ornament().padding(.top, 6)
        }
        .frame(maxWidth: .infinity)
        .padding(.top, 6).padding(.bottom, 4)
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(.isHeader)
    }
}

private struct ChapterSection: View {
    let chapter: ScholaChapter
    let lessons: [ScholaLesson]
    let progress: ScholaProgress
    let next: ScholaLesson?
    let onOpen: (String) -> Void

    var body: some View {
        VStack(spacing: 10) {
            ChapterHeader(chapter: chapter)
            ScholaCardBox {
                VStack(spacing: 0) {
                    ForEach(Array(lessons.enumerated()), id: \.element.id) { i, l in
                        LessonRow(lesson: l, progress: progress, isNext: l.id == next?.id, onOpen: onOpen)
                        if i < lessons.count - 1 { Hairline() }
                    }
                }
            }
        }
    }
}

private struct LessonRow: View {
    let lesson: ScholaLesson
    let progress: ScholaProgress
    let isNext: Bool
    let onOpen: (String) -> Void

    var body: some View {
        let st = progress.state(lesson.id)
        let inProgress = isNext && !st.passed && progress.lessons[lesson.id] != nil
        let total = lesson.pages.count + 1
        Button { onOpen(lesson.id) } label: {
            VStack(alignment: .leading, spacing: 8) {
                HStack(spacing: 14) {
                    Text("\(lesson.num)")
                        .font(.system(size: a11y(20, relativeTo: .headline), design: .serif).italic())
                        .foregroundStyle(inProgress ? Color.sanctuaryRed : Color.goldLeaf)
                        .frame(width: 30)
                    VStack(alignment: .leading, spacing: 1) {
                        Text(lesson.title).appFont(.body.weight(.medium)).foregroundStyle(Color.primaryText)
                        Text(lesson.summary).appFont(.bodySm.italic()).foregroundStyle(Color.secondaryText)
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    if st.passed { PassedSeal() }
                    else if inProgress { Cap("\(min(st.page, lesson.pages.count) + 1) / \(total)") }
                }
                if inProgress {
                    GeometryReader { geo in
                        ZStack(alignment: .leading) {
                            Capsule().fill(ScholaColor.rule)
                            Capsule().fill(Color.goldLeaf).frame(width: geo.size.width * max(0.02, min(1, CGFloat(st.page) / CGFloat(total))))
                        }
                    }
                    .frame(height: 2)
                    .padding(.leading, 44)
                }
            }
            .padding(.horizontal, 16).padding(.vertical, inProgress ? 14 : 12)
            .background(inProgress ? ScholaColor.highlight : Color.clear)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }
}

private struct ChapterTile: View {
    let chapter: ScholaChapter
    let count: Int
    let onTap: () -> Void
    var body: some View {
        Button(action: onTap) {
            ScholaCardBox {
                VStack(spacing: 2) {
                    Text(roman(chapter.num))
                        .font(.system(size: a11y(24, relativeTo: .title2), design: .serif).italic())
                        .foregroundStyle(Color.sanctuaryRed)
                    Cap(chapter.latin, tracking: 3)
                    Text(chapter.title + " · " + ui("schola.lessons_count", "{0} lessons").replacingOccurrences(of: "{0}", with: "\(count)"))
                        .appFont(.bodySm.italic()).foregroundStyle(Color.secondaryText).multilineTextAlignment(.center)
                }
                .frame(maxWidth: .infinity)
                .padding(.horizontal, 14).padding(.vertical, 16)
            }
        }
        .buttonStyle(.plain)
        .frame(maxWidth: .infinity)
    }
}

private struct WordOfTheDay: View {
    let course: ScholaCourse
    var body: some View {
        let day = Int((Date().timeIntervalSince1970 + Double(TimeZone.current.secondsFromGMT())) / 86400)
        let w = course.words[((day % course.words.count) + course.words.count) % course.words.count]
        VStack(spacing: 4) {
            Cap(ui("schola.word_of_day", "Verbum Hodie"), color: .goldLeaf)
            Text(w.lat).font(.system(size: a11y(28, relativeTo: .title1), design: .serif).italic()).foregroundStyle(Color.primaryText).multilineTextAlignment(.center)
            Text("[\(w.phon)]").appFont(.bodySm).foregroundStyle(Color.secondaryText)
            Text(w.eng).appFont(.bodyIt).foregroundStyle(Color.primaryText).multilineTextAlignment(.center)
        }
        .frame(maxWidth: .infinity)
        .padding(18)
        .overlay(alignment: .top) { Hairline(color: .goldLeaf, height: 0.75) }
        .overlay(alignment: .bottom) { Hairline(color: .goldLeaf, height: 0.75) }
        .accessibilityElement(children: .combine)
    }
}

private struct VocabularyLink: View {
    let known: Int
    let onTap: () -> Void
    var body: some View {
        Button(action: onTap) {
            ScholaCardBox {
                HStack {
                    VStack(alignment: .leading, spacing: 1) {
                        Cap(ui("schola.vocab", "Vocabularium"))
                        Text(known == 0 ? ui("schola.vocab_none", "The words of each lesson gather here")
                             : ui("schola.vocab_count", "The {0} words you have met").replacingOccurrences(of: "{0}", with: "\(known)"))
                            .appFont(.body).foregroundStyle(Color.primaryText)
                    }
                    Spacer()
                    Image(systemName: "chevron.right").foregroundStyle(Color.secondaryText).accessibilityHidden(true)
                }
                .padding(.horizontal, 16).padding(.vertical, 14)
                .frame(minHeight: 44)
            }
        }
        .buttonStyle(.plain)
    }
}
