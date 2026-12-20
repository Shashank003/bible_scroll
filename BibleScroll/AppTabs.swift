import SwiftUI

struct AppTabs: View {
    @Binding private var widgetVerseID: String?
    @Binding private var openStillmode: Bool
    @State private var selectedTab = 0
    @State private var visitedTabs: Set<Int> = [0]
    @State private var currentDate = Date()
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @Namespace private var tabSelection
    @AppStorage("bible.translation") private var translationID = "KJV"
    @State private var requestedVerseID: String?
    @Environment(\.scenePhase) private var scenePhase
    @State private var library: BibleLibrary?
    @State private var loadFailed = false
    @StateObject private var bookmarks = SavedVersesStore()
    @StateObject private var interactions = VerseInteractions()
    @StateObject private var readingProgress = ReadingProgress()
    @StateObject private var activity = ReadingActivity()
    @StateObject private var devotionals = DevotionalStore()
    @StateObject private var plans = ReadingPlanStore()

    init(widgetVerseID: Binding<String?> = .constant(nil), openStillmode: Binding<Bool> = .constant(false)) {
        _widgetVerseID = widgetVerseID
        _openStillmode = openStillmode
    }

    var body: some View {
        Group {
            if let library {
                // The custom capsule below is the only tab bar. Keeping a native
                // TabView underneath it can reveal a second bar on navigation changes.
                ZStack {
                    if visitedTabs.contains(0) || selectedTab == 0 {
                        HomeView(library: library, openReader: { reference in
                            requestedVerseID = reference
                            selectedTab = 1
                        }, openDailyReading: { selectedTab = 3 })
                        .tabVisibility(selectedTab == 0)
                    }
                    if visitedTabs.contains(2) || selectedTab == 2 {
                        ShortsView(isActive: selectedTab == 2)
                            .tabVisibility(selectedTab == 2)
                    }
                    if visitedTabs.contains(3) || selectedTab == 3 {
                        DailyReadingView(library: library)
                            .tabVisibility(selectedTab == 3)
                    }
                    if visitedTabs.contains(4) || selectedTab == 4 {
                        NavigationStack { StillmodeView() }
                            .tabVisibility(selectedTab == 4)
                    }
                    if visitedTabs.contains(1) || selectedTab == 1 {
                        BibleReaderView(library: library, requestedVerseID: $requestedVerseID)
                            .id(library.translationID)
                            .tabVisibility(selectedTab == 1)
                    }
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .safeAreaInset(edge: .bottom, spacing: 0) {
                    compactTabBar
                }
            } else if loadFailed {
                ContentUnavailableView("Unable to open the Bible", systemImage: "book.closed",
                    description: Text("The bundled text could not be loaded. Please rebuild or reinstall the app."))
            } else {
                ProgressView("Opening your Bible…")
            }
        }
        .environmentObject(bookmarks)
        .environmentObject(interactions)
        .environmentObject(readingProgress)
        .environmentObject(activity)
        .environmentObject(devotionals)
        .environmentObject(plans)
        .onChange(of: scenePhase) { _, phase in
            if phase == .active {
                currentDate = .now
                activity.recordOpen()
            }
        }
        .onReceive(NotificationCenter.default.publisher(for: .NSCalendarDayChanged)) { _ in
            currentDate = .now
            if scenePhase == .active { activity.recordOpen() }
        }
        .onReceive(NotificationCenter.default.publisher(for: .NSSystemTimeZoneDidChange)) { _ in
            currentDate = .now
        }
        .tint(AppStyle.bronze)
        .onAppear { routeStillmode() }
        .onChange(of: selectedTab) { _, tab in visitedTabs.insert(tab) }
        .onChange(of: openStillmode) { _, _ in routeStillmode() }
        .onChange(of: widgetVerseID) { _, _ in openWidgetVerse() }
        .task(id: translationID) {
            activity.recordOpen()
            let selectedTranslation = translationID
            do {
                let loaded = try await Task.detached(priority: .userInitiated) { try BibleLibrary(translationID: selectedTranslation) }.value
                guard !Task.isCancelled else { return }
                plans.load(from: loaded)
                library = loaded
                openWidgetVerse()
            } catch { loadFailed = true }
        }
    }

    private var compactTabBar: some View {
        HStack(spacing: 3) {
            tabButton("Home", icon: "house", selectedIcon: "house.fill", tag: 0)
            tabButton("Shorts", icon: "play.rectangle", selectedIcon: "play.rectangle.fill", tag: 2)
            tabButton("Daily Reading", icon: "sun.max", selectedIcon: "sun.max.fill", tag: 3,
                      pending: plans.hasPendingReading(on: currentDate))
            tabButton("Stillmode", icon: "leaf", selectedIcon: "leaf.fill", tag: 4)
            tabButton("The Bible", icon: "book", selectedIcon: "book.fill", tag: 1)
        }
        .padding(5)
        .background(.ultraThinMaterial, in: Capsule())
        .overlay(Capsule().stroke(AppStyle.border, lineWidth: 1))
        .shadow(color: AppStyle.shadow, radius: 14, x: 0, y: 5)
        .frame(maxWidth: 480)
        .padding(.horizontal, 12)
        .padding(.top, 6).padding(.bottom, 5)
    }

    private func tabButton(_ title: String, icon: String, selectedIcon: String,
                           tag: Int, pending: Bool = false) -> some View {
        let selected = selectedTab == tag
        return Button {
            withAnimation(reduceMotion ? nil : .easeInOut(duration: 0.2)) {
                selectedTab = tag
            }
        } label: {
            VStack(spacing: 4) {
                Image(systemName: selected ? selectedIcon : icon)
                    .font(.system(size: 20, weight: .regular, design: .rounded))
                    .frame(height: 23)
                    .overlay(alignment: .bottom) {
                        if pending {
                            Capsule().fill(AppStyle.bronze)
                                .frame(width: 12, height: 3)
                                .offset(y: 4)
                        }
                    }
                Text(title)
                    .font(.caption2.weight(selected ? .semibold : .medium))
                    .lineLimit(1)
                    .minimumScaleFactor(0.8)
            }
            .foregroundStyle(selected ? AppStyle.bronze : AppStyle.ink.opacity(0.6))
            .frame(maxWidth: .infinity, minHeight: 52)
            .contentShape(Capsule())
            .background {
                if selected {
                    Capsule().fill(AppStyle.soft)
                        .matchedGeometryEffect(id: "selected-tab", in: tabSelection)
                }
            }
        }
        .buttonStyle(.plain)
        .accessibilityLabel(title)
        .accessibilityValue(pending ? "Today’s reading is waiting" : "")
        .accessibilityAddTraits(selected ? .isSelected : [])
    }

    private func openWidgetVerse() {
        guard let library, let reference = widgetVerseID else { return }
        defer { widgetVerseID = nil }
        guard library.indexByID[reference] != nil else { return }
        requestedVerseID = reference
        selectedTab = 1
    }

    private func routeStillmode() {
        guard openStillmode else { return }
        selectedTab = 4
        openStillmode = false
    }
}

private extension View {
    /// Retain each visited screen’s position while excluding inactive screens
    /// from touch handling and VoiceOver.
    func tabVisibility(_ visible: Bool) -> some View {
        self
            .opacity(visible ? 1 : 0)
            .allowsHitTesting(visible)
            .accessibilityHidden(!visible)
    }
}
