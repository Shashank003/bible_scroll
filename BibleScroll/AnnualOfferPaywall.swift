import SwiftUI

struct AnnualOfferPaywall: View {
    let option: SubscriptionOption?
    let busy: Bool
    let discountPercent: Int?
    let regularPrice: String?
    let close: () -> Void
    let claim: () -> Void
    let restore: () -> Void
    let terms: () -> Void
    let privacy: () -> Void

    var body: some View {
        GeometryReader { area in
            ScrollView {
                VStack(spacing: 26) {
                    HStack {
                        Button(action: close) {
                            Image(systemName: "xmark").frame(width: 44, height: 44)
                                .background(.white.opacity(0.08), in: Circle())
                        }
                        .accessibilityLabel("Back to subscription options")
                        Spacer()
                    }
                    .padding(.top, 8)
                    ZStack {
                        Circle().fill(CinematicPaywallStyle.gold.opacity(0.25))
                            .frame(width: 130, height: 130).blur(radius: 35)
                        Image(systemName: "bird.fill")
                            .font(.system(size: 78, weight: .light))
                            .foregroundStyle(.white)
                            .rotationEffect(.degrees(-12))
                            .shadow(color: CinematicPaywallStyle.gold.opacity(0.5), radius: 20)
                    }
                    .frame(height: area.size.height < 700 ? 100 : 150)
                    .accessibilityHidden(true)
                    VStack(spacing: 16) {
                        Text("Make room for faith,\nat a special price.")
                            .font(.system(.title, design: .rounded).bold())
                            .foregroundStyle(CinematicPaywallStyle.gold)
                        Text("Keep growing in the Word with annual access to Stillword.")
                            .font(.body).foregroundStyle(.white.opacity(0.85))
                    }
                    .multilineTextAlignment(.center).fixedSize(horizontal: false, vertical: true)
                    if let option {
                        VStack(spacing: 14) {
                            HStack(spacing: 8) {
                                if let discountPercent {
                                    Text("SAVE \(discountPercent)%").font(.caption.weight(.bold))
                                }
                                Text("Special price").font(.caption.weight(.semibold))
                            }
                            .padding(.horizontal, 16).padding(.vertical, 9)
                            .foregroundStyle(CinematicPaywallStyle.gold)
                            .background(CinematicPaywallStyle.gold.opacity(0.15), in: Capsule())
                            Text("Annual access").font(.subheadline).foregroundStyle(.white.opacity(0.75))
                            if discountPercent != nil, let regularPrice {
                                Text("\(regularPrice) / \(option.period)")
                                    .font(.subheadline).strikethrough().foregroundStyle(.white.opacity(0.55))
                            }
                            Text(option.product.localizedPricePerWeek.map { "\($0)/week" } ?? "\(option.price)/\(option.period)")
                                .font(.system(.largeTitle, design: .rounded).bold())
                                .multilineTextAlignment(.center).fixedSize(horizontal: false, vertical: true)
                            Text("(billed yearly at \(option.price))")
                                .font(.caption).foregroundStyle(.white.opacity(0.7))
                                .multilineTextAlignment(.center)
                        }
                        .padding(24).frame(maxWidth: .infinity)
                        .background(.white.opacity(0.06), in: RoundedRectangle(cornerRadius: 24))
                        .overlay(RoundedRectangle(cornerRadius: 24).stroke(.white.opacity(0.13)))
                    } else {
                        Text("This offer isn’t available right now.")
                            .font(.subheadline).multilineTextAlignment(.center)
                    }
                    Spacer(minLength: 8)
                    VStack(spacing: 12) {
                        Button(action: claim) {
                            HStack {
                                if busy { ProgressView().tint(.black) }
                                Text("Start watching")
                            }
                        }
                        .buttonStyle(CinematicPaywallButtonStyle()).disabled(option == nil || busy)
                        ViewThatFits(in: .horizontal) {
                            HStack(spacing: 18) { links }
                            VStack(spacing: 0) { links }
                        }
                        .font(.caption2).foregroundStyle(.white.opacity(0.7))
                    }
                }
                .padding(.horizontal, 24).padding(.bottom, 12)
                .frame(maxWidth: 520).frame(minHeight: area.size.height)
                .frame(maxWidth: .infinity)
            }
            .scrollIndicators(.hidden)
        }
        .foregroundStyle(.white).buttonStyle(.plain)
        .background(LinearGradient(colors: [Color(red: 0.045, green: 0.13, blue: 0.18),
                                           Color(red: 0.12, green: 0.32, blue: 0.44),
                                           Color(red: 0.25, green: 0.48, blue: 0.62)],
                                   startPoint: .top, endPoint: .bottom).ignoresSafeArea())
        .preferredColorScheme(.dark)
    }

    @ViewBuilder private var links: some View {
        Button("Restore Purchases", action: restore).frame(minHeight: 44).disabled(busy)
        Button("Terms", action: terms).frame(minHeight: 44)
        Button("Privacy", action: privacy).frame(minHeight: 44)
    }
}
