package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val StudyClockDarkScheme = darkColorScheme(
    primary = StudyBlue,
    onPrimary = TextPrimary,
    primaryContainer = StudyBlueContainer,
    onPrimaryContainer = StudyCyan,
    secondary = BreakOrange,
    onSecondary = TextPrimary,
    secondaryContainer = BreakOrangeContainer,
    onSecondaryContainer = BreakAmber,
    tertiary = StatusGreen,
    onTertiary = VoidBlack,
    background = VoidBlack,
    onBackground = TextPrimary,
    surface = SurfaceDark,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceCard,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = VoidBlack,
    surfaceContainerLow = ObsidianBg,
    surfaceContainer = SurfaceDark,
    surfaceContainerHigh = SurfaceCard,
    surfaceContainerHighest = SurfaceElevated,
    outline = HairlineBorder,
    outlineVariant = DialTrack,
    error = AlarmRed,
    onError = TextPrimary,
    errorContainer = AlarmRedContainer,
    onErrorContainer = AlarmRed
)

private val StudyClockShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun StudyClockTheme(
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = false
                isAppearanceLightNavigationBars = false
            }
        }
    }

    MaterialTheme(
        colorScheme = StudyClockDarkScheme,
        typography = Typography,
        shapes = StudyClockShapes,
        content = content
    )
}
