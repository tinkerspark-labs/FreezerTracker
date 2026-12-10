package app.tinkerspark.freezertracker.ui.theme

import androidx.compose.runtime.Composable

/**
 * Sets the colour of the system bar icons for the theme. The header band is dark in every theme, so the
 * status bar icons are light; the gesture bar sits on the page background, so its icons follow [darkTheme].
 * Does nothing on iOS.
 */
@Composable
expect fun SystemBarsEffect(darkTheme: Boolean)
