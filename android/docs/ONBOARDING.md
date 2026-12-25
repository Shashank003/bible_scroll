# Android onboarding

Port of the Scripture-focused iOS onboarding at commit `e25126b` (version 4.1, build 6), before the Shorts redesign. iOS source remains unchanged.

Order: distraction artwork → turn scrolling into Scripture → Scripture demo → reading-plan demo → verse-study demo → Stillmode introduction → name and seven reading-preference questions (screen-time comparison follows its question) → seven-second preparation → dove/time for God → Bible reading introduction → optional daily reminder → personal pledge → reader reviews → Android subscription integration boundary.

Answers, typed/drawn signature, pledge date and reminder settings use private SharedPreferences. The signature is normalized to drawing-area dimensions. This is a personal pledge, not an electronic contract. Android notification permission can be declined without blocking onboarding. Daily alarms are inexact and may arrive later under Android battery restrictions; they are rescheduled after boot, timezone and clock changes.

Three existing iOS demo recordings are bundled as Android raw resources; no network access is required for those recordings. They loop muted and pause when the activity backgrounds. There is no Apple Screen Time request. The final screen is a RevenueCat-backed annual/weekly paywall with live prices, eligible trial terms, restore, and legal links. An active entitlement shows a subscription confirmation; Android app blocking and the reading experience beyond onboarding remain separate integration work.

Build: use Android Studio's bundled JDK with `./gradlew assembleDebug` from `android/`.
