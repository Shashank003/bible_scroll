import SwiftUI

struct SocialTimeIntroduction: View {
    let answer: String
    let back: () -> Void
    let next: () -> Void
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var floating = false
    @State private var displayedYears = 0.0
    @ScaledMetric(relativeTo: .largeTitle) private var numberSize = 68

    private let horizon = 60
    // Selected category bounds, projected over 60 years:
    // hours × 60 / 24 = 5, 10, 15, 20 full years respectively.
    private var hours: Double { ScreenTimeComparison.hours(for: answer) }
    private var years: Double { hours * Double(horizon) / 24 }
    private var formattedYears: String { years.formatted(.number.precision(.fractionLength(0))) }

    var body: some View {
        GeometryReader { area in
            ScrollView {
                VStack(spacing: 24) {
                    HStack {
                        Button(action: back) {
                            Image(systemName: "chevron.left").font(.system(size: 23, weight: .semibold))
                                .frame(width: 44, height: 44)
                        }.buttonStyle(.plain).accessibilityLabel("Change screen time")
                        Spacer()
                    }
                    Spacer(minLength: 4)
                    illustration
                    Text("At this rate you are going to spend")
                        .modifier(IntroductionHeadline()).multilineTextAlignment(.center)
                    VStack(spacing: 8) {
                        Text("ESTIMATE OVER \(horizon) YEARS")
                            .font(.system(.caption, design: .rounded).weight(.semibold)).tracking(1.4)
                            .foregroundStyle(IntroductionStyle.ink.opacity(0.6))
                        Text(displayedYears, format: .number.precision(.fractionLength(0...1)))
                            .font(.system(size: numberSize, weight: .bold, design: .rounded))
                            .contentTransition(.numericText(value: displayedYears))
                            .monospacedDigit()
                        Text("years on your phone")
                            .font(.system(.title3, design: .rounded).weight(.bold))
                            .multilineTextAlignment(.center)
                    }
                    .padding(24).frame(maxWidth: .infinity)
                    .background(.white.opacity(0.85), in: RoundedRectangle(cornerRadius: 28))
                    .overlay(RoundedRectangle(cornerRadius: 28).stroke(IntroductionStyle.brown.opacity(0.1)))
                    .accessibilityElement(children: .ignore)
                    .accessibilityLabel("Estimated \(formattedYears) years on your phone over \(horizon) years")
                    Spacer(minLength: 12)
                }
                .padding(.horizontal, 24).padding(.bottom, 18)
                .frame(maxWidth: 500).frame(minHeight: area.size.height)
                .frame(maxWidth: .infinity)
            }.scrollIndicators(.hidden)
        }
        .safeAreaInset(edge: .bottom, spacing: 0) {
            Button("Continue", action: next).buttonStyle(IntroductionButtonStyle())
                .frame(maxWidth: 472).padding(.horizontal, 24).padding(.top, 14).padding(.bottom, 22)
                .frame(maxWidth: .infinity).background(IntroductionStyle.cream)
        }
        .foregroundStyle(IntroductionStyle.brown)
        .background(IntroductionStyle.cream.ignoresSafeArea()).preferredColorScheme(.light)
        .task {
            if reduceMotion { displayedYears = years; return }
            withAnimation(.easeOut(duration: 1.5)) { displayedYears = years }
            withAnimation(.easeInOut(duration: 1.2).repeatForever(autoreverses: true)) { floating = true }
        }
        .onChange(of: reduceMotion) { _, reduced in
            if reduced { floating = false; displayedYears = years }
        }
    }

    private var illustration: some View {
        ZStack {
            Circle().fill(IntroductionStyle.brown.opacity(0.04)).frame(width: 172, height: 172)
            Circle().stroke(IntroductionStyle.brown.opacity(0.09), style: StrokeStyle(lineWidth: 1, dash: [3, 7]))
                .frame(width: 148, height: 148)
            Text("🤯").font(.system(size: 90))
                .rotationEffect(.degrees(reduceMotion ? 0 : floating ? 7 : -5))
                .scaleEffect(reduceMotion ? 1 : floating ? 1.08 : 0.96)
                .offset(y: reduceMotion ? 0 : floating ? -5 : 3)
                .shadow(color: IntroductionStyle.brown.opacity(0.12), radius: 12, y: 8)
            Image(systemName: "sparkle").font(.system(size: 24)).offset(x: -77, y: -44)
                .opacity(floating && !reduceMotion ? 0.4 : 0.85)
            Image(systemName: "sparkle").font(.system(size: 16)).offset(x: 74, y: 42)
                .opacity(floating && !reduceMotion ? 0.9 : 0.4)
        }
        .frame(height: 180).accessibilityHidden(true)
    }
}
