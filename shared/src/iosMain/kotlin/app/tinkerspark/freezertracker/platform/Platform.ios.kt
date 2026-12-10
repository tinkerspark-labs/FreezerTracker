package app.tinkerspark.freezertracker.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import platform.Foundation.NSBundle
import platform.Foundation.NSDate
import platform.Foundation.NSDateFormatter
import platform.Foundation.dateWithTimeIntervalSince1970

/*
 * iOS versions of the platform pieces. Sheet drawing, storage, thumbnails and share are real (IosStores.kt,
 * sheet/IosSheetRenderer.kt, step 6); speech is real too (IosSpeechInput.kt, step 7); the backup picker is real too (IosBackupFiles.kt, step 8).
 */

actual fun formatDateTime(millis: Long): String {
    val formatter = NSDateFormatter()
    formatter.dateFormat = "d MMM yyyy, h:mm a"
    return formatter.stringFromDate(NSDate.dateWithTimeIntervalSince1970(millis / 1000.0))
}

@Composable
actual fun rememberAppInfo(): AppInfo = remember {
    val bundle = NSBundle.mainBundle
    AppInfo(
        versionName = bundle.objectForInfoDictionaryKey("CFBundleShortVersionString") as? String ?: "unknown",
        buildNumber = (bundle.objectForInfoDictionaryKey("CFBundleVersion") as? String)?.toLongOrNull() ?: 1L,
        isDebugBuild = false,
        installedAtMillis = 0L,
        privacyNote = "This app has no account, no internet access and no tracking. If iCloud Backup is turned on, " +
            "iOS may also save your list and your PDF sheets in your iCloud device backup and restore them on a new phone. " +
            "Dictate uses the microphone only when you tap it. It listens on the phone, offline, when your language allows; " +
            "otherwise iOS sends your voice to Apple's speech service."
    )
}

@Composable
actual fun rememberSheetOpener(): SheetOpener = rememberIosSheetOpener()

@Composable
actual fun rememberBackupFiles(
    onExported: (error: String?) -> Unit,
    onImported: (text: String?, error: String?) -> Unit
): BackupFiles = rememberIosBackupFiles(onExported, onImported)

@Composable
actual fun rememberSpeechInput(onText: (String) -> Unit): SpeechInput = rememberIosSpeechInput(onText)

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) {
    // iOS has no system Back button; screens use the arrow in their header.
}
