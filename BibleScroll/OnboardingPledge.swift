import SwiftUI

private struct PledgePoint: Codable {
    let x: Double
    let y: Double
}

private struct SignedPledge: Codable {
    let name: String
    let date: Date
    let strokes: [[PledgePoint]]
    let typedSignature: String?
}

struct OnboardingPledge: View {
    let back: () -> Void
    let next: () -> Void
    var requestsName = false
    @AppStorage(OnboardingPreferences.key) private var preferences = "{}"
    @AppStorage("onboarding.pledge.v1") private var signedData = Data()
    @State private var strokes: [[PledgePoint]] = []
    @State private var currentStroke: [PledgePoint] = []
    @State private var typing = false
    @State private var typedSignature = ""
    @State private var signedDate = Date()
    @State private var saveError = false

    private var name: String {
        let value = (OnboardingPreferences.decode(preferences)["name"] ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
        return value.isEmpty ? "Friend" : value
    }
    private var hasSignature: Bool {
        typing ? !typedSignature.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty : strokes.contains { $0.count >= 2 }
    }

    var body: some View {
        ScrollView {
            VStack(spacing: 26) {
                HStack {
                    Button(action: back) {
                        Image(systemName: "chevron.left").font(.system(size: 23, weight: .semibold))
                            .frame(width: 44, height: 44)
                    }.buttonStyle(.plain).accessibilityLabel("Back")
                    Spacer()
                }
                (
                    Text("Make your ").foregroundStyle(IntroductionStyle.ink)
                    + Text("commitment").foregroundStyle(IntroductionStyle.brown)
                )
                .modifier(IntroductionHeadline()).multilineTextAlignment(.center)
                .fixedSize(horizontal: false, vertical: true).padding(.top, 10)
                VStack(spacing: 12) {
                    Text("“Commit thy works unto the LORD, and thy thoughts shall be established.”")
                        .font(.system(.title3, design: .rounded).italic())
                        .foregroundStyle(.secondary).multilineTextAlignment(.center).lineSpacing(4)
                    Text("Proverbs 16:3 · KJV")
                        .font(.system(.subheadline, design: .rounded)).foregroundStyle(.secondary)
                }
                VStack(alignment: .leading, spacing: 20) {
                    Text("MY COMMITMENT")
                        .font(.system(.caption, design: .rounded).weight(.bold)).tracking(2)
                        .foregroundStyle(IntroductionStyle.brown)
                    if requestsName {
                        TextField("Your name (optional)", text: Binding(
                            get: { OnboardingPreferences.decode(preferences)["name"] ?? "" },
                            set: { value in
                                var answers = OnboardingPreferences.decode(preferences)
                                answers["name"] = String(value.replacingOccurrences(of: "\n", with: " ").prefix(50))
                                if let data = try? JSONEncoder().encode(answers), let json = String(data: data, encoding: .utf8) {
                                    preferences = json
                                    clearSignature()
                                }
                            }))
                            .textContentType(.givenName).textInputAutocapitalization(.words)
                            .autocorrectionDisabled()
                            .padding(16)
                            .background(IntroductionStyle.brown.opacity(0.05), in: RoundedRectangle(cornerRadius: 14))
                    }
                    (
                        Text("I, ") + Text(name).bold()
                        + Text(", will use Stillword to ")
                        + Text("put God first every day").bold()
                        + Text(", and ") + Text("read the Bible.").bold()
                    )
                    .font(.system(.title3, design: .rounded))
                    .lineSpacing(5).fixedSize(horizontal: false, vertical: true)
                    if typing {
                        TextField("Type your signature", text: $typedSignature)
                            .font(.custom("SnellRoundhand", size: 32, relativeTo: .title))
                            .textContentType(.name).autocorrectionDisabled()
                            .onChange(of: typedSignature) { _, value in
                                if value.count > 80 { typedSignature = String(value.prefix(80)) }
                            }
                            .padding(20).frame(minHeight: 150)
                            .background(IntroductionStyle.brown.opacity(0.05), in: RoundedRectangle(cornerRadius: 19))
                            .accessibilityLabel("Typed signature")
                    } else {
                        signaturePad
                    }
                    HStack(alignment: .firstTextBaseline) {
                        Text("Signature")
                        Spacer()
                        Text(signedDate.formatted(date: .abbreviated, time: .omitted))
                            .multilineTextAlignment(.trailing)
                    }.font(.system(.caption, design: .rounded)).foregroundStyle(.secondary)
                    HStack {
                        Button(typing ? "Draw signature instead" : "Type signature instead") { typing.toggle() }
                        Spacer()
                        Button("Clear") { clearSignature() }
                    }
                    .font(.system(.caption, design: .rounded).weight(.semibold))
                    .foregroundStyle(IntroductionStyle.brown).buttonStyle(.plain)
                    .frame(minHeight: 44)
                }
                .padding(22).frame(maxWidth: .infinity, alignment: .leading)
                .background(.white.opacity(0.55), in: RoundedRectangle(cornerRadius: 28))
                .overlay(RoundedRectangle(cornerRadius: 28).stroke(IntroductionStyle.brown.opacity(0.09)))
                .shadow(color: IntroductionStyle.brown.opacity(0.04), radius: 18, y: 8)
                if saveError {
                    Text("Your signature couldn’t be saved. Please try again.")
                        .font(.system(.footnote, design: .rounded)).foregroundStyle(.red)
                }
            }
            .padding(.horizontal, 24).padding(.bottom, 24)
            .frame(maxWidth: 520).frame(maxWidth: .infinity)
        }
        .scrollIndicators(.hidden)
        .safeAreaInset(edge: .bottom, spacing: 0) {
            Button(hasSignature ? "Continue" : "Sign above to continue", action: sign)
                .buttonStyle(IntroductionButtonStyle()).disabled(!hasSignature)
                .frame(maxWidth: 472).padding(.horizontal, 24).padding(.top, 14).padding(.bottom, 22)
                .frame(maxWidth: .infinity).background(IntroductionStyle.cream)
        }
        .foregroundStyle(IntroductionStyle.ink)
        .background(IntroductionStyle.cream.ignoresSafeArea()).preferredColorScheme(.light)
        .onAppear { restoreSignature() }
    }

    private var signaturePad: some View {
        GeometryReader { geometry in
            ZStack {
                RoundedRectangle(cornerRadius: 19).fill(IntroductionStyle.brown.opacity(0.05))
                if strokes.isEmpty && currentStroke.isEmpty {
                    Label("Sign here with your finger", systemImage: "signature")
                        .font(.system(.subheadline, design: .rounded)).foregroundStyle(.secondary)
                        .multilineTextAlignment(.center).padding(20).allowsHitTesting(false)
                }
                Canvas { context, size in
                    for points in strokes + [currentStroke] where !points.isEmpty {
                        var path = Path()
                        for (index, point) in points.enumerated() {
                            let position = CGPoint(x: point.x * size.width, y: point.y * size.height)
                            if index == 0 { path.move(to: position) } else { path.addLine(to: position) }
                        }
                        context.stroke(path, with: .color(IntroductionStyle.ink), style: StrokeStyle(lineWidth: 3, lineCap: .round, lineJoin: .round))
                    }
                }
                .contentShape(Rectangle())
                .gesture(DragGesture(minimumDistance: 0)
                    .onChanged { value in
                        guard geometry.size.width > 0, geometry.size.height > 0,
                              currentStroke.count < 2_000, strokes.count < 100,
                              strokes.reduce(0, { $0 + $1.count }) + currentStroke.count < 10_000 else { return }
                        currentStroke.append(PledgePoint(
                            x: min(1, max(0, value.location.x / geometry.size.width)),
                            y: min(1, max(0, value.location.y / geometry.size.height))))
                    }
                    .onEnded { _ in
                        if currentStroke.count >= 2 { strokes.append(currentStroke) }
                        currentStroke = []
                    })
            }
            .clipShape(RoundedRectangle(cornerRadius: 19))
            .accessibilityElement(children: .ignore)
            .accessibilityLabel("Signature drawing area. Alternatively, use Type signature instead below.")
        }
        .frame(height: 190)
    }

    private func clearSignature() {
        strokes = []; currentStroke = []; typedSignature = ""; signedData = Data()
        signedDate = .now
    }
    private func restoreSignature() {
        guard let value = try? JSONDecoder().decode(SignedPledge.self, from: signedData), value.name == name else {
            clearSignature()
            return
        }
        strokes = value.strokes
        typedSignature = value.typedSignature ?? ""
        typing = value.typedSignature != nil
        signedDate = value.date
    }
    private func sign() {
        guard hasSignature else { return }
        let record = SignedPledge(name: name, date: .now, strokes: typing ? [] : strokes,
                                  typedSignature: typing ? typedSignature.trimmingCharacters(in: .whitespacesAndNewlines) : nil)
        do { signedData = try JSONEncoder().encode(record); next() }
        catch { saveError = true }
    }
}
