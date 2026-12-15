import SwiftUI

/// Shared styling for onboarding and subscription screens.
enum IntroductionStyle {
    static let cream = Color(red: 0.985, green: 0.960, blue: 0.925)
    static let brown = Color(red: 0.44, green: 0.23, blue: 0.12)
    static let ink = Color(red: 0.16, green: 0.15, blue: 0.14)
}

struct IntroductionHeadline: ViewModifier {
    @ScaledMetric(relativeTo: .largeTitle) private var size = 32
    func body(content: Content) -> some View {
        content.font(.system(size: size, weight: .bold, design: .rounded))
    }
}

struct IntroductionButtonStyle: ButtonStyle {
    @Environment(\.isEnabled) private var enabled
    func makeBody(configuration: Configuration) -> some View {
        HStack(spacing: 16) {
            configuration.label
            Image(systemName: "arrow.right")
                .font(.system(size: 22, weight: .semibold))
                .accessibilityHidden(true)
        }
        .font(.system(.title3, design: .rounded).weight(.bold))
        .multilineTextAlignment(.center)
        .foregroundStyle(.white)
        .frame(maxWidth: .infinity, minHeight: 60)
        .padding(.horizontal, 16).padding(.vertical, 2)
        .background(IntroductionStyle.brown, in: RoundedRectangle(cornerRadius: 17))
        .background {
            RoundedRectangle(cornerRadius: 17)
                .fill(IntroductionStyle.brown.opacity(0.8)).offset(y: configuration.isPressed ? 2 : 5)
        }
        .shadow(color: IntroductionStyle.brown.opacity(0.18), radius: configuration.isPressed ? 6 : 16, x: 0, y: configuration.isPressed ? 5 : 12)
        .offset(y: configuration.isPressed ? 2 : 0)
        .opacity(enabled ? 1 : 0.45)
        .contentShape(RoundedRectangle(cornerRadius: 17))
    }
}
