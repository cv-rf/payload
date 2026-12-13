package eu.atticllabs.payload.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

val OneUiCardShape = RoundedCornerShape(26.dp)
val OneUiButtonShape = RoundedCornerShape(50)

private val OneUiDarkColorScheme = darkColorScheme(
    primary = OneUiBlue,
    onPrimary = Color.White,
    primaryContainer = OneUiBlueSecondary,
    secondary = OneUiBlueSecondary,
    background = OneUiDarkBackground,
    surface = OneUiDarkSurface,
    surfaceVariant = OneUiDarkCard,
    onBackground = Color(0xFFF0F3F8),
    onSurface = Color(0xFFF0F3F8),
    onSurfaceVariant = Color(0xFFC4CBD8)
)

private val OneUiLightColorScheme = lightColorScheme(
    primary = OneUiBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE5F1FF),
    secondary = OneUiBlueSecondary,
    background = OneUiLightBackground,
    surface = OneUiLightSurface,
    surfaceVariant = Color(0xFFEAF0F8),
    onBackground = Color(0xFF161A22),
    onSurface = Color(0xFF161A22),
    onSurfaceVariant = Color(0xFF5A6474)
)

private val DarkColorScheme = darkColorScheme(
    primary = Purple80,
    secondary = PurpleGrey80,
    tertiary = Pink80
)

private val LightColorScheme = lightColorScheme(
    primary = Purple40,
    secondary = PurpleGrey40,
    tertiary = Pink40
)

@Composable
fun PayloadTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    oneUiTheme: Boolean = false,
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        oneUiTheme -> {
            if (darkTheme) OneUiDarkColorScheme else OneUiLightColorScheme
        }
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
