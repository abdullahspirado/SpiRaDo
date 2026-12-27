package com.example.ui.theme.hoda

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * Unified Hoda shape scale:
 * - Cards: 20dp
 * - Chips / soft rows: 16dp
 * - Capsule buttons & active nav pill: 28dp
 * - Small icons / icon tiles: 12dp
 */
object HodaShapeTokens {
    val iconBox = RoundedCornerShape(12.dp)
    val chip = RoundedCornerShape(16.dp)
    val card = RoundedCornerShape(20.dp)
    val capsule = RoundedCornerShape(28.dp)
    val circle = CircleShape
}

val HodaShapes = Shapes(
    small = HodaShapeTokens.iconBox,
    medium = HodaShapeTokens.chip,
    large = HodaShapeTokens.card,
    extraLarge = HodaShapeTokens.capsule,
)
