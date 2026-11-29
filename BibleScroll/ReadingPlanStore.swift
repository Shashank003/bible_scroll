import Combine
import Foundation

final class ReadingPlanStore: ObservableObject {
    @Published private(set) var plans: [ReadingPlan] = []
    @Published private(set) var selectedID: String?
    @Published private(set) var completedDays: [String: Set<Int>]
    @Published private(set) var completionDates: [String: Set<String>]
    private let defaults: UserDefaults

    init(defaults: UserDefaults = .standard) {
        self.defaults = defaults
        selectedID = defaults.string(forKey: "plans.selected")
        completedDays = defaults.data(forKey: "plans.completedDays")
            .flatMap { try? JSONDecoder().decode([String: Set<Int>].self, from: $0) } ?? [:]
        completionDates = defaults.data(forKey: "plans.completionDates")
            .flatMap { try? JSONDecoder().decode([String: Set<String>].self, from: $0) } ?? [:]
    }

    var selected: ReadingPlan? { plans.first { $0.id == selectedID } }

    func load(from bible: BibleLibrary) { plans = ReadingPlan.catalog(in: bible) }

    func select(_ plan: ReadingPlan) {
        selectedID = plan.id
        defaults.set(plan.id, forKey: "plans.selected")
    }

    func completedCount(for plan: ReadingPlan) -> Int {
        (completedDays[plan.id] ?? []).filter { plan.days.indices.contains($0) }.count
    }

    func nextDay(for plan: ReadingPlan) -> Int? {
        plan.days.indices.first { !(completedDays[plan.id] ?? []).contains($0) }
    }

    func hasPendingReading(on date: Date = .now, calendar: Calendar = .current) -> Bool {
        guard let plan = selected, nextDay(for: plan) != nil else { return false }
        return !(completionDates[plan.id] ?? []).contains(dateKey(date, calendar: calendar))
    }

    func markDone(day: Int, in plan: ReadingPlan, at date: Date = .now, calendar: Calendar = .current) {
        guard plan.days.indices.contains(day) else { return }
        var completed = completedDays[plan.id] ?? []
        guard completed.insert(day).inserted else { return }
        completedDays[plan.id] = completed
        // Re-reading an already completed lesson doesn't satisfy a new day's reading.
        var dates = completionDates[plan.id] ?? []
        dates.insert(dateKey(date, calendar: calendar))
        completionDates[plan.id] = dates
        if let data = try? JSONEncoder().encode(completionDates) {
            defaults.set(data, forKey: "plans.completionDates")
        }
        if let data = try? JSONEncoder().encode(completedDays) {
            defaults.set(data, forKey: "plans.completedDays")
        }
    }

    private func dateKey(_ date: Date, calendar: Calendar) -> String {
        var gregorian = Calendar(identifier: .gregorian)
        gregorian.timeZone = calendar.timeZone
        let parts = gregorian.dateComponents([.year, .month, .day], from: date)
        return String(format: "%04d-%02d-%02d", parts.year ?? 0, parts.month ?? 0, parts.day ?? 0)
    }
}
