import SwiftUI

/// An explanation only: Screen Time authorization and app selection remain
/// explicit actions in Stillmode after onboarding.
struct StillmodeIntroduction: View {
    let back: () -> Void
    let next: () -> Void
    @ScaledMetric(relativeTo: .largeTitle) private var headlineSize = 32
    private let cream = IntroductionStyle.cream
    private let brown = IntroductionStyle.brown
    private let ink = IntroductionStyle.ink

    var body: some View {
        GeometryReader { geometry in
            ScrollView {
                VStack(spacing: 0) {
                    HStack {
                        Button(action: back) {
                            Image(systemName: "chevron.left")
                                .font(.system(size: 23, weight: .semibold))
                                .foregroundStyle(ink.opacity(0.5))
                                .frame(width: 44, height: 44)
                                .contentShape(Rectangle())
                        }.buttonStyle(.plain).accessibilityLabel("Back")
                        Spacer()
                    }
                    Spacer(minLength: 40)
                    VStack(spacing: 34) {
                        (
                            Text("Stillmode").foregroundStyle(ink)
                            + Text("™")
                                .font(.system(size: headlineSize * 0.42, weight: .semibold, design: .rounded))
                                .baselineOffset(headlineSize * 0.35)
                                .foregroundStyle(ink)
                            + Text(" can block\n").foregroundStyle(ink)
                            + Text("distracting apps").foregroundStyle(brown)
                            + Text(" until").foregroundStyle(ink)
                        )
                        .font(.system(size: headlineSize, weight: .bold, design: .rounded))
                        .multilineTextAlignment(.center).lineSpacing(5)
                        .fixedSize(horizontal: false, vertical: true)

                        HStack(alignment: .top, spacing: 12) {
                            appIcon("Instagram", kind: .instagram)
                            appIcon("Facebook", kind: .facebook)
                            appIcon("TikTok", kind: .tiktok)
                            appIcon("LinkedIn", kind: .linkedin)
                        }
                        .padding(.horizontal, 2)

                        (
                            Text("you ").foregroundStyle(ink)
                            + Text("read the Bible").foregroundStyle(brown)
                            + Text("\neveryday.").foregroundStyle(ink)
                        )
                        .font(.system(size: headlineSize, weight: .bold, design: .rounded))
                        .multilineTextAlignment(.center).lineSpacing(8)
                        .fixedSize(horizontal: false, vertical: true)
                    }
                    Spacer(minLength: 52)
                }
                .padding(.horizontal, 24)
                .frame(maxWidth: 520)
                .frame(minHeight: geometry.size.height, alignment: .top)
                .frame(maxWidth: .infinity)
            }
            .scrollIndicators(.hidden)
        }
        .safeAreaInset(edge: .bottom, spacing: 0) {
            Button("Continue", action: next)
            .buttonStyle(IntroductionButtonStyle())
            .frame(maxWidth: 472)
            .padding(.horizontal, 24).padding(.top, 14).padding(.bottom, 22)
            .frame(maxWidth: .infinity)
            .background(cream)
        }
        .background(cream.ignoresSafeArea())
        .preferredColorScheme(.light)
    }

    private func appIcon(_ name: String, kind: LockedSocialIcon.Kind) -> some View {
        VStack(spacing: 12) {
            LockedSocialIcon(kind: kind)
                .aspectRatio(1, contentMode: .fit)
                .frame(maxWidth: 78)
            Text(name)
                .font(.system(.caption, design: .rounded).weight(.semibold))
                .foregroundStyle(ink.opacity(0.6))
                .lineLimit(1).minimumScaleFactor(0.7)
        }
        .frame(maxWidth: .infinity)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("\(name), locked")
    }
}

/// Code-drawn social app illustrations with an independent foreground lock.
/// No dependency on external icon downloads or icon fonts.
private struct LockedSocialIcon: View {
    enum Kind { case instagram, facebook, tiktok, linkedin }
    let kind: Kind

    var body: some View {
        GeometryReader { geometry in
            let side = geometry.size.width
            let radius = side * 0.25
            ZStack {
                RoundedRectangle(cornerRadius: radius, style: .continuous)
                    .fill(background)
                mark(side: side)
                RoundedRectangle(cornerRadius: radius, style: .continuous)
                    .fill(.black.opacity(0.28))
                Image(systemName: "lock.fill")
                    .font(.system(size: side * 0.33, weight: .semibold))
                    .foregroundStyle(.white)
                    .shadow(color: .black.opacity(0.4), radius: 3, y: 2)
            }
            .overlay(RoundedRectangle(cornerRadius: radius).stroke(.white.opacity(0.4), lineWidth: 1))
            .shadow(color: .black.opacity(0.16), radius: 9, x: 0, y: 7)
        }
    }

    private var background: LinearGradient {
        let colors: [Color]
        switch kind {
        case .instagram: colors = [Color(red: 0.35, green: 0.15, blue: 0.68), .purple, Color(red: 0.90, green: 0.32, blue: 0.26), Color(red: 0.98, green: 0.75, blue: 0.30)]
        case .facebook: colors = [Color(red: 0.18, green: 0.35, blue: 0.65), Color(red: 0.12, green: 0.27, blue: 0.53)]
        case .tiktok: colors = [.black, Color(white: 0.08)]
        case .linkedin: colors = [Color(red: 0.15, green: 0.43, blue: 0.64), Color(red: 0.13, green: 0.29, blue: 0.43)]
        }
        return LinearGradient(colors: colors, startPoint: .topLeading, endPoint: .bottomTrailing)
    }

    @ViewBuilder private func mark(side: CGFloat) -> some View {
        switch kind {
        case .instagram:
            ZStack(alignment: .topTrailing) {
                RoundedRectangle(cornerRadius: side * 0.18).stroke(.white.opacity(0.85), lineWidth: side * 0.055)
                Circle().stroke(.white.opacity(0.85), lineWidth: side * 0.055).padding(side * 0.15)
                Circle().fill(.white.opacity(0.85)).frame(width: side * 0.09, height: side * 0.09).padding(side * 0.09)
            }.padding(side * 0.16)
        case .facebook:
            Text("f").font(.system(size: side * 1.05, weight: .bold, design: .rounded))
                .foregroundStyle(.white.opacity(0.85)).offset(x: side * 0.035, y: side * 0.14)
                .frame(width: side, height: side).clipped()
        case .tiktok:
            ZStack {
                Image(systemName: "music.note").foregroundStyle(.cyan).offset(x: -side * 0.035)
                Image(systemName: "music.note").foregroundStyle(.pink).offset(x: side * 0.035, y: side * 0.02)
                Image(systemName: "music.note").foregroundStyle(.white.opacity(0.85))
            }.font(.system(size: side * 0.70, weight: .bold))
        case .linkedin:
            Text("in").font(.system(size: side * 0.68, weight: .bold))
                .tracking(-side * 0.04).foregroundStyle(.white.opacity(0.85))
        }
    }
}
