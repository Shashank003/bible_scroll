import SwiftUI
import Combine

@main
struct BibleScrollApp: App {
    @UIApplicationDelegateAdaptor(AppOrientationDelegate.self) private var orientationDelegate
    var body: some Scene {
        WindowGroup {
            AppEntryView()
        }
    }
}

private struct AppEntryView: View {
    @StateObject private var subscriptions = SubscriptionStore()
    @ObservedObject private var stillmode = StillmodeStore.shared
    @State private var showingStillmode = false
    @State private var openStillmodeTab = false
    @Environment(\.scenePhase) private var scenePhase
    @AppStorage("onboarding.reconnect.completed") private var completed = false
    @State private var launching = true
    @State private var widgetVerseID: String?
    @AppStorage("app.theme") private var theme = "system"
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        Group {
            if (launching && (completed || !OnboardingPresentation.useShortsFlow)) || (completed && !subscriptions.bootstrapped) {
                AppLoadingView()
            } else if completed {
                if subscriptions.grantsAccess {
                    AppTabs(widgetVerseID: $widgetVerseID, openStillmode: $openStillmodeTab)
                } else {
                    PaywallView(back: { completed = false }, finish: { completed = true })
                }
            } else {
                OnboardingView { completed = true }
            }
        }
        .environmentObject(subscriptions)
        .overlay(alignment: .topTrailing) {
            // Keep active restrictions manageable at the subscription gate,
            // without placing a floating control over onboarding pages.
            if stillmode.enabled && completed && !subscriptions.grantsAccess {
                Button { showingStillmode = true } label: {
                    Label("Stillmode", systemImage: "leaf")
                        .font(.caption.weight(.semibold)).padding(12)
                        .background(AppStyle.surface, in: Capsule())
                }.padding().tint(AppStyle.bronze)
            }
        }
        .sheet(isPresented: $showingStillmode) { NavigationStack { StillmodeView(showsCloseButton: true) } }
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
        .task { refreshStillmode() }
        .onReceive(Timer.publish(every: 60, on: .main, in: .common).autoconnect()) { _ in
            if stillmode.enabled { stillmode.refresh() }
        }
        .onReceive(NotificationCenter.default.publisher(for: .NSCalendarDayChanged)) { _ in stillmode.refresh() }
        .onReceive(NotificationCenter.default.publisher(for: .NSSystemTimeZoneDidChange)) { _ in stillmode.refresh() }
        .onChange(of: scenePhase) { _, phase in
            if phase == .active {
                refreshStillmode()
                Task { await subscriptions.refreshAccess() }
            }
        }
        .task {
            guard launching else { return }
            do { try await Task.sleep(for: .milliseconds(650)) }
            catch { return }
            withAnimation(.easeOut(duration: reduceMotion ? 0 : 0.25)) { launching = false }
        }
    }

    private func refreshStillmode() {
        stillmode.refresh()
        if StillmodeState.defaults?.bool(forKey: "openStillmode") == true {
            StillmodeState.defaults?.removeObject(forKey: "openStillmode")
            if completed && subscriptions.grantsAccess {
                openStillmodeTab = true
            } else {
                showingStillmode = true
            }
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
