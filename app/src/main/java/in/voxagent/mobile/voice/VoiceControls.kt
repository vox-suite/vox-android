package `in`.voxagent.mobile.voice

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.unit.dp

@Composable
fun VoiceControls(
    status: VoiceStatus,
    muted: Boolean,
    speaking: Boolean,
    onMute: () -> Unit,
    onStop: () -> Unit,
    onSend: (String) -> Boolean,
    modifier: Modifier = Modifier,
) {
    var text by remember { mutableStateOf("") }
    var typing by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val active = status == VoiceStatus.ACTIVE
    Surface(modifier = modifier, tonalElevation = 4.dp) {
        Column(
            Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    when {
                        !active -> "Connecting…"
                        muted -> "Mic muted"
                        speaking -> "Vox is speaking"
                        else -> "Listening"
                    },
                    Modifier.weight(1f).padding(horizontal = 6.dp),
                    style = MaterialTheme.typography.titleMedium,
                )
                if (active) {
                    IconToggleButton(typing, { typing = it }) {
                        Icon(Icons.Outlined.Keyboard, "Type to Vox")
                    }
                    IconButton(onClick = onMute) {
                        Icon(
                            if (muted) Icons.Outlined.MicOff else Icons.Outlined.Mic,
                            if (muted) "Unmute microphone" else "Mute microphone",
                        )
                    }
                }
                FilledIconButton(
                    onClick = onStop,
                    modifier = Modifier.size(52.dp),
                    colors =
                        IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.error
                        ),
                ) {
                    Icon(Icons.Outlined.CallEnd, "End call")
                }
            }
            if (typing && active)
                OutlinedTextField(
                    text,
                    {
                        text = it.take(2000)
                        failed = false
                    },
                    Modifier.fillMaxWidth(),
                    label = { Text("Type to Vox") },
                    singleLine = true,
                    isError = failed,
                    supportingText =
                        if (failed) {
                            { Text("Couldn’t send. Try again.") }
                        } else null,
                    trailingIcon = {
                        IconButton(
                            enabled = text.isNotBlank(),
                            onClick = {
                                failed = !onSend(text.trim())
                                if (!failed) text = ""
                            },
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.Send, "Send")
                        }
                    },
                )
        }
    }
}
