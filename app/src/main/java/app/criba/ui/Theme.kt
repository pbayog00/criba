package app.criba.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val KeepColor = Color(0xFF2FAE73)
val DiscardColor = Color(0xFFE5484D)
val FavoriteColor = Color(0xFFDB9200)
val LaterColor = Color(0xFF5B8DEF)

val PhotoSeries @Composable get() = if (isSystemInDarkTheme()) Color(0xFF3987E5) else Color(0xFF2A78D6)
val VideoSeries @Composable get() = if (isSystemInDarkTheme()) Color(0xFFD95926) else Color(0xFFEB6834)

private val Light = lightColorScheme(
    primary = Color(0xFF1B1B1F),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE4E2DC),
    onPrimaryContainer = Color(0xFF1B1B1F),
    secondaryContainer = Color(0xFF1B1B1F),
    onSecondaryContainer = Color.White,
    background = Color(0xFFF6F5F2),
    onBackground = Color(0xFF1B1B1F),
    surface = Color(0xFFF6F5F2),
    onSurface = Color(0xFF1B1B1F),
    onSurfaceVariant = Color(0xFF63626A),
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color(0xFFEAE8E3),
    outline = Color(0xFFB9B7B0),
    outlineVariant = Color(0xFFDEDCD6),
    inverseSurface = Color(0xFF1B1B1F),
    inverseOnSurface = Color.White,
    inversePrimary = Color(0xFFFFC96B),
    error = Color(0xFFC9353B),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFF2F1EE),
    onPrimary = Color(0xFF1B1B1F),
    primaryContainer = Color(0xFF2C2C33),
    onPrimaryContainer = Color(0xFFF2F1EE),
    secondaryContainer = Color(0xFFF2F1EE),
    onSecondaryContainer = Color(0xFF1B1B1F),
    background = Color(0xFF111114),
    onBackground = Color(0xFFF2F1EE),
    surface = Color(0xFF111114),
    onSurface = Color(0xFFF2F1EE),
    onSurfaceVariant = Color(0xFFA5A4AD),
    surfaceContainerLow = Color(0xFF1D1D22),
    surfaceContainer = Color(0xFF1D1D22),
    surfaceContainerHigh = Color(0xFF1D1D22),
    surfaceContainerHighest = Color(0xFF2C2C33),
    outline = Color(0xFF55545E),
    outlineVariant = Color(0xFF34343C),
    inverseSurface = Color(0xFFF2F1EE),
    inverseOnSurface = Color(0xFF1B1B1F),
    inversePrimary = Color(0xFF8A5A00),
    error = Color(0xFFFF7A7E),
)

@Composable
fun CribaTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) Dark else Light, content = content)
}
