import Foundation

struct ShortEpisode: Decodable, Identifiable {
    let id: String
    let title: String
    let videoURL: URL?
    let coverURL: URL?
}

struct ShortStory: Decodable, Identifiable {
    let id: String
    let title: String
    let reference: String
    let symbol: String
    let isNewTestament: Bool
    let episodes: [ShortEpisode]
    let coverURL: URL?
    var available: Bool { episodes.contains { $0.videoURL != nil } }
}

struct ShortsFeedSelection: Identifiable {
    let id = UUID()
    let storyID: String
    let episodeID: String
    let resume: Bool
    let stories: [ShortStory]
}

/// The catalog order defines the next series. A rating page separates every series.
struct ShortsFeedPage: Identifiable {
    let story: ShortStory
    let episode: ShortEpisode?
    let episodeNumber: Int
    let episodeCount: Int
    var id: String { episode?.id ?? "rating.\(story.id)" }

    static func make(stories: [ShortStory]) -> [Self] {
        stories.flatMap { story -> [Self] in
            let episodes = story.episodes.filter { $0.videoURL != nil }
            guard !episodes.isEmpty else { return [] }
            return episodes.enumerated().map { index, episode in
                Self(story: story, episode: episode, episodeNumber: index + 1, episodeCount: episodes.count)
            } + [Self(story: story, episode: nil, episodeNumber: 0, episodeCount: episodes.count)]
        }
    }
}

