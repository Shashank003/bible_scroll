import SwiftUI

/// Transparent comparison assumptions shared by the two screen-time screens.
enum ScreenTimeComparison {
    static func hours(for answer: String) -> Double {
        switch answer {
        case "4": return 4
        case "6-8": return 6
        case "8-plus": return 8
        default: return 2
        }
    }
}

/// Consistent spacing and fixed bottom action, with scrolling on smaller phones.
struct JourneyPage<Content: View>: View {
    let back: () -> Void
    let next: () -> Void
    var buttonTitle = "Continue"
    @ViewBuilder let content: () -> Content

    var body: some View {
        GeometryReader { area in
            ScrollView {
                VStack(spacing: 0) {
                    HStack {
                        Button(action: back) {
                            Image(systemName: "chevron.left").font(.system(size: 23, weight: .semibold))
                                .frame(width: 44, height: 44)
                        }.buttonStyle(.plain).accessibilityLabel("Back")
                        Spacer()
                    }
                    Spacer(minLength: 32)
                    VStack(spacing: 28, content: content)
                        .frame(maxWidth: 460)
                    Spacer(minLength: 40)
                }
                .padding(.horizontal, 24)
                .frame(minHeight: area.size.height).frame(maxWidth: .infinity)
            }.scrollIndicators(.hidden)
        }
        .safeAreaInset(edge: .bottom, spacing: 0) {
            Button(buttonTitle, action: next).buttonStyle(IntroductionButtonStyle())
                .frame(maxWidth: 472).padding(.horizontal, 24).padding(.top, 14).padding(.bottom, 22)
                .frame(maxWidth: .infinity).background(IntroductionStyle.cream)
        }
        .foregroundStyle(IntroductionStyle.ink)
        .background(IntroductionStyle.cream.ignoresSafeArea()).preferredColorScheme(.light)
    }
}

struct TimeForGodIntroduction: View {
    let back: () -> Void
    let next: () -> Void
    @AppStorage(OnboardingPreferences.key) private var preferences = "{}"
    private var dailyTime: String {
        switch OnboardingPreferences.decode(preferences)["duration"] {
        case "2-5": return "2–5 minutes"
        case "5-15": return "5–15 minutes"
        case "30": return "30 minutes"
        case "60": return "1 hour"
        default: return "a few minutes"
        }
    }
    var body: some View {
        JourneyPage(back: back, next: next) {
            Text("🕊️").font(.system(size: 96)).padding(.bottom, 8).accessibilityHidden(true)
            Text("You can choose how you spend your time.")
                .font(.system(.title3, design: .rounded).weight(.medium))
                .foregroundStyle(.secondary).multilineTextAlignment(.center)
            Text("Make more time\nfor God.")
                .modifier(IntroductionHeadline()).foregroundStyle(IntroductionStyle.brown)
                .multilineTextAlignment(.center).fixedSize(horizontal: false, vertical: true)
            Text("Start with \(dailyTime) a day for Scripture and prayer.")
                .font(.system(.body, design: .rounded)).foregroundStyle(.secondary)
                .multilineTextAlignment(.center).lineSpacing(4)
        }
    }
}

struct ReadingTimeIntroduction: View {
    let back: () -> Void
    let next: () -> Void
    var body: some View {
        JourneyPage(back: back, next: next, buttonTitle: "Start journey") {
            Text("📖").font(.system(size: 96)).padding(.bottom, 8).accessibilityHidden(true)
            (
                Text("You could read the\n").foregroundStyle(IntroductionStyle.ink)
                + Text("entire Bible").foregroundStyle(IntroductionStyle.brown)
                + Text(" in 30 days").foregroundStyle(IntroductionStyle.ink)
            )
            .modifier(IntroductionHeadline()).multilineTextAlignment(.center)
            .fixedSize(horizontal: false, vertical: true)
            Text("if you traded your screen time for Scripture time.")
                .font(.system(.title3, design: .rounded)).foregroundStyle(.secondary)
                .multilineTextAlignment(.center).lineSpacing(4)

        }
    }
}

struct ScreenTimeConnectionIntroduction: View {
    let back: () -> Void
    let next: () -> Void
    @ObservedObject private var mode = StillmodeStore.shared
    @Environment(\.scenePhase) private var phase
    @State private var error: String?
    var body: some View {
        JourneyPage(back: { if !mode.busy { back() } }, next: connect,
                    buttonTitle: mode.busy ? "Connecting…" : mode.authorized ? "Continue" : "Connect Screen Time") {
            HStack(spacing: -8) {
                Image(systemName: "hourglass")
                    .font(.system(size: 48, weight: .semibold)).foregroundStyle(.white)
                    .frame(width: 100, height: 110)
                    .background(Color(red: 0.39, green: 0.34, blue: 0.77), in: RoundedRectangle(cornerRadius: 24))
                    .rotationEffect(.degrees(-14))
                Image(systemName: "book.closed.fill")
                    .font(.system(size: 48, weight: .medium)).foregroundStyle(.white)
                    .frame(width: 100, height: 110)
                    .background(IntroductionStyle.brown, in: RoundedRectangle(cornerRadius: 24))
                    .rotationEffect(.degrees(14)).offset(y: 10)
            }.padding(.bottom, 14).accessibilityHidden(true)
            Text("Connect Stillword\nto Screen Time")
                .modifier(IntroductionHeadline()).multilineTextAlignment(.center)
            Text("Allow Apple’s Screen Time access so Stillmode can pause the apps you choose until you complete your daily prayer.")
                .font(.system(.body, design: .rounded)).foregroundStyle(.secondary)
                .multilineTextAlignment(.center).lineSpacing(4)
            if mode.authorized {
                Label("Screen Time connected", systemImage: "checkmark.circle.fill")
                    .font(.system(.subheadline, design: .rounded).weight(.semibold)).foregroundStyle(.green)
            }
            if let error {
                Text(error).font(.system(.footnote, design: .rounded)).foregroundStyle(.red)
                    .multilineTextAlignment(.center)
            }
            Text("You’ll choose your apps and enable blocking in the Stillmode tab. Connecting here doesn’t turn on blocking.")
                .font(.system(.footnote, design: .rounded)).foregroundStyle(.secondary)
                .multilineTextAlignment(.center)
            Button("Not now", action: next)
                .font(.system(.subheadline, design: .rounded)).foregroundStyle(.secondary)
                .frame(minHeight: 44).disabled(mode.busy).buttonStyle(.plain)
        }
        .onAppear { mode.refresh() }
        .onChange(of: phase) { _, value in if value == .active { mode.refresh() } }
    }
    private func connect() {
        guard !mode.busy else { return }
        if mode.authorized { next(); return }
        error = nil
        Task {
            await mode.authorize()
            if mode.authorized { next() }
            else {
                error = mode.message ?? "Screen Time permission wasn’t granted. Try again or choose Not now."
                mode.message = nil
            }
        }
    }
}
