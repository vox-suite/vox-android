package `in`.voxagent.mobile.phoneui

import `in`.voxagent.mobile.ui.voxGlass
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vox.theme.VoxColors as Dark
import com.vox.theme.VoxLightColors as Light
import `in`.voxagent.mobile.ui.theme.*

internal enum class Tone(val day: Color, val night: Color) {
    Sky(Light.Sky, Dark.Sky),
    Violet(Light.Violet, Dark.Violet),
    Mint(Light.Mint, Dark.Mint),
    Gold(Light.Gold, Dark.Gold),
    Teal(Light.Teal, Dark.Teal);

    val color: Color
        @Composable
        get() = if (MaterialTheme.colorScheme.background == Dark.Background) night else day
}

@Composable
internal fun Modifier.panel() =
    this.padding(horizontal = 16.dp, vertical = 3.dp)
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium)
        .clip(MaterialTheme.shapes.medium)
        .voxGlass()

@Composable
internal fun <T> Switcher(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    change: (T) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            .background(colors.surfaceVariant, MaterialTheme.shapes.medium)
            .padding(4.dp)
            .selectableGroup()
    ) {
        options.forEach { option ->
            val active = option == selected
            Box(
                Modifier.weight(1f)
                    .heightIn(min = 44.dp)
                    .clip(MaterialTheme.shapes.small)
                    .then(if (active) Modifier.voxGlass() else Modifier)
                    .background(if (active) colors.surface else Color.Transparent)
                    .selectable(active, role = Role.Tab, onClick = { change(option) }),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label(option),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (active) colors.onSurface else colors.onSurfaceVariant,
                )
            }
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
    GlyphFrame(color) { Icon(icon, null, tint = color, modifier = Modifier.size(22.dp)) }
}

@Composable
internal fun GlyphFrame(color: Color, content: @Composable () -> Unit) {
    Box(
        Modifier.size(40.dp)
            .background(color.copy(alpha = .10f), MaterialTheme.shapes.small)
            .border(1.dp, color.copy(alpha = .23f), MaterialTheme.shapes.small),
        contentAlignment = Alignment.Center,
    ) {
        content()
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
