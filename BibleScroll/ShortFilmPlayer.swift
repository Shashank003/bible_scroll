import SwiftUI
import AVKit
import Combine

/// Streaming only: stores a playback timestamp, never a downloaded film.
@MainActor private final class ShortPlayback: ObservableObject {
    let player = AVPlayer()
    @Published var failed = false
    @Published var waiting = true
    private var observation: NSKeyValueObservation?
    private var clock: Any?
    private var ended: NSObjectProtocol?
    private let key: String
    private let url: URL
    private let episodeID: String

    init(episodeID: String, url: URL) {
        self.url = url
        self.episodeID = episodeID
        key = "shorts.position.\(episodeID)"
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

    func start() {
        failed = false
        waiting = true
        let item = AVPlayerItem(url: url)
        player.replaceCurrentItem(with: item)
        observation = item.observe(\.status, options: [.initial, .new]) { [weak self] item, _ in
            let status = item.status
            Task { @MainActor [weak self] in
                guard let self else { return }
                self.failed = status == .failed
                self.waiting = status == .unknown
            }
        }
        let seconds = UserDefaults.standard.double(forKey: key)
        if seconds.isFinite && seconds > 0 {
            player.seek(to: CMTime(seconds: seconds, preferredTimescale: 600))
        }
        player.play()
    }

    func stop() { savePosition(); player.pause() }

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
            ZStack {
                Color.black.ignoresSafeArea()
                VideoPlayer(player: playback.player)
                if playback.waiting { ProgressView("Preparing your film…").tint(.white).foregroundStyle(.white) }
                if playback.failed {
                    VStack(spacing: 16) {
                        Image(systemName: "wifi.exclamationmark").font(.largeTitle)
                        Text("Unable to play this story").font(.headline)
                        Text("Check your internet connection and try again.").multilineTextAlignment(.center)
                        Button("Try again") { playback.start() }.buttonStyle(.borderedProminent)
                    }
                    .padding(28).background(.regularMaterial, in: RoundedRectangle(cornerRadius: 24)).padding(24)
                }
            }
            .navigationTitle(title)
            .navigationBarTitleDisplayMode(.inline)
            .toolbar { ToolbarItem(placement: .confirmationAction) { Button("Done") { dismiss() } } }
        }
        .onAppear { playback.start() }
        .onDisappear { playback.stop() }
        .onChange(of: scenePhase) { _, phase in if phase != .active { playback.stop() } }
    }
}
