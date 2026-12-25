# Android Bible reader

`MainActivity` opens `StillwordApp` when `SubscriptionState.hasAccess` is true, including existing local REVIEWER access. The app starts on The Bible. Home, Shorts, Daily Reading and Stillmode are placeholders.

## Structure

- `StillwordApp.kt`: the five-tab shell and translation loading/error state.
- `BibleData.kt`: models, canonical verse lookup, background JSON decoding and in-memory translation cache.
- `AndroidBibleReader.kt`: fixed header, one-verse vertical gesture paging, measured horizontal verse parts, haptics and chapter rail.
- `ReaderSheets.kt`: book/chapter/verse picker, offline translation chooser and font-size sheet.
- `AppIcons.kt`: lightweight shared outline icons drawn in Compose.

## Offline data

`app/src/main/assets/bible/kjv.json` and `web.json` are copies of the existing iOS datasets. Each contains 66 books and 1,189 chapters. Empty verse slots remain addressable; they are never silently dropped. References use `BOOK.chapter.verse` and remain stable across translations. When updating source data, update the Android copies too.

A repository instance survives tab changes and caches decoded translations. Decode runs on Dispatchers.IO. Paging does not parse JSON, read disk or call the backend. Only previous/current/next verse views are composed.

## Reader behavior

Each completed vertical drag can move at most one adjacent verse; fling speed cannot skip verses. Buttons offer accessible previous/next actions. Long verses are divided into at most 38-word parts, with smaller parts where the measured screen space requires them. Horizontal swipes and part arrows reveal all remaining words. The reference remains visible in the header and below the text.

The chapter rail can be dragged or tapped for direct verse navigation. A completed adjacent forward transition from the final verse marks that chapter complete. Picker jumps and backward movement do not. Chapters completed this way show green checks in the picker and are common to KJV and WEB.

SharedPreferences `bible_reader` persists the last canonical reference, translation, text size and completed chapter IDs. No cloud sync is used.

## Verification

Build and unit tests:

```sh
JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" ./gradlew assembleDebug testDebugUnitTest
```

On-device checks: swipe quickly up and down; use Leviticus 11:43–45; open Esther 8:9 for multiple horizontal parts; change font size and translation; cross a chapter boundary; switch tabs; close and reopen. Verify with TalkBack and larger system fonts before production. Bookmarks, notes and likes are intentionally outside this milestone.

## Home and Daily Reading

Home offers a calendar-day verse rotation across the offline Bible, continue reading,
bookmarks, and General settings (Light/Dark/System and text size).

Daily Reading has John (21 days), Proverbs (31), and Genesis (50). It uses a separate
full-screen chapter reader and keeps its position separately from the main reader.
Swiping up past the last verse or tapping the final next button completes a reading.
Only one new plan day can be completed per local calendar date. Missed dates never
skip chapters. Completed chapters can be reread without advancing the plan.
Switching plans preserves each plan's progress. Progress is common to KJV and WEB.

All reading preferences remain in `bible_reader` SharedPreferences. Daily plan state
uses `reading_plan` and `reading.<plan-id>.*` keys. The daily reminder does not control
plan rollover: local calendar date does, including after resuming the app.
