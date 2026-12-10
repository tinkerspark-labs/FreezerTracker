package app.tinkerspark.freezertracker

/**
 * Simple navigation sealed class used by MainActivity.
 *
 * - List:     shows the list of items.
 * - Edit:     opens the edit screen for a given item id (null = new item).
 * - Sheet:    opens the PDF-generation screen.
 * - Backup:   opens the JSON backup/export screen.
 * - Settings: opens the settings screen (theme choice).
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
