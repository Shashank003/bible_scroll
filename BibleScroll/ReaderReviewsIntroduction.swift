import SwiftUI

struct ReaderReviewsIntroduction: View {
    let back: () -> Void
    let next: () -> Void
    @State private var selectedReview = ""

    var body: some View {
        GeometryReader { area in
            let cardWidth = min(440, max(1, area.size.width - 48))
            ScrollView {
                VStack(spacing: 0) {
                    HStack {
                        Button(action: back) {
                            Image(systemName: "chevron.left")
                                .font(.system(size: 23, weight: .semibold))
                                .foregroundStyle(IntroductionStyle.ink.opacity(0.5))
                                .frame(width: 44, height: 44)
                                .contentShape(Rectangle())
                        }
                        .buttonStyle(.plain).accessibilityLabel("Back")
                        Spacer()
                    }.padding(.horizontal, 24)

                    Spacer(minLength: 30)
                    (
                        Text("Read the Bible\nevery day with\n")
                            .foregroundStyle(IntroductionStyle.ink)
                        + Text("Stillword").foregroundStyle(IntroductionStyle.brown)
                    )
                    .modifier(IntroductionHeadline())
                    .multilineTextAlignment(.center).lineSpacing(6)
                    .fixedSize(horizontal: false, vertical: true)
                    .padding(.horizontal, 28)

                    award.padding(.vertical, 32)

                    if !ReaderReview.published.isEmpty {
                        ScrollView(.horizontal) {
                            HStack(alignment: .top, spacing: 16) {
                                ForEach(ReaderReview.published) { review in
                                    reviewCard(review).frame(width: cardWidth).id(review.id)
                                }
                            }
                            .scrollTargetLayout()
                            .padding(.horizontal, max(24, (area.size.width - cardWidth) / 2))
                            .padding(.vertical, 14)
                        }
                        .scrollIndicators(.hidden)
                        .scrollTargetBehavior(.viewAligned)
                        .scrollPosition(id: Binding<String?>(
                            get: { selectedReview.isEmpty ? nil : selectedReview },
                            set: { selectedReview = $0 ?? "" }))
                        HStack(spacing: 6) {
                            ForEach(ReaderReview.published) { review in
                                let active = review.id == (selectedReview.isEmpty ? ReaderReview.published.first?.id : selectedReview)
                                Capsule().fill(IntroductionStyle.brown.opacity(active ? 1 : 0.18))
                                    .frame(width: active ? 18 : 5, height: 5)
                            }
                        }
                        .padding(.top, 7).accessibilityHidden(true)
                    }
                    Spacer(minLength: 28)
                }
                .frame(minHeight: area.size.height)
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
                .background(IntroductionStyle.cream)
        }
        .background(IntroductionStyle.cream.ignoresSafeArea())
        .preferredColorScheme(.light)
    }

    private var award: some View {
        HStack(spacing: 8) {
            Image(systemName: "laurel.leading")
                .font(.system(size: 66, weight: .regular))
                .accessibilityHidden(true)
            VStack(spacing: 8) {
                Text("#1").font(.system(.largeTitle, design: .rounded).weight(.bold))
                    .foregroundStyle(IntroductionStyle.brown)
                Text("Christian App of 2027")
                    .font(.system(.title3, design: .rounded).weight(.bold))
                    .multilineTextAlignment(.center).fixedSize(horizontal: false, vertical: true)
                HStack(spacing: 7) {
                    ForEach(0..<5) { _ in Image(systemName: "star.fill") }
                }
                .font(.system(size: 18, weight: .semibold))
                .foregroundStyle(Color(red: 0.81, green: 0.44, blue: 0.08))
                .accessibilityHidden(true)
            }
            Image(systemName: "laurel.trailing")
                .font(.system(size: 66, weight: .regular))
                .accessibilityHidden(true)
        }
        .foregroundStyle(IntroductionStyle.ink)
        .padding(.horizontal, 24).frame(maxWidth: 460)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel("Number 1 Christian App of 2027")
    }

    private func reviewCard(_ review: ReaderReview) -> some View {
        VStack(alignment: .leading, spacing: 16) {
            HStack {
                Image(systemName: "quote.opening")
                    .font(.system(size: 22, weight: .bold))
                    .foregroundStyle(IntroductionStyle.brown)
                    .accessibilityHidden(true)
                Spacer()
                Text(review.displayName)
                    .font(.system(.subheadline, design: .rounded).weight(.semibold))
                    .foregroundStyle(IntroductionStyle.ink.opacity(0.6))
            }
            Text(review.quote)
                .font(.system(.body, design: .rounded))
                .foregroundStyle(IntroductionStyle.ink)
                .lineSpacing(5).fixedSize(horizontal: false, vertical: true)
        }
        .padding(24).frame(maxWidth: .infinity, minHeight: 190, alignment: .topLeading)
        .background(.white, in: RoundedRectangle(cornerRadius: 28))
        .shadow(color: IntroductionStyle.brown.opacity(0.08), radius: 12, x: 0, y: 8)
        .accessibilityElement(children: .combine)
    }
}
