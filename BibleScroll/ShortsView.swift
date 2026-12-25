import SwiftUI
import AVKit

private extension ShortStory {
    var color: Color { isNewTestament ? .teal : .brown }
}

private struct ShortsCatalog: Decodable {
    let stories: [ShortStory]
}

/// All story and episode content comes from the backend catalog.
struct ShortsView: View {
    var isActive = true

    var body: some View {
        ShortsLibraryView(isActive: isActive)
    }
}

private struct ShortsLibraryView: View {
    var isActive = true
    @ObservedObject private var history = ShortsWatchHistory.shared
    @State private var featuredIDs: [String] = []
    @State private var featuredID: String?
    @State private var stories: [ShortStory] = []
    @State private var loading = false
    @State private var failed = false
    @State private var failureMessage = "Bible stories couldn’t be loaded. Please try again."
    @State private var playing: ShortsFeedSelection?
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
                        if !stories.isEmpty {
                            featuredCarousel
                            continueWatching
                            if stories.contains(where: { !$0.isNewTestament }) {
                                storyRow("Old Testament", stories: stories.filter { !$0.isNewTestament })
                            }
                            if stories.contains(where: { $0.isNewTestament }) {
                                storyRow("New Testament", stories: stories.filter { $0.isNewTestament })
                            }
                            VStack(alignment: .leading, spacing: 7) {
                                Text("Story by story")
                                    .font(.system(.largeTitle, design: .rounded).bold())
                                    .accessibilityAddTraits(.isHeader)
                                Text("Each story, with every episode in order.")
                                    .font(.subheadline).foregroundStyle(.secondary)
                            }
                            .padding(.horizontal, 22)
                            .padding(.top, 8)
                            ForEach(stories) { story in
                                episodeRow(story)
                            }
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
        .fullScreenCover(item: $playing) { selection in
            ShortsFeedPlayer(stories: selection.stories, selection: selection)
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
            // Publish only stories with an episode that can actually be watched.
            stories = catalog.stories.filter(\.available)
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
                            Button { play(story) } label: {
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
                            Button { play(story, episodeID: episode.id, resume: true) } label: {
                                VStack(alignment: .leading, spacing: 8) {
                                    poster(story, episode: story.episodes.firstIndex(where: { $0.id == episode.id }).map { $0 + 1 })
                                        .frame(width: 132, height: 172)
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

        }
        .padding(.horizontal, 22)
    }

    private func storyRow(_ title: String, stories: [ShortStory]) -> some View {
        VStack(alignment: .leading, spacing: 14) {
            Text(title).font(.title3.weight(.semibold)).padding(.horizontal, 22)
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(alignment: .top, spacing: 14) {
                    ForEach(stories) { story in
                        Button { play(story) } label: {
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
                        Button { play(story) } label: {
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
        let episodeCover = episode.flatMap { number in
            story.episodes.indices.contains(number - 1) ? story.episodes[number - 1].coverURL : nil
        }
        let cover = episodeCover ?? story.coverURL
        return ZStack {
            LinearGradient(colors: [story.color.opacity(0.65), Color(red: 0.08, green: 0.10, blue: 0.13)], startPoint: .topLeading, endPoint: .bottomTrailing)
            Circle().fill(story.color.opacity(0.4)).frame(width: 120, height: 120).blur(radius: 35).offset(x: 35, y: -40)
            if let cover {
                GeometryReader { area in
                    AsyncImage(url: cover) { phase in
                        switch phase {
                        case .success(let image):
                            image.resizable().scaledToFill()
                        case .empty:
                            Color.clear.overlay { ProgressView().tint(.white) }
                        default:
                            Color.clear
                        }
                    }
                    .frame(width: area.size.width, height: area.size.height).clipped()
                }
                LinearGradient(colors: [.clear, .black.opacity(0.85)], startPoint: .top, endPoint: .bottom)
            }
            VStack(spacing: 16) {
                Text(episode.map { "EPISODE \($0)" } ?? "BIBLE STORIES")
                    .font(.system(size: 8, weight: .semibold)).tracking(2)
                Spacer(minLength: 0)
                if cover == nil {
                    Image(systemName: story.symbol).font(.system(size: 38, weight: .ultraLight))
                        .accessibilityHidden(true)
                }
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

    private func play(_ story: ShortStory, episodeID: String? = nil, resume: Bool = false) {
        guard let episode = story.episodes.first(where: { $0.videoURL != nil && (episodeID == nil || $0.id == episodeID) }) else { return }
        playing = ShortsFeedSelection(storyID: story.id, episodeID: episode.id, resume: resume, stories: stories)
    }
}
