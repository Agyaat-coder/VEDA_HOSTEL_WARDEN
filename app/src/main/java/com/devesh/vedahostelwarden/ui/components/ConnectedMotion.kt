package com.devesh.vedahostelwarden.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sin

/** One continuous pill, rather than a different background fading in each tab. */
internal fun Modifier.fluidTabTrail(
    count: Int,
    position: () -> Float,
    color: Color,
    widthDp: Int
): Modifier = drawBehind {
    if (count <= 0 || size.width <= 0f) return@drawBehind
    val logical = position().coerceIn(0f, (count - 1).toFloat())
    val visual = if (layoutDirection == LayoutDirection.Rtl) count - 1f - logical else logical
    val slot = size.width / count
    val center = (visual + .5f) * slot
    val between = logical - floor(logical)
    val stretch = sin(between * Math.PI).toFloat().coerceIn(0f, 1f)
    val width = (widthDp.dp.toPx() * (1f + .27f * stretch)).coerceAtMost(slot * 1.12f)
    val height = 29.dp.toPx() * (1f - .08f * stretch)
    drawRoundRect(
        color = color,
        topLeft = Offset(center - width / 2f, 4.dp.toPx() + (29.dp.toPx() - height) / 2f),
        size = Size(width, height),
        cornerRadius = CornerRadius(height / 2f)
    )
}

/** Physical depth is driven by finger/pager motion, with no independent timer. */
internal fun Modifier.fluidPageDepth(distance: () -> Float): Modifier = graphicsLayer {
    val away = abs(distance()).coerceIn(0f, 1f)
    scaleX = 1f - .045f * away
    scaleY = 1f - .045f * away
    translationY = 12.dp.toPx() * away
}
