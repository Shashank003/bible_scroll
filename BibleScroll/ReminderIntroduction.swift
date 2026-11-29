import SwiftUI

struct ReminderIntroduction: View {
    let back: () -> Void
    let next: () -> Void
    @AppStorage("notifications.daily.enabled") private var enabled = false
    @AppStorage("notifications.daily.hour") private var hour = 9
    @AppStorage("notifications.daily.minute") private var minute = 0
    @State private var saving = false
    @State private var errorMessage: String?

    private var reminderTime: Binding<Date> {
        Binding(get: {
            Calendar.current.date(from: DateComponents(hour: hour, minute: minute)) ?? Date()
        }, set: { value in
            let parts = Calendar.current.dateComponents([.hour, .minute], from: value)
            hour = parts.hour ?? 9
            minute = parts.minute ?? 0
        })
    }

    var body: some View {
        VStack(spacing: 0) {
            HStack {
                Button(action: back) {
                    Image(systemName: "arrow.left").frame(width: 44, height: 44)
                }
                .accessibilityLabel("Previous screen")
                .disabled(saving)
                Spacer()
            }
            .padding(.horizontal, 18)
            ScrollView {
                VStack(spacing: 26) {
                    ZStack {
                        Circle().fill(AppStyle.soft.opacity(0.5)).frame(width: 170, height: 170)
                        Circle().fill(AppStyle.paper).frame(width: 124, height: 124)
                            .overlay(Circle().stroke(AppStyle.border, lineWidth: 1))
                            .shadow(color: AppStyle.shadow, radius: 20, y: 10)
                        Image(systemName: "bell.badge")
                            .font(.system(size: 44, weight: .light)).foregroundStyle(AppStyle.bronze)
                    }
                    .accessibilityHidden(true)
                    VStack(spacing: 14) {
                        Text("A little Scripture,\nevery day.")
                            .font(.system(.largeTitle, design: .serif))
                        Text("Choose a quiet moment. We’ll send you a gentle reminder.")
                            .font(.body).foregroundStyle(.secondary).lineSpacing(4)
                    }
                    .multilineTextAlignment(.center).fixedSize(horizontal: false, vertical: true)
                    VStack(spacing: 14) {
                        Text("YOUR DAILY MOMENT")
                            .font(.caption.weight(.medium)).tracking(1.5).foregroundStyle(AppStyle.bronze)
                        DatePicker("Reminder time", selection: reminderTime, displayedComponents: .hourAndMinute)
                            .datePickerStyle(.wheel).labelsHidden()
                            .frame(maxWidth: 300)
                            .disabled(saving)
                        Text("You can change this anytime in Settings.")
                            .font(.caption).foregroundStyle(.secondary)
                    }
                    .padding(20).frame(maxWidth: .infinity)
                    .background(AppStyle.paper, in: RoundedRectangle(cornerRadius: 26))
                    .overlay(RoundedRectangle(cornerRadius: 26).stroke(AppStyle.border, lineWidth: 1))
                    if let errorMessage {
                        Text(errorMessage).font(.callout).foregroundStyle(.red)
                            .multilineTextAlignment(.center)
                    }
                }
                .frame(maxWidth: 440).padding(.horizontal, 28).padding(.vertical, 24)
                .frame(maxWidth: .infinity)
            }
            .scrollIndicators(.hidden)
            VStack(spacing: 8) {
                Button {
                    Task { await enableReminder() }
                } label: {
                    HStack(spacing: 10) {
                        if saving { ProgressView().tint(.white) }
                        Text("Enable daily reminder")
                    }
                    .font(.body.weight(.semibold)).foregroundStyle(.white)
                    .frame(maxWidth: .infinity, minHeight: 58)
                    .background(AppStyle.button, in: Capsule())
                }
                .disabled(saving)
                Button("Not now", action: next)
                    .font(.subheadline).foregroundStyle(.secondary)
                    .frame(maxWidth: .infinity, minHeight: 44)
                    .disabled(saving)
            }
            .buttonStyle(.plain).padding(.horizontal, 30).padding(.top, 12).padding(.bottom, 16)
        }
        .foregroundStyle(AppStyle.ink).tint(AppStyle.bronze)
        .background(AppStyle.canvas.ignoresSafeArea())
    }

    @MainActor
    private func enableReminder() async {
        guard !saving else { return }
        saving = true
        errorMessage = nil
        defer { saving = false }
        do {
            enabled = try await DailyReminder.configure(enabled: true, hour: hour, minute: minute,
                                                        requestPermission: true)
            // Declining permission never prevents continuing onboarding.
            next()
        } catch {
            errorMessage = "Your reminder couldn’t be saved. Try again, or continue without one."
        }
    }
}
