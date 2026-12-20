import SwiftUI
import AVKit

private struct ShortEpisode: Decodable, Identifiable {
    let id: String
    let title: String
    let videoURL: URL?
}

private struct ShortStory: Decodable, Identifiable {
    let id: String
    let title: String
    let reference: String
    let symbol: String
    let isNewTestament: Bool
    let episodes: [ShortEpisode]
    let coverURL: URL?
    var color: Color { isNewTestament ? .teal : .brown }
    var available: Bool { episodes.contains { $0.videoURL != nil } }
}

private struct ShortsCatalog: Decodable {
    let stories: [ShortStory]
}

/// Compile-time presentation choice, shared by all users of a given build.
/// Set true before archiving a release while Shorts is still unfinished.
private enum ShortsRelease {
    static let showComingSoon = false
}

struct ShortsView: View {
    var isActive = true

    var body: some View {
        if ShortsRelease.showComingSoon {
            ShortsComingSoonView()
        } else {
            ShortsLibraryView(isActive: isActive)
        }
    }
}

private struct ShortsComingSoonView: View {
    var body: some View {
        ZStack {
            AppStyle.backdrop.ignoresSafeArea()
            ScrollView {
                VStack(spacing: 24) {
                    Spacer(minLength: 60)
                    Image(systemName: "play.rectangle.fill")
                        .font(.system(size: 44, weight: .light))
                        .foregroundStyle(AppStyle.bronze)
                        .frame(width: 112, height: 112)
                        .background(AppStyle.paper, in: RoundedRectangle(cornerRadius: 32))
                        .overlay(RoundedRectangle(cornerRadius: 32).stroke(AppStyle.border))
                        .shadow(color: AppStyle.shadow, radius: 24, y: 10)
                        .accessibilityHidden(true)

                    Text("SHORTS")
                        .font(.caption.weight(.semibold))
                        .tracking(3)
                        .foregroundStyle(AppStyle.bronze)
                    Text("Coming soon")
                        .font(.system(.largeTitle, design: .serif).weight(.medium))
                        .foregroundStyle(AppStyle.ink)
                    Text("Watch the Bible,\nstory by story.")
                        .font(.title3)
                        .foregroundStyle(AppStyle.ink.opacity(0.65))
                        .lineSpacing(5)
                    Spacer(minLength: 60)
                }
                .multilineTextAlignment(.center)
                .padding(28)
                .frame(maxWidth: .infinity)
            }
            .defaultScrollAnchor(.center)
        }
    }
}

private struct ShortsLibraryView: View {
    var isActive = true
    @ObservedObject private var history = ShortsWatchHistory.shared
    @State private var featuredIDs: [String] = []
    @State private var featuredID: String?
    @State private var storyByStory = false
    @State private var stories: [ShortStory] = []
    @State private var loading = false
    @State private var failed = false
    @State private var failureMessage = "Bible stories couldn’t be loaded. Please try again."
    @State private var playing: ShortEpisode?
    @Environment(\.scenePhase) private var scenePhase

    var body: some View {
        NavigationStack {
            ZStack {
                AppStyle.backdrop.ignoresSafeArea()
                ScrollView {
                    VStack(alignment: .leading, spacing: 30) {
                        header
                        if loading && stories.isEmpty {
                            ProgressView("Loading Bible stories…").frame(maxWidth: .infinity)
                        }
                        if failed {
                            VStack(spacing: 12) {
                                Label(failureMessage, systemImage: "exclamationmark.circle")
                                Button("Try again") { Task { await loadCatalog() } }
                            }
                            .font(.subheadline).padding(.horizontal, 22)
                        }
                        if !loading && !failed && stories.isEmpty {
                            ContentUnavailableView("Stories are on their way", systemImage: "play.rectangle",
                                description: Text("New Bible stories will appear here when published."))
                        }
                        if storyByStory {
                            VStack(alignment: .leading, spacing: 6) {
                                Text("Story by story").font(.title2.bold())
                                Text("Each story, with every episode in order.")
                                    .font(.subheadline).foregroundStyle(.secondary)
                            }
                            ForEach(stories) { story in
                                episodeRow(story)
                            }
                        } else {
                            featuredCarousel
                            continueWatching
                            storyRow("Old Testament", stories: stories.filter { !$0.isNewTestament })
                            storyRow("New Testament", stories: stories.filter { $0.isNewTestament })
                        }
                    }
                    .padding(.vertical, 18)
                }
                .refreshable { await loadCatalog() }
            }
            .foregroundStyle(AppStyle.ink)
            .toolbar(.hidden, for: .navigationBar)
        }
        .tint(AppStyle.bronze)
        .task { await loadCatalog() }
        .onChange(of: isActive) { _, active in
            if active { shuffleFeatured(); Task { await loadCatalog() } }
        }
        .onChange(of: scenePhase) { _, phase in
            if phase == .active { Task { await loadCatalog() } }
        }
        .sheet(item: $playing) { episode in
            if let url = episode.videoURL { ShortFilmPlayer(episodeID: episode.id, title: episode.title, url: url) }
        }
    }

    @MainActor private func loadCatalog() async {
        guard !loading else { return }
        loading = true
        defer { loading = false }
        do {
            let raw = Bundle.main.object(forInfoDictionaryKey: "AIBackendURL") as? String ?? ""
            guard let base = URL(string: raw), base.scheme == "https", base.host != nil else { throw URLError(.badURL) }
            var request = URLRequest(url: base.appendingPathComponent("v1/shorts"), cachePolicy: .reloadIgnoringLocalCacheData, timeoutInterval: 20)
            request.setValue("application/json", forHTTPHeaderField: "Accept")
            let (data, response) = try await URLSession.shared.data(for: request)
            guard let http = response as? HTTPURLResponse else { throw URLError(.badServerResponse) }
            if http.statusCode == 404 {
                failureMessage = "Bible stories aren’t available on the server yet. Please try again later."
                failed = true
                return
            }
            guard http.statusCode == 200 else { throw URLError(.badServerResponse) }
            let catalog = try JSONDecoder().decode(ShortsCatalog.self, from: data)
            guard Set(catalog.stories.map(\.id)).count == catalog.stories.count else { throw URLError(.cannotParseResponse) }
            stories = catalog.stories
            if featuredIDs.isEmpty || Set(featuredIDs) != Set(stories.map(\.id)) { shuffleFeatured() }
            failed = false
        } catch is CancellationError {
        } catch {
            if !Task.isCancelled {
                let networkError = error as? URLError
                let offline = networkError?.code == .notConnectedToInternet || networkError?.code == .networkConnectionLost
                failureMessage = offline
                    ? "Connect to the internet to load Bible stories."
                    : "Bible stories couldn’t be loaded. Please try again."
                failed = true
            }
        }
    }

    private func shuffleFeatured() {
        var ids = stories.map(\.id).shuffled()
        if ids.count > 1, ids.first == featuredID {
            ids.swapAt(0, 1)
        }
        featuredIDs = ids
        featuredID = ids.first
    }

    private var featuredCarousel: some View {
        VStack(spacing: 12) {
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 12) {
                    ForEach(featuredIDs, id: \.self) { id in
                        if let story = stories.first(where: { $0.id == id }) {
                            NavigationLink { storyDetail(story) } label: {
                                poster(story)
                                    .frame(height: 330)
                                    .containerRelativeFrame(.horizontal, count: 1, spacing: 12)
                            }
                            .buttonStyle(.plain)
                            .id(id)
                        }
                    }
                }
                .scrollTargetLayout()
            }
            .contentMargins(.horizontal, 28, for: .scrollContent)
            .scrollTargetBehavior(.viewAligned)
            .scrollPosition(id: $featuredID)
            if !featuredIDs.isEmpty {
                Text("\((featuredIDs.firstIndex(of: featuredID ?? "") ?? 0) + 1) / \(featuredIDs.count)")
                    .font(.caption2.monospacedDigit()).foregroundStyle(.secondary)
                    .accessibilityLabel("Featured story \((featuredIDs.firstIndex(of: featuredID ?? "") ?? 0) + 1) of \(featuredIDs.count)")
            }
        }
    }

    private var continueWatching: some View {
        let items = history.entries.compactMap { entry -> (ShortsWatchHistory.Entry, ShortStory, ShortEpisode)? in
            for story in stories {
                if let episode = story.episodes.first(where: { $0.id == entry.id && $0.videoURL != nil }) {
                    return (entry, story, episode)
                }
            }
            return nil
        }
        return VStack(alignment: .leading, spacing: 14) {
            Text("Continue watching").font(.title3.weight(.semibold)).padding(.horizontal, 22)
            if items.isEmpty {
                HStack(spacing: 14) {
                    Image(systemName: "play.circle").font(.title2).foregroundStyle(AppStyle.bronze)
                    Text("Your unfinished stories will appear here.")
                        .font(.subheadline).foregroundStyle(.secondary)
                }
                .padding(18).frame(maxWidth: .infinity, alignment: .leading)
                .background(AppStyle.paper, in: RoundedRectangle(cornerRadius: 20))
                .padding(.horizontal, 22)
            } else {
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(alignment: .top, spacing: 14) {
                        ForEach(items, id: \.0.id) { entry, story, episode in
                            Button { playing = episode } label: {
                                VStack(alignment: .leading, spacing: 8) {
                                    poster(story).frame(width: 132, height: 172)
                                        .overlay(alignment: .bottomLeading) {
                                            Image(systemName: "play.fill")
                                                .font(.caption).foregroundStyle(.white)
                                                .padding(10).background(.black.opacity(0.5), in: Circle()).padding(10)
                                        }
                                    ProgressView(value: entry.fraction).tint(AppStyle.bronze)
                                    Text(episode.title).font(.subheadline.weight(.medium)).lineLimit(2)
                                    Text("Resume at \(Int(entry.seconds) / 60):\(String(format: "%02d", Int(entry.seconds) % 60))")
                                        .font(.caption).foregroundStyle(.secondary)
                                }
                                .frame(width: 132, alignment: .leading)
                            }
                            .buttonStyle(.plain)
                            .accessibilityLabel("Resume \(story.title), \(episode.title)")
                        }
                    }
                    .padding(.horizontal, 22).padding(.bottom, 8)
                }
            }
        }
    }

    private var header: some View {
        VStack(alignment: .leading, spacing: 20) {
            HStack(alignment: .firstTextBaseline) {
                Text("Shorts").font(.system(.largeTitle, design: .rounded).bold())
                Spacer()
                Text("STILLWORD").font(.caption2.weight(.semibold)).tracking(2)
                    .foregroundStyle(AppStyle.bronze)
            }
            Text("Watch the Bible, story by story.")
                .font(.subheadline)
                .foregroundStyle(.secondary)
            Picker("Browse shorts", selection: $storyByStory) {
                Text("Browse").tag(false)
                Text("Story by story").tag(true)
            }
            .pickerStyle(.segmented)
        }
        .padding(.horizontal, 22)
    }

    private var introduction: some View {
        VStack(alignment: .leading, spacing: 10) {
            Label("THE STORIES OF SCRIPTURE", systemImage: "play.rectangle")
                .font(.caption2.weight(.semibold)).tracking(1.5)
                .foregroundStyle(AppStyle.bronze)
            Text("Extraordinary stories.\nA deeper understanding.")
                .font(.system(.title, design: .serif).weight(.medium))
                .fixedSize(horizontal: false, vertical: true)
            Text("Explore the stories coming to Stillword.")
                .font(.subheadline).foregroundStyle(.secondary)
        }
        .padding(24)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(AppStyle.paper, in: RoundedRectangle(cornerRadius: 26))
        .overlay(RoundedRectangle(cornerRadius: 26).stroke(AppStyle.border))
        .padding(.horizontal, 22)
    }

    private func storyRow(_ title: String, stories: [ShortStory]) -> some View {
        VStack(alignment: .leading, spacing: 14) {
            Text(title).font(.title3.weight(.semibold)).padding(.horizontal, 22)
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(alignment: .top, spacing: 14) {
                    ForEach(stories) { story in
                        NavigationLink {
                            storyDetail(story)
                        } label: {
                            posterCard(story, subtitle: story.reference)
                        }
                        .buttonStyle(.plain)
                    }
                }
                .scrollTargetLayout()
                .padding(.horizontal, 22)
                .padding(.bottom, 8)
            }
            .scrollTargetBehavior(.viewAligned)
        }
    }

    private func episodeRow(_ story: ShortStory) -> some View {
        VStack(alignment: .leading, spacing: 14) {
            Text(story.title).font(.title3.weight(.semibold)).padding(.horizontal, 22)
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(alignment: .top, spacing: 14) {
                    ForEach(Array(story.episodes.enumerated()), id: \.offset) { index, episode in
                        NavigationLink {
                            storyDetail(story)
                        } label: {
                            posterCard(story, subtitle: episode.title, episode: index + 1)
                        }
                        .buttonStyle(.plain)
                    }
                }
                .scrollTargetLayout()
                .padding(.horizontal, 22)
                .padding(.bottom, 8)
            }
            .scrollTargetBehavior(.viewAligned)
        }
    }

    private func posterCard(_ story: ShortStory, subtitle: String, episode: Int? = nil) -> some View {
        VStack(alignment: .leading, spacing: 7) {
            poster(story, episode: episode)
                .frame(width: 132, height: 184)
            Text(story.title).font(.subheadline.weight(.medium)).lineLimit(2)
            Text(subtitle).font(.caption).foregroundStyle(.secondary).lineLimit(2)
        }
        .frame(width: 132, alignment: .leading)
        .accessibilityElement(children: .combine)
    }

    private func poster(_ story: ShortStory, episode: Int? = nil) -> some View {
        ZStack {
            LinearGradient(colors: [story.color.opacity(0.65), Color(red: 0.08, green: 0.10, blue: 0.13)], startPoint: .topLeading, endPoint: .bottomTrailing)
            Circle().fill(story.color.opacity(0.4)).frame(width: 120, height: 120).blur(radius: 35).offset(x: 35, y: -40)
            if let cover = story.coverURL {
                AsyncImage(url: cover) { image in image.resizable().scaledToFill() } placeholder: { Color.clear }
                    .frame(maxWidth: .infinity, maxHeight: .infinity).clipped()
                LinearGradient(colors: [.clear, .black.opacity(0.85)], startPoint: .top, endPoint: .bottom)
            }
            VStack(spacing: 16) {
                Text(episode.map { "EPISODE \($0)" } ?? "BIBLE STORIES")
                    .font(.system(size: 8, weight: .semibold)).tracking(2)
                Spacer(minLength: 0)
                Image(systemName: story.symbol).font(.system(size: 38, weight: .ultraLight))
                    .accessibilityHidden(true)
                Spacer(minLength: 0)
                Text(story.title.uppercased())
                    .font(.system(.subheadline, design: .serif).weight(.semibold))
                    .multilineTextAlignment(.center)
                Text(story.available ? "WATCH NOW" : "COMING SOON").font(.system(size: 8, weight: .medium)).tracking(1.4).opacity(0.7)
            }
            .padding(14)
            .foregroundStyle(.white)
        }
        .clipShape(RoundedRectangle(cornerRadius: 14))
        .overlay(RoundedRectangle(cornerRadius: 14).stroke(.white.opacity(0.15)))
        .shadow(color: AppStyle.shadow, radius: 8, y: 4)
    }

    private func storyDetail(_ story: ShortStory) -> some View {
        ScrollView {
            VStack(spacing: 22) {
                poster(story).frame(width: 190, height: 270)
                Text(story.title).font(.system(.largeTitle, design: .serif)).multilineTextAlignment(.center)
                Text(story.reference).font(.subheadline).foregroundStyle(AppStyle.bronze)
                Text(story.available ? "Choose an episode to watch. Internet required." : "This story is coming soon.")
                    .font(.body).foregroundStyle(.secondary)
                VStack(alignment: .leading, spacing: 0) {
                    ForEach(Array(story.episodes.enumerated()), id: \.offset) { index, title in
                        Button {
                            if title.videoURL != nil { playing = title }
                        } label: {
                        HStack(spacing: 14) {
                            Text(String(format: "%02d", index + 1))
                                .font(.caption.monospacedDigit()).foregroundStyle(AppStyle.bronze)
                            Text(title.title).font(.subheadline)
                            Spacer()
                            Image(systemName: title.videoURL == nil ? "clock" : "play.circle.fill").foregroundStyle(AppStyle.bronze)
                        }
                        .padding(18)
                        }
                        .buttonStyle(.plain)
                        .disabled(title.videoURL == nil)
                        if index < story.episodes.count - 1 { Divider().padding(.horizontal, 18) }
                    }
                }
                .background(AppStyle.surface, in: RoundedRectangle(cornerRadius: 22))
            }
            .padding(24)
            .frame(maxWidth: 560)
            .frame(maxWidth: .infinity)
        }
        .background(AppStyle.canvas.ignoresSafeArea())
        .foregroundStyle(AppStyle.ink)
        .navigationTitle("Bible stories")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar(.visible, for: .navigationBar)
    }
}
