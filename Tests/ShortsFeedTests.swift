import Foundation

@main struct ShortsFeedTests {
    static func main() throws {
        let data = try Data(contentsOf: URL(fileURLWithPath: "backend/data/shorts.json"))
        struct Catalog: Decodable { let stories: [ShortStory] }
        let catalog = try JSONDecoder().decode(Catalog.self, from: data)
        let pages = ShortsFeedPage.make(stories: catalog.stories)
        precondition(pages.map(\.id) == ["adam-and-eve-1", "adam-and-eve-2", "adam-and-eve-3", "rating.adam-and-eve"])
        precondition(pages[0].episodeNumber == 1 && pages[2].episodeNumber == 3)
        precondition(pages.allSatisfy { $0.episodeCount == 3 })
        let next = ShortStory(id: "next", title: "Next series", reference: "Genesis", symbol: "book", isNewTestament: false,
            episodes: [.init(id: "next-1", title: "Next episode", videoURL: URL(string: "https://example.com/movie.m3u8"), coverURL: nil)], coverURL: nil)
        let unpublished = ShortStory(id: "future", title: "Future", reference: "Genesis", symbol: "book", isNewTestament: false,
            episodes: [.init(id: "future-1", title: "Not published", videoURL: nil, coverURL: nil)], coverURL: nil)
        let extended = ShortsFeedPage.make(stories: catalog.stories + [unpublished, next])
        precondition(extended.map(\.id) == pages.map(\.id) + ["next-1", "rating.next"])
        precondition(ShortsFeedPage.make(stories: []).isEmpty)
        print("Passed: backend episode order, series rating boundaries, next series, unpublished episodes and empty catalog.")
    }
}
