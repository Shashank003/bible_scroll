import SwiftUI

/// Cinematic presentation; prices, trials, purchase and restore remain RevenueCat-backed.
struct PaywallView: View {
    let back: () -> Void
    let finish: () -> Void
    @EnvironmentObject private var subscriptions: SubscriptionStore
    @Environment(\.openURL) private var openURL
    @Environment(\.dynamicTypeSize) private var dynamicTypeSize
    @State private var selectedID: String?
    @State private var secondStep = false
    @State private var missingLegal = false

    private var selected: SubscriptionOption? {
        subscriptions.options.first { $0.id == selectedID }
            ?? subscriptions.options.first { $0.product.subscriptionPeriod?.unit == .year }
            ?? subscriptions.options.first
    }

    var body: some View {
        Group {
            if secondStep {
                AnnualOfferPaywall(option: subscriptions.secondAnnual, busy: subscriptions.busy,
                    discountPercent: subscriptions.rescueDiscountPercent,
                    regularPrice: subscriptions.rescueRegularAnnual?.price,
                    close: { secondStep = false }, claim: {
                        guard let option = subscriptions.secondAnnual else { return }
                        Task { if await subscriptions.purchase(option) { finish() } }
                    }, restore: restore, terms: { legal(subscriptions.termsURL) },
                    privacy: { legal(subscriptions.privacyURL) })
            } else {
                GeometryReader { area in
                    let topInset = area.safeAreaInsets.top
                    let heroHeight = (area.size.height + topInset + area.safeAreaInsets.bottom) * 0.5
                    ScrollView {
                        VStack(spacing: 0) {
                            hero(height: heroHeight, topInset: topInset)
                            VStack(spacing: 12) {
                                Text("Watch the Bible. Build your faith.")
                                    .font(.system(.headline, design: .rounded).bold())
                                    .multilineTextAlignment(.center)
                                    .fixedSize(horizontal: false, vertical: true)
                                benefits
                                readerFeedback
                                options
                            }
                            .padding(.horizontal, 22)
                            .frame(maxWidth: 520)
                            .frame(maxWidth: .infinity)
                            .padding(.top, -64)
                            if dynamicTypeSize.isAccessibilitySize { footer }
                        }
                        .frame(maxWidth: .infinity)
                        .padding(.bottom, 8)
                    }
                    .scrollIndicators(.hidden)
                    .ignoresSafeArea(.container, edges: .top)
                    .safeAreaInset(edge: .bottom, spacing: 0) {
                        if !dynamicTypeSize.isAccessibilitySize { footer }
                    }
                }
            }
        }
        .background(CinematicPaywallStyle.background.ignoresSafeArea())
        .foregroundStyle(.white)
        .tint(CinematicPaywallStyle.gold)
        .preferredColorScheme(.dark)
        .safeAreaInset(edge: .top, spacing: 0) {
            if subscriptions.canSkipPaywallForTesting {
                Button {
                    subscriptions.skipPaywallForTesting()
                    if subscriptions.grantsAccess { finish() }
                } label: {
                    Label("Skip paywall · TestFlight", systemImage: "forward.end")
                        .font(.footnote.weight(.semibold)).frame(maxWidth: .infinity, minHeight: 44)
                }
                .buttonStyle(.plain).background(CinematicPaywallStyle.background)
                .disabled(subscriptions.busy)
            }
        }
        .task {
            if subscriptions.hasPremium { finish(); return }
            if subscriptions.options.isEmpty { await subscriptions.load() }
        }
        .onChange(of: subscriptions.hasPremium) { _, active in if active { finish() } }
        .alert("Subscriptions", isPresented: Binding(
            get: { secondStep && subscriptions.message != nil },
            set: { if !$0 { subscriptions.message = nil } })) {
                Button("OK") { subscriptions.message = nil }
            } message: { Text(subscriptions.message ?? "") }
        .alert("Page unavailable", isPresented: $missingLegal) {
            Button("OK", role: .cancel) { }
        } message: { Text("This page couldn’t be opened. Please try again later.") }
    }

    private func hero(height: CGFloat, topInset: CGFloat) -> some View {
        Rectangle().fill(CinematicPaywallStyle.background)
            .frame(height: height)
            .overlay {
                GeometryReader { imageArea in
                    Image("PaywallJesus").resizable().scaledToFill()
                        .frame(width: imageArea.size.width, height: imageArea.size.height, alignment: .top)
                        .clipped()
                }
            }
            .clipped()
            .overlay {
                LinearGradient(stops: [.init(color: .clear, location: 0.45),
                                       .init(color: CinematicPaywallStyle.background.opacity(0.65), location: 0.78),
                                       .init(color: CinematicPaywallStyle.background, location: 1)],
                               startPoint: .top, endPoint: .bottom)
            }
            .overlay(alignment: .topLeading) {
                Button { secondStep = true } label: {
                    Image(systemName: "xmark").font(.subheadline.weight(.medium))
                        .foregroundStyle(.white).frame(width: 44, height: 44)
                        .background(.black.opacity(0.3), in: Circle())
                }
                .buttonStyle(.plain).disabled(subscriptions.busy)
                .padding(.horizontal, 14).padding(.top, topInset + 8)
                .accessibilityLabel("View annual offer")
            }
            .accessibilityElement(children: .contain)
    }

    private var benefits: some View {
        VStack(alignment: .leading, spacing: 9) {
            benefit("play.rectangle", "Bible movies, story by story")
            benefit("leaf", "Make room for prayer with Stillmode")
            benefit("book", "Read Scripture one verse at a time")
            benefit("rectangle.on.rectangle", "A daily verse on your screen")
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private func benefit(_ icon: String, _ text: String) -> some View {
        HStack(alignment: .top, spacing: 12) {
            Image(systemName: icon).font(.body).foregroundStyle(CinematicPaywallStyle.gold).frame(width: 23)
            Text(text).font(.subheadline).foregroundStyle(CinematicPaywallStyle.secondary)
                .fixedSize(horizontal: false, vertical: true)
        }
    }

    private var readerFeedback: some View {
        VStack(spacing: 4) {
            Text("Rated 4.8").font(.caption.weight(.semibold))
            HStack(spacing: 5) {
                ForEach(0..<5, id: \.self) { _ in Image(systemName: "star.fill") }
            }
            .font(.caption).foregroundStyle(CinematicPaywallStyle.gold)
            .accessibilityLabel("Five stars")
            Text("Loved by thousands of Christians")
                .font(.caption.weight(.medium))
                .multilineTextAlignment(.center)
        }
        .padding(.vertical, 2)
    }

    private var options: some View {
        VStack(spacing: 9) {
            if subscriptions.loading { ProgressView("Loading plans…").font(.caption) }
            ForEach(subscriptions.options) { option in
                Button { selectedID = option.id } label: { planCard(option) }
                    .buttonStyle(.plain).disabled(subscriptions.busy)
                    .accessibilityAddTraits(selected?.id == option.id ? .isSelected : [])
            }
        }
    }

    private func planCard(_ option: SubscriptionOption) -> some View {
        let chosen = selected?.id == option.id
        let annual = option.product.subscriptionPeriod?.unit == .year
        return VStack(spacing: 0) {
            if annual {
                Text("MOST POPULAR")
                    .font(.caption2.weight(.bold)).tracking(1.1)
                    .frame(maxWidth: .infinity).padding(.vertical, 5)
                    .foregroundStyle(CinematicPaywallStyle.background)
                    .background(CinematicPaywallStyle.gold)
            }
            HStack(spacing: 12) {
                Image(systemName: chosen ? "checkmark.circle.fill" : "circle")
                    .font(.title3).foregroundStyle(chosen ? CinematicPaywallStyle.gold : .white.opacity(0.5))
                VStack(alignment: .leading, spacing: 5) {
                    Text("\(option.title) Plan").font(.body.weight(.semibold))
                    if annual {
                        Text("\(option.price)/year")
                            .font(.caption2).foregroundStyle(CinematicPaywallStyle.secondary)
                    }
                    if let trial = option.trial {
                        Text("\(trial) free trial").font(.caption).foregroundStyle(CinematicPaywallStyle.gold)
                    }
                }
                Spacer(minLength: 4)
                VStack(alignment: .trailing, spacing: 4) {
                    Text(option.product.localizedPricePerWeek.map { "\($0)/week" } ?? "\(option.price)/\(option.period)")
                        .font(.body.weight(.bold)).monospacedDigit()
                }
            }
            .padding(.horizontal, 14).padding(.vertical, 10).frame(minHeight: 62)
        }
        .background(chosen ? Color.white.opacity(0.14) : Color.white.opacity(0.06))
        .clipShape(RoundedRectangle(cornerRadius: 17))
        .overlay(RoundedRectangle(cornerRadius: 17).stroke(chosen ? CinematicPaywallStyle.gold : .white.opacity(0.3), lineWidth: chosen ? 2 : 1))
        .foregroundStyle(.white)
        .contentShape(RoundedRectangle(cornerRadius: 17))
    }

    private var footer: some View {
        VStack(spacing: 5) {
            if let message = subscriptions.message {
                Text(message).font(.caption).foregroundStyle(.red.opacity(0.95)).multilineTextAlignment(.center)
                if subscriptions.options.isEmpty {
                    Button("Try again") { Task { await subscriptions.load() } }.frame(minHeight: 44)
                }
            }
            Button {
                guard let selected else { return }
                Task { if await subscriptions.purchase(selected) { finish() } }
            } label: {
                HStack {
                    if subscriptions.busy { ProgressView().tint(CinematicPaywallStyle.background) }
                    Text(selected?.trial == nil ? "Continue" : "Start my free trial")
                }
            }
            .buttonStyle(CinematicPaywallButtonStyle())
            .disabled(selected == nil || subscriptions.busy || subscriptions.loading)
            ViewThatFits(in: .horizontal) {
                HStack(spacing: 10) { legalLinks }
                VStack(spacing: 0) { legalLinks }
            }
            .font(.caption2).foregroundStyle(CinematicPaywallStyle.secondary)
        }
        .padding(.horizontal, 22).padding(.top, 8).padding(.bottom, 2)
        .frame(maxWidth: 520).frame(maxWidth: .infinity)
        .background(CinematicPaywallStyle.background)
        .buttonStyle(.plain)
    }

    @ViewBuilder private var legalLinks: some View {
        Button("Restore Purchases", action: restore).frame(minHeight: 44)
        Text("·").accessibilityHidden(true)
        Button("Terms") { legal(subscriptions.termsURL) }.frame(minHeight: 44)
        Text("·").accessibilityHidden(true)
        Button("Privacy") { legal(subscriptions.privacyURL) }.frame(minHeight: 44)
    }

    private func restore() { Task { if await subscriptions.restore() { finish() } } }
    private func legal(_ url: URL?) {
        if let url, url.scheme == "https" { openURL(url) } else { missingLegal = true }
    }
}

enum CinematicPaywallStyle {
    static let background = Color(red: 0.035, green: 0.035, blue: 0.035)
    static let gold = Color(red: 0.91, green: 0.66, blue: 0.28)
    static let secondary = Color.white.opacity(0.7)
}

struct CinematicPaywallButtonStyle: ButtonStyle {
    @Environment(\.isEnabled) private var enabled
    func makeBody(configuration: Configuration) -> some View {
        configuration.label.font(.headline).foregroundStyle(CinematicPaywallStyle.background)
            .frame(maxWidth: .infinity, minHeight: 56)
            .padding(.horizontal, 14).padding(.vertical, 2)
            .background(CinematicPaywallStyle.gold, in: RoundedRectangle(cornerRadius: 16))
            .opacity(enabled ? (configuration.isPressed ? 0.8 : 1) : 0.4)
            .scaleEffect(configuration.isPressed ? 0.985 : 1)
    }
}
