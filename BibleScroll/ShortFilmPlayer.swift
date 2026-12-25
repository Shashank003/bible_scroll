import SwiftUI
import AVKit
import Combine

/// Streaming only: stores a playback timestamp, never a downloaded film.
@MainActor private final class ShortPlayback: ObservableObject {
    let player = AVPlayer()
    @Published var failed = false
    @Published var waiting = true
    private var observation: NSKeyValueObservation?
    private var bufferingObservation: NSKeyValueObservation?
    private var started = false
    var isFullScreen = false
    private var clock: Any?
    private var ended: NSObjectProtocol?
    private let key: String
    private let url: URL
    private let episodeID: String

    init(episodeID: String, url: URL) {
        self.url = url
        self.episodeID = episodeID
        key = "shorts.position.\(episodeID)"
        player.automaticallyWaitsToMinimizeStalling = true
        bufferingObservation = player.observe(\.timeControlStatus, options: [.new]) { [weak self] player, _ in
            let buffering = player.timeControlStatus == .waitingToPlayAtSpecifiedRate
            Task { @MainActor [weak self] in
                guard let self else { return }
                self.waiting = !self.failed && (buffering || self.player.currentItem?.status == .unknown)
            }
        }
        clock = player.addPeriodicTimeObserver(forInterval: CMTime(seconds: 2, preferredTimescale: 600), queue: .main) { [weak self] _ in
            Task { @MainActor [weak self] in self?.savePosition() }
        }
        ended = NotificationCenter.default.addObserver(forName: .AVPlayerItemDidPlayToEndTime, object: nil, queue: .main) { [weak self] notification in
            Task { @MainActor [weak self] in
                guard let self, let item = notification.object as? AVPlayerItem, item === self.player.currentItem else { return }
                UserDefaults.standard.set(0, forKey: self.key)
                UserDefaults.standard.set(true, forKey: "shorts.watched.\(episodeID)")
                ShortsWatchHistory.shared.remove(id: episodeID)
            }
        }
    }

    func startIfNeeded() {
        guard !started else { return }
        start()
    }

    func start() {
        started = true
        observation = nil
        failed = false
        waiting = true
        let item = AVPlayerItem(url: url)
        player.replaceCurrentItem(with: item)
        observation = item.observe(\.status, options: [.initial, .new]) { [weak self] item, _ in
            let status = item.status
            Task { @MainActor [weak self] in
                guard let self else { return }
                self.failed = status == .failed
                self.waiting = !self.failed && (status == .unknown || self.player.timeControlStatus == .waitingToPlayAtSpecifiedRate)
            }
        }
        let seconds = UserDefaults.standard.double(forKey: key)
        if seconds.isFinite && seconds > 0 {
            player.seek(to: CMTime(seconds: seconds, preferredTimescale: 600))
        }
        player.play()
    }

    func stop() { savePosition(); player.pause() }

    func screenDisappeared() {
        // AVKit covers the inline screen when it presents its full-screen player.
        guard !isFullScreen else { return }
        stop()
    }

    private func savePosition() {
        let seconds = player.currentTime().seconds
        let duration = player.currentItem?.duration.seconds ?? .nan
        guard seconds.isFinite, seconds >= 0 else { return }
        UserDefaults.standard.set(duration.isFinite && seconds >= duration - 1 ? 0 : seconds, forKey: key)
        ShortsWatchHistory.shared.record(id: episodeID, seconds: seconds, duration: duration)
    }

    deinit {
        if let clock { player.removeTimeObserver(clock) }
        if let ended { NotificationCenter.default.removeObserver(ended) }
    }
}

struct ShortFilmPlayer: View {
    let title: String
    @StateObject private var playback: ShortPlayback
    @Environment(\.dismiss) private var dismiss
    @Environment(\.scenePhase) private var scenePhase

    init(episodeID: String, title: String, url: URL) {
        self.title = title
        _playback = StateObject(wrappedValue: ShortPlayback(episodeID: episodeID, url: url))
    }

    var body: some View {
        NavigationStack {
            GeometryReader { area in
                ScrollView {
                    VStack(alignment: .leading, spacing: 22) {
                        playerSurface
                            .frame(width: area.size.width, height: min(area.size.width * 9 / 16, area.size.height))
                        VStack(alignment: .leading, spacing: 10) {
                            Label("STILLWORD SHORTS", systemImage: "film")
                                .font(.caption.weight(.semibold)).tracking(1.5)
                                .foregroundStyle(Color(red: 0.91, green: 0.66, blue: 0.28))
                            Text(title)
                                .font(.system(.title2, design: .rounded).bold())
                                .fixedSize(horizontal: false, vertical: true)
                            Text("Use the player controls to pause, seek, or watch full screen.")
                                .font(.subheadline).foregroundStyle(.white.opacity(0.65))
                                .fixedSize(horizontal: false, vertical: true)
                        }
                        .padding(.horizontal, 22).padding(.bottom, 24)
                    }
                }
                .scrollIndicators(.hidden)
            }
            .background(Color(red: 0.035, green: 0.04, blue: 0.05).ignoresSafeArea())
            .foregroundStyle(.white)
            .navigationTitle("Now playing")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar { ToolbarItem(placement: .confirmationAction) { Button("Done") { dismiss() } } }
            .toolbarBackground(.black, for: .navigationBar)
            .toolbarBackground(.visible, for: .navigationBar)
        }
        .preferredColorScheme(.dark)
        .tint(.white)
        .onAppear { playback.startIfNeeded() }
        .onDisappear { playback.screenDisappeared() }
        .onChange(of: scenePhase) { _, phase in
            // Transient inactivity during presentation isn't an app exit.
            if phase == .background { playback.stop() }
        }
    }

    private var playerSurface: some View {
        ZStack {
            Color.black
            ShortNativePlayer(playback: playback)
            if playback.waiting && !playback.failed {
                ProgressView("Loading video…")
                    .font(.caption).tint(.white).foregroundStyle(.white)
                    .padding(16).background(.black.opacity(0.65), in: RoundedRectangle(cornerRadius: 14))
                    .allowsHitTesting(false)
            }
            if playback.failed {
                VStack(spacing: 12) {
                    Image(systemName: "wifi.exclamationmark").font(.title2)
                    Text("Unable to play this story").font(.headline)
                    Text("Check your connection and try again.")
                        .font(.caption).multilineTextAlignment(.center)
                    Button("Try again") { playback.start() }
                        .buttonStyle(.borderedProminent).tint(.white).foregroundStyle(.black)
                }
                .padding(20).frame(maxWidth: .infinity, maxHeight: .infinity)
                .background(.black.opacity(0.9))
            }
        }
        .clipped()
        .accessibilityIdentifier("shorts.videoPlayer")
    }
}

/// Native transport, scrubbing, captions, AirPlay and full-screen controls.
/// Aspect-fit preserves the entire film, including videos with a different ratio.
private struct ShortNativePlayer: UIViewControllerRepresentable {
    let playback: ShortPlayback

    func makeCoordinator() -> Coordinator { Coordinator(playback: playback) }

    func makeUIViewController(context: Context) -> AVPlayerViewController {
        let controller = AVPlayerViewController()
        controller.player = playback.player
        controller.delegate = context.coordinator
        controller.videoGravity = .resizeAspect
        controller.showsPlaybackControls = true
        controller.allowsPictureInPicturePlayback = false
        return controller
    }

    func updateUIViewController(_ controller: AVPlayerViewController, context: Context) {
        if controller.player !== playback.player { controller.player = playback.player }
    }

    static func dismantleUIViewController(_ controller: AVPlayerViewController, coordinator: Coordinator) {
        coordinator.playback.stop()
        controller.delegate = nil
        controller.player = nil
    }

    @MainActor final class Coordinator: NSObject, @preconcurrency AVPlayerViewControllerDelegate {
        let playback: ShortPlayback

        init(playback: ShortPlayback) { self.playback = playback }

        func playerViewController(_ playerViewController: AVPlayerViewController,
                                  willBeginFullScreenPresentationWithAnimationCoordinator coordinator: UIViewControllerTransitionCoordinator) {
            playback.isFullScreen = true
            preservePlayback(during: coordinator)
            coordinator.animate(alongsideTransition: nil) { [weak self] context in
                if context.isCancelled { self?.playback.isFullScreen = false }
            }
        }

        func playerViewController(_ playerViewController: AVPlayerViewController,
                                  willEndFullScreenPresentationWithAnimationCoordinator coordinator: UIViewControllerTransitionCoordinator) {
            preservePlayback(during: coordinator)
            coordinator.animate(alongsideTransition: nil) { [weak self] context in
                self?.playback.isFullScreen = context.isCancelled
            }
        }

        private func preservePlayback(during coordinator: UIViewControllerTransitionCoordinator) {
            let player = playback.player
            let wasPlaying = player.rate > 0 || player.timeControlStatus == .waitingToPlayAtSpecifiedRate
            coordinator.animate(alongsideTransition: nil) { [weak self] _ in
                guard let self else { return }
                guard wasPlaying, UIApplication.shared.applicationState == .active,
                      !self.playback.failed else { return }
                player.play()
            }
        }
    }
}
