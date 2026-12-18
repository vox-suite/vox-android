package `in`.voxagent.mobile.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val tabs =
    listOf(Destination.Home, Destination.Timeline, Destination.Tasks, Destination.Library)

@Composable
fun VoxBottomNav(
    destination: Destination,
    onDestination: (Destination) -> Unit,
    onTalk: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val selected =
        when (destination) {
            Destination.Chat -> Destination.Home
            in tabs -> destination
            else -> Destination.Library
        }
    val colors = MaterialTheme.colorScheme
    Box(
        modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = colors.surface.copy(alpha = .97f),
            shadowElevation = 10.dp,
            border = BorderStroke(1.dp, colors.outlineVariant),
        ) {
            Row(
                Modifier.widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .heightIn(min = 72.dp)
                    .voxGlass()
                    .padding(6.dp)
                    .selectableGroup(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabs.forEachIndexed { index, page ->
                    if (index == 2) {
                        IconButton(
                            onClick = onTalk,
                            modifier =
                                Modifier.size(60.dp).semantics {
                                    contentDescription = "Talk to Vox"
                                },
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(Color(0xFF26354D), Color(0xFF070C16), Color(0xFF111F36)),
                                        ),
                                    )
                                    .border(
                                        1.dp,
                                        Brush.linearGradient(
                                            listOf(Color(0xAAE2F1FF), Color(0x33324259), colors.primary),
                                        ),
                                        CircleShape,
                                    )
                                    .voxGlass(),
                                contentAlignment = Alignment.Center,
                            ) {
                                VoxLogo(
                                    modifier = Modifier.clearAndSetSemantics {},
                                    size = 46.dp,
                                    animated = true,
                                )
                            }
                        }
                    }
                    val active = page == selected
                    val tint by
                        animateColorAsState(if (active) colors.primary else colors.onSurfaceVariant)
                    Column(
                        Modifier.weight(1f)
                            .clip(CircleShape)
                            .selectable(active, role = Role.Tab, onClick = { onDestination(page) })
                            .padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        DockIcon(page, tint, active)
                        Text(
                            page.title,
                            color = tint,
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            maxLines = 1,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DockIcon(page: Destination, tint: Color, active: Boolean) {
    Canvas(Modifier.size(25.dp)) {
        val u = size.width / 24
        val stroke = Stroke(1.85f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun point(x: Float, y: Float) = Offset(x * u, y * u)
        fun line(x: Float, y: Float, x2: Float, y2: Float) =
            drawLine(tint, point(x, y), point(x2, y2), stroke.width, StrokeCap.Round)
        fun tile(x: Float, y: Float, w: Float, h: Float, r: Float) {
            val size = Size(w * u, h * u)
            if (active)
                drawRoundRect(tint.copy(alpha = .20f), point(x, y), size, CornerRadius(r * u))
            drawRoundRect(tint, point(x, y), size, CornerRadius(r * u), stroke)
        }
        when (page) {
            Destination.Home -> {
                val house =
                    Path().apply {
                        moveTo(2.7f * u, 11 * u)
                        quadraticTo(2.7f * u, 9 * u, 4 * u, 8 * u)
                        lineTo(9.5f * u, 3.5f * u)
                        quadraticTo(12 * u, 1.5f * u, 14.5f * u, 3.5f * u)
                        lineTo(20 * u, 8 * u)
                        quadraticTo(21.3f * u, 9 * u, 21.3f * u, 11 * u)
                        lineTo(20.5f * u, 18 * u)
                        quadraticTo(20 * u, 21 * u, 17 * u, 21 * u)
                        lineTo(7 * u, 21 * u)
                        quadraticTo(4 * u, 21 * u, 3.5f * u, 18 * u)
                        close()
                    }
                if (active) drawPath(house, tint.copy(alpha = .20f))
                drawPath(house, tint, style = stroke)
                line(10f, 16.5f, 14f, 16.5f)
            }
            Destination.Timeline -> {
                line(5f, 5f, 5f, 19f)
                listOf(5f, 12f, 19f).forEachIndexed { i, y ->
                    drawCircle(tint, 2.2f * u, point(5f, y))
                    line(11f, y, if (i == 1) 16f else 20f, y)
                }
            }
            Destination.Tasks -> {
                tile(3f, 3f, 18f, 18f, 6f)
                line(8f, 12f, 11f, 15f)
                line(11f, 15f, 16f, 9f)
            }
            Destination.Library -> {
                tile(2f, 4f, 5f, 16f, 2.4f)
                tile(10f, 4f, 4f, 16f, 2f)
                line(17.5f, 6f, 21.5f, 19f)
            }
            else -> Unit
        }
    }
}
