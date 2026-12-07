package app.tinkerspark.freezertracker.ui.about

import android.content.Context
import android.content.pm.ApplicationInfo
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.pm.PackageInfoCompat
import app.tinkerspark.freezertracker.ui.components.AppScreen
import app.tinkerspark.freezertracker.ui.components.BulletText
import app.tinkerspark.freezertracker.ui.components.SectionCard
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Version details read from the installed app. */
private data class AppInfo(
    val versionName: String,
    val versionCode: Long,
    val isDebugBuild: Boolean,
    val updatedAtMillis: Long
)

private fun readAppInfo(context: Context): AppInfo {
    val info = context.packageManager.getPackageInfo(context.packageName, 0)
    return AppInfo(
        versionName = info.versionName ?: "unknown",
        versionCode = PackageInfoCompat.getLongVersionCode(info),
        isDebugBuild = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0,
        updatedAtMillis = info.lastUpdateTime
    )
}

/**
 * About: the app version, what's new, and the facts worth knowing (where the data lives, privacy,
 * a few tips). `dishes` and `portions` describe the current list.
 */
@Composable
fun AboutScreen(dishes: Int, portions: Int, onBack: () -> Unit) {
    val context = LocalContext.current
    val app = remember { readAppInfo(context) }
    val updated = remember(app.updatedAtMillis) {
        SimpleDateFormat("d MMM yyyy, h:mm a", Locale.getDefault()).format(Date(app.updatedAtMillis))
    }

    AppScreen(title = "About", subtitle = "Freezer-Tracker", onBack = onBack) {
        SectionCard {
            Text("Freezer-Tracker", style = MaterialTheme.typography.titleLarge)
            Text("Version ${app.versionName} (build ${app.versionCode})", style = MaterialTheme.typography.bodyLarge)
            Text(
                if (app.isDebugBuild) "Debug build, for testing" else "Release build",
                style = MaterialTheme.typography.bodyMedium,
                color = if (app.isDebugBuild) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary,
                fontWeight = FontWeight.Medium
            )
            Text("Installed or updated: $updated", style = MaterialTheme.typography.bodyMedium)
        }

        SectionCard {
            Text("What's new", style = MaterialTheme.typography.titleMedium)
            RELEASE_NOTES.forEach { release ->
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    Text("Version ${release.version}: ${release.title}", style = MaterialTheme.typography.titleSmall)
                    release.items.forEach { item ->
                        BulletText(item)
                    }
                }
            }
        }

        SectionCard {
            Text("Your data", style = MaterialTheme.typography.titleMedium)
            val dishText = if (dishes == 1) "dish" else "dishes"
            val portionText = if (portions == 1) "portion" else "portions"
            Text(
                "Right now: $dishes $dishText and $portions $portionText.",
                style = MaterialTheme.typography.bodyLarge
            )
            Text(
                "This app has no account, no internet access and no tracking. If your phone has Google backup turned on, " +
                    "Android may also save your list (not the PDF sheets) to your Google account and restore it on a new phone. " +
                    "Dictate uses the microphone only when you tap it. It listens on the phone, offline, when it can; " +
                    "otherwise Android's own speech service opens, which may send your voice to Google.",
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                "Uninstalling the app or clearing its data deletes your list from this phone. Use Settings > Back up or restore to save a copy " +
                    "you control, especially before changing phones.",
                style = MaterialTheme.typography.bodyMedium
            )
        }

        SectionCard {
            Text("Good to know", style = MaterialTheme.typography.titleMedium)
            listOf(
                "Tap a dish to edit its name, category or quantity. Use − and + beside it for quick changes. The circled number is how many portions are left, and it fills in when there is one.",
                "A sheet marked Out of date no longer matches your list. Open Sheet and tap Update with latest data.",
                "A long list continues onto a second page automatically, so nothing is dropped.",
                "Print the PDF on yellow paper. The sheet has no background colour of its own."
            ).forEach { tip ->
                BulletText(tip)
            }
        }

        SectionCard {
            Text("Built with", style = MaterialTheme.typography.titleMedium)
            Text(
                "Kotlin, Jetpack Compose and Room. No third-party services.",
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}
