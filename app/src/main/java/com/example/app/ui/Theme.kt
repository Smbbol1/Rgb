package com.example.app.ui
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val BorderDark = Color(0xFF262626)
val SoftWhite = Color(0xFFE5E5E5)
val RgbAccent = Color(0xFFFF2A55)

private val PureAmoledColors = darkColorScheme(
    primary = RgbAccent, onPrimary = Color.White,
    background = Color(0xFF000000), onBackground = SoftWhite,
    surface = Color(0xFF000000), onSurface = SoftWhite,
    surfaceVariant = Color(0xFF0A0A0A), onSurfaceVariant = Color(0xFFB0B0B0),
    outline = BorderDark
)

private val StandardDarkColors = darkColorScheme(
    primary = RgbAccent, onPrimary = Color.White,
    background = Color(0xFF121316), onBackground = SoftWhite,
    surface = Color(0xFF181A1F), onSurface = SoftWhite,
    surfaceVariant = Color(0xFF20232A), onSurfaceVariant = Color(0xFFB8BCC4),
    outline = Color(0xFF32363F)
)

fun cardBorder() = BorderStroke(1.dp, BorderDark)

@Composable
fun RgbPlusTheme(pureAmoled: Boolean = true, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (pureAmoled) PureAmoledColors else StandardDarkColors, content = content)
}
