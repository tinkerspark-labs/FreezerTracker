package app.tinkerspark.freezertracker

/**
 * The screens of the app; [FreezerTrackerApp] switches between them.
 *
 * - List:     shows the list of items.
 * - Edit:     opens the edit screen for a given item id (null = new item).
 * - Sheet:    opens the PDF-generation screen.
 * - Backup:   opens the JSON backup/export screen.
 * - Settings: theme, how dishes are shown, and the way to Freezers, Backup and About.
 * - Freezers: add, rename and delete freezers.
 * - Voice:    say or type what went into the freezer.
 * - About:    version, what's new and privacy.
 */
sealed class Screen {
    object List : Screen()
    data class Edit(val id: Long?) : Screen()
    object Sheet : Screen()
    object Backup : Screen()
    object Settings : Screen()
    object About : Screen()
    object Voice : Screen()
    object Freezers : Screen()
}

/** Where Back goes: the screens opened from Settings return to it, the rest to the list. */
val Screen.parent: Screen
    get() = when (this) {
        Screen.About, Screen.Backup, Screen.Freezers -> Screen.Settings
        else -> Screen.List
    }

/** Text form used to keep the current screen across rotation. */
fun Screen.toSavedString(): String = when (this) {
    is Screen.List -> "list"
    is Screen.Edit -> "edit:" + (id?.toString() ?: "new")
    is Screen.Sheet -> "sheet"
    is Screen.Backup -> "backup"
    is Screen.Settings -> "settings"
    is Screen.About -> "about"
    is Screen.Voice -> "voice"
    is Screen.Freezers -> "freezers"
}

/** Inverse of [toSavedString]. Anything unrecognised becomes the list screen. */
fun screenFromSavedString(saved: String): Screen = when {
    saved == "sheet" -> Screen.Sheet
    saved == "backup" -> Screen.Backup
    saved == "settings" -> Screen.Settings
    saved == "about" -> Screen.About
    saved == "voice" -> Screen.Voice
    saved == "freezers" -> Screen.Freezers
    saved == "edit:new" -> Screen.Edit(null)
    saved.startsWith("edit:") -> {
        val id = saved.removePrefix("edit:").toLongOrNull()
        if (id != null) Screen.Edit(id) else Screen.List
    }
    else -> Screen.List
}
