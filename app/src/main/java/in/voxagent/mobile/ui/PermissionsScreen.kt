package `in`.voxagent.mobile.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import `in`.voxagent.mobile.phoneui.Glyph
import `in`.voxagent.mobile.ui.theme.*

@Composable
fun PermissionsScreen(
    micOn: Boolean,
    locationOn: Boolean,
    onToggleMic: (Boolean) -> Unit,
    onToggleLocation: (Boolean) -> Unit,
    onOpenSettings: () -> Unit,
    onAllowAll: () -> Unit,
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)
    Column(
        Modifier.fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        VoxLogo(size = 72.dp)
        Text(
            "Choose what to share",
            style = MaterialTheme.typography.headlineLarge,
            fontFamily = VoxSpaceGroteskFontFamily,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            "Both permissions are optional. You can change them later in your account.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Permission("Microphone", "Talk to Vox during voice calls.", micOn, onToggleMic) {
            Glyph(Icons.Outlined.Mic)
        }
        Permission(
            "Location",
            "Show your position while the map is open.",
            locationOn,
            onToggleLocation,
        ) {
            Glyph(Icons.Outlined.LocationOn)
        }
        TextButton(onClick = onOpenSettings) { Text("Android app settings") }
        Button(
            shape = MaterialTheme.shapes.medium,
            onClick = onClose,
            modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
        ) {
            Text(if (!micOn && !locationOn) "Continue without access" else "Continue")
        }
        if (!micOn && !locationOn)
            OutlinedButton(
                shape = MaterialTheme.shapes.medium,
                onClick = onAllowAll,
                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
            ) {
                Text("Allow both")
            }
    }
}

@Composable
private fun Permission(
    title: String,
    summary: String,
    enabled: Boolean,
    toggle: (Boolean) -> Unit,
    icon: @Composable () -> Unit,
) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(summary) },
        leadingContent = icon,
        trailingContent = { Switch(enabled, null) },
        modifier =
            Modifier.border(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant,
                    MaterialTheme.shapes.medium,
                )
                .clip(MaterialTheme.shapes.medium)
                .toggleable(value = enabled, role = Role.Switch, onValueChange = toggle),
    )
}
