import SwiftUI

@main
struct BibleScrollApp: App {
    var body: some Scene {
        WindowGroup {
            AppEntryView()
        }
    }
}

private struct AppEntryView: View {
    @StateObject private var subscriptions = SubscriptionStore()
    @Environment(\.scenePhase) private var scenePhase
    @AppStorage("onboarding.reconnect.completed") private var completed = false
    @State private var launching = true
    @State private var widgetVerseID: String?
    @AppStorage("app.theme") private var theme = "system"
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        Group {
            if launching || (completed && !subscriptions.bootstrapped) {
                AppLoadingView()
            } else if completed {
                if subscriptions.grantsAccess {
                    AppTabs(widgetVerseID: $widgetVerseID)
                } else {
                    PaywallView(back: { completed = false }, finish: { completed = true })
                }
            } else {
                OnboardingView { completed = true }
            }
        }
        .environmentObject(subscriptions)
        .onOpenURL { url in
            guard url.scheme?.lowercased() == "stillword", url.host?.lowercased() == "verse",
                  url.user == nil, url.password == nil, url.port == nil,
                  url.query == nil, url.fragment == nil else { return }
            let components = url.pathComponents.filter { $0 != "/" }
            guard components.count == 1,
                  components[0].range(of: "^[A-Z0-9]{3}\\.[1-9][0-9]{0,2}\\.[1-9][0-9]{0,2}$",
                                      options: .regularExpression) != nil else { return }
            // Retain the destination while loading, onboarding, or subscribing.
            // AppTabs verifies it against the loaded Bible before navigating.
            widgetVerseID = components[0]
        }
        .preferredColorScheme(theme == "light" ? .light : theme == "dark" ? .dark : nil)
        .task { await subscriptions.load() }
        .onChange(of: scenePhase) { _, phase in
            if phase == .active { Task { await subscriptions.refreshAccess() } }
        }
        .task {
            guard launching else { return }
            do { try await Task.sleep(for: .milliseconds(650)) }
            catch { return }
            withAnimation(.easeOut(duration: reduceMotion ? 0 : 0.25)) { launching = false }
        }
    }
}

private struct AppLoadingView: View {
    var body: some View {
        VStack(spacing: 28) {
            Image("AppLogo").resizable().scaledToFit().frame(width: 96, height: 96)
                .accessibilityHidden(true)
            ProgressView().controlSize(.small).tint(AppStyle.bronze)
                .accessibilityLabel("Opening your Bible")
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(AppStyle.canvas.ignoresSafeArea())
    }
}
