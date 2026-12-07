package app.tinkerspark.freezertracker.ui.about

/** One release's notes. Pure Kotlin (no Android imports) so it can be unit tested. */
data class ReleaseNotes(val version: String, val title: String, val items: List<String>)

/**
 * What's new, newest release first. Add a new entry at the top when you bump `versionName`
 * in app/build.gradle.kts.
 */
val RELEASE_NOTES: List<ReleaseNotes> = listOf(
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
            "Dictate: say \"I have 14 butter chicken\" and the dish is added with its number, category guessed. You check it first, and a dish already on the list gets the number added to it."
        )
    )
)
