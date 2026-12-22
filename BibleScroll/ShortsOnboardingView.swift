import SwiftUI
import AVFoundation
import Combine

/// Preserve the previous questionnaire flow while the Shorts introduction is developed.
enum OnboardingPresentation {
    static let useShortsFlow = true
}

struct OnboardingView: View {
    let finish: () -> Void

    var body: some View {
        if OnboardingPresentation.useShortsFlow {
            ShortsOnboardingView(finish: finish)
        } else {
            LegacyOnboardingView(finish: finish)
        }
    }
}

private struct ShortsOnboardingView: View {
    let finish: () -> Void
    private enum Screen { case welcome, questions, timeForGod, readingTime, reminder, widget, reviews, loading, paywall }
    @State private var step = Screen.welcome
    @State private var quizQuestion = 0
    @StateObject private var music = OnboardingMusic()
    @Environment(\.scenePhase) private var phase
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        Group {
            switch step {
            case .welcome: ShortsWelcomeScreen(next: { move(to: .questions) }, restore: { move(to: .paywall) })
            case .questions:
                OnboardingQuiz(questionIndex: $quizQuestion,
                               back: { move(to: .welcome) }, next: { move(to: .timeForGod) },
                               questions: shortQuestions, showsScreenTimeInsight: true)
            case .loading: OnboardingPreferencesLoading(next: { move(to: .paywall) }, questions: shortQuestions)
            case .timeForGod: TimeForGodIntroduction(back: { move(to: .questions) }, next: { move(to: .readingTime) })
            case .readingTime: ReadingTimeIntroduction(back: { move(to: .timeForGod) }, next: { move(to: .reminder) })
            case .reminder: ReminderIntroduction(back: { move(to: .readingTime) }, next: { move(to: .widget) })
            case .widget: VerseWidgetIntroduction(back: { move(to: .reminder) }, next: { move(to: .reviews) })
            case .reviews: ReaderReviewsIntroduction(back: { move(to: .widget) }, next: { move(to: .loading) })
            case .paywall: PaywallView(back: { move(to: .reviews) }, finish: finish)
            }
        }
        .preferredColorScheme(.light)
        .safeAreaInset(edge: .top, spacing: 0) {
            if step != .welcome && step != .paywall {
                HStack {
                    OnboardingSoundButton(muted: music.muted, action: music.toggleMute,
                        color: AppStyle.bronze)
                    Spacer()
                }
                .padding(.horizontal, 24).padding(.vertical, 4)
                .background(AppStyle.canvas)
            }
        }
        .onChange(of: step) { _, step in music.setEnabled(step != .welcome) }
        .onChange(of: phase) { _, phase in music.setForeground(phase == .active) }
        .onDisappear { music.stop() }
    }

    private func move(to step: Screen) {
        withAnimation(reduceMotion ? nil : .easeInOut(duration: 0.25)) { self.step = step }
    }

    private var shortQuestions: [OnboardingQuestion] {
        [
            .init(id: "shorts.socialMediaTime", title: "How much time do you spend on social media every day?",
                  subtitle: "Choose the amount closest to your daily average.", choices: [
                    .init(id: "under-1", title: "Less than 1 hour", symbol: "clock"),
                    .init(id: "1-2", title: "1–2 hours", symbol: "clock"),
                    .init(id: "3-4", title: "3–4 hours", symbol: "clock"),
                    .init(id: "5-plus", title: "5 hours or more", symbol: "clock")]),
            .init(id: "shorts.biggestStruggle", title: "What’s your biggest struggle right now?",
                  subtitle: "Choose what feels most relevant to you.", choices: [
                    .init(id: "distraction", title: "Spending too much time scrolling", symbol: "iphone"),
                    .init(id: "worry", title: "Feeling stressed or overwhelmed", symbol: "cloud"),
                    .init(id: "distance", title: "Feeling distant from God", symbol: "heart"),
                    .init(id: "consistency", title: "Building a consistent daily habit", symbol: "calendar")]),
            .init(id: "shorts.faithBarrier", title: "What gets in the way of your faith?",
                  subtitle: "What makes spending time with Scripture difficult?", choices: [
                    .init(id: "focus", title: "Reading feels boring or hard to focus on", symbol: "text.book.closed"),
                    .init(id: "time", title: "I never seem to have the time", symbol: "clock"),
                    .init(id: "overwhelming", title: "The Bible feels overwhelming", symbol: "books.vertical"),
                    .init(id: "understanding", title: "I find it hard to understand", symbol: "questionmark.circle")]),
            .init(id: "frequency", title: "How often do you read the Bible?",
                  subtitle: "There’s no right or wrong place to start.", choices: [
                    .init(id: "starting", title: "I’m just getting started", symbol: "leaf"),
                    .init(id: "occasionally", title: "Every now and then", symbol: "book.closed"),
                    .init(id: "weekly", title: "A few days a week", symbol: "calendar"),
                    .init(id: "daily", title: "Most days or every day", symbol: "checkmark.circle")]),
            .init(id: "shorts.exploreFirst", title: "What would you like to explore first?",
                  subtitle: "Choose the feature that interests you most.", choices: [
                    .init(id: "movies", title: "Bible movies", symbol: "play.rectangle"),
                    .init(id: "stillmode", title: "Stillmode (block distracting apps)", symbol: "leaf"),
                    .init(id: "reader", title: "Scroll through the Bible", symbol: "book"),
                    .init(id: "widgets", title: "Daily verse widgets", symbol: "rectangle.on.rectangle")])
        ]
    }
}

@MainActor private final class OnboardingMusic: ObservableObject {
    @Published private(set) var muted = false
    private var player: AVAudioPlayer?
    private var enabled = false
    private var foreground = true

    init() {
        // Prefer the supplied Anima Christi recording; retain the existing music as fallback.
        let animaChristi = ["mp3", "m4a", "wav"].compactMap {
            Bundle.main.url(forResource: "anima-christi", withExtension: $0)
        }.first
        guard let url = animaChristi
            ?? Bundle.main.url(forResource: "onboarding-music", withExtension: "mp3") else { return }
        player = try? AVAudioPlayer(contentsOf: url)
        player?.numberOfLoops = -1
        player?.volume = 0
        player?.prepareToPlay()
    }

    func setEnabled(_ value: Bool) { enabled = value; update() }
    func setForeground(_ value: Bool) { foreground = value; update() }
    func toggleMute() { muted.toggle(); update() }
    func stop() { player?.stop() }

    private func update() {
        guard enabled, foreground, !muted else { player?.pause(); return }
        // Ambient respects the iPhone's silent switch and other audio.
        do {
            try AVAudioSession.sharedInstance().setCategory(.ambient, mode: .default)
            try AVAudioSession.sharedInstance().setActive(true)
        } catch { return }
        if player?.isPlaying != true {
            player?.volume = 0
            player?.play()
        }
        player?.volume = 1.0
    }
}

private struct OnboardingSoundButton: View {
    let muted: Bool
    let action: () -> Void
    var color: Color = AppStyle.bronze

    var body: some View {
        Button(action: action) {
            Image(systemName: muted ? "speaker.slash" : "speaker.wave.2")
                .font(.body.weight(.medium)).foregroundStyle(color)
                .frame(width: 44, height: 44)
                .background(color.opacity(0.08), in: Circle())
                .overlay(Circle().stroke(color.opacity(0.5)))
        }
        .buttonStyle(.plain)
        .accessibilityLabel(muted ? "Turn sound on" : "Mute sound")
    }
}

@MainActor private final class WelcomeFilm: ObservableObject {
    let player = AVQueuePlayer()
    @Published var reveal = false
    @Published var muted = false
    private var looper: AVPlayerLooper?
    private var observer: Any?
    private var revealed = false

    init() {
        // Bundled opening trailer; retain the Scripture demo as a missing-resource fallback.
        let url = Bundle.main.url(forResource: "onboarding-shorts", withExtension: "mp4")
            ?? Bundle.main.url(forResource: "onboarding-scripture", withExtension: "mp4")
        player.isMuted = false
        player.preventsDisplaySleepDuringVideoPlayback = false
        guard let url else { reveal = true; return }
        looper = AVPlayerLooper(player: player, templateItem: AVPlayerItem(url: url))
        observer = player.addPeriodicTimeObserver(forInterval: CMTime(seconds: 0.2, preferredTimescale: 600), queue: .main) { [weak self] time in
            let seconds = time.seconds
            Task { @MainActor [weak self] in
                guard let self, !self.revealed, seconds >= 5 else { return }
                self.revealed = true
                self.reveal = true
            }
        }
    }

    func toggleSound() { muted.toggle(); player.isMuted = muted }
    deinit { if let observer { player.removeTimeObserver(observer) } }
}

private struct ShortsWelcomeScreen: View {
    let next: () -> Void
    let restore: () -> Void
    @StateObject private var film = WelcomeFilm()
    @State private var compact = false
    @Environment(\.scenePhase) private var phase
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    private let gold = Color(red: 0.93, green: 0.70, blue: 0.33)

    var body: some View {
        GeometryReader { geometry in
            let width = geometry.size.width
            let height = geometry.size.height
            let top = max(geometry.safeAreaInsets.top, 59)
            let bottom = max(geometry.safeAreaInsets.bottom, 34)
            let available = max(160, height - top - bottom - 290)
            let phoneHeight = min(available, 540)
            let phoneWidth = min(width - 64, phoneHeight * 0.57)
            let phoneY = top + 160 + phoneHeight / 2

            ZStack(alignment: .top) {
                LinearGradient(colors: [Color(red: 0.08, green: 0.24, blue: 0.31),
                                        Color(red: 0.30, green: 0.48, blue: 0.52),
                                        Color(red: 0.64, green: 0.74, blue: 0.70)],
                               startPoint: .top, endPoint: .bottom)

                VStack(spacing: 18) {
                    HStack {
                        OnboardingSoundButton(muted: film.muted, action: film.toggleSound, color: gold)
                        Spacer()
                        Text("Stillword").font(.system(.title2, design: .rounded).bold()).foregroundStyle(.white)
                        Spacer()
                        Color.clear.frame(width: 44, height: 44)
                    }
                    (Text("The Bible ").foregroundColor(.white)
                     + Text("comes alive.").foregroundColor(gold))
                        .font(.system(size: 32, weight: .bold, design: .rounded))
                        .multilineTextAlignment(.center)
                        .minimumScaleFactor(0.75).lineLimit(2)
                    Text("Watch the Bible, story by story.")
                        .font(.subheadline).foregroundStyle(.white.opacity(0.8))
                }
                .padding(.horizontal, 24).padding(.top, top + 4)
                .opacity(compact ? 1 : 0)
                .accessibilityHidden(!compact)

                WelcomeVideoSurface(player: film.player)
                    .frame(width: compact ? phoneWidth : width, height: compact ? phoneHeight : height)
                    .background(.black)
                    .clipShape(RoundedRectangle(cornerRadius: compact ? 34 : 0))
                    .overlay {
                        RoundedRectangle(cornerRadius: compact ? 34 : 0)
                            .stroke(Color(red: 0.06, green: 0.08, blue: 0.09), lineWidth: compact ? 7 : 0)
                    }
                    .overlay(alignment: .top) {
                        Capsule().fill(.black).frame(width: phoneWidth * 0.3, height: 18)
                            .padding(.top, 12).opacity(compact ? 1 : 0)
                    }
                    .shadow(color: .black.opacity(compact ? 0.24 : 0), radius: 25, y: 15)
                    .position(x: width / 2, y: compact ? phoneY : height / 2)
                    .accessibilityHidden(true)

                VStack(spacing: 10) {
                    Button(action: next) {
                        HStack {
                            Text("Start watching")
                            Image(systemName: "arrow.right")
                        }
                        .font(.headline)
                        .foregroundStyle(Color(red: 0.16, green: 0.14, blue: 0.10))
                        .frame(maxWidth: .infinity, minHeight: 58)
                        .background(gold, in: RoundedRectangle(cornerRadius: 19))
                    }
                    Button("Already subscribed?", action: restore)
                        .font(.subheadline).underline().foregroundStyle(.white.opacity(0.9))
                        .frame(minHeight: 44)
                }
                .padding(.horizontal, 24).padding(.bottom, bottom + 6)
                .frame(maxHeight: .infinity, alignment: .bottom)
                .opacity(compact ? 1 : 0)
                .allowsHitTesting(compact)
                .accessibilityHidden(!compact)

                if !compact {
                    HStack {
                        OnboardingSoundButton(muted: film.muted, action: film.toggleSound, color: gold)
                        Spacer()
                    }
                    .padding(.horizontal, 24).padding(.top, top + 4)
                    Button("Continue") { reveal() }
                        .font(.subheadline.weight(.semibold)).foregroundStyle(.white)
                        .padding(.horizontal, 20).frame(minHeight: 44)
                        .background(.black.opacity(0.35), in: Capsule())
                        .padding(.bottom, bottom + 12)
                        .frame(maxHeight: .infinity, alignment: .bottom)
                }
            }
            .task {
                if reduceMotion { compact = true }
                film.player.play()
                // A failed or missing media file must never trap onboarding.
                try? await Task.sleep(for: .seconds(7))
                guard !Task.isCancelled else { return }
                reveal()
            }
            .onChange(of: film.reveal) { _, ready in if ready { reveal() } }
            .onChange(of: phase) { _, phase in
                if phase == .active { film.player.play() } else { film.player.pause() }
            }
            .onDisappear { film.player.pause() }
        }
        .ignoresSafeArea()
        .statusBarHidden(!compact)
    }

    private func reveal() {
        guard !compact else { return }
        withAnimation(reduceMotion ? nil : .spring(response: 0.95, dampingFraction: 0.88)) { compact = true }
    }
}

private struct WelcomeVideoSurface: UIViewRepresentable {
    let player: AVPlayer
    func makeUIView(context: Context) -> Surface {
        let view = Surface()
        view.playerLayer.videoGravity = .resizeAspectFill
        view.playerLayer.player = player
        return view
    }
    func updateUIView(_ view: Surface, context: Context) { view.playerLayer.player = player }
    static func dismantleUIView(_ view: Surface, coordinator: ()) { view.playerLayer.player = nil }
    final class Surface: UIView {
        override class var layerClass: AnyClass { AVPlayerLayer.self }
        var playerLayer: AVPlayerLayer { layer as! AVPlayerLayer }
    }
}

private struct VerseWidgetIntroduction: View {
    let back: () -> Void
    let next: () -> Void

    var body: some View {
        ScrollView {
            VStack(spacing: 28) {
                HStack {
                    Button(action: back) { Image(systemName: "chevron.left").frame(width: 44, height: 44) }
                    Spacer()
                }
                Text("Scripture,\nat a glance.")
                    .font(.system(.largeTitle, design: .serif).weight(.medium))
                Text("Keep a daily Bible verse on your Home Screen or Lock Screen.")
                    .font(.body).foregroundStyle(.secondary)
                VStack(spacing: 24) {
                    Text("9:41").font(.system(size: 64, weight: .light, design: .rounded))
                    VStack(alignment: .leading, spacing: 8) {
                        Label("VERSE OF THE DAY", systemImage: "book.closed")
                            .font(.caption2.weight(.semibold)).tracking(1)
                        Text("Be still, and know that I am God.")
                            .font(.system(.title3, design: .serif))
                        Text("Psalm 46:10 · KJV").font(.caption)
                    }
                    .padding(20).frame(maxWidth: .infinity, alignment: .leading)
                    .background(.white.opacity(0.16), in: RoundedRectangle(cornerRadius: 24))
                    Spacer(minLength: 30)
                }
                .padding(24).foregroundStyle(.white)
                .frame(maxWidth: 300, minHeight: 300)
                .background(LinearGradient(colors: [AppStyle.selected, AppStyle.bronze, .init(red: 0.74, green: 0.59, blue: 0.40)], startPoint: .topLeading, endPoint: .bottomTrailing), in: RoundedRectangle(cornerRadius: 38))
                .overlay(RoundedRectangle(cornerRadius: 38).stroke(AppStyle.border, lineWidth: 5))
                .accessibilityElement(children: .combine)
                Text("After setup, add Stillword from your iPhone’s widget gallery.")
                    .font(.footnote).foregroundStyle(.secondary)
            }
            .multilineTextAlignment(.center)
            .padding(24).frame(maxWidth: 520).frame(maxWidth: .infinity)
        }
        .safeAreaInset(edge: .bottom) {
            Button("Continue", action: next)
                .buttonStyle(IntroductionButtonStyle())
                .padding(24).background(AppStyle.canvas)
        }
        .background(AppStyle.canvas.ignoresSafeArea()).foregroundStyle(AppStyle.ink).tint(AppStyle.bronze)
    }
}
