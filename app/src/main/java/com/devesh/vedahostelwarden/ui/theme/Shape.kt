package com.devesh.vedahostelwarden.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

object VedaShapes {
    val small: Shape = RoundedCornerShape(12.dp)      // Icon containers, buttons, inputs (12.dp)
    val medium: Shape = RoundedCornerShape(16.dp)     // Search bar (16.dp)
    val card: Shape = RoundedCornerShape(20.dp)       // Card Surfaces (20.dp)
    val nav: Shape = RoundedCornerShape(28.dp)        // Bottom Navigation Bar (28.dp)
    val pill: Shape = RoundedCornerShape(50)          // Status Pills (50)
    val large: Shape = RoundedCornerShape(24.dp)      // Dialogs, modal bottom sheets
    val circle: Shape = CircleShape                  // Avatars, round action buttons

    val materialShapes = Shapes(
        small = RoundedCornerShape(12.dp),
        medium = RoundedCornerShape(16.dp),
        large = RoundedCornerShape(20.dp),
        extraLarge = RoundedCornerShape(24.dp)
    )
}
