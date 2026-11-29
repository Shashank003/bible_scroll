import WidgetKit
import SwiftUI

struct VerseOfTheDayEntry: TimelineEntry {
    let date: Date
    let verseID: String
    let reference: String
    let text: String

    // Preview and safe fallback when the bundled dataset cannot be read.
    static func initial(on date: Date = .now) -> Self {
        Self(date: date, verseID: "PSA.46.10", reference: "Psalm 46:10",
             text: "Be still, and know that I am God: I will be exalted among the heathen, I will be exalted in the earth.")
    }
}

struct VerseOfTheDayProvider: TimelineProvider {
    // Uses the same source files and KJV resource as the main app, bundled in
    // this extension too. No network request or App Group is needed.
    private static let library = try? BibleLibrary(translationID: "KJV")

    private func entry(on date: Date = .now) -> VerseOfTheDayEntry {
        guard let bible = Self.library else { return .initial(on: date) }
        let id = DailyVerse.reference(on: date, in: bible)
        guard let index = bible.indexByID[id], bible.verses.indices.contains(index) else {
            return .initial(on: date)
        }
        let verse = bible.verses[index]
        return VerseOfTheDayEntry(date: date, verseID: verse.id,
                                 reference: verse.reference, text: verse.text)
    }

    func placeholder(in context: Context) -> VerseOfTheDayEntry {
        .initial()
    }

    func getSnapshot(in context: Context, completion: @escaping (VerseOfTheDayEntry) -> Void) {
        completion(entry())
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<VerseOfTheDayEntry>) -> Void) {
        let now = Date()
        let calendar = Calendar.current
        let today = calendar.startOfDay(for: now)
        var entries = [entry(on: now)]

        // Preload a week so the verse can change without opening Stillword.
        // Calendar-day arithmetic respects local midnight and daylight saving.
        for offset in 1..<7 {
            guard let date = calendar.date(byAdding: .day, value: offset, to: today) else { continue }
            entries.append(entry(on: date))
        }

        if let refresh = calendar.date(byAdding: .day, value: 7, to: today) {
            completion(Timeline(entries: entries, policy: .after(refresh)))
        } else {
            completion(Timeline(entries: entries, policy: .atEnd))
        }
    }
}

struct StillwordWidgetsEntryView: View {
    let entry: VerseOfTheDayEntry
    @Environment(\.widgetFamily) private var family

    var body: some View {
        Group {
            if family == .accessoryRectangular {
                lockScreenContent
            } else {
                homeScreenContent
            }
        }
        .containerBackground(.fill.tertiary, for: .widget)
        .widgetURL(URL(string: "stillword://verse/\(entry.verseID)"))
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("Verse of the Day. \(entry.reference). King James Version. \(entry.text)")
    }

    private var lockScreenContent: some View {
        VStack(alignment: .leading, spacing: 3) {
            HStack(spacing: 4) {
                Image(systemName: "book.closed")
                    .font(.caption2)
                Text(entry.reference)
                    .font(.caption.weight(.semibold))
                    .lineLimit(1)
                    .minimumScaleFactor(0.85)
            }
            Text(entry.text)
                .font(.system(.caption, design: .serif))
                .lineLimit(3)
                .truncationMode(.tail)
                .multilineTextAlignment(.leading)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .leading)
    }

    private var homeScreenContent: some View {
        VStack(alignment: .leading, spacing: family == .systemLarge ? 18 : 10) {
            Label("VERSE OF THE DAY", systemImage: "book.closed")
                .font(.caption2.weight(.semibold))
                .foregroundStyle(.secondary)
            Text(entry.text)
                .font(.system(family == .systemLarge ? .title2 : .body, design: .serif))
                .lineSpacing(family == .systemLarge ? 5 : 2)
                .lineLimit(family == .systemLarge ? 10 : 5)
                .frame(maxWidth: .infinity, alignment: .leading)
            Spacer(minLength: 0)
            Text(entry.reference)
                .font(.caption.weight(.semibold))
        }
    }
}

struct StillwordWidgets: Widget {
    let kind = "StillwordWidgets"

    var body: some WidgetConfiguration {
        StaticConfiguration(kind: kind, provider: VerseOfTheDayProvider()) { entry in
            StillwordWidgetsEntryView(entry: entry)
        }
        .configurationDisplayName("Verse of the Day")
        .description("A moment in Scripture with Stillword.")
        .supportedFamilies([.systemMedium, .systemLarge, .systemSmall, .accessoryRectangular])
    }
}

#Preview(as: .systemSmall) {
    StillwordWidgets()
} timeline: {
    VerseOfTheDayEntry.initial()
}

#Preview("Lock Screen", as: .accessoryRectangular) {
    StillwordWidgets()
} timeline: {
    VerseOfTheDayEntry.initial()
}

#Preview("Wide Home Screen", as: .systemMedium) {
    StillwordWidgets()
} timeline: {
    VerseOfTheDayEntry.initial()
}

#Preview("Large Home Screen", as: .systemLarge) {
    StillwordWidgets()
} timeline: {
    VerseOfTheDayEntry.initial()
}
