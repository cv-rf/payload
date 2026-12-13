package eu.atticllabs.payload.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.CircleShape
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
val OneUiPillShape = RoundedCornerShape(50)
val OneUiBadgeShape = CircleShape

private val OneUiDarkColorScheme = darkColorScheme(
    primary = OneUiBlueDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF1B2E4B),
    onPrimaryContainer = Color(0xFFCBE3FF),
    secondary = OneUiBlue,
    onSecondary = Color.White,
    background = OneUiDarkBackground,
    onBackground = OneUiDarkTextPrimary,
    surface = OneUiDarkBackground,
    onSurface = OneUiDarkTextPrimary,
    surfaceVariant = OneUiDarkSurface,
    onSurfaceVariant = OneUiDarkTextSecondary,
    outline = OneUiDarkCardBorder,
    outlineVariant = Color(0xFF1F232D)
)

private val OneUiLightColorScheme = lightColorScheme(
    primary = OneUiBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE5F1FF),
    onPrimaryContainer = Color(0xFF003875),
    secondary = OneUiBlueDark,
    onSecondary = Color.White,
    background = OneUiLightBackground,
    onBackground = OneUiLightTextPrimary,
    surface = OneUiLightBackground,
    onSurface = OneUiLightTextPrimary,
    surfaceVariant = OneUiLightSurface,
    onSurfaceVariant = OneUiLightTextSecondary,
    outline = OneUiLightCardBorder,
    outlineVariant = Color(0xFFE8EBF2)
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
