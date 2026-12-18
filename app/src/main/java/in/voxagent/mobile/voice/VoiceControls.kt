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
import `in`.voxagent.mobile.ui.VoxLogo

@Composable
fun VoiceControls(
    status: VoiceStatus,
    muted: Boolean,
    speaking: Boolean,
    recording: Boolean,
    onRecord: () -> Unit,
    onStopRecording: () -> Unit,
    onMute: () -> Unit,
    onStop: () -> Unit,
    onSend: (String) -> Boolean,
    modifier: Modifier = Modifier,
) {
    var text by remember { mutableStateOf("") }
    var typing by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val active = status == VoiceStatus.ACTIVE
    var confirm by remember { mutableStateOf(false) }
    if (confirm && active)
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Record this Vox call?") },
            text = {
                Text(
                    "Get everyone’s consent first. Both sides are saved on this phone. Vox sends audio to Core and its AI provider for transcription and syncs the transcript and summary to Meetings."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirm = false
                        onRecord()
                    }
                ) {
                    Text("Start recording")
                }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } },
        )
    Surface(modifier = modifier, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(
            Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                VoxLogo(size = 42.dp, animated = speaking || !active)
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
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError,
                        ),
                ) {
                    Icon(Icons.Outlined.CallEnd, "End call")
                }
            }
            if (active)
                TextButton(
                    onClick = { if (recording) onStopRecording() else confirm = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        if (recording) Icons.Outlined.StopCircle
                        else Icons.Outlined.FiberManualRecord,
                        null,
                        tint = MaterialTheme.colorScheme.error,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(if (recording) "Recording · Stop and save" else "Record Vox call")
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
