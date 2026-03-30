package dev.suoxing.motionphoto.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = SkyBlueDark,
    onPrimary = Ink950,
    primaryContainer = Color(0xFF24478C),
    onPrimaryContainer = Color(0xFFE0E8FF),
    secondary = TealDark,
    onSecondary = Ink950,
    secondaryContainer = Color(0xFF1A4E4A),
    onSecondaryContainer = Color(0xFFD3FFF9),
    tertiary = AmberDark,
    onTertiary = Ink950,
    tertiaryContainer = Color(0xFF5C410F),
    onTertiaryContainer = Color(0xFFFFE3BE),
    background = Ink950,
    onBackground = Color(0xFFE7EDF7),
    surface = Ink900,
    onSurface = Color(0xFFE7EDF7),
    surfaceVariant = Color(0xFF243247),
    onSurfaceVariant = Slate300,
    error = ErrorRedDark,
    onError = Ink950,
    errorContainer = Color(0xFF7C2D24),
    onErrorContainer = Color(0xFFFFDAD4),
)

private val LightColorScheme = lightColorScheme(
    primary = SkyBlue,
    onPrimary = Snow,
    primaryContainer = Color(0xFFDDE6FF),
    onPrimaryContainer = Color(0xFF102B5F),
    secondary = Teal,
    onSecondary = Snow,
    secondaryContainer = Color(0xFFD5F5F1),
    onSecondaryContainer = Color(0xFF073F3B),
    tertiary = Amber,
    onTertiary = Snow,
    tertiaryContainer = Color(0xFFF9E0B9),
    onTertiaryContainer = Color(0xFF5F3C06),
    background = Cloud100,
    onBackground = Ink900,
    surface = Snow,
    onSurface = Ink900,
    surfaceVariant = Cloud200,
    onSurfaceVariant = Slate700,
    error = ErrorRed,
    onError = Snow,
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
)

@Composable
fun MotionPhotoTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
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
        content = content,
    )
}
