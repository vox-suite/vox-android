package `in`.voxagent.mobile.phoneui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import `in`.voxagent.mobile.ui.theme.*
import kotlin.math.*

/** Static contour lines keep the idle voice surface inexpensive. */
@Composable
fun VoiceArt(modifier: Modifier = Modifier) {
    val strokes = remember { listOf(Color(0xFF86FAE4), Color(0xFF83C0FF), Color(0xFFB39AFE)) }
    Canvas(modifier) {
        val paint = Brush.horizontalGradient(strokes)
        for (line in 0..35) {
            val phase = line / 35f
            val path = Path()
            for (i in 0..144) {
                val x = i / 144f
                val envelope = sin(PI * x).toFloat()
                val wave = sin(10f * x + 3f * phase) * .28f + sin(16f * x - phase * 2f) * .13f
                val y = .53f + envelope * wave + (phase - .5f) * .19f
                if (i == 0) path.moveTo(0f, y * size.height)
                else path.lineTo(x * size.width, y * size.height)
            }
            drawPath(
                path,
                paint,
                alpha = .35f + .6f * phase,
                style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()),
            )
        }
    }
}

@Composable
fun PageTitle(
    title: String,
    onBack: (() -> Unit)? = null,
    action: @Composable RowScope.() -> Unit = {},
) {
    Row(
        Modifier.fillMaxWidth()
            .padding(
                start = if (onBack == null) 20.dp else 6.dp,
                end = 10.dp,
                top = 10.dp,
                bottom = 10.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null)
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") }
        Text(
            title,
            Modifier.weight(1f),
            style = MaterialTheme.typography.headlineMedium,
            fontFamily = VoxSpaceGroteskFontFamily,
            fontWeight = FontWeight.SemiBold,
        )
        action()
    }
}

@Composable
fun Glyph(icon: ImageVector, color: Color = MaterialTheme.colorScheme.primary) {
    Box(
        Modifier.size(44.dp).background(color.copy(alpha = .13f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(22.dp))
    }
}

@Composable
fun Notice(message: String, retry: (() -> Unit)? = null) {
    Column(
        Modifier.fillMaxWidth().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            message,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
        if (retry != null) TextButton(onClick = retry) { Text("Try again") }
    }
}
