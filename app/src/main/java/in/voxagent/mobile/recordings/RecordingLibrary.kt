package `in`.voxagent.mobile.recordings

import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.os.Build
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.work.WorkInfo
import androidx.work.WorkManager
import `in`.voxagent.mobile.phoneui.*
import java.io.File
import java.time.Instant
import kotlinx.coroutines.*

@Composable
internal fun RecordingStatus(start: Long?) {
    val context = LocalContext.current
    var seconds by remember(start) { mutableLongStateOf(0) }
    LaunchedEffect(start) {
        if (start != null && start > 0)
            while (true) {
                seconds = (SystemClock.elapsedRealtime() - start) / 1000
                delay(500)
            }
    }
    Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.FiberManualRecord, null, tint = MaterialTheme.colorScheme.error)
            Spacer(Modifier.width(8.dp))
            Text(
                if (start == 0L) "Starting…"
                else "Recording %02d:%02d".format(seconds / 60, seconds % 60),
                Modifier.weight(1f),
            )
            TextButton(enabled = start != 0L, onClick = { MeetingRecorder.stop(context) }) {
                Text("Stop and save")
            }
        }
    }
}

@Composable
internal fun RecordingLibrary(callActive: Boolean, open: (Meeting) -> Unit = {}) {
    val context = LocalContext.current
    val folder = remember(context) { runCatching { RecordingFiles.folder(context) }.getOrNull() }
    if (folder == null) {
        Notice("Sign in again to access recordings.")
        return
    }
    val revision by RecordingFiles.revision.collectAsState()
    val start by MeetingRecorder.started.collectAsState()
    val failure by MeetingRecorder.failure.collectAsState()
    var files by remember(folder) { mutableStateOf(emptyList<File>()) }
    LaunchedEffect(folder, revision) {
        files =
            withContext(Dispatchers.IO) {
                folder
                    .listFiles()
                    .orEmpty()
                    .filter { it.isFile && it.extension in setOf("wav", "m4a", "audio") }
                    .sortedByDescending { it.lastModified() }
            }
    }
    var error by remember { mutableStateOf<String?>(null) }
    var sync by remember { mutableStateOf(true) }
    var upload by remember { mutableStateOf<File?>(null) }
    var importingPrompt by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    var importing by remember { mutableStateOf(false) }
    var playing by remember { mutableStateOf<File?>(null) }
    var remove by remember { mutableStateOf<File?>(null) }
    val scope = rememberCoroutineScope()
    val permissions =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            if (
                ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                    PackageManager.PERMISSION_GRANTED && !callActive
            )
                MeetingRecorder.start(context, sync)
            else error = "Allow microphone access and end any active call to record."
        }
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null)
                scope.launch {
                    importing = true
                    try {
                        withContext(Dispatchers.IO) {
                            RecordingFiles.importAudio(context, folder, uri)
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        error =
                            "Choose a playable audio file up to 512 MB and check available space."
                    } finally {
                        importing = false
                    }
                }
        }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { playing = null }
    LaunchedEffect(callActive, start) { if (callActive || start != null) playing = null }
    playing?.let { file ->
        DisposableEffect(file) {
            val player = MediaPlayer()
            player.setOnCompletionListener { playing = null }
            player.setOnErrorListener { _, _, _ ->
                error = "Couldn’t play this file."
                playing = null
                true
            }
            player.setOnPreparedListener { if (playing == file) it.start() }
            try {
                player.setDataSource(file.path)
                player.prepareAsync()
            } catch (_: Exception) {
                error = "Couldn’t open this recording."
                playing = null
            }
            onDispose { player.release() }
        }
    }
    val disclosure =
        "Vox sends audio to Core and its AI provider for transcription. Your transcript and summary sync to Meetings. Get everyone’s consent first."
    if (importingPrompt || upload != null)
        AlertDialog(
            onDismissRequest = {
                importingPrompt = false
                upload = null
            },
            title = {
                Text(if (importingPrompt) "Import and transcribe?" else "Transcribe and sync?")
            },
            text = { Text(disclosure) },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (importingPrompt) picker.launch(arrayOf("audio/*"))
                        else upload?.let { MeetingWorker.enqueue(context, it) }
                        importingPrompt = false
                        upload = null
                    }
                ) {
                    Text(if (importingPrompt) "Choose audio" else "Continue")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        importingPrompt = false
                        upload = null
                    }
                ) {
                    Text("Cancel")
                }
            },
        )
    if (confirm)
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Record a meeting?") },
            text = {
                Column {
                    Text("Vox uses your microphone until you stop, even with the screen locked.")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = sync, onCheckedChange = { sync = it })
                        Text("Transcribe and sync")
                    }
                    Text(
                        if (sync) disclosure
                        else "Get everyone’s consent. Audio stays on this phone.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !callActive,
                    onClick = {
                        confirm = false
                        permissions.launch(
                            buildList {
                                    add(Manifest.permission.RECORD_AUDIO)
                                    if (Build.VERSION.SDK_INT >= 33)
                                        add(Manifest.permission.POST_NOTIFICATIONS)
                                }
                                .toTypedArray()
                        )
                    },
                ) {
                    Text("Start recording")
                }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } },
        )
    remove?.let { file ->
        AlertDialog(
            onDismissRequest = { remove = null },
            title = { Text("Delete this recording?") },
            text = {
                Text(
                    "This deletes the audio from this phone and stops pending processing. Any transcript or summary already synced to Core remains in Meetings."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (playing == file) playing = null
                        if (file.delete()) {
                            WorkManager.getInstance(context).cancelUniqueWork(file.meetingId)
                            scope.launch(Dispatchers.IO) { file.checkpoints.deleteRecursively() }
                            RecordingFiles.revision.value++
                        } else error = "Couldn’t delete the recording."
                        remove = null
                    }
                ) {
                    Text("Delete")
                }
            },
            dismissButton = { TextButton(onClick = { remove = null }) { Text("Cancel") } },
        )
    }
    if (start != null) RecordingStatus(start)
    LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(vertical = 8.dp)) {
        item {
            Column(
                Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (start == null && !callActive)
                    Button(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        shape = MaterialTheme.shapes.medium,
                        onClick = {
                            playing = null
                            error = null
                            confirm = true
                        },
                    ) {
                        Icon(Icons.Rounded.Mic, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Record meeting")
                    }
                if (start == null) {
                    OutlinedButton(
                        enabled = !importing && !callActive,
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        onClick = {
                            error = null
                            importingPrompt = true
                        },
                    ) {
                        Text(if (importing) "Importing…" else "Import call or meeting audio")
                    }
                    Text(
                        "Record Vox calls from the call controls. For other calls, import audio saved by your phone or calling app.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else
                    Text(
                        "Recording microphone audio on this phone. You can lock the screen or switch apps.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                (error ?: failure)?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Text(
                    "On this phone",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(top = 12.dp),
                )
                if (files.isEmpty())
                    Text("No recordings yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        items(files, key = { it.name }) { file ->
            val active = playing == file
            ListItem(
                modifier = Modifier.panel(),
                headlineContent = { Text(file.recordingTitle) },
                supportingContent = {
                    Column {
                        Text(dateTime.format(Instant.ofEpochMilli(file.lastModified())))
                        val work by
                            remember(file) {
                                    WorkManager.getInstance(context)
                                        .getWorkInfosForUniqueWorkFlow(file.meetingId)
                                }
                                .collectAsState(initial = null)
                        val info = work?.firstOrNull()
                        val saved by
                            produceState<Pair<Boolean, Boolean>?>(
                                null,
                                file,
                                revision,
                                info?.state,
                            ) {
                                value =
                                    withContext(Dispatchers.IO) {
                                        File(file.checkpoints, "synced").exists() to
                                            File(file.checkpoints, "published").exists()
                                    }
                            }
                        val complete =
                            saved?.first == true || info?.state == WorkInfo.State.SUCCEEDED
                        val busy = info?.state?.isFinished == false
                        when {
                            complete -> Text("Synced to Core")
                            busy ->
                                Text(
                                    info?.progress?.getString("status")
                                        ?: if ((info?.runAttemptCount ?: 0) > 0) "Waiting to retry…"
                                        else "Queued for sync"
                                )
                            info?.state == WorkInfo.State.FAILED ->
                                Text(
                                    info.outputData.getString("status") ?: "Sync failed",
                                    color = MaterialTheme.colorScheme.error,
                                )
                        }
                        if (complete || saved?.second == true)
                            TextButton(
                                onClick = {
                                    open(
                                        Meeting(file.meetingId, file.recordingTitle, file.createdMs)
                                    )
                                }
                            ) {
                                Text(if (complete) "Open recap" else "Open transcript")
                            }
                        if (work != null && saved != null && !complete && !busy)
                            TextButton(onClick = { upload = file }) {
                                Text(if (info == null) "Transcribe and sync" else "Retry sync")
                            }
                    }
                },
                leadingContent = {
                    IconButton(
                        enabled = !callActive && start == null,
                        onClick = {
                            playing = if (active) null else file
                            error = null
                        },
                    ) {
                        Icon(
                            if (active) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                            if (active) "Stop playback" else "Play recording",
                        )
                    }
                },
                trailingContent = {
                    IconButton(onClick = { remove = file }) {
                        Icon(Icons.Rounded.DeleteOutline, "Delete recording")
                    }
                },
            )
        }
    }
}
