# First Google Play upload

Application ID: `com.coderustlers.stillword`. Do not change it after the first Play Console upload.

## Local signing

The Gradle release configuration reads `android/keystore.properties`, pointing to `android/upload-keystore.jks` with alias `stillword-upload`. Both files are ignored by Git and have owner-only filesystem permissions. Back up both files securely outside this repository. Do not share or commit them. A new checkout needs these signing files to produce the same signed upload artifact.

Google Play App Signing should manage the app-signing key; the local upload key signs App Bundles submitted to Play.

## Build

From `android/`:

```sh
JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" ./gradlew bundleRelease
```

Output: `android/app/build/outputs/bundle/release/app-release.aab`.

Upload this artifact to **Test and release → Testing → Internal testing → Create new release** in Stillword's Play Console. Complete Play App Signing if prompted. Start with internal testing. Successful subscription or `REVIEWER` referral access opens the five-tab app. The Bible reader is functional; Home, Shorts, Daily Reading and Stillmode show Coming soon placeholders. Those four features are not implemented on Android yet.

Version 1.0, versionCode 1 is the initial Android upload. Increase versionCode before each later upload. These Android values are independent of iOS versions/builds.

Version code 2 adds Play Billing 8.3.0. Version code 3 integrates RevenueCat and the native paywall. Increase the version code before every subsequent uploaded bundle.

## RevenueCat

`StillwordApplication` configures the Google Play public SDK key once, using RevenueCat's anonymous customer ID. `Subscriptions` loads offering `default`, checks entitlement `stillword_pro`, and exposes purchase and restore operations. Subscription status refreshes on activity start and on SDK updates; subscription status stays separate from the locally persisted `REVIEWER` referral access grant. Prices come from Google Play through RevenueCat.

The last onboarding screen presents `SubscriptionPaywall` with annual and weekly packages from `default`. The UI displays Google Play's localized price, billing period, available free trial and all pricing phases. It purchases the same default subscription option whose terms are displayed. There is no hard-coded seven-day trial or price. Plans are selected by their actual billing period, so a weekly product mapped to a monthly package slot remains visible. The cinematic paywall uses the existing iOS artwork with a gold action button. Closing it opens an annual-offer screen using `duplicate_default` / `custom_yearly_2` only when an eligible no-trial annual Android product is mapped there; otherwise the screen explicitly reports that the offer is unavailable. Annual weekly comparisons use the annual price divided by 52, with the actual annual charge also shown. Discounts are calculated only when both prices share a currency. Unverified rating and popularity claims are not included. The primary action opens Google Play billing. Restore, legal links, loading/retry and error states are provided. Pending payments remain locked until the entitlement becomes active. Purchase cancellation is not displayed as an error.

Verify on a physical device installed through the internal-test opt-in link, with the same Google account configured as a Play license tester. Check plan prices, new purchase/trial, restore, cancellation, pending payment, and expiry before production. A successful build verifies SDK API compatibility, not dashboard mapping or real purchases.

## Device development

The package changed from the starter application's `com.example.stillword`. The old starter may remain as a separate icon on your phone; its locally saved answers are not transferred. The new package launches using:

```sh
"$HOME/Library/Android/sdk/platform-tools/adb" shell am start -n com.coderustlers.stillword/.MainActivity
```
