package `in`.voxagent.mobile.phoneui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import com.vox.theme.VoxColors as Dark
import com.vox.theme.VoxLightColors as Light
import `in`.voxagent.mobile.ui.VoxLogo
import `in`.voxagent.mobile.ui.theme.*

@Composable
internal fun AppearancePicker(setting: AppearanceSetting) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.padding(horizontal = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Appearance", style = MaterialTheme.typography.titleLarge)
        Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Appearance.entries.forEach { mode ->
                val selected = mode == setting.mode
                Column(
                    Modifier.weight(1f)
                        .selectable(
                            selected,
                            role = Role.RadioButton,
                            onClick = { setting.select(mode) },
                        )
                ) {
                    val shape = MaterialTheme.shapes.medium
                    Box(
                        Modifier.fillMaxWidth()
                            .height(92.dp)
                            .clip(shape)
                            .border(
                                if (selected) 2.dp else 1.dp,
                                if (selected) colors.primary else colors.outline,
                                shape,
                            )
                    ) {
                        Preview(mode, setting.accent.swatch)
                        VoxLogo(
                            Modifier.align(Alignment.Center)
                                .offset(x = 13.dp, y = (-7).dp)
                                .clearAndSetSemantics {},
                            size = 44.dp,
                        )
                    }
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 42.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            when (mode) {
                                Appearance.Auto -> Icons.Rounded.DesktopWindows
                                Appearance.Light -> Icons.Rounded.WbSunny
                                Appearance.Dark -> Icons.Rounded.NightsStay
                            },
                            null,
                            Modifier.size(16.dp),
                            tint = colors.onSurfaceVariant,
                        )
                        Text(
                            mode.name,
                            Modifier.weight(1f).padding(start = 5.dp),
                            style = MaterialTheme.typography.labelLarge,
                        )
                        Box(
                            Modifier.size(16.dp)
                                .border(
                                    1.dp,
                                    if (selected) colors.primary else colors.outline,
                                    CircleShape,
                                )
                                .background(
                                    if (selected) colors.primary else Color.Transparent,
                                    CircleShape,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected)
                                Icon(
                                    Icons.Rounded.Check,
                                    null,
                                    Modifier.size(13.dp),
                                    tint = colors.onPrimary,
                                )
                        }
                    }
                }
            }
        }
        HorizontalDivider()
        Text("Accent color", style = MaterialTheme.typography.titleMedium)
        Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Accent.entries.forEach { accent ->
                val selected = accent == setting.accent
                Row(
                    Modifier.weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(MaterialTheme.shapes.medium)
                        .background(if (selected) colors.primaryContainer else Color.Transparent)
                        .selectable(
                            selected,
                            role = Role.RadioButton,
                            onClick = { setting.selectAccent(accent) },
                        ),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(18.dp).background(accent.swatch, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected)
                            Icon(
                                Icons.Rounded.Check,
                                null,
                                Modifier.size(14.dp),
                                tint = Dark.Background,
                            )
                    }
                    Text(
                        accent.name,
                        Modifier.padding(start = 6.dp),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@Composable
private fun Preview(mode: Appearance, accent: Color) {
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val center = Offset(.64f * w, .43f * h)
        fun DrawScope.workspace(dark: Boolean) {
            val line = if (dark) Dark.BorderStrong else Light.BorderStrong
            drawRect(if (dark) Dark.Background else Light.Background)
            drawRect(if (dark) Dark.Sidebar else Light.Sidebar, size = Size(w * .28f, h))
            drawLine(line, Offset(w * .28f, 0f), Offset(w * .28f, h))
            repeat(3) { drawCircle(line, 1.6.dp.toPx(), Offset(w * (.07f + it * .07f), h * .15f)) }
            repeat(4) {
                drawRoundRect(
                    if (it == 0) accent else line,
                    Offset(.05f * w, h * (.30f + it * .14f)),
                    Size(w * .17f, 3.dp.toPx()),
                    CornerRadius(3f),
                )
            }
            drawCircle(
                Brush.radialGradient(
                    listOf(accent.copy(alpha = .23f), Color.Transparent),
                    center,
                    h * .43f,
                ),
                h * .43f,
                center,
            )
            drawCircle(
                accent.copy(alpha = .55f),
                minOf(h * .28f, w * .30f),
                center,
                style =
                    Stroke(
                        1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f)),
                    ),
            )
            drawRoundRect(
                if (dark) Dark.SurfaceRaised else Light.SurfaceRaised,
                Offset(.40f * w, .79f * h),
                Size(.48f * w, .13f * h),
                CornerRadius(4.dp.toPx()),
            )
            repeat(3) {
                drawRoundRect(
                    if (it == 0) accent else line,
                    Offset((.45f + .14f * it) * w, h * .84f),
                    Size(.10f * w, .03f * h),
                    CornerRadius(3f),
                )
            }
        }
        workspace(mode == Appearance.Dark)
        if (mode == Appearance.Auto)
            clipPath(
                Path().apply {
                    moveTo(.57f * w, 0f)
                    lineTo(w, 0f)
                    lineTo(w, h)
                    lineTo(.43f * w, h)
                    close()
                }
            ) {
                workspace(true)
            }
    }
}
