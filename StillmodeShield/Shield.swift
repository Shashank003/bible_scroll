import ManagedSettings
import ManagedSettingsUI
import UIKit

final class StillmodeShield: ShieldConfigurationDataSource {
    private var appearance: ShieldConfiguration {
        let bronze = UIColor(red: 0.53, green: 0.34, blue: 0.20, alpha: 1)
        let buttonTitle: String
        if #available(iOS 26.5, *) { buttonTitle = "Open Stillword" }
        else { buttonTitle = "Close this app" }
        return ShieldConfiguration(
            backgroundBlurStyle: .systemMaterial,
            backgroundColor: UIColor(red: 0.97, green: 0.95, blue: 0.92, alpha: 1),
            icon: UIImage(systemName: "leaf.circle.fill")?.withTintColor(bronze, renderingMode: .alwaysOriginal),
            title: .init(text: "A little stillness first.", color: .black),
            subtitle: .init(text: "Open Stillword and finish your daily prayer to continue. You can also turn Stillmode off there at any time.", color: .darkGray),
            primaryButtonLabel: .init(text: buttonTitle, color: .white),
            primaryButtonBackgroundColor: bronze,
            secondaryButtonLabel: nil)
    }
    override func configuration(shielding application: Application) -> ShieldConfiguration { appearance }
    override func configuration(shielding application: Application, in category: ActivityCategory) -> ShieldConfiguration { appearance }
}
