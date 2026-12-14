package eu.atticllabs.payload.ui.theme

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

// Authentic Samsung One UI 6 / 7 Shape Tokens
val OneUiCardShape = RoundedCornerShape(28.dp)
val OneUiTileShape = RoundedCornerShape(14.dp)
val OneUiPillShape = RoundedCornerShape(50)
val OneUiBadgeShape = CircleShape

// Top White Glass Reflection Highlight Overlay (One UI 6 / 7 Glass Reflection Effect)
val OneUiGlassReflectionBrush = Brush.verticalGradient(
    listOf(
        Color.White.copy(alpha = 0.16f),
        Color.White.copy(alpha = 0.04f),
        Color.Transparent
    )
)

@Composable
fun OneUiCard(
    modifier: Modifier = Modifier,
    isOneUi: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    val cardShape = if (isOneUi) OneUiCardShape else RoundedCornerShape(20.dp)
    val cardBg = MaterialTheme.colorScheme.surfaceVariant

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(cardBg)
            .then(
                if (isOneUi) {
                    Modifier.border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                        shape = cardShape
                    )
                } else Modifier
            )
    ) {
        // One UI 6/7 Top White Glass Reflection Overlay
        if (isOneUi) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .background(OneUiGlassReflectionBrush)
            )
        }

        Column(modifier = Modifier.fillMaxWidth(), content = content)
    }
}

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
