package app.tinkerspark.freezertracker.ui.about

import app.tinkerspark.freezertracker.ui.components.counted
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.tinkerspark.freezertracker.platform.formatDateTime
import app.tinkerspark.freezertracker.platform.rememberAppInfo
import app.tinkerspark.freezertracker.ui.components.AppScreen
import app.tinkerspark.freezertracker.ui.components.BulletText
import app.tinkerspark.freezertracker.ui.components.SectionCard
import app.tinkerspark.freezertracker.update.UpdateViewModel

/**
 * About: the app version, what's new, and the facts worth knowing (where the data lives, privacy,
 * a few tips). `dishes` and `portions` describe the current list.
 */
@Composable
fun AboutScreen(dishes: Int, portions: Int, updates: UpdateViewModel?, onBack: () -> Unit) {
    val app = rememberAppInfo()
    val updated = remember(app.installedAtMillis) { app.installedAtMillis?.let { formatDateTime(it) } }

    AppScreen(title = "About", subtitle = "Freezer Tracker", onBack = onBack) {
        SectionCard {
            Text("Freezer Tracker", style = MaterialTheme.typography.titleLarge)
            Text("Version ${app.versionName} (build ${app.buildNumber})", style = MaterialTheme.typography.bodyLarge)
            Text(
                if (app.isDebugBuild) "Debug build, for testing" else "Release build",
                style = MaterialTheme.typography.bodyMedium,
                color = if (app.isDebugBuild) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary,
                fontWeight = FontWeight.Medium
            )
            if (updated != null) Text("Installed or updated: $updated", style = MaterialTheme.typography.bodyMedium)
        }

        if (updates != null) UpdateSection(updates, app.versionName)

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
            Text(
                "Right now: ${counted(dishes, "dish", "dishes")} and ${counted(portions, "portion", "portions")}.",
                style = MaterialTheme.typography.bodyLarge
            )
            Text(app.privacyNote, style = MaterialTheme.typography.bodyMedium)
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
                "The sheet has no background colour of its own, so print it on white or yellow paper. Pick which on the Sheet screen to preview it."
            ).forEach { tip ->
                BulletText(tip)
            }
        }

        SectionCard {
            Text("Built with", style = MaterialTheme.typography.titleMedium)
            Text(
                "Kotlin, Jetpack Compose and Room.",
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}
