package app.tinkerspark.freezertracker.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

/**
 * Colours the Material scheme has no slot for (the app header band and the category accent), plus the
 * corner radius of this theme: [controlRadius] for buttons and fields, [cardRadius] for cards.
 */
@Immutable
data class AppExtras(
    val headerBackground: Color,
    val onHeader: Color,
    val banner: Color,
    val onBanner: Color,
    val controlRadius: Dp,
    val cardRadius: Dp
)

/** Which theme is active, so screens can pick the matching layout style. */
val LocalAppThemeId = staticCompositionLocalOf { AppThemeId.DEFAULT }
val LocalAppExtras = staticCompositionLocalOf {
    AppExtras(Navy, Color(0xFFF7F1E3), ForestGreen, Color.White, 8.dp, 12.dp)
}

private val FarmhouseScheme = lightColorScheme(
    primary = Navy, onPrimary = Color(0xFFFFF8EA),
    primaryContainer = FrostIce, onPrimaryContainer = Color(0xFF12324F),
    secondary = ForestGreen, onSecondary = Color.White,
    secondaryContainer = Color(0xFFD6E6D9), onSecondaryContainer = Color(0xFF1E4A2B),
    tertiary = Rust, onTertiary = Color.White,
    background = FarmPaper, onBackground = Charcoal,
    surface = FarmCard, onSurface = Charcoal,
    surfaceVariant = Color(0xFFEADFC8), onSurfaceVariant = Color(0xFF5A5240),
    outline = Color(0xFF8C8068), outlineVariant = FarmEdge
)

private val FrostScheme = lightColorScheme(
    primary = Navy, onPrimary = Color.White,
    primaryContainer = FrostIce, onPrimaryContainer = Color(0xFF0F3350),
    secondary = Color(0xFF4A6B85), onSecondary = Color.White,
    secondaryContainer = FrostIce, onSecondaryContainer = FrostInk,
    tertiary = Rust, onTertiary = Color.White,
    background = FrostBackground, onBackground = FrostInk,
    surface = Color.White, onSurface = FrostInk,
    surfaceVariant = Color(0xFFDCE7EF), onSurfaceVariant = Color(0xFF4F6272),
    outline = Color(0xFF7A8E9E), outlineVariant = Color(0xFFC9D8E4)
)

private val ChalkScheme = darkColorScheme(
    primary = Color(0xFF8FB8DE), onPrimary = Color(0xFF0E2A44),
    primaryContainer = ChalkNavy, onPrimaryContainer = Color.White,
    secondary = ChalkGreen, onSecondary = Color(0xFF10261A),
    secondaryContainer = ForestGreen, onSecondaryContainer = Color(0xFFE6F3EA),
    tertiary = ChalkRust, onTertiary = Color(0xFF3A1A0E),
    background = ChalkSlate, onBackground = ChalkWhite,
    surface = ChalkCard, onSurface = ChalkWhite,
    surfaceVariant = Color(0xFF3A4842), onSurfaceVariant = Color(0xFFC3CCC2),
    outline = Color(0xFF8FA095), outlineVariant = ChalkLine
)

private val FarmhouseExtras = AppExtras(Navy, Color(0xFFF7F1E3), ForestGreen, Color.White, 8.dp, 12.dp)
private val FrostExtras = AppExtras(Navy, Color.White, Navy, Color.White, 12.dp, 16.dp)
private val ChalkExtras = AppExtras(ChalkCard, ChalkWhite, ChalkGreen, ChalkSlate, 10.dp, 14.dp)

/** The Material colour scheme of [id]; also used by the Settings previews. */
fun schemeFor(id: AppThemeId) = when (id) {
    AppThemeId.FARMHOUSE -> FarmhouseScheme
    AppThemeId.FROST -> FrostScheme
    AppThemeId.CHALK -> ChalkScheme
}

/** The extra colours and radii of [id]; also used by the Settings previews. */
fun extrasFor(id: AppThemeId) = when (id) {
    AppThemeId.FARMHOUSE -> FarmhouseExtras
    AppThemeId.FROST -> FrostExtras
    AppThemeId.CHALK -> ChalkExtras
}

@Composable
fun FreezerTrackerTheme(
    themeId: AppThemeId = AppThemeId.DEFAULT,
    content: @Composable () -> Unit
) {
    val isDark = themeId == AppThemeId.CHALK
    val scheme = schemeFor(themeId)
    val extras = extrasFor(themeId)

    // The header band runs under the status bar and is dark in every theme, so the status bar icons are
    // light. The gesture bar sits on the page background, so its icons follow the theme.
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = false
            controller.isAppearanceLightNavigationBars = !isDark
        }
    }

    CompositionLocalProvider(LocalAppThemeId provides themeId, LocalAppExtras provides extras) {
        MaterialTheme(
            colorScheme = scheme,
            typography = Typography,
            content = content
        )
    }
}
