package app.tinkerspark.freezertracker.ui.about

/** One release's notes. */
data class ReleaseNotes(val version: String, val title: String, val items: List<String>)

/**
 * What's new, newest release first. Add a new entry at the top when you bump `versionName`
 * in app/build.gradle.kts.
 */
val RELEASE_NOTES: List<ReleaseNotes> = listOf(
    ReleaseNotes(
        version = "1.3.1",
        title = "Fixes",
        items = listOf(
            "Backups: saving over an older file, or rotating while saving, no longer leaves a broken or empty backup.",
            "A new dish can no longer go into the wrong freezer after Android has closed the app in the background.",
            "A dish restocked from 0 now shows today's date frozen.",
            "Dictation keeps accented letters, so crème brûlée stays crème brûlée.",
            "Android: rotating the phone no longer loses what you are typing or recording, and leaving the app stops an OpenAI recording without sending it.",
            "Android: background downloads now wait for Wi-Fi."
        )
    ),
    ReleaseNotes(
        version = "1.3.0",
        title = "Updates inside the app",
        items = listOf(
            "Android: a newer version can now be downloaded and installed from inside the app. Nothing installs unless you tap Update now.",
            "Android: automatic checks happen at most once every 6 hours. Check for updates on this screen works at any time.",
            "Android: you can have updates downloaded in the background."
        )
    ),
    ReleaseNotes(
        version = "1.2.4",
        title = "Select and delete, better dictation",
        items = listOf(
            "Tap Select on the list (or long-press a dish) to tick several dishes and delete them together.",
            "Android: dictation now uses Android's own speech dialog, which hears words more accurately.",
            "Android: optional OpenAI dictation with your own key, switched on from the Dictate screen. It sends your recording to OpenAI."
        )
    ),
    ReleaseNotes(
        version = "1.2.3",
        title = "A bolder icon",
        items = listOf("A new app icon, a thermometer on violet, that is easier to spot among your apps.")
    ),
    ReleaseNotes(
        version = "1.2.2",
        title = "A new icon",
        items = listOf("A new app icon: your freezer list with a snowflake.")
    ),
    ReleaseNotes(
        version = "1.2.1",
        title = "A tidier name",
        items = listOf("The app is now called Freezer Tracker, without the hyphen.")
    ),
    ReleaseNotes(
        version = "1.2",
        title = "Updates and yellow paper",
        items = listOf(
            "Android: the app can tell you when a newer version is out, and link to the download. Check from this screen, or let it check once a week. This is its only use of the internet.",
            "Print the date each dish was frozen on the sheet (a switch on the Sheet screen).",
            "Choose white or yellow paper on the Sheet screen to preview the sheet on it.",
            "Importing a backup now says that saved PDF sheets will be removed."
        )
    ),
    ReleaseNotes(
        version = "1.1",
        title = "Several freezers and dates frozen",
        items = listOf(
            "Keep more than one freezer. Tap a freezer under the header to switch, and add, rename or delete freezers in Settings > Freezers.",
            "Each dish can have a date frozen. The list shows \"Frozen 3 Nov · 5 wks\", and marks a dish \"old\" after a time you choose in Settings (6 months to start with).",
            "Sort the dishes in each category by name, oldest first or newest first.",
            "One printed sheet per freezer, with the freezer's name in the title. The Sheet screen has a freezer picker and keeps each freezer's saved sheets apart.",
            "Backups now hold every freezer and the dates. Older backup files still load, as a single freezer. A backup made by this version cannot be read by the earlier version of the app."
        )
    ),
    ReleaseNotes(
        version = "1.0",
        title = "First full release",
        items = listOf(
            "Keep your freezer list: add, edit and delete dishes, and change quantities with − and +.",
            "Print-ready A5 sheet with circled countdown numbers. Long lists continue onto a second page.",
            "Saved sheets: keep several, see which are out of date, update them with the latest data or delete them.",
            "Three themes in Settings: Farmhouse Pantry (default), Frost Dashboard and Chalkboard Larder.",
            "Back up your list to a file and restore it later. If your phone has Google backup on, Android also saves your list there.",
            "A circled number shows how many portions are left, like the numbers on the printed sheet, and fills in when there is one. The Sheet screen shows a picture of each saved sheet.",
            "Three sheet looks to print, matching the app themes: Farmhouse, Frost and Chalk. They use thin rules and no solid colour, so they are light on ink for a home laser or inkjet printer on white paper.",
            "Dictate: say \"I have 14 butter chicken\" and the dish is added with its number, category guessed. You check it first, and a dish already on the list gets the number added to it."
        )
    )
)
