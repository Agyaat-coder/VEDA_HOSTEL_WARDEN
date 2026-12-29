package com.devesh.vedahostelwarden.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color

// ==================================================
// OFFICIAL VEDA STUDENT APP DESIGN SYSTEM TOKENS
// ==================================================

// Canvas & Surface Colors
val VedaCanvasBg = Color(0xFFF4F5F9)            // Soft cool gray background
val VedaCardSurface = Color(0xFFFFFFFF)          // Pure white card surface
val VedaHairlineBorder = Color(0xFFE8EEF5)       // Hairline subtle card border
val VedaInputBg = Color(0xFFFFFFFF)              // Pure white input surface
val VedaInputBorder = Color(0xFFE2E8F0)          // Input border

// Typography Colors
val VedaDeepNavy = Color(0xFF0F1E36)             // Primary headings deep navy
val VedaSlateText = Color(0xFF64748B)            // Subtitles & metadata slate gray
val VedaMutedText = Color(0xFF94A3B8)            // Muted placeholder text

// Brand & Icon Colors
val VedaPrimaryNavy = Color(0xFF214CC9)          // Primary action deep navy button & icon tint
val VedaSoftBlueContainer = Color(0xFFEBF2FE)    // Icon container soft-blue fill & active tab pill

// Status Pill Colors
val VedaGreenBg = Color(0xFFDCFCE7)              // ACTIVATED / PUBLISHED soft green bg
val VedaGreenText = Color(0xFF15803D)            // ACTIVATED / PUBLISHED green text

val VedaAmberBg = Color(0xFFFEF3C7)              // PENDING / UPCOMING / UNMARKED soft amber bg
val VedaAmberText = Color(0xFFB45309)            // PENDING / UPCOMING / UNMARKED amber text

val VedaSlateBg = Color(0xFFF1F5F9)              // CLOSED / DRAFT / INACTIVE soft slate bg
val VedaSlatePillText = Color(0xFF64748B)        // CLOSED / DRAFT / INACTIVE slate text

val VedaRedBg = Color(0xFFFEE2E2)                // ABSENT / ERROR soft red bg
val VedaRedText = Color(0xFFB91C1C)              // ABSENT / ERROR red text

object VedaColors {
    val Primary: Color
        @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.primary

    val Background: Color
        @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.background

    val Surface: Color
        @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.surface

    val Border: Color
        @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.outline

    val TextPrimary: Color
        @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.onBackground

    val TextSecondary: Color
        @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.onSurfaceVariant

    val TextMuted: Color
        @Composable @ReadOnlyComposable get() = VedaSlateText

    val InfoBg: Color
        @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.primaryContainer

    val InfoBorder: Color
        @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.outline

    val DashedBorder: Color
        @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.outline

    val SuccessBg: Color
        @Composable @ReadOnlyComposable get() = VedaGreenBg

    val SuccessText: Color
        @Composable @ReadOnlyComposable get() = VedaGreenText

    val PendingBg: Color
        @Composable @ReadOnlyComposable get() = VedaAmberBg

    val PendingText: Color
        @Composable @ReadOnlyComposable get() = VedaAmberText

    val DangerBg: Color
        @Composable @ReadOnlyComposable get() = VedaRedBg

    val DangerText: Color
        @Composable @ReadOnlyComposable get() = VedaRedText

    val NeutralBg: Color
        @Composable @ReadOnlyComposable get() = VedaSlateBg

    val NeutralText: Color
        @Composable @ReadOnlyComposable get() = VedaSlatePillText

    val DisabledBg: Color
        @Composable @ReadOnlyComposable get() = VedaSlateBg

    val DisabledText: Color
        @Composable @ReadOnlyComposable get() = VedaSlateText
}

// Legacy Aliases
val VedaCanvasLight = VedaCanvasBg
val VedaSurfaceLight = VedaCardSurface
val VedaRaisedLight = VedaSoftBlueContainer
val VedaBorderLight = VedaHairlineBorder
val VedaAccentLight = VedaPrimaryNavy
val VedaAccentSoftLight = VedaSoftBlueContainer
val VedaInkLight = VedaDeepNavy
val VedaMutedLight = VedaSlateText
val VedaGreenLight = VedaGreenText
val VedaGreenSoftLight = VedaGreenBg
val VedaAmberLight = VedaAmberText
val VedaAmberSoftLight = VedaAmberBg
val VedaRedLight = VedaRedText
val VedaRedSoftLight = VedaRedBg

val VedaCanvasDark = VedaCanvasBg
val VedaSurfaceDark = VedaCardSurface
val VedaRaisedDark = VedaSoftBlueContainer
val VedaBorderDark = VedaHairlineBorder
val VedaAccentDark = VedaPrimaryNavy
val VedaAccentSoftDark = VedaSoftBlueContainer
val VedaInkDark = VedaDeepNavy
val VedaMutedDark = VedaSlateText
val VedaGreenDark = VedaGreenText
val VedaGreenSoftDark = VedaGreenBg
val VedaAmberDark = VedaAmberText
val VedaAmberSoftDark = VedaAmberBg
val VedaRedDark = VedaRedText
val VedaRedSoftDark = VedaRedBg

val VedaNavyBackground = VedaCanvasBg
val VedaNavySurface = VedaCardSurface
val VedaCardBackground = VedaCardSurface
val VedaCardBorder = VedaHairlineBorder
val VedaBluePrimary = VedaPrimaryNavy
val VedaBlueLight = Color(0xFF3B82F6)
val VedaBlueDark = VedaSoftBlueContainer
val VedaTextPrimary = VedaDeepNavy
val VedaTextSecondary = VedaSlateText
val VedaTextMuted = VedaSlateText
val VedaSuccessGreen = VedaGreenText
val VedaSuccessBg = VedaGreenBg
val VedaWarningYellow = VedaAmberText
val VedaWarningBg = VedaAmberBg
val VedaDangerRed = VedaRedText
val VedaDangerBg = VedaRedBg
val VedaChipBackground = VedaSoftBlueContainer
val VedaSky = Color(0xFF38BDF8)
val VedaPurple = Color(0xFFC084FC)
val VedaOrange = Color(0xFFFB923C)

// Legacy / Direct Color Aliases
val EmeraldGreen = VedaGreenText
val EmeraldGreenBg = VedaGreenBg
val AmberWarning = VedaAmberText
val AmberWarningBg = VedaAmberBg
val DeepNavy = VedaDeepNavy
val SlateGray = VedaSlateText
val CrimsonRed = VedaRedText


