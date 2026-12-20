import SwiftUI
import Combine
import FamilyControls
import DeviceActivity

@MainActor
final class StillmodeStore: ObservableObject {
    static let shared = StillmodeStore()
    @Published private(set) var enabled = false
    @Published private(set) var completed = false
    @Published private(set) var authorized = false
    @Published var message: String?
    @Published private(set) var busy = false
    static let activity = DeviceActivityName("stillmode.daily")

    init() { refresh() }

    func refresh() {
        enabled = StillmodeState.enabled
        authorized = StillmodeState.authorized
        completed = StillmodeState.isComplete()
        StillmodeState.reconcile()
    }

    func authorize(reportErrors: Bool = true) async {
        guard !busy else { return }
        message = nil
        refresh()
        guard !authorized else { return }
        busy = true
        defer { busy = false }
        do {
            try await AuthorizationCenter.shared.requestAuthorization(for: .individual)
            refresh()
        } catch {
            refresh()
            // Declining or canceling permission is a normal user choice,
            // including when permission is requested from the Stillmode tab.
            if let failure = error as? FamilyControlsError, failure == .authorizationCanceled {
                return
            }
            guard !authorized, reportErrors else { return }
            message = authorizationMessage(for: error)
        }
    }

    private func authorizationMessage(for error: Error) -> String {
        let explanation: String
        if let failure = error as? FamilyControlsError {
            switch failure {
            case .authorizationCanceled:
                explanation = "Screen Time access wasn’t enabled. You can connect it later from Stillmode."
            case .invalidAccountType:
                explanation = "Apple requires a valid iCloud account on this iPhone. Check your Apple Account in Settings, then try again."
            case .authenticationMethodUnavailable:
                explanation = "Set a device passcode in iPhone Settings before connecting Screen Time."
            case .networkError:
                explanation = "Apple couldn’t complete authorization. Check your internet connection and try again."
            case .authorizationConflict:
                explanation = "Apple reported a conflict with another parental-controls authorization. Review your Screen Time access settings and try again."
            case .restricted:
                explanation = "A device restriction prevents Screen Time authorization. Check parental controls or device-management restrictions in Settings."
            case .unavailable:
                explanation = "Apple couldn’t set up Screen Time access on this device. Restart your iPhone and try again."
            default:
                explanation = "Screen Time authorization failed: \(error.localizedDescription)"
            }
        } else {
            explanation = "Screen Time authorization failed: \(error.localizedDescription)"
        }
        #if DEBUG
        let details = error as NSError
        return "\(explanation)\n\nApple error: \(details.domain) (\(details.code))"
        #else
        return explanation
        #endif
    }

    func enable(selection: FamilyActivitySelection, reset: Date) {
        guard StillmodeState.defaults != nil else {
            message = "Stillmode needs its shared App Group enabled in Xcode before it can block apps."
            return
        }
        guard authorized else { message = "Stillmode needs Screen Time access to pause your selected apps. The rest of Stillword is available without this permission."; return }
        guard !selection.applicationTokens.isEmpty else { message = "Choose at least one individual app. Category and website selections aren’t used."; return }
        let time = Calendar.current.dateComponents([.hour, .minute], from: reset)
        // Stop the old schedule before changing settings; callbacks see disabled state.
        disable()
        do {
            try StillmodeState.saveSelection(selection)
            StillmodeState.hour = time.hour ?? 7
            StillmodeState.minute = time.minute ?? 0
            let end = ((StillmodeState.hour * 60 + StillmodeState.minute) + 1439) % 1440
            let schedule = DeviceActivitySchedule(
                intervalStart: DateComponents(hour: StillmodeState.hour, minute: StillmodeState.minute),
                intervalEnd: DateComponents(hour: end / 60, minute: end % 60), repeats: true)
            try DeviceActivityCenter().startMonitoring(Self.activity, during: schedule)
            StillmodeState.enabled = true
            refresh()
        } catch {
            disable()
            message = "Stillmode couldn’t start its daily schedule. Your apps haven’t been blocked. Please try again."
        }
    }

    func disable() {
        StillmodeState.enabled = false
        DeviceActivityCenter().stopMonitoring([Self.activity])
        StillmodeState.store.clearAllSettings()
        refresh()
    }
    func finishPrayer() {
        StillmodeState.complete()
        refresh()
    }
}
