package com.devesh.vedahostelwarden.ui.theme
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.devesh.vedahostelwarden.data.repository.ThemeMode
import com.devesh.vedahostelwarden.data.util.findActivity

private val VedaStudentColorScheme = lightColorScheme(
    primary = VedaPrimaryNavy,
    onPrimary = Color.White,
    primaryContainer = VedaSoftBlueContainer,
    onPrimaryContainer = VedaPrimaryNavy,
    secondary = VedaSlateText,
    onSecondary = Color.White,
    background = VedaCanvasBg,
    onBackground = VedaDeepNavy,
    surface = VedaCardSurface,
    onSurface = VedaDeepNavy,
    surfaceVariant = VedaSoftBlueContainer,
    onSurfaceVariant = VedaSlateText,
    outline = VedaHairlineBorder,
    error = VedaRedText,
    onError = Color.White,
    errorContainer = VedaRedBg,
    onErrorContainer = VedaRedText
)

private val VedaDarkColorScheme = darkColorScheme(
    primary = Color(0xFF91B6FF),
    onPrimary = Color(0xFF090D19),
    primaryContainer = Color(0xFF243863),
    onPrimaryContainer = Color(0xFF91B6FF),
    secondary = Color(0xFFA0AEC0),
    onSecondary = Color(0xFF090D19),
    background = Color(0xFF090D19),
    onBackground = Color(0xFFF1F5FD),
    surface = Color(0xFF1C202E),
    onSurface = Color(0xFFF1F5FD),
    surfaceVariant = Color(0xFF272C3C),
    onSurfaceVariant = Color(0xFFA0AEC0),
    outline = Color(0xFF2B3C58),
    error = Color(0xFFE6A2A6),
    onError = Color(0xFF090D19),
    errorContainer = Color(0xFF3E2937),
    onErrorContainer = Color(0xFFE6A2A6)
)

// Semantic Extension Properties for Custom VEDA Design System Tokens
val ColorScheme.raisedSurface: Color
    @Composable
    @ReadOnlyComposable
    get() = surfaceVariant

val ColorScheme.success: Color
    @Composable
    @ReadOnlyComposable
    get() = if (background.red > 0.4f) Color(0xFF15803D) else Color(0xFF89CDB0)

val ColorScheme.successSoft: Color
    @Composable
    @ReadOnlyComposable
    get() = if (background.red > 0.4f) Color(0xFFDCFCE7) else Color(0xFF1C3C38)

val ColorScheme.warning: Color
    @Composable
    @ReadOnlyComposable
    get() = if (background.red > 0.4f) Color(0xFFB45309) else Color(0xFFE1C17C)

val ColorScheme.warningSoft: Color
    @Composable
    @ReadOnlyComposable
    get() = if (background.red > 0.4f) Color(0xFFFEF3C7) else Color(0xFF3A3427)

val ColorScheme.errorSoft: Color
    @Composable
    @ReadOnlyComposable
    get() = errorContainer

val ColorScheme.mutedText: Color
    @Composable
    @ReadOnlyComposable
    get() = if (background.red > 0.4f) Color(0xFF64748B) else Color(0xFFA0AEC0)


@Composable
fun VEDAHOSTELWARDENTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    darkTheme: Boolean = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    },
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) VedaDarkColorScheme else VedaStudentColorScheme
    val view = LocalView.current

    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window
            if (window != null) {
                val insetsController = WindowCompat.getInsetsController(window, view)
                insetsController.isAppearanceLightStatusBars = !darkTheme
                insetsController.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme.copy(
                background = animateColorAsState(colorScheme.background, tween(160), label = "background").value,
                surface = animateColorAsState(colorScheme.surface, tween(160), label = "surface").value,
                onSurface = animateColorAsState(colorScheme.onSurface, tween(160), label = "onSurface").value,
                onBackground = animateColorAsState(colorScheme.onBackground, tween(160), label = "onBackground").value,
            ),
        typography = Typography,
        shapes = VedaShapes.materialShapes,
        content = content
    )
}

