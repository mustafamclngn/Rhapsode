package com.mustafamclngn.rhapsode.ui.theme

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The Rhapsode logo: two beamed notes with curled heads (same shapes as rhapsode-logo.svg). */
val RhapsodeLogoVector: ImageVector by lazy {
    ImageVector.Builder(
        name = "RhapsodeLogo",
        defaultWidth = 49.dp,
        defaultHeight = 46.dp,
        viewportWidth = 98f,
        viewportHeight = 92f,
    ).apply {
        val stroke = SolidColor(Color.White)
        // Left stem curling into the left note head
        path(stroke = stroke, strokeLineWidth = 5.5f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
            moveTo(28f, 26f)
            curveTo(40f, 34f, 44f, 62f, 36f, 76f)
            curveTo(30f, 86f, 14f, 86f, 10f, 76f)
            curveTo(6f, 66f, 18f, 59f, 26f, 67f)
        }
        // Beam rising to the peak
        path(stroke = stroke, strokeLineWidth = 5.5f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
            moveTo(28f, 26f)
            curveTo(42f, 34f, 56f, 26f, 58f, 6f)
        }
        // Right stem sweeping down into the right note head
        path(stroke = stroke, strokeLineWidth = 5.5f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) {
            moveTo(58f, 6f)
            curveTo(62f, 28f, 84f, 46f, 88f, 64f)
            curveTo(92f, 80f, 76f, 88f, 64f, 85f)
            curveTo(52f, 82f, 50f, 68f, 58f, 63f)
            curveTo(65f, 59f, 72f, 65f, 69f, 72f)
        }
    }.build()
}

@Composable
fun RhapsodeLogo(
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    color: Color = RhapsodeColors.Gold,
) {
    Icon(
        imageVector = RhapsodeLogoVector,
        contentDescription = "Rhapsode logo",
        tint = color,
        modifier = modifier.size(size),
    )
}
