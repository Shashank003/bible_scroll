import Foundation

struct StillmodePrayer: Decodable, Identifiable {
    let id: String
    let theme: String
    let verseID: String
    let reference: String
    let scripture: String
    let prayer: String
    let reflection: String
}

enum StillmodePrayers {
    // Loaded once, entirely offline. The JSON is included by the app folder's
    // synchronized resource membership; extensions don't need the prayer library.
    static let all: [StillmodePrayer] = {
        guard let url = Bundle.main.url(forResource: "stillmode-prayers", withExtension: "json"),
              let data = try? Data(contentsOf: url),
              let entries = try? JSONDecoder().decode([StillmodePrayer].self, from: data),
              !entries.isEmpty else { return [fallback] }
        return entries
    }()

    static func today(at date: Date = .now) -> StillmodePrayer {
        prayer(forPeriodStarting: StillmodeState.periodStart(at: date))
    }

    static func prayer(forPeriodStarting start: Date) -> StillmodePrayer {
        all[index(forPeriodStarting: start, count: all.count)]
    }

    static func index(forPeriodStarting start: Date, count: Int, timeZone: TimeZone = .current) -> Int {
        guard count > 0 else { return 0 }
        // Count local calendar days, not elapsed 24-hour intervals. This keeps
        // the rotation stable across daylight saving and Gregorian year changes.
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = timeZone
        let epoch = calendar.date(from: DateComponents(year: 2026, month: 1, day: 1))!
        let day = calendar.startOfDay(for: start)
        let offset = calendar.dateComponents([.day], from: epoch, to: day).day ?? 0
        return ((offset % count) + count) % count
    }

    // Missing/corrupt resources must never prevent a person from unblocking apps.
    private static let fallback = StillmodePrayer(
        id: "fallback", theme: "Be still", verseID: "PSA.46.10", reference: "Psalms 46:10",
        scripture: "Be still, and know that I am God: I will be exalted among the heathen, I will be exalted in the earth.",
        prayer: "Heavenly Father, I bring You my restless mind and unfinished plans. Quiet the urge to fill every silence. Help me remember that You are God and I do not have to hold everything together. Let my first attention belong to You, and guide me into this day with peace. Amen.",
        reflection: "What thought keeps interrupting your quiet? Bring it honestly to God.")
}
