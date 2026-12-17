package `in`.voxagent.mobile.phoneui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

internal val dateTime =
    DateTimeFormatter.ofPattern("d MMM · h:mm a").withZone(ZoneId.systemDefault())

@Composable
internal fun TaskLine(task: Task, open: () -> Unit) {
    ListItem(
        headlineContent = { Text(task.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        supportingContent = {
            Text(
                dateTime.format(Instant.parse(task.due)) +
                    (task.remaining_minutes?.let { "   ·   $it min" } ?: "")
            )
        },
        leadingContent = {
            Glyph(
                if (task.state == "done") Icons.Outlined.CheckCircle
                else Icons.Outlined.RadioButtonUnchecked
            )
        },
        modifier =
            Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                .clip(MaterialTheme.shapes.medium)
                .clickable(onClick = open),
    )
}

private val stages = mapOf("confirmed" to "To do", "suggested" to "Suggested", "done" to "Done")

@Composable
internal fun Tasks(api: Workspace) {
    var stage by rememberSaveable { mutableStateOf("confirmed") }
    var selected by remember { mutableStateOf<Task?>(null) }
    var adding by remember { mutableStateOf(false) }
    Column {
        PageTitle("Tasks") {
            FilledTonalIconButton(onClick = { adding = true }) {
                Icon(Icons.Outlined.Add, "New task")
            }
        }
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            stages.forEach { (value, title) ->
                FilterChip(stage == value, { stage = value }, { Text(title) })
            }
        }
        Load(api, "tasks", api::tasks) { tasks, reload ->
            val visible = tasks.filter { it.state == stage }.sortedBy { Instant.parse(it.due) }
            if (visible.isEmpty()) Notice("No tasks here yet.")
            LazyColumn {
                items(visible, key = { it.id }) { task -> TaskLine(task) { selected = task } }
            }
            if (adding || selected != null)
                TaskSheet(
                    api,
                    selected,
                    {
                        adding = false
                        selected = null
                    },
                ) {
                    stage = it
                    reload()
                }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TaskSheet(api: Workspace, task: Task?, close: () -> Unit, saved: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf("") }
    var due by remember {
        mutableStateOf(LocalDateTime.now().plusHours(1).withSecond(0).withNano(0))
    }
    val request = remember(title, due) { UUID.randomUUID() }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    fun save(state: String) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                if (task == null)
                    api.addTask(title, due.atZone(ZoneId.systemDefault()).toInstant(), request)
                else api.changeTask(task, state)
                saved(state)
                close()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failed = true
            } finally {
                busy = false
            }
        }
    }
    ModalBottomSheet(onDismissRequest = { if (!busy) close() }) {
        Column(
            Modifier.fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(task?.title ?: "New task", style = MaterialTheme.typography.headlineSmall)
            if (task == null) {
                OutlinedTextField(
                    title,
                    { title = it },
                    Modifier.fillMaxWidth(),
                    enabled = !busy,
                    label = { Text("What needs doing?") },
                )
                TextButton(
                    enabled = !busy,
                    onClick = {
                        DatePickerDialog(
                                context,
                                { _, y, m, d ->
                                    TimePickerDialog(
                                            context,
                                            { _, h, min ->
                                                due = LocalDateTime.of(y, m + 1, d, h, min)
                                            },
                                            due.hour,
                                            due.minute,
                                            android.text.format.DateFormat.is24HourFormat(context),
                                        )
                                        .show()
                                },
                                due.year,
                                due.monthValue - 1,
                                due.dayOfMonth,
                            )
                            .show()
                    },
                ) {
                    Text("Due " + dateTime.format(due.atZone(ZoneId.systemDefault())))
                }
                Button(onClick = { save("confirmed") }, enabled = title.isNotBlank() && !busy) {
                    Text("Add task")
                }
            } else {
                Text("Due " + dateTime.format(Instant.parse(task.due)))
                task.description?.takeIf { it.isNotBlank() }?.let { Text(it) }
                val target = if (task.state == "confirmed") "done" else "confirmed"
                Button(onClick = { save(target) }, enabled = !busy) {
                    Text(if (target == "done") "Mark done" else "Move to To do")
                }
            }
            if (busy) LinearProgressIndicator()
            if (failed) Text("Couldn’t save. Try again.", color = MaterialTheme.colorScheme.error)
        }
    }
}
