package app.tinkerspark.freezertracker.platform

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.ImageBitmap
import app.tinkerspark.freezertracker.sheet.SheetPlan
import app.tinkerspark.freezertracker.sheet.SheetStyle
import app.tinkerspark.freezertracker.update.AvailableUpdate

/*
 * Everything the shared code needs from the phone, written as plain interfaces. Android and iOS each provide
 * their own versions (androidMain / iosMain). Shared screens only ever talk to these.
 */

/** Version details of the installed app. */
data class AppInfo(
    val versionName: String,
    val buildNumber: Long,
    val isDebugBuild: Boolean,
    /** When this version was installed, or null where the phone does not say (iOS). */
    val installedAtMillis: Long?,
    /** What the About screen says about data, backups and the microphone; it differs between Android and iOS. */
    val privacyNote: String
)

/** A tiny key-value store for settings such as the chosen theme. */
interface SettingsStore {
    fun getString(key: String): String?
    fun putString(key: String, value: String)
}

/**
 * Where the app is published, and so where news of a newer version comes from. GitHub releases is the only one so far;
 * a store would be another implementation. With none (iOS, and Android store builds) the app does not check.
 */
interface UpdateSource {
    /** The latest published version and the link to get it, or null when there is no news of one. Throws when it cannot be read. */
    suspend fun latestRelease(): AvailableUpdate?
}

/** A sheet could not be written to or read from storage. */
class SheetStorageException(message: String) : Exception(message)

/** Where the saved sheet PDFs live, and how they are drawn. Sheets are identified by their file name. */
interface SheetStore {
    /** File names of everything in the sheets folder. */
    suspend fun list(): List<String>

    /** Draws [plan] as a PDF in the look of [style]. [freezerName] goes in the title; a non-null [datesAsOf] ("today" as a day start) prints each dish's date frozen. */
    suspend fun render(plan: SheetPlan, style: SheetStyle, freezerName: String, datesAsOf: Long?): ByteArray

    /** Saves [bytes] under [name], all or nothing. Throws [SheetStorageException] if it cannot. */
    suspend fun save(name: String, bytes: ByteArray)

    suspend fun delete(name: String)

    /** A picture of page 1 of the saved sheet, or null if it cannot be drawn. */
    suspend fun thumbnail(name: String, widthPx: Int): ImageBitmap?
}

/** Opens a saved sheet in a PDF viewer, or hands it to the share menu. */
interface SheetOpener {
    /** False when no PDF viewer is available. */
    fun open(name: String): Boolean
    fun share(name: String)
}

/** The system file picker, for backup export and import. Results arrive through the callbacks given when it was made. */
interface BackupFiles {
    /** Asks where to save, then writes [text] there. */
    fun export(fileName: String, text: String)

    /** Asks which file to load, then reads it as text. */
    fun import()
}

/** Speech to text. */
interface SpeechInput {
    val listening: Boolean

    /** The optional OpenAI mode with the owner's own key, or null where there is none (iOS, store builds). */
    val openAi: OpenAiSetup? get() = null

    /** Which engine was used, or what went wrong. */
    val note: String?
    fun start()
}

/** The owner's choice to dictate through OpenAI with their own key. Both values are kept on this phone only. */
interface OpenAiSetup {
    var enabled: Boolean
    var key: String
}

/** A date and time for people to read, for example "7 Dec 2026, 10:16 PM". */
expect fun formatDateTime(millis: Long): String

@Composable
expect fun rememberAppInfo(): AppInfo

@Composable
expect fun rememberSheetOpener(): SheetOpener

/** [onExported] gets null on success or an error message; [onImported] gets the file text, or an error message. */
@Composable
expect fun rememberBackupFiles(
    onExported: (error: String?) -> Unit,
    onImported: (text: String?, error: String?) -> Unit
): BackupFiles

@Composable
expect fun rememberSpeechInput(onText: (String) -> Unit): SpeechInput

/** Handles the phone's Back gesture (Android). Does nothing on iOS. */
@Composable
expect fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit)
