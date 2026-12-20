import SwiftUI

struct OnboardingQuestion: Identifiable {
    struct Choice: Identifiable {
        let id: String
        let title: String
        let symbol: String
    }
    let id: String
    let title: String
    let subtitle: String
    let choices: [Choice]

    // Stable IDs keep saved answers independent of future wording changes.
    static let all: [OnboardingQuestion] = [
        .init(id: "name", title: "What is your name?", subtitle: "We’ll use your name to personalize your commitment.", choices: []),
        .init(id: "socialHours", title: "What is your average screen time", subtitle: "Choose your average daily time on your phone.", choices: [
            .init(id: "under-2", title: "under 2 hours", symbol: "clock"),
            .init(id: "4", title: "4 hours", symbol: "clock"),
            .init(id: "6-8", title: "6–8 hours", symbol: "clock"),
            .init(id: "8-plus", title: "8+ hours", symbol: "clock")]),
        .init(id: "goal", title: "What would you like to focus on?", subtitle: "Choose what matters most to you right now.", choices: [
            .init(id: "habit", title: "Read the Bible more consistently", symbol: "calendar"),
            .init(id: "understanding", title: "Understand Scripture better", symbol: "book"),
            .init(id: "prayer", title: "Make more time for prayer", symbol: "hands.sparkles"),
            .init(id: "distraction", title: "Spend less time distracted", symbol: "iphone.slash")]),
        .init(id: "frequency", title: "How often do you read the Bible?", subtitle: "There’s no right or wrong place to start.", choices: [
            .init(id: "starting", title: "I’m just getting started", symbol: "leaf"),
            .init(id: "occasionally", title: "Every now and then", symbol: "book.closed"),
            .init(id: "weekly", title: "A few days a week", symbol: "calendar"),
            .init(id: "daily", title: "Most days or every day", symbol: "checkmark.circle")]),
        .init(id: "barrier", title: "What makes it difficult to stay consistent?", subtitle: "Pick the challenge you notice most often.", choices: [
            .init(id: "forgetting", title: "I forget to make time", symbol: "bell"),
            .init(id: "busy", title: "My days are busy", symbol: "clock"),
            .init(id: "phone", title: "I get distracted by my phone", symbol: "iphone"),
            .init(id: "understanding", title: "I don’t always understand what I read", symbol: "text.book.closed")]),
        .init(id: "duration", title: "How much time would you like to set aside?", subtitle: "Start with an amount that fits your day.", choices: [
            .init(id: "2-5", title: "2–5 minutes a day", symbol: "clock"),
            .init(id: "5-15", title: "5–15 minutes a day", symbol: "clock"),
            .init(id: "30", title: "30 minutes a day", symbol: "clock"),
            .init(id: "60", title: "1 hour a day", symbol: "clock")]),
        .init(id: "content", title: "What would you like to explore first?", subtitle: "Choose the part of Stillword that interests you most.", choices: [
            .init(id: "verses", title: "Reading one verse at a time", symbol: "book.pages"),
            .init(id: "analysis", title: "Verse explanations and context", symbol: "text.magnifyingglass"),
            .init(id: "devotionals", title: "Daily devotionals", symbol: "sun.horizon"),
            .init(id: "prayer", title: "Guided daily prayer", symbol: "leaf")]),
        .init(id: "stillmode", title: "Would you like help pausing distracting apps?", subtitle: "Stillmode can pause selected apps until you finish your daily prayer.", choices: [
            .init(id: "interested", title: "Yes, I’d like to try Stillmode", symbol: "lock.iphone"),
            .init(id: "considering", title: "I’d like to explore it first", symbol: "sparkle.magnifyingglass"),
            .init(id: "later", title: "Not right now", symbol: "clock")])
    ]
}

enum OnboardingPreferences {
    static let key = "onboarding.readingPreferences.v1"
    static func decode(_ json: String) -> [String: String] {
        guard let data = json.data(using: .utf8),
              let values = try? JSONDecoder().decode([String: String].self, from: data) else { return [:] }
        return values
    }
    static func title(for id: String, in json: String) -> String? {
        let answers = decode(json)
        return OnboardingQuestion.all.first { $0.id == id }?.choices.first { $0.id == answers[id] }?.title
    }
}

struct OnboardingQuiz: View {
    @Binding var questionIndex: Int
    let back: () -> Void
    let next: () -> Void
    var questions: [OnboardingQuestion] = OnboardingQuestion.all
    var showsScreenTimeInsight = true
    @AppStorage(OnboardingPreferences.key) private var storedAnswers = "{}"
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    @State private var showingScreenTimeInsight = false

    private var question: OnboardingQuestion {
        questions[min(max(0, questionIndex), questions.count - 1)]
    }
    private var selected: String? { OnboardingPreferences.decode(storedAnswers)[question.id] }
    private var validSelection: Bool {
        if question.id == "name" { return !(selected ?? "").trimmingCharacters(in: .whitespacesAndNewlines).isEmpty }
        return question.choices.contains { $0.id == selected }
    }

    var body: some View {
        if showingScreenTimeInsight {
            SocialTimeIntroduction(answer: selected ?? "under-2", back: {
                showingScreenTimeInsight = false
            }, next: {
                showingScreenTimeInsight = false
                questionIndex += 1
            }, yearsOverride: question.id == "shorts.socialMediaTime" ? socialMediaYears : nil,
               activityLabel: question.id == "shorts.socialMediaTime" ? "years on social media" : "years on your phone")
        } else {
            questionScreen
        }
    }

    // Display values follow the option order: 5, 10, 15, 20, then 25 years.
    private var socialMediaYears: Double {
        guard let index = question.choices.firstIndex(where: { $0.id == selected }) else { return 0 }
        return Double(index + 1) * 5
    }

    private var questionScreen: some View {
        VStack(spacing: 0) {
            HStack(spacing: 14) {
                Button(action: previous) {
                    Image(systemName: "chevron.left").font(.system(size: 23, weight: .semibold))
                        .frame(width: 44, height: 44)
                }.buttonStyle(.plain).accessibilityLabel("Previous question")
                ProgressView(value: Double(questionIndex + 1), total: Double(questions.count))
                    .tint(IntroductionStyle.brown).accessibilityLabel("Question progress")
                Text("\(questionIndex + 1) of \(questions.count)")
                    .font(.system(.caption, design: .rounded).weight(.semibold)).monospacedDigit()
            }.padding(.horizontal, 18).padding(.top, 6)
            ScrollView {
                VStack(alignment: .leading, spacing: 24) {
                    VStack(alignment: .leading, spacing: 14) {
                        Text(question.title).modifier(IntroductionHeadline())
                            .fixedSize(horizontal: false, vertical: true)
                            .accessibilityAddTraits(.isHeader)
                        Text(question.subtitle).font(.system(.body, design: .rounded))
                            .foregroundStyle(IntroductionStyle.ink.opacity(0.65)).lineSpacing(4)
                    }
                    if question.id == "name" {
                        VStack(alignment: .leading, spacing: 12) {
                            TextField("Your first name", text: Binding(
                                get: { selected ?? "" },
                                set: { save(String($0.replacingOccurrences(of: "\n", with: " ").prefix(50))) }))
                                .font(.system(.title2, design: .rounded).weight(.semibold))
                                .textContentType(.givenName).textInputAutocapitalization(.words)
                                .autocorrectionDisabled().submitLabel(.continue)
                                .padding(22).background(.white, in: RoundedRectangle(cornerRadius: 19))
                                .overlay(RoundedRectangle(cornerRadius: 19).stroke(IntroductionStyle.brown.opacity(0.2)))
                                .onSubmit { advance() }
                                .accessibilityLabel("Your first name")
                            Text("A first name or nickname is enough.")
                                .font(.system(.footnote, design: .rounded)).foregroundStyle(.secondary)
                        }
                    } else {
                    VStack(spacing: 12) {
                        ForEach(question.choices) { choice in
                            Button { save(choice.id) } label: {
                                HStack(spacing: 14) {
                                    Image(systemName: choice.symbol)
                                        .font(.system(size: 21, weight: .medium))
                                        .frame(width: 28).foregroundStyle(IntroductionStyle.brown)
                                    Text(choice.title).font(.system(.body, design: .rounded).weight(.semibold))
                                        .multilineTextAlignment(.leading).fixedSize(horizontal: false, vertical: true)
                                    Spacer(minLength: 4)
                                    Image(systemName: selected == choice.id ? "checkmark.circle.fill" : "circle")
                                        .font(.system(size: 22)).foregroundStyle(IntroductionStyle.brown.opacity(selected == choice.id ? 1 : 0.25))
                                }
                                .padding(18).frame(maxWidth: .infinity, minHeight: 74, alignment: .leading)
                                .background(selected == choice.id ? IntroductionStyle.brown.opacity(0.09) : Color.white.opacity(0.8), in: RoundedRectangle(cornerRadius: 19))
                                .overlay(RoundedRectangle(cornerRadius: 19).stroke(IntroductionStyle.brown.opacity(selected == choice.id ? 0.8 : 0.12), lineWidth: selected == choice.id ? 2 : 1))
                            }
                            .buttonStyle(.plain)
                            .accessibilityAddTraits(selected == choice.id ? .isSelected : [])
                        }
                    }
                    }
                }
                .padding(.horizontal, 24).padding(.vertical, 28)
                .frame(maxWidth: 520).frame(maxWidth: .infinity)
            }.scrollIndicators(.hidden)
            Button("Continue") { advance() }
                .buttonStyle(IntroductionButtonStyle()).disabled(!validSelection)
                .frame(maxWidth: 472).padding(.horizontal, 24).padding(.top, 12).padding(.bottom, 22)
        }
        .foregroundStyle(IntroductionStyle.ink)
        .background(IntroductionStyle.cream.ignoresSafeArea()).preferredColorScheme(.light)
    }

    private func save(_ answer: String) {
        var values = OnboardingPreferences.decode(storedAnswers)
        values[question.id] = answer
        if let data = try? JSONEncoder().encode(values), let json = String(data: data, encoding: .utf8) {
            storedAnswers = json
        }
    }
    private func previous() {
        if questionIndex == 0 { back() }
        else { withAnimation(reduceMotion ? nil : .easeInOut(duration: 0.2)) { questionIndex -= 1 } }
    }
    private func advance() {
        guard validSelection else { return }
        if showsScreenTimeInsight && ["socialHours", "shorts.socialMediaTime"].contains(question.id) {
            showingScreenTimeInsight = true
            return
        }
        if questionIndex < questions.count - 1 {
            withAnimation(reduceMotion ? nil : .easeInOut(duration: 0.2)) { questionIndex += 1 }
        } else { next() }
    }
}

struct OnboardingPreferencesLoading: View {
    let next: () -> Void
    var questions: [OnboardingQuestion]? = nil
    @AppStorage(OnboardingPreferences.key) private var storedAnswers = "{}"
    @Environment(\.scenePhase) private var phase
    @State private var percent = 0
    @State private var advanced = false

    var body: some View {
        ScrollView {
            VStack(spacing: 28) {
                ZStack {
                    Circle().stroke(IntroductionStyle.brown.opacity(0.1), lineWidth: 9)
                    Circle().trim(from: 0, to: Double(percent) / 100)
                        .stroke(IntroductionStyle.brown, style: StrokeStyle(lineWidth: 9, lineCap: .round))
                        .rotationEffect(.degrees(-90))
                    VStack(spacing: 7) {
                        Image(systemName: "book.closed").font(.system(size: 30, weight: .medium))
                        Text("\(percent)%").font(.system(.title, design: .rounded).weight(.bold)).monospacedDigit()
                    }
                }
                .frame(width: 172, height: 172).padding(.bottom, 10)
                .accessibilityElement(children: .ignore).accessibilityLabel("Preparing preferences")
                .accessibilityValue("\(percent) percent")
                Text("Preparing your reading preferences")
                    .modifier(IntroductionHeadline()).multilineTextAlignment(.center)
                Text("Your choices are saved for your Stillword experience.")
                    .font(.system(.body, design: .rounded)).foregroundStyle(.secondary)
                    .multilineTextAlignment(.center)
                VStack(alignment: .leading, spacing: 18) {
                    if let questions {
                        ForEach(questions) { question in
                            if let selected = OnboardingPreferences.decode(storedAnswers)[question.id],
                               let choice = question.choices.first(where: { $0.id == selected }) {
                                Label(choice.title, systemImage: choice.symbol)
                                    .font(.system(.subheadline, design: .rounded).weight(.semibold))
                                    .foregroundStyle(IntroductionStyle.ink)
                            }
                        }
                    } else {
                    preference("Your focus", id: "goal", symbol: "scope")
                    preference("Your daily time", id: "duration", symbol: "clock")
                    preference("Your interests", id: "content", symbol: "book")
                    }
                }
                .padding(22).frame(maxWidth: .infinity, alignment: .leading)
                .background(.white.opacity(0.8), in: RoundedRectangle(cornerRadius: 24))
            }
            .padding(28).frame(maxWidth: 500).frame(maxWidth: .infinity)
        }
        .defaultScrollAnchor(.center)
        .foregroundStyle(IntroductionStyle.brown)
        .background(IntroductionStyle.cream.ignoresSafeArea()).preferredColorScheme(.light)
        .task(id: phase) {
            guard phase == .active, !advanced else { return }
            do {
                // Seven seconds of visible progress. Backgrounding pauses the flow;
                // cancellation must not unexpectedly advance a different screen.
                while percent < 100 {
                    try await Task.sleep(for: .milliseconds(70))
                    try Task.checkCancellation()
                    percent += 1
                }
                // Briefly show the final value before leaving this screen.
                try await Task.sleep(for: .milliseconds(200))
                try Task.checkCancellation()
                advanced = true
                next()
            } catch { /* Resume from the current percentage on foregrounding. */ }
        }
    }

    @ViewBuilder private func preference(_ title: String, id: String, symbol: String) -> some View {
        if let answer = OnboardingPreferences.title(for: id, in: storedAnswers) {
            HStack(alignment: .top, spacing: 12) {
                Image(systemName: symbol).frame(width: 24).padding(.top, 3)
                VStack(alignment: .leading, spacing: 5) {
                    Text(title).font(.system(.caption, design: .rounded)).foregroundStyle(.secondary)
                    Text(answer).font(.system(.subheadline, design: .rounded).weight(.semibold))
                        .foregroundStyle(IntroductionStyle.ink)
                }
            }
        }
    }
}
