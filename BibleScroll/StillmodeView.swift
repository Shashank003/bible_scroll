import SwiftUI
import FamilyControls
import UIKit

struct StillmodeView: View {
    var showsCloseButton = false
    @ObservedObject private var mode = StillmodeStore.shared
    @Environment(\.dismiss) private var dismiss
    @Environment(\.scenePhase) private var phase
    @Environment(\.openURL) private var openURL
    @State private var attemptedConnection = false
    @State private var selection = StillmodeState.selection
    @State private var reset = Calendar.current.date(from: DateComponents(hour: StillmodeState.hour, minute: StillmodeState.minute)) ?? .now
    @State private var picking = false
    @State private var praying = false

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 24) {
                VStack(spacing: 16) {
                    Image(systemName: "leaf.fill").font(.system(size: 38)).foregroundStyle(AppStyle.bronze)
                        .frame(width: 90, height: 90).background(AppStyle.soft, in: Circle())
                    Text("A little stillness first.").font(.system(.largeTitle, design: .serif))
                    Text("Let your daily prayer come before your daily scroll.")
                        .foregroundStyle(.secondary).multilineTextAlignment(.center)
                }.frame(maxWidth: .infinity).padding(.vertical, 16)

                if mode.enabled {
                    Label(mode.completed ? "Prayer complete · apps unlocked" : "Your daily prayer is waiting",
                          systemImage: mode.completed ? "checkmark.circle.fill" : "sun.horizon")
                        .foregroundStyle(mode.completed ? Color.green : AppStyle.bronze)
                    action(mode.completed ? "Pray again" : "Begin today’s prayer") { praying = true }
                }

                if !mode.authorized {
                    VStack(alignment: .leading, spacing: 16) {
                        Label("Screen Time access", systemImage: "hourglass")
                            .font(.title3.weight(.semibold))
                        Text("Stillmode uses Screen Time to pause the apps you choose until you finish your daily prayer. Screen Time access is needed only for this optional feature. You can use the rest of Stillword without it.")
                            .font(.subheadline).foregroundStyle(.secondary)
                            .fixedSize(horizontal: false, vertical: true)
                        action(mode.busy ? "Continuing…" : "Continue") {
                            Task {
                                await mode.authorize()
                                attemptedConnection = true
                            }
                        }.disabled(mode.busy)
                        if attemptedConnection && !mode.busy {
                            Text("Screen Time isn’t connected. Stillmode will remain off. You can continue using the other tabs or review your settings.")
                                .font(.footnote).foregroundStyle(.secondary)
                            Button("Open Settings") {
                                if let url = URL(string: UIApplication.openSettingsURLString) { openURL(url) }
                            }
                            .font(.subheadline.weight(.medium))
                            .frame(minHeight: 44)
                        }
                    }
                    .padding(22)
                    .background(AppStyle.surface, in: RoundedRectangle(cornerRadius: 24))
                }

                VStack(alignment: .leading, spacing: 18) {
                    Text("Your daily rhythm").font(.system(.title2, design: .serif))
                    Button { picking = true } label: {
                        HStack {
                            Label("Choose distracting apps", systemImage: "apps.iphone")
                            Spacer()
                            Text("\(selection.applicationTokens.count)").monospacedDigit()
                        }.frame(minHeight: 48)
                    }.disabled(!mode.authorized)
                    Text("Expand categories to select individual apps. Leave Stillword unselected so you can always return to pray.")
                        .font(.caption).foregroundStyle(.secondary)
                    DatePicker("Daily reset", selection: $reset, displayedComponents: .hourAndMinute)
                    Text("At this time each day, your chosen apps pause until you finish a prayer in Stillword. Turning Stillmode on may pause them immediately. You can turn it off at any time.")
                        .font(.footnote).foregroundStyle(.secondary)
                    action(mode.enabled ? "Save changes" : "Enable Stillmode") { mode.enable(selection: selection, reset: reset) }
                        .disabled(!mode.authorized || selection.applicationTokens.isEmpty || mode.busy)
                    if mode.enabled {
                        Button { mode.disable() } label: {
                            Label("Turn off Stillmode", systemImage: "power")
                                .font(.system(.subheadline, design: .rounded).weight(.semibold))
                                .foregroundStyle(AppStyle.bronze)
                                .frame(maxWidth: .infinity, minHeight: 52)
                                .background(AppStyle.soft.opacity(0.45), in: Capsule())
                                .overlay(Capsule().stroke(AppStyle.border, lineWidth: 1))
                                .contentShape(Capsule())
                        }
                        .buttonStyle(.plain)
                        .accessibilityHint("Unblocks your selected apps and stops the daily Stillmode schedule")
                    }
                }.padding(22).background(AppStyle.surface, in: RoundedRectangle(cornerRadius: 24))
                Text("Screen Time access is optional. App choices and prayer completion stay on this device. Existing Apple Screen Time limits remain separate.")
                    .font(.footnote).foregroundStyle(.secondary)
            }.padding(22)
        }
        .background(AppStyle.canvas).foregroundStyle(AppStyle.ink)
        .navigationTitle("Stillmode").navigationBarTitleDisplayMode(.inline)
        .toolbar {
            if showsCloseButton {
                ToolbarItem(placement: .confirmationAction) { Button("Done") { dismiss() } }
            }
        }
        .familyActivityPicker(isPresented: $picking, selection: $selection)
        .fullScreenCover(isPresented: $praying) { StillmodePrayerView() }
        .alert("Stillmode", isPresented: Binding(get: { mode.message != nil }, set: { if !$0 { mode.message = nil } })) {
            Button("OK") { mode.message = nil }
        } message: { Text(mode.message ?? "") }
        .onAppear { mode.refresh() }
        .onChange(of: phase) { _, value in if value == .active { mode.refresh() } }
    }

    private func action(_ title: String, perform: @escaping () -> Void) -> some View {
        Button(action: perform) {
            Text(title).font(.headline).frame(maxWidth: .infinity).padding(.vertical, 17)
                .foregroundStyle(.white).background(AppStyle.button, in: Capsule())
        }.buttonStyle(.plain)
    }
}

private struct StillmodePrayerView: View {
    @Environment(\.dismiss) private var dismiss
    @State private var step = 0
    @State private var finished = false
    @State private var prayerDay: Date
    @State private var prayer: StillmodePrayer
    @State private var dayChanged = false

    init() {
        let start = StillmodeState.periodStart()
        _prayerDay = State(initialValue: start)
        _prayer = State(initialValue: StillmodePrayers.prayer(forPeriodStarting: start))
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 30) {
                    Image(systemName: finished ? "checkmark.seal.fill" : "sun.horizon.fill")
                        .font(.system(size: 44)).foregroundStyle(finished ? Color.green : AppStyle.bronze)
                        .padding(24).background(AppStyle.soft, in: Circle())
                    Text(prayer.theme)
                        .font(.caption.weight(.semibold)).tracking(0.5)
                        .foregroundStyle(AppStyle.bronze)
                        .padding(.horizontal, 16).padding(.vertical, 9)
                        .background(AppStyle.soft, in: Capsule())
                    Text(finished ? "Carry this peace with you." : step == 0 ? "Be still." : step == 1 ? "Make room for prayer." : "A moment of your own.")
                        .font(.system(.largeTitle, design: .serif)).multilineTextAlignment(.center)
                    if dayChanged {
                        Text("A new prayer day has begun. Here is your prayer for today.")
                            .font(.footnote).foregroundStyle(.secondary).multilineTextAlignment(.center)
                    }
                    Text(content).font(.system(.title2, design: .serif)).lineSpacing(9)
                        .multilineTextAlignment(.center).fixedSize(horizontal: false, vertical: true)
                    Button {
                        if finished { dismiss(); return }
                        let currentDay = StillmodeState.periodStart()
                        guard currentDay == prayerDay else {
                            prayerDay = currentDay
                            prayer = StillmodePrayers.prayer(forPeriodStarting: currentDay)
                            step = 0
                            dayChanged = true
                            return
                        }
                        if step < 2 { step += 1 }
                        else {
                            StillmodeStore.shared.finishPrayer()
                            finished = true
                            UINotificationFeedbackGenerator().notificationOccurred(.success)
                        }
                    } label: {
                        Text(finished ? "Continue your day" : step == 2 ? "I’ve finished praying" : "Continue")
                            .font(.headline).frame(maxWidth: .infinity).padding(18)
                            .foregroundStyle(.white).background(AppStyle.button, in: Capsule())
                    }.padding(.top, 12)
                }.padding(28).padding(.top, 30)
            }.background(AppStyle.backdrop).foregroundStyle(AppStyle.ink)
                .toolbar { ToolbarItem(placement: .cancellationAction) { Button("Close") { dismiss() } } }
        }
    }
    private var content: String {
        if finished { return "Your daily prayer is complete. Stillmode’s restrictions are lifted until the next daily reset." }
        if step == 0 { return "“\(prayer.scripture)”\n\n\(prayer.reference) · KJV\n\nTake a breath. Let this moment belong to God." }
        if step == 1 { return prayer.prayer }
        return "\(prayer.reflection)\n\nSpend a quiet moment with God in your own words. When you’re ready, finish your prayer below." }
}
