package id.campusmart.app.core.designsystem

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

object CsShape {
    val band = RoundedCornerShape(24.dp)
    val sheet = RoundedCornerShape(24.dp)
    val card = RoundedCornerShape(16.dp)
    val button = RoundedCornerShape(14.dp)
    val chip = RoundedCornerShape(8.dp)
    val segmented = RoundedCornerShape(10.dp)
}

val CsShapes = Shapes(
    extraSmall = CsShape.chip,
    small = CsShape.segmented,
    medium = CsShape.card,
    large = CsShape.sheet,
    extraLarge = CsShape.sheet,
)
