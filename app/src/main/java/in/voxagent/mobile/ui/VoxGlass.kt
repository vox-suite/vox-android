package `in`.voxagent.mobile.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

/** Apply inside a clipped surface. Keep the center clear for text and controls. */
@Composable
internal fun Modifier.voxGlass(): Modifier {
    val colors = MaterialTheme.colorScheme
    val light = colors.surface.luminance() > .5f
    val tint = colors.primary.copy(alpha = if (light) .08f else .13f)
    return drawWithCache {
        val height = size.height.coerceAtLeast(1f)
        val shine = Brush.radialGradient(
            listOf(Color.White.copy(alpha = if (light) .20f else .14f), Color.Transparent),
            center = Offset(size.width * .13f, -height * .3f),
            radius = height * 1.2f,
        )
        val reflection = Brush.radialGradient(
            listOf(tint, Color.Transparent),
            center = Offset(size.width * .94f, height * 1.18f),
            radius = height,
        )
        val edge = Brush.verticalGradient(
            listOf(Color.White.copy(alpha = .23f), Color.Transparent),
            endY = 2.dp.toPx(),
        )
        onDrawWithContent {
            drawContent()
            drawRect(shine)
            drawRect(reflection)
            drawRect(edge)
        }
    }
}
