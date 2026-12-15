import ManagedSettings

final class StillmodeAction: ShieldActionDelegate {
    override func handle(action: ShieldAction, for application: ApplicationToken,
                         completionHandler: @escaping (ShieldActionResponse) -> Void) {
        if #available(iOS 26.5, *) {
            StillmodeState.defaults?.set(true, forKey: "openStillmode")
            completionHandler(.openParentalControlsApp)
        } else {
            // Older iOS versions require opening Stillword manually.
            completionHandler(.close)
        }
    }
}
