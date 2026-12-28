# FreezerTracker

A simple Android app, working offline, for tracking what is in your freezer and printing an A5 sheet of it.

## Features

- Keep a list of dishes in four categories (Meals, Desserts, Soups, Meat & Roasts) and change quantities with − and +.
- Print-ready A5 sheet with circled countdown numbers. A long list continues onto a second page; items with quantity 0 are left off.
- Saved sheets: each is marked "Out of date" when the list has changed, and can be updated or deleted.
- Three themes: Farmhouse Pantry, Frost Dashboard and Chalkboard Larder.
- Back up the list to a file and restore it later. Android's own Google backup, if you have it on, also saves the list (not the PDF sheets).
- No account, no tracking and no analytics. The internet is used for app updates (anonymous requests to this repository's releases, at most once every 6 hours, when you open the app or in the background if you switch on background downloads; both can be switched off; and whenever you tap the button; a new version installs only when you tap Update now) and, only if you switch it on, for optional OpenAI dictation with your own key, which sends your recording to OpenAI. Dictation otherwise uses Android's own speech service, which may send your voice to Google.

## Download

The signed APK is on the [releases page](https://github.com/tinkerspark-labs/FreezerTracker/releases/latest). The app can check for newer releases itself.

## Build

Needs the Android SDK and JDK 17. From the project folder:

```
./gradlew :app:assembleDebug          # debug APK
./gradlew :app:testDebugUnitTest      # unit tests on the JVM
```

The stack is Kotlin, Jetpack Compose and Room in a single `app` module (minSdk 26). See [`CHANGELOG.md`](CHANGELOG.md) for what changed in each release.

## Contributing and licence

This is a personal project and is not currently accepting outside contributions, but issues and suggestions are welcome. The project is licensed under the [Apache License 2.0](LICENSE) (see also `NOTICE`); contributions, if ever accepted, would be under the same licence.

Development uses AI assistance (Claude Code); every change is built and tested before it is committed.
