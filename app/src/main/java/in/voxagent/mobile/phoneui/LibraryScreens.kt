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
                        leadingContent = { Glyph(Icons.Outlined.Link) },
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
internal fun Meetings(api: Workspace, back: () -> Unit) {
    var selected by remember { mutableStateOf<Meeting?>(null) }
    val current = selected
    if (current != null) {
        BackHandler { selected = null }
        Column {
            PageTitle("Meeting", { selected = null })
            Load(current.id, "meeting", { api.meeting(current.id) }) { record, _ ->
                MeetingReader(current, record)
            }
        }
    } else {
        val previous = remember(api) { mutableStateListOf<Meeting>() }
        Column {
            PageTitle("Meetings", back)
            Load(previous.size, "meetings", { api.meetings(previous.size) }) { records, _ ->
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
                            modifier = Modifier.clickable { selected = meeting },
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

private fun JsonObject.text(name: String) = (get(name) as? JsonPrimitive)?.contentOrNull.orEmpty()

@Composable
private fun MeetingReader(meeting: Meeting, record: JsonObject) {
    val paragraphs =
        remember(record) {
            val analysis = record["analysis"] as? JsonObject
            val response = analysis?.get("response") as? JsonObject
            val recap = response?.get("analysis") as? JsonObject
            val overview = recap?.get("overview") as? JsonArray
            buildList {
                    if (analysis?.text("stale") != "true")
                        overview?.forEach { add(it.jsonObject.text("text")) }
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
    LazyColumn(
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item { Text(meeting.title, style = MaterialTheme.typography.headlineSmall) }
        items(paragraphs) { Text(it) }
        if (segments.isNotEmpty())
            item { Text("Transcript", style = MaterialTheme.typography.titleLarge) }
        items(segments) { Text(it.text("text")) }
        if (segments.isEmpty() && paragraphs.isEmpty())
            item { Notice("No notes or transcript available.") }
    }
}
