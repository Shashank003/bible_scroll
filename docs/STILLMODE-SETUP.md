# Stillmode: Apple setup and device verification

Stillmode is implemented locally using individual Screen Time authorization. No server,
AI request, notification permission, or usage-report extension is involved. It blocks
explicitly selected app tokens until the user finishes the bundled daily prayer.
Categories and websites selected in Apple's picker are deliberately ignored.

## Signing setup (required before running)

In Xcode, select the project, then each of these four targets:

- BibleScroll — `com.coderustlers.scrollbible`
- StillmodeMonitor — `com.coderustlers.scrollbible.stillmodemonitor`
- StillmodeShield — `com.coderustlers.scrollbible.stillmodeshield`
- StillmodeAction — `com.coderustlers.scrollbible.stillmodeaction`

For each, under Signing & Capabilities:

1. Use the same development team as BibleScroll.
2. Enable **Family Controls**.
3. Enable **App Groups** and register/select exactly
   `group.com.coderustlers.scrollbible.stillmode`.
4. Allow Xcode to refresh signing profiles. The project already points all four
   targets at `Config/Stillmode.entitlements`.

The existing widget target does not need these new capabilities.
The App Group must be registered to your team; adding an entitlement file alone
cannot register it. If shared storage is unavailable, Stillmode refuses to enable.

## Distribution approval

The Apple Developer Account Holder must request the Family Controls distribution
entitlement for the main app AND each of the three Screen Time extensions. Apple
approval is required for TestFlight/App Store distribution. Development signing
success does not establish distribution approval.

Describe the feature as voluntary personal device management: users select their
own distracting apps, opt into a daily schedule, complete a self-reported prayer,
and can disable restrictions at any time. No parental/child-account functionality
is offered.

https://developer.apple.com/documentation/FamilyControls/requesting-the-family-controls-entitlement

## How it works

Stillmode tab → allow Screen Time → select individual apps → daily reset time →
Enable. Only save/enable applies a changed selection or schedule. Initial enabling
can block immediately if the current prayer period is incomplete.

One named ManagedSettingsStore (`stillmode`) owns these restrictions. Disabling
clears only that store and stops only Stillmode's monitoring schedule. Apple Screen
Time limits and other apps' restrictions remain separate.

The local reset time defines a prayer day, e.g. 7 AM through the following 7 AM.
Completion is persisted as a date before clearing shields. The monitor reconciles
at the next interval start; it never unlocks on interval end. Foreground activation,
date/time-zone changes, and a foreground minute timer reconcile UI and restrictions.
Apple schedules monitor callbacks when the device is in use; do not promise exact
wall-clock execution while idle or powered off.

On iOS 26.5+, the shield's Open Stillword button asks the system to foreground the
app and routes to the Stillmode tab (or the management sheet outside the subscription gate). On older iOS, the shield tells users to
open Stillword manually and its button closes the blocked app. No unsupported URL
launching from a shield extension is used.

A Stillmode management button remains available outside the subscription gate
while enabled, allowing prayer completion or disabling without purchasing access.
The app never verifies whether someone actually prayed; completion is self-reported.

## Physical iPhone checklist (not yet verified)

- Grant and deny individual Screen Time permission; cancellation must not block.
- Choose a nonessential test app, excluding Stillword. Category-only selection
  should show a helpful message, not enable an empty block.
- Enable and open the selected app; verify the shield text and button.
- Finish all three prayer steps; verify immediate unblock and completion status.
- Close/reopen Stillword and revisit the selected app; no reblocking that prayer day.
- Put the reset a few minutes ahead, finish the current prayer, close Stillword,
  then use the phone after reset; verify blocking and a fresh prayer period.
- Disable while blocked; confirm restrictions are removed immediately.
- Change selection/reset time and save; verify only the new selected apps block.
- Restart phone, change time zone, cross daylight-saving changes, revoke permission
  in Settings, and test a clean reinstall. Confirm a reachable way to disable.
- Lose/restore subscription access with Stillmode enabled; management must remain
  reachable through the entry screen's Stillmode button.
- Confirm the new targets sign/archive using approved distribution profiles.

Before release, update privacy/support copy to describe optional Screen Time app
selection and on-device prayer completion. Keep app and extension build/version
numbers aligned when preparing the next upload (currently preserved at 2.0 / 2).

## Daily prayer library

`BibleScroll/stillmode-prayers.json` contains 60 original complete prayers, each with
one full passage from the bundled KJV and a personal reflection prompt. The app
loads this once locally; no AI, network request, or additional permission is needed.

`StillmodePrayers.swift` selects a prayer by the Gregorian calendar date of the
current Stillmode period's start. With a 7 AM reset, yesterday's entry remains until
7 AM, then advances. The sequence repeats after 60 calendar days, not 60 completions.
Reopening or selecting Pray again keeps that period's prayer. Calendar-day arithmetic
avoids daylight-saving drift; changing the reset or local time zone can change the
current period. Existing completion is evaluated using the same period boundary.

If a session crosses the reset, its next action loads the new day's prayer at the
first step rather than unlocking the new day with an old session. If the resource
cannot load, a complete built-in fallback prayer keeps unlocking available.
