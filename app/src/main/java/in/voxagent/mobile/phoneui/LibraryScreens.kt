package `in`.voxagent.mobile.phoneui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.Instant
import kotlinx.serialization.json.*

@Composable
internal fun AccountsPage(api: Workspace, back: () -> Unit) {
    Column {
        PageTitle("Connections", back)
        Load(api, "connections", api::accounts) { accounts, refresh ->
            LazyColumn {
                item { Notice("Manage linked accounts in Vox Desktop.") }
                items(accounts) { account ->
                    ListItem(
                        headlineContent = { Text(account.display_name ?: account.provider) },
                        supportingContent = {
                            Text(account.provider + " · " + account.sync_state.replace('_', ' '))
                        },
                        leadingContent = { Glyph(Icons.Outlined.Link, Tone.Violet.color) },
                        modifier = Modifier.panel(),
                    )
                }
                item {
                    TextButton(onClick = refresh, modifier = Modifier.fillMaxWidth()) {
                        Text("Refresh")
                    }
                }
            }
        }
    }
}

@Composable
internal fun Meetings(api: Workspace, back: () -> Unit, callActive: Boolean) {
    val recording by `in`.voxagent.mobile.recordings.MeetingRecorder.started.collectAsState()
    var local by
        androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(recording != null) }
    var selected by remember { mutableStateOf<Meeting?>(null) }
    val current = selected
    if (current != null) {
        BackHandler { selected = null }
        Column {
            PageTitle("Meeting", { selected = null })
            if (recording != null) `in`.voxagent.mobile.recordings.RecordingStatus(recording)
            Load(current.id, "meeting", { api.meeting(current.id) }) { record, _ ->
                MeetingReader(current, record)
            }
        }
    } else {
        val syncRevision by `in`.voxagent.mobile.recordings.RecordingFiles.revision.collectAsState()
        val previous = remember(api, syncRevision) { mutableStateListOf<Meeting>() }
        Column {
            PageTitle("Meetings", back)
            Switcher(listOf(false, true), local, { if (it) "Recordings" else "Recaps" }) {
                local = it
            }
            if (local)
                `in`.voxagent.mobile.recordings.RecordingLibrary(callActive) { selected = it }
            else {
                if (recording != null) `in`.voxagent.mobile.recordings.RecordingStatus(recording)
                Load(previous.size to syncRevision, "meetings", { api.meetings(previous.size) }) {
                    records,
                    _ ->
                    val all = (previous + records).distinctBy { it.id }
                    if (all.isEmpty()) Notice("No meetings yet.")
                    LazyColumn {
                        items(all, key = { it.id }) { meeting ->
                            ListItem(
                                headlineContent = { Text(meeting.title) },
                                leadingContent = { Glyph(Icons.Outlined.GraphicEq) },
                                supportingContent = {
                                    Text(dateTime.format(Instant.ofEpochMilli(meeting.created_ms)))
                                },
                                modifier = Modifier.panel().clickable { selected = meeting },
                            )
                        }
                        if (records.size == 30)
                            item {
                                TextButton(onClick = { previous.addAll(records) }) {
                                    Text("Earlier meetings")
                                }
                            }
                    }
                }
            }
        }
    }
}

private fun JsonObject.text(name: String) = (get(name) as? JsonPrimitive)?.contentOrNull.orEmpty()

@Composable
internal fun MeetingReader(meeting: Meeting, record: JsonObject) {
    val paragraphs =
        remember(record) {
            val analysis = record["analysis"] as? JsonObject
            val response = analysis?.get("response") as? JsonObject
            val recap = response?.get("analysis") as? JsonObject
            val overview = recap?.get("overview") as? JsonArray
            buildList {
                    if (analysis?.text("stale") != "true") {
                        overview?.forEach { add(it.jsonObject.text("text")) }
                        for ((key, label) in
                            listOf(
                                "decisions" to "Decisions",
                                "open_questions" to "Open questions",
                                "actions" to "Action items",
                            )) {
                            val lines =
                                (recap?.get(key) as? JsonArray)
                                    .orEmpty()
                                    .map {
                                        it.jsonObject.text(
                                            if (key == "actions") "title" else "text"
                                        )
                                    }
                                    .filter(String::isNotBlank)
                            if (lines.isNotEmpty())
                                add(label + "\n" + lines.joinToString("\n") { "• $it" })
                        }
                    }
                    add(record.text("notes"))
                }
                .filter(String::isNotBlank)
        }
    val segments =
        remember(record) {
            (record["tracks"] as? JsonArray)
                .orEmpty()
                .flatMap { track ->
                    (track.jsonObject["segments"] as? JsonArray).orEmpty().map { it.jsonObject }
                }
                .sortedBy { it.text("start_ms").toLongOrNull() }
        }
    var transcript by remember(meeting.id) { mutableStateOf(paragraphs.isEmpty()) }
    if (segments.isNotEmpty() && paragraphs.isNotEmpty())
        Switcher(listOf(false, true), transcript, { if (it) "Transcript" else "Recap" }) {
            transcript = it
        }
    key(transcript) {
        LazyColumn(
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Text(
                    record.text("title").ifBlank { meeting.title },
                    style = MaterialTheme.typography.headlineSmall,
                )
            }
            item {
                Text(
                    dateTime.format(Instant.ofEpochMilli(meeting.created_ms)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                HorizontalDivider(Modifier.padding(top = 16.dp))
            }
            if (!transcript) items(paragraphs) { Text(it) }
            else
                items(segments) { segment ->
                    segment.text("start_ms").toLongOrNull()?.let {
                        val seconds = it / 1000
                        Text(
                            "%02d:%02d".format(seconds / 60, seconds % 60),
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                    Text(segment.text("text"))
                }
            if (segments.isEmpty() && paragraphs.isEmpty())
                item { Notice("No notes or transcript available.") }
        }
    }
}
