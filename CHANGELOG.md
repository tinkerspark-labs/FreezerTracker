# Changelog

What changed in each release, newest first.

## 1.3.1 (29 December 2026)
- **Backups:** saving over a longer old backup no longer leaves its tail behind, and rotating the phone or Android closing the app while you pick the file no longer leaves an empty one. Import now offers files that other apps labelled differently, refuses files too big to be a backup, and reads in the background.
- **Freezers:** a new dish can no longer go to the wrong freezer (or crash the app) after Android had closed the app.
- **Date frozen:** a dish restocked from 0 with + or dictation gets today's date.
- **Dictation:** accented letters are kept. Leaving the app stops an OpenAI recording and sends nothing (Android).
- **Rotation (Android):** typed text and recordings are no longer lost.
- **Sheet (Android):** a long freezer name is printed smaller instead of running off the page.
- **Updates (Android):** background downloads wait for Wi-Fi. Clearer message when a phone cannot run a new version.
- **Accessibility:** the OpenAI switch is named for screen readers, and the − and + buttons are larger.

## 1.3.0 (28 December 2026)
- **Updates inside the app (Android):** the app offers a newer version with Update now, Later or Skip, then downloads and installs it itself. Android asks you to allow installs from the app the first time, and Google Play Protect may ask about a scan.
- **Automatic checks:** at most once every 6 hours, on opening the app, and in the background if you switch on background downloads. Check for updates on the About screen works at any time.
- **Background download:** an optional switch on the About screen. Nothing installs without a tap.
- **No more shared limit:** the check reads a small file attached to each release instead of GitHub's API.

## 1.2.4 (20 December 2026)
- **Delete several dishes:** tap Select (or long-press a dish) on the list, tick the dishes, then Delete. It asks before removing them.
- **Dictation (Android):** it now always uses Android's own speech dialog, which hears words more accurately than the offline listener it replaced. The app no longer needs the microphone permission for this.
- **OpenAI dictation (Android, optional):** on the Dictate screen you can switch on dictation through OpenAI with your own key. It sends your recording and the words heard to OpenAI, and is off until you do.

## 1.2.3 (20 December 2026)
- **Icon:** a bolder app icon, a thermometer reading cold on violet, easier to find among other apps.

## 1.2.2 (14 December 2026)
- **Icon:** a new app icon, a freezer list with a snowflake.

## 1.2.1 (13 December 2026)
- **Name:** the app is now shown as Freezer Tracker, without the hyphen.
- **Build:** a store build (`-Pstore`) leaves out the update check and the internet permission.

## 1.2.0 (13 December 2026)
**New**
- **Update check (Android):** the app can say when a newer version is out and link to the download, from the About screen or once a week (which you can switch off). It is the app's only use of the internet, and nothing about your list is sent.
- **Date on the sheet:** optionally print the date each dish was frozen.
- **Paper:** choose white or yellow paper on the Sheet screen to preview the sheet.
- **Import:** the warning now says saved PDF sheets will be removed.
- **Signed download:** releases carry an APK. An earlier copy installed from source is signed differently: export a backup, uninstall it, install this one, then import.

## 1.1.0 (10 December 2026)
**New**
- **Several freezers:** switch with the chips under the header, and add, rename or delete freezers in Settings > Freezers. Your existing dishes move into one freezer called "Freezer".
- **Date frozen:** each dish can carry the date it was frozen (new dishes start with today). The list shows how long ago, and marks dishes as old after a limit you choose in Settings.
- **Sort:** dishes in each category by name, oldest first or newest first.
- **Sheets per freezer:** one printed sheet per freezer, with its name in the title, and saved sheets kept per freezer.
- **Backup version 2:** the file holds every freezer and the dates. Older files still load as one freezer, but older versions of the app cannot read the new file.
- **iOS:** an iPhone version shares the same screens; it is built automatically but has not been released.

## 1.1.0-ios-preview.1 (8 December 2026)
- **Build only:** a preview of work in progress. The Android app now shares its screens with a new iOS version, and there are three sheet looks to print (Farmhouse, Frost, Chalk). The iOS build is being checked by the automatic build and is not released.

## 1.0.1 (7 December 2026)
- **Build:** the automatic build now makes the Gradle wrapper executable before it runs. The app is unchanged.

## 1.0.0 (23 November 2026)
**New**
- **Freezer list:** add, edit and delete dishes, and change quantities with − and +.
- **Printable sheet:** an A5 sheet with circled countdown numbers. Long lists continue onto a second page.
- **Saved sheets:** keep several, see which are out of date, update them with the latest data or delete them.
- **Themes:** Farmhouse Pantry (default), Frost Dashboard and Chalkboard Larder, chosen in Settings.
- **Backup:** save your list to a file and restore it later. Import asks before it replaces your list. If your phone has Google backup on, Android also saves your list (not the PDF sheets) there.
- **About screen:** shows the version, what's new and the privacy facts (no internet access, no tracking).
- **Look:** a circled number shows how many portions are left, like the numbers on the printed sheet, and fills in when there is one. The Sheet screen shows a picture of each saved sheet. New Stacked Tubs app icon.
- **Dictate:** say or type what went into the freezer, for example "14 butter chicken and 3 lentil soup". The app finds each dish, number and category, shows them for checking, and adds the number to a dish already on the list. It listens on the phone, offline, when it can, and otherwise opens Android's speech service. The microphone is used only when you tap it.
