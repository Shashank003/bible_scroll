import Foundation
import FamilyControls
import ManagedSettings

/// Shared with Screen Time extensions. Never fall back to standard defaults:
/// that would leave the extensions unable to see prayer completion.
enum StillmodeState {
    static let groupID = "group.com.coderustlers.scrollbible.stillmode"
    static let store = ManagedSettingsStore(named: .init("stillmode"))
    static var authorized: Bool {
        let status = AuthorizationCenter.shared.authorizationStatus
        if status == .approved { return true }
        if #available(iOS 26.4, *), status == .approvedWithDataAccess { return true }
        return false
    }
    static var defaults: UserDefaults? {
        guard FileManager.default.containerURL(forSecurityApplicationGroupIdentifier: groupID) != nil else { return nil }
        return UserDefaults(suiteName: groupID)
    }
    static var enabled: Bool {
        get { defaults?.bool(forKey: "enabled") ?? false }
        set { defaults?.set(newValue, forKey: "enabled") }
    }
    static var hour: Int {
        get { defaults?.object(forKey: "hour") as? Int ?? 7 }
        set { defaults?.set(newValue, forKey: "hour") }
    }
    static var minute: Int {
        get { defaults?.integer(forKey: "minute") ?? 0 }
        set { defaults?.set(newValue, forKey: "minute") }
    }
    static var selection: FamilyActivitySelection {
        guard let data = defaults?.data(forKey: "selection"),
              let value = try? JSONDecoder().decode(FamilyActivitySelection.self, from: data) else {
            return FamilyActivitySelection()
        }
        return value
    }
    static func saveSelection(_ value: FamilyActivitySelection) throws {
        defaults?.set(try JSONEncoder().encode(value), forKey: "selection")
    }
    static func periodStart(at date: Date = .now) -> Date {
        Calendar.current.nextDate(after: date.addingTimeInterval(1),
                                  matching: DateComponents(hour: hour, minute: minute, second: 0),
                                  matchingPolicy: .nextTime, repeatedTimePolicy: .first,
                                  direction: .backward) ?? Calendar.current.startOfDay(for: date)
    }
    static func isComplete(at date: Date = .now) -> Bool {
        guard let completion = defaults?.object(forKey: "completedAt") as? Date else { return false }
        return completion >= periodStart(at: date) && completion <= date
    }
    static func complete() { defaults?.set(Date(), forKey: "completedAt"); store.clearAllSettings() }
    static func reconcile() {
        guard enabled, authorized, !isComplete() else {
            store.clearAllSettings()
            return
        }
        let value = selection
        // Only explicit apps: no broad categories that might include Stillword itself.
        store.shield.applications = value.applicationTokens.isEmpty ? nil : value.applicationTokens
        store.shield.webDomains = nil
        store.shield.applicationCategories = nil
        store.shield.webDomainCategories = nil
        // Recheck after applying in case prayer completed concurrently in the app.
        if !enabled || isComplete() { store.clearAllSettings() }
    }
}
