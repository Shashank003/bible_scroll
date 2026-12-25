import SwiftUI
import AVKit
import Combine

@MainActor private final class ShortsFeedPlayback: ObservableObject {
    let player = AVPlayer()
    @Published var waiting = false
    @Published var failed = false
    @Published var playing = false
    @Published var progress = 0.0
    @Published var duration = 0.0
    var onEnd: (() -> Void)?
    private var episode: ShortEpisode?
    private var status: NSKeyValueObservation?
    private var control: NSKeyValueObservation?
    private var clock: Any?
    private var end: NSObjectProtocol?
    private var ticks = 0
    private var allowsPlayback = false
    private var preloaded: AVPlayerItem?
    private var preloadedURL: URL?

    init() {
        player.actionAtItemEnd = .pause
        control = player.observe(\.timeControlStatus, options: [.new]) { [weak self] player, _ in
            let state = player.timeControlStatus
            Task { @MainActor [weak self] in
                self?.playing = state == .playing
                self?.waiting = state == .waitingToPlayAtSpecifiedRate
            }
        }
        clock = player.addPeriodicTimeObserver(forInterval: CMTime(seconds: 0.5, preferredTimescale: 600), queue: .main) { [weak self] _ in
            Task { @MainActor [weak self] in
                guard let self else { return }
                let time = self.player.currentTime().seconds
                let length = self.player.currentItem?.duration.seconds ?? 0
                if length.isFinite && length > 0 { self.duration = length }
                if time.isFinite { self.progress = min(max(time / max(self.duration, 1), 0), 1) }
                self.ticks += 1
                if self.ticks.isMultiple(of: 4) { self.savePosition() }
            }
        }
        end = NotificationCenter.default.addObserver(forName: .AVPlayerItemDidPlayToEndTime, object: nil, queue: .main) { [weak self] notification in
            let item = notification.object as? AVPlayerItem
            Task { @MainActor [weak self] in
                guard let self, let item, item === self.player.currentItem else { return }
                if let episode = self.episode {
                    UserDefaults.standard.set(0, forKey: "shorts.position.\(episode.id)")
                    ShortsWatchHistory.shared.remove(id: episode.id)
                }
                self.onEnd?()
            }
        }
    }

    func load(_ episode: ShortEpisode?, resume: Bool = false, next: ShortEpisode? = nil) {
        savePosition()
        player.pause()
        allowsPlayback = true
        status = nil
        self.episode = episode
        failed = false; progress = 0; duration = 0; waiting = false
        guard let episode, let url = episode.videoURL else {
            player.replaceCurrentItem(with: nil)
            return
        }
        // Retain the next item's asset metadata; only the active player streams audio/video.
        let item = preloadedURL == url ? (preloaded ?? AVPlayerItem(url: url)) : AVPlayerItem(url: url)
        preloaded = nil; preloadedURL = nil
        waiting = true
        try? AVAudioSession.sharedInstance().setCategory(.playback, mode: .moviePlayback)
        try? AVAudioSession.sharedInstance().setActive(true)
        player.replaceCurrentItem(with: item)
        let saved = resume ? UserDefaults.standard.double(forKey: "shorts.position.\(episode.id)") : 0
        status = item.observe(\.status, options: [.initial, .new]) { [weak self] item, _ in
            let state = item.status
            Task { @MainActor [weak self] in
                guard let self, self.player.currentItem === item else { return }
                self.failed = state == .failed
                if state == .failed { self.waiting = false }
            }
        }
        if saved.isFinite && saved > 0 {
            player.seek(to: CMTime(seconds: saved, preferredTimescale: 600)) { [weak self] finished in
                Task { @MainActor [weak self] in
                    guard let self, finished, self.allowsPlayback, self.player.currentItem === item else { return }
                    self.player.play()
                }
            }
        } else { player.play() }
        if let nextURL = next?.videoURL {
            let asset = AVURLAsset(url: nextURL)
            preloaded = AVPlayerItem(asset: asset)
            preloadedURL = nextURL
            Task { _ = try? await asset.load(.isPlayable) }
        }
    }

    func toggle() {
        allowsPlayback = true
        if player.timeControlStatus == .paused {
            if progress >= 0.999 { player.seek(to: .zero) }
            player.play()
        } else { player.pause() }
    }
    func seek(_ fraction: Double) {
        guard duration > 0 else { return }
        player.seek(to: CMTime(seconds: fraction * duration, preferredTimescale: 600))
    }
    func pause() { allowsPlayback = false; savePosition(); player.pause() }
    private func savePosition() {
        guard let episode else { return }
        let time = player.currentTime().seconds
        let length = player.currentItem?.duration.seconds ?? .nan
        guard time.isFinite, time >= 0 else { return }
        UserDefaults.standard.set(length.isFinite && time >= length - 1 ? 0 : time, forKey: "shorts.position.\(episode.id)")
        ShortsWatchHistory.shared.record(id: episode.id, seconds: time, duration: length)
    }
    deinit {
        if let clock { player.removeTimeObserver(clock) }
        if let end { NotificationCenter.default.removeObserver(end) }
    }
}

enum ShortsPlayerLayout {
    case immersive, widescreen
}

struct ShortsFeedPlayer: View {
    let layout: ShortsPlayerLayout
    let stories: [ShortStory]
    let selection: ShortsFeedSelection
    @Environment(\.dismiss) private var dismiss
    @Environment(\.scenePhase) private var phase
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @StateObject private var playback = ShortsFeedPlayback()
    @State private var index: Int
    @State private var drag: CGFloat = 0
    @State private var viewportWidth: CGFloat = 0
    @State private var swipeHintVisible = false
    @State private var swipeHintTask: Task<Void, Never>?
    @State private var isSeeking = false
    @State private var transitioning = false
    @State private var controlsVisible = true
    @State private var controlsTask: Task<Void, Never>?
    @State private var likedEpisodes = Set(UserDefaults.standard.stringArray(forKey: "shorts.likedEpisodes") ?? [])
    @State private var favoriteStories = Set(UserDefaults.standard.stringArray(forKey: "shorts.favoriteStories") ?? [])
    @State private var rating = 0
    @State private var saving = false
    @State private var ratingError = false
    @State private var savedRating = false
    @State private var ratingTask: Task<Void, Never>?
    @State private var transitionTask: Task<Void, Never>?
    private let pages: [ShortsFeedPage]

    init(stories: [ShortStory], selection: ShortsFeedSelection, layout: ShortsPlayerLayout = .widescreen) {
        self.layout = layout
        self.stories = stories; self.selection = selection
        let pages = ShortsFeedPage.make(stories: stories)
        self.pages = pages
        _index = State(initialValue: pages.firstIndex { $0.story.id == selection.storyID && $0.episode?.id == selection.episodeID } ?? 0)
    }

    private var page: ShortsFeedPage? { pages.indices.contains(index) ? pages[index] : nil }
    private var nextSeries: String? {
        pages.dropFirst(index + 1).first { $0.episode != nil }?.story.title
    }

    var body: some View {
        ZStack(alignment: .topLeading) {
        GeometryReader { area in
            ZStack {
                Color.black
                if let page {
                    ZStack {
                        if index + 1 < pages.count {
                            preview(pages[index + 1]).offset(x: area.size.width + drag)
                        }
                        if index > 0 { preview(pages[index - 1]).offset(x: -area.size.width + drag) }
                        Group {
                            if page.episode != nil {
                                if layout == .widescreen && area.size.width < area.size.height { widescreenFilm(page, area: area) }
                                else { film(page, area: area) }
                            }
                            else { ratingScreen(page, area: area) }
                        }
                        .offset(x: drag)
                        .simultaneousGesture(DragGesture(minimumDistance: 28)
                            .onChanged { value in
                                guard !transitioning, !saving, !isSeeking,
                                      abs(value.translation.width) > abs(value.translation.height) * 1.3 else { return }
                                let canMove = value.translation.width < 0 ? index + 1 < pages.count : index > 0
                                drag = value.translation.width * (canMove ? 1 : 0.12)
                            }
                            .onEnded { value in
                                guard !transitioning, !saving, !isSeeking else { return }
                                guard abs(value.translation.width) > abs(value.translation.height) * 1.3 else { resetDrag(); return }
                                let amount = value.predictedEndTranslation.width
                                if amount < -90 { move(1, width: area.size.width) }
                                else if amount > 90 { move(-1, width: area.size.width) }
                                else { resetDrag() }
                            })
                    }
                    .clipped()
                }

            }
            .accessibilityAction(named: "Next episode") { move(1, width: area.size.width) }
            .accessibilityAction(named: "Previous episode") { move(-1, width: area.size.width) }
            .onChange(of: area.size.width, initial: true) { _, width in
                viewportWidth = width
            }
        }
        .ignoresSafeArea()

        // Keep navigation in the safe area, independent of the full-screen video
        // and its tap-to-hide controls. There is always a working way to leave.
        Button {
            controlsTask?.cancel()
            transitionTask?.cancel()
            playback.pause()
            dismiss()
        } label: {
            Image(systemName: "arrow.left")
                .font(.system(size: 22, weight: .regular))
                .frame(width: 48, height: 48)
                .background(.black.opacity(0.3), in: Circle())
                .contentShape(Circle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel("Back to Shorts")
        .opacity(page?.episode == nil || controlsVisible ? 1 : 0)
        .allowsHitTesting(page?.episode == nil || controlsVisible)
        .padding(.leading, 20)
        .padding(.top, 18)
        .zIndex(1)
        }
        .foregroundStyle(.white).preferredColorScheme(.dark)
        .task {
            if layout == .widescreen { AppOrientationDelegate.set(.landscape) }
            playback.onEnd = {
                // Episode pages are followed by the next episode, or by the
                // series rating page when the final episode finishes.
                guard page?.episode != nil, phase == .active else { return }
                move(1, width: viewportWidth)
            }
            playPage(resume: selection.resume)
        }
        .onChange(of: playback.playing) { _, playing in
            revealControls()
        }
        .onChange(of: phase) { _, phase in if phase != .active { playback.pause() } }
        .onDisappear {
            AppOrientationDelegate.set(.portrait)
            swipeHintTask?.cancel(); controlsTask?.cancel(); transitionTask?.cancel(); ratingTask?.cancel(); playback.onEnd = nil; playback.pause()
        }
    }

    // The immersive layout below remains available by passing layout: .immersive.
    private func widescreenFilm(_ page: ShortsFeedPage, area: GeometryProxy) -> some View {
        let landscape = area.size.width > area.size.height
        let filmWidth = landscape ? min(area.size.width * 0.65, area.size.height * 1.25) : area.size.width
        return ZStack {
            Color(red: 0.045, green: 0.043, blue: 0.04)
            LinearGradient(colors: [Color.brown.opacity(0.13), .clear, .black.opacity(0.35)], startPoint: .topLeading, endPoint: .bottomTrailing)
                .allowsHitTesting(false)
            VStack(spacing: 0) {
                Spacer(minLength: landscape ? 55 : 100)
                ZStack {
                    Color.black
                    preview(page)
                    FeedVideoSurface(player: playback.player)
                        .opacity(playback.waiting ? 0 : 1)
                        .contentShape(Rectangle())
                        .onTapGesture { revealControls() }
                    if playback.waiting { ProgressView().tint(.white).allowsHitTesting(false) }
                    if playback.failed {
                        Button { playPage(resume: true) } label: {
                            Label("Try again", systemImage: "arrow.clockwise")
                                .padding(16).background(.black.opacity(0.7), in: Capsule())
                        }
                    } else if !playback.waiting {
                        Button { playback.toggle(); revealControls() } label: {
                            Image(systemName: playback.playing ? "pause.fill" : "play.fill")
                                .font(.system(size: 25, weight: .light))
                                .frame(width: 64, height: 64)
                                .background(.black.opacity(0.35), in: Circle())
                        }
                        .accessibilityLabel(playback.playing ? "Pause" : "Play")
                        .opacity(controlsVisible ? 1 : 0)
                        .allowsHitTesting(controlsVisible)
                    }
                }
                .frame(width: filmWidth, height: filmWidth * 9 / 16)
                .clipped()

                VStack(alignment: .leading, spacing: 13) {
                    progressTrack

                    HStack(alignment: .top, spacing: 12) {
                        VStack(alignment: .leading, spacing: 8) {
                            Text(page.story.title).font(.system(size: 13, weight: .medium))
                                .foregroundStyle(.white.opacity(0.55))
                            Text(page.episode?.title ?? "")
                                .font(.system(size: landscape ? 20 : 25, weight: .medium, design: .serif))
                                .fixedSize(horizontal: false, vertical: true)
                            Text("Episode \(page.episodeNumber) of \(page.episodeCount)")
                                .font(.system(size: 12)).foregroundStyle(.white.opacity(0.45))
                        }.frame(maxWidth: .infinity, alignment: .leading)
                        Button {
                            guard let id = page.episode?.id else { return }
                            if !likedEpisodes.insert(id).inserted { likedEpisodes.remove(id) }
                            UserDefaults.standard.set(Array(likedEpisodes), forKey: "shorts.likedEpisodes")
                        } label: {
                            Image(systemName: likedEpisodes.contains(page.episode?.id ?? "") ? "heart.fill" : "heart")
                                .font(.system(size: 23, weight: .light)).frame(width: 44, height: 44)
                                .foregroundStyle(likedEpisodes.contains(page.episode?.id ?? "") ? .pink : .white.opacity(0.75))
                        }.accessibilityLabel("Like episode")
                        Button {
                            if !favoriteStories.insert(page.story.id).inserted { favoriteStories.remove(page.story.id) }
                            UserDefaults.standard.set(Array(favoriteStories), forKey: "shorts.favoriteStories")
                        } label: {
                            Image(systemName: favoriteStories.contains(page.story.id) ? "star.fill" : "star")
                                .font(.system(size: 22, weight: .light)).frame(width: 44, height: 44)
                                .foregroundStyle(.white.opacity(0.75))
                        }.accessibilityLabel("Favorite series")
                    }
                }
                .padding(.horizontal, 24)
                .frame(width: filmWidth)
                Spacer(minLength: 18)
                if !landscape {
                    VStack(spacing: 9) {
                        Image(systemName: "arrow.left").font(.system(size: 12, weight: .medium))
                        Text("Swipe left for the next episode").font(.system(size: 11))
                    }
                    .foregroundStyle(.white.opacity(0.35))
                    .opacity(swipeHintVisible ? 1 : 0)
                    .padding(.bottom, max(area.safeAreaInsets.bottom, 28) + 16)
                    .allowsHitTesting(false)
                }
            }
        }
    }

    private func film(_ page: ShortsFeedPage, area: GeometryProxy) -> some View {
        let landscape = area.size.width > area.size.height
        return ZStack {
            preview(page)
            FeedVideoSurface(player: playback.player, gravity: .resizeAspectFill)
                .frame(width: area.size.width, height: area.size.height)
                .clipped()
                .opacity(playback.waiting ? 0 : 1)
                .contentShape(Rectangle()).onTapGesture {
                    playback.toggle()
                    revealControls()
                }
            LinearGradient(colors: [.black.opacity(0.25), .clear, .clear, .black.opacity(0.8)], startPoint: .top, endPoint: .bottom)
                .allowsHitTesting(false)
            if playback.waiting { ProgressView().tint(.white).allowsHitTesting(false) }
            if playback.failed {
                VStack(spacing: 12) {
                    Image(systemName: "wifi.exclamationmark").font(.largeTitle)
                    Text("This episode couldn’t be played.")
                    Button("Try again") { playPage(resume: true) }.buttonStyle(.bordered)
                }.padding(22).background(.black.opacity(0.8), in: RoundedRectangle(cornerRadius: 20))
            }
            if !playback.waiting && !playback.failed {
                Button { playback.toggle(); revealControls() } label: {
                    Image(systemName: playback.playing ? "pause.fill" : "play.fill")
                        .font(.system(size: 30, weight: .light))
                        .frame(width: 78, height: 78)
                        .background(.black.opacity(0.22), in: Circle())
                }
                .accessibilityLabel(playback.playing ? "Pause" : "Play")
                .opacity(controlsVisible ? 1 : 0)
                .allowsHitTesting(controlsVisible)
            }
            VStack(spacing: landscape ? 8 : 24) {
                Spacer()
                HStack(alignment: .bottom, spacing: 22) {
                    VStack(alignment: .leading, spacing: landscape ? 6 : 14) {
                        Text(page.story.title).font(.system(size: landscape ? 13 : 17)).foregroundStyle(.white.opacity(0.9))
                        Text(page.episode?.title ?? "").font(.system(size: landscape ? 21 : 25, weight: .semibold))
                        Text("Ep. \(page.episodeNumber) of \(page.episodeCount)")
                            .font(.system(size: 14)).foregroundStyle(.white.opacity(0.8)).padding(.top, 5)
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    VStack(spacing: 26) {
                        Button {
                            guard let id = page.episode?.id else { return }
                            if !likedEpisodes.insert(id).inserted { likedEpisodes.remove(id) }
                            UserDefaults.standard.set(Array(likedEpisodes), forKey: "shorts.likedEpisodes")
                        } label: {
                            Image(systemName: likedEpisodes.contains(page.episode?.id ?? "") ? "heart.fill" : "heart")
                                .font(.system(size: 29, weight: .light)).frame(width: 48, height: 48)
                                .foregroundStyle(likedEpisodes.contains(page.episode?.id ?? "") ? .pink : .white)
                        }.accessibilityLabel(likedEpisodes.contains(page.episode?.id ?? "") ? "Unlike episode" : "Like episode")
                        Button {
                            if !favoriteStories.insert(page.story.id).inserted { favoriteStories.remove(page.story.id) }
                            UserDefaults.standard.set(Array(favoriteStories), forKey: "shorts.favoriteStories")
                        } label: {
                            VStack(spacing: 7) {
                                Image(systemName: favoriteStories.contains(page.story.id) ? "star.fill" : "star")
                                    .font(.system(size: 28, weight: .light)).frame(width: 48, height: 44)
                                Text("Favorite").font(.system(size: 11))
                            }
                        }.accessibilityLabel(favoriteStories.contains(page.story.id) ? "Remove favorite" : "Favorite series")
                    }
                    .offset(x: 18)
                }
                progressTrack
            }
            .padding(.horizontal, landscape ? 64 : 28)
            .padding(.bottom, max(area.safeAreaInsets.bottom, 0) + (landscape ? 24 : 14))
            .frame(maxWidth: landscape ? min(area.size.width, 1000) : .infinity)
            .frame(maxWidth: .infinity)
            .opacity(controlsVisible ? 1 : 0)
            .allowsHitTesting(controlsVisible)

            if swipeHintVisible {
                VStack(spacing: 7) {
                    Image(systemName: "arrow.left").font(.system(size: 16, weight: .light))
                    Text("Swipe left\nNext episode")
                        .font(.system(size: 10)).multilineTextAlignment(.center)
                }
                .foregroundStyle(.white.opacity(0.65))
                .padding(12).background(.black.opacity(0.18), in: RoundedRectangle(cornerRadius: 14))
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .trailing)
                .padding(.trailing, landscape ? 64 : 24)
                .allowsHitTesting(false)
            }
        }
    }

    private var progressTrack: some View {
                GeometryReader { track in
                    ZStack(alignment: .leading) {
                        Capsule().fill(.white.opacity(0.25)).frame(height: 3)
                        Capsule().fill(.white).frame(width: max(3, track.size.width * playback.progress), height: 3)
                    }
                    .frame(height: 44)
                    .contentShape(Rectangle())
                    .gesture(DragGesture(minimumDistance: 0).onChanged { value in
                        isSeeking = true; controlsTask?.cancel(); controlsVisible = true
                        playback.seek(min(max(value.location.x / max(track.size.width, 1), 0), 1))
                    }.onEnded { _ in finishSeeking(); revealControls() })
                    .accessibilityElement()
                    .accessibilityLabel("Playback position")
                    .accessibilityValue("\(Int(playback.progress * 100)) percent")
                    .accessibilityAdjustableAction { direction in
                        playback.seek(min(max(playback.progress + (direction == .increment ? 0.05 : -0.05), 0), 1))
                        revealControls()
                    }
                }
                .frame(height: 44)
                .opacity(controlsVisible ? 1 : 0)
                .allowsHitTesting(controlsVisible)
    }

    private func ratingScreen(_ page: ShortsFeedPage, area: GeometryProxy) -> some View {
        ZStack {
            LinearGradient(colors: [Color(red: 0.04, green: 0.11, blue: 0.16), Color(red: 0.16, green: 0.39, blue: 0.52)], startPoint: .top, endPoint: .bottom)
            VStack(spacing: 12) {
                Text("YOU FINISHED").font(.caption2).tracking(3).foregroundStyle(.white.opacity(0.55))
                Text(page.story.title).font(.system(.largeTitle, design: .rounded).weight(.medium))
                Spacer()
                Text("Rate this series").font(.subheadline)
                HStack(spacing: 12) {
                    ForEach(1...5, id: \.self) { star in
                        Button { submit(star, for: page.story.id) } label: {
                            Image(systemName: star <= rating ? "star.fill" : "star")
                                .font(.system(size: 29, weight: .light)).frame(minWidth: 44, minHeight: 50)
                        }
                        .accessibilityLabel("\(star) \(star == 1 ? "star" : "stars")")
                        .accessibilityAddTraits(star == rating ? .isSelected : [])
                        .disabled(saving)
                    }
                }
                .foregroundStyle(rating > 0 ? Color(red: 0.96, green: 0.76, blue: 0.42) : .white)
                if saving { ProgressView("Saving…").font(.caption).tint(.white) }
                else if ratingError {
                    Button("Couldn’t save. Tap to retry.") { submit(rating, for: page.story.id) }.font(.caption)
                } else if savedRating { Text("Thank you for your feedback").font(.caption).foregroundStyle(.white.opacity(0.7)) }
                Spacer()
                if let nextSeries {
                    Button { move(1, width: area.size.width) } label: {
                        VStack(spacing: 9) {
                            Image(systemName: "arrow.left")
                            Text("Swipe left for more").font(.caption)
                            Text("Up next: \(nextSeries)").font(.caption2).foregroundStyle(.white.opacity(0.6))
                        }.frame(maxWidth: .infinity, minHeight: 70)
                    }.disabled(saving || ratingError)
                } else {
                    Text("You’re all caught up").font(.subheadline)
                    Text("More Bible stories are on their way.").font(.caption).foregroundStyle(.white.opacity(0.65))
                    Button("Back to Shorts") { dismiss() }.buttonStyle(.bordered).padding(.top, 12)
                }
            }
            .multilineTextAlignment(.center)
            .padding(.horizontal, 20)
            .padding(.top, area.safeAreaInsets.top + (area.size.width > area.size.height ? 28 : 68))
            .padding(.bottom, area.safeAreaInsets.bottom + 52)
        }
    }

    private func preview(_ page: ShortsFeedPage) -> some View {
        ZStack {
            Color(red: 0.04, green: 0.11, blue: 0.16)
            if let url = page.episode?.coverURL ?? page.story.coverURL {
                GeometryReader { area in
                    AsyncImage(url: url) { image in image.resizable().scaledToFit() } placeholder: { Color.black }
                        .frame(width: area.size.width, height: area.size.height)
                }
            }
        }.allowsHitTesting(false)
    }

    private func finishSeeking() {
        // Let the parent swipe gesture finish before accepting navigation again.
        Task { @MainActor in
            try? await Task.sleep(for: .milliseconds(100))
            isSeeking = false
        }
    }

    private func revealControls() {
        controlsTask?.cancel()
        withAnimation(.easeOut(duration: 0.2)) { controlsVisible = true }
        let delay: Duration = playback.playing ? .milliseconds(2500) : .seconds(5)
        controlsTask = Task { @MainActor in
            do { try await Task.sleep(for: delay) } catch { return }
            guard !Task.isCancelled else { return }
            withAnimation(.easeOut(duration: 0.3)) { controlsVisible = false }
        }
    }

    private func resetDrag() {
        withAnimation(.easeOut(duration: 0.18)) { drag = 0 }
    }
    private func move(_ direction: Int, width: CGFloat) {
        guard !transitioning, !saving, pages.indices.contains(index + direction) else { resetDrag(); return }
        if direction > 0 && page?.episode == nil && ratingError { resetDrag(); return }
        swipeHintTask?.cancel(); swipeHintVisible = false
        transitioning = true
        playback.pause()
        withAnimation(reduceMotion ? nil : .easeInOut(duration: 0.25)) { drag = -CGFloat(direction) * width }
        transitionTask = Task { @MainActor in
            do { if !reduceMotion { try await Task.sleep(for: .milliseconds(250)) } }
            catch { return }
            guard !Task.isCancelled else { return }
            index += direction
            var transaction = Transaction(); transaction.disablesAnimations = true
            withTransaction(transaction) { drag = 0 }
            transitioning = false
            playPage()
            UISelectionFeedbackGenerator().selectionChanged()
        }
    }
    private func playPage(resume: Bool = false) {
        guard let page else { return }
        controlsTask?.cancel(); controlsVisible = true
        swipeHintTask?.cancel()
        swipeHintVisible = page.episodeNumber == 1 && page.episode != nil
        if swipeHintVisible {
            swipeHintTask = Task { @MainActor in
                do { try await Task.sleep(for: .seconds(4)) } catch { return }
                guard !Task.isCancelled else { return }
                withAnimation(.easeOut(duration: 0.5)) { swipeHintVisible = false }
            }
        }
        ratingTask?.cancel(); rating = 0; saving = false; ratingError = false; savedRating = false
        let next = pages.dropFirst(index + 1).first { $0.episode != nil }?.episode
        playback.load(page.episode, resume: resume, next: next)
    }
    private func submit(_ stars: Int, for storyID: String) {
        guard (1...5).contains(stars), !saving else { return }
        rating = stars; saving = true; ratingError = false; savedRating = false
        let key = "shorts.feedbackID.\(storyID)"
        let feedbackID = UserDefaults.standard.string(forKey: key) ?? UUID().uuidString.lowercased()
        UserDefaults.standard.set(feedbackID, forKey: key)
        ratingTask = Task { @MainActor in
            defer { saving = false }
            do {
                let raw = Bundle.main.object(forInfoDictionaryKey: "AIBackendURL") as? String ?? ""
                guard let base = URL(string: raw), base.scheme == "https", base.host != nil else { throw URLError(.badURL) }
                var request = URLRequest(url: base.appendingPathComponent("v1/shorts/ratings"), timeoutInterval: 20)
                request.httpMethod = "POST"
                request.setValue("application/json", forHTTPHeaderField: "Content-Type")
                request.httpBody = try JSONEncoder().encode(RatingRequest(storyID: storyID, feedbackID: feedbackID, rating: stars))
                let (data, response) = try await URLSession.shared.data(for: request)
                guard let http = response as? HTTPURLResponse, http.statusCode == 200,
                      try JSONDecoder().decode(RatingResponse.self, from: data).saved else { throw URLError(.badServerResponse) }
                guard !Task.isCancelled else { return }
                savedRating = true
            } catch { if !Task.isCancelled { ratingError = true } }
        }
    }
    private struct RatingRequest: Encodable { let storyID: String; let feedbackID: String; let rating: Int }
    private struct RatingResponse: Decodable { let saved: Bool }
}

private struct FeedVideoSurface: UIViewRepresentable {
    let player: AVPlayer
    var gravity: AVLayerVideoGravity = .resizeAspect
    final class Surface: UIView {
        override class var layerClass: AnyClass { AVPlayerLayer.self }
    }
    func makeUIView(context: Context) -> Surface {
        let view = Surface()
        view.clipsToBounds = true
        (view.layer as? AVPlayerLayer)?.videoGravity = gravity
        (view.layer as? AVPlayerLayer)?.player = player
        return view
    }
    func updateUIView(_ view: Surface, context: Context) {
        if let layer = view.layer as? AVPlayerLayer {
            layer.videoGravity = gravity
            if layer.player !== player { layer.player = player }
        }
    }
    static func dismantleUIView(_ view: Surface, coordinator: ()) {
        (view.layer as? AVPlayerLayer)?.player = nil
    }
}

// Permit landscape only while the Shorts player is presented.
@MainActor final class AppOrientationDelegate: NSObject, UIApplicationDelegate {
    static var orientations: UIInterfaceOrientationMask = .portrait

    func application(_ application: UIApplication, supportedInterfaceOrientationsFor window: UIWindow?) -> UIInterfaceOrientationMask {
        Self.orientations
    }

    static func set(_ mask: UIInterfaceOrientationMask) {
        orientations = mask
        guard let scene = UIApplication.shared.connectedScenes
            .compactMap({ $0 as? UIWindowScene }).first(where: { $0.activationState == .foregroundActive }) else { return }
        var controller = scene.windows.first(where: \.isKeyWindow)?.rootViewController
        while let presented = controller?.presentedViewController { controller = presented }
        controller?.setNeedsUpdateOfSupportedInterfaceOrientations()
        scene.requestGeometryUpdate(.iOS(interfaceOrientations: mask))
    }
}
