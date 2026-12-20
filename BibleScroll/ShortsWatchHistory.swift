import Foundation
import Combine

/// Only playback metadata is saved. Video files are always streamed.
@MainActor final class ShortsWatchHistory: ObservableObject {
    struct Entry: Codable, Identifiable {
        let id: String
        var seconds: Double
        var duration: Double?
        var updatedAt: Date

        var fraction: Double {
            guard let duration, duration > 0 else { return 0 }
            return min(max(seconds / duration, 0), 1)
        }
    }

    static let shared = ShortsWatchHistory()
    @Published private(set) var entries: [Entry]
    private let defaults: UserDefaults
    private let storageKey = "shorts.continueWatching.v1"

    init(defaults: UserDefaults = .standard) {
        self.defaults = defaults
        let data = defaults.data(forKey: storageKey) ?? Data()
        entries = Array(((try? JSONDecoder().decode([Entry].self, from: data)) ?? [])
            .filter { $0.seconds.isFinite && $0.seconds > 0 }
            .sorted { $0.updatedAt > $1.updatedAt }.prefix(5))
    }

    func record(id: String, seconds: Double, duration: Double?) {
        guard seconds.isFinite, seconds > 0 else { return }
        let validDuration = duration.flatMap { $0.isFinite && $0 > 0 ? $0 : nil }
        if let validDuration, seconds >= validDuration - 1 {
            remove(id: id)
            return
        }
        entries.removeAll { $0.id == id }
        entries.insert(Entry(id: id, seconds: seconds, duration: validDuration, updatedAt: .now), at: 0)
        entries = Array(entries.prefix(5))
        persist()
    }

    func remove(id: String) {
        entries.removeAll { $0.id == id }
        persist()
    }

    private func persist() {
        if let data = try? JSONEncoder().encode(entries) { defaults.set(data, forKey: storageKey) }
    }
}
