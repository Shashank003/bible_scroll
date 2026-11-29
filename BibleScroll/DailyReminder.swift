import Foundation
import UserNotifications

/// Shared by onboarding and Settings; replacing the same request avoids duplicates.
enum DailyReminder {
    static let identifier = "stillword.daily-reading"

    static func configure(enabled: Bool, hour: Int, minute: Int,
                          requestPermission: Bool) async throws -> Bool {
        let center = UNUserNotificationCenter.current()
        guard enabled else {
            center.removePendingNotificationRequests(withIdentifiers: [identifier])
            center.removeDeliveredNotifications(withIdentifiers: [identifier])
            return false
        }
        var status = await center.notificationSettings().authorizationStatus
        if requestPermission && status == .notDetermined {
            _ = try await center.requestAuthorization(options: [.alert, .sound])
            status = await center.notificationSettings().authorizationStatus
        }
        guard status == .authorized || status == .provisional || status == .ephemeral else {
            center.removePendingNotificationRequests(withIdentifiers: [identifier])
            return false
        }
        let content = UNMutableNotificationContent()
        content.title = "A moment in the Word"
        content.body = "Take a quiet moment for Scripture. Your daily reading is waiting in Stillword."
        content.sound = .default
        let trigger = UNCalendarNotificationTrigger(
            dateMatching: DateComponents(hour: hour, minute: minute), repeats: true)
        try await center.add(UNNotificationRequest(identifier: identifier, content: content, trigger: trigger))
        return true
    }
}
