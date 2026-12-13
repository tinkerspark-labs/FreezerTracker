package app.tinkerspark.freezertracker.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.ui.graphics.Shape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.tinkerspark.freezertracker.ui.theme.AppThemeId
import app.tinkerspark.freezertracker.ui.theme.LocalAppExtras
import app.tinkerspark.freezertracker.ui.theme.LocalAppThemeId

/**
 * The frame every secondary screen uses: a themed header band with an optional back arrow, then a
 * scrolling column of content with even spacing. Keeps Backup, Sheet, Edit and Settings looking
 * like the list screen.
 */
@Composable
fun AppScreen(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val extras = LocalAppExtras.current
    val shape = headerShape()
    Column(modifier = Modifier.fillMaxSize()) {
        // The header colour runs under the status bar; the title sits below it.
        Surface(color = extras.headerBackground, contentColor = extras.onHeader, shape = shape) {
            Row(
                modifier = Modifier
                    .statusBarsPadding()
                    .fillMaxWidth()
                    .padding(start = if (onBack != null) 4.dp else 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onBack != null) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(role = Role.Button, onClick = onBack)
                            .semantics { contentDescription = "Back" },
                        contentAlignment = Alignment.Center
                    ) {
                        BackArrowIcon(tint = extras.onHeader)
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleLarge)
                    if (subtitle != null) {
                        Text(subtitle, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content
        )
    }
}

/** The bottom of the header band: rounded in Frost, square otherwise. */
@Composable
fun headerShape(): Shape =
    if (LocalAppThemeId.current == AppThemeId.FROST) RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp) else RectangleShape

/** "1 dish", "2 dishes": a number with the right form of the word. */
fun counted(count: Int, one: String, many: String): String = "$count ${if (count == 1) one else many}"

/** One row of choices that scrolls sideways; [trailing] adds anything after them. */
@Composable
fun <T> ChoiceChips(
    options: List<T>,
    selected: T?,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    contentPadding: PaddingValues = PaddingValues(),
    trailing: @Composable RowScope.() -> Unit = {}
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(contentPadding),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        for (option in options) {
            FilterChip(selected = option == selected, onClick = { onSelect(option) }, label = { Text(label(option)) })
        }
        trailing()
    }
}

/** Asks before something is deleted: a red Delete and a "Keep it". */
@Composable
fun ConfirmDeleteDialog(title: String, text: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                )
            ) { Text("Delete") }
        },
        dismissButton = { OutlinedButton(onClick = onDismiss) { Text("Keep it") } }
    )
}

/** A grouped block of content whose shape follows the active theme. */
@Composable
fun SectionCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val themeId = LocalAppThemeId.current
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(LocalAppExtras.current.cardRadius)
    Surface(
        color = colors.surface,
        shape = shape,
        border = if (themeId == AppThemeId.FROST) null else BorderStroke(1.dp, colors.outlineVariant),
        shadowElevation = if (themeId == AppThemeId.FROST) 1.dp else 0.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content
        )
    }
}

/** A short message: neutral/positive by default, red when [isError]. */
@Composable
fun NoticeCard(text: String, isError: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    Surface(
        color = if (isError) colors.errorContainer else colors.secondaryContainer,
        contentColor = if (isError) colors.onErrorContainer else colors.onSecondaryContainer,
        shape = RoundedCornerShape(LocalAppExtras.current.controlRadius),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(12.dp))
    }
}

/** Farmhouse and Chalk use the rust accent for main actions; Frost keeps its navy primary. */
@Composable
fun accentButtonColors(): ButtonColors =
    if (LocalAppThemeId.current == AppThemeId.FROST) {
        ButtonDefaults.buttonColors()
    } else {
        ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.tertiary,
            contentColor = MaterialTheme.colorScheme.onTertiary
        )
    }

/** The main action on a screen: filled, accent coloured, full width. */
@Composable
fun AppPrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(LocalAppExtras.current.controlRadius),
        colors = accentButtonColors(),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
    ) { Text(text) }
}

/** A destructive action such as Delete: outlined in the error colour, full width. */
@Composable
fun AppDangerButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(LocalAppExtras.current.controlRadius),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.error),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
    ) { Text(text) }
}

/** A secondary action: outlined, full width. */
@Composable
fun AppSecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(LocalAppExtras.current.controlRadius),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
    ) { Text(text) }
}

/** The accent colour used for marks that mean "act" or "last one": rust, or navy in Frost. */
@Composable
fun accentColor(): Color =
    if (LocalAppThemeId.current == AppThemeId.FROST) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary

/** One line of a bulleted list: a small dot, then the text. */
@Composable
fun BulletText(text: String, modifier: Modifier = Modifier) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            Modifier
                .padding(top = 8.dp)
                .size(4.dp)
                .background(MaterialTheme.colorScheme.onSurfaceVariant, CircleShape)
        )
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    }
}
