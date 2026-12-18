package `in`.voxagent.mobile.phoneui

import androidx.compose.ui.draw.clip
import `in`.voxagent.mobile.ui.voxGlass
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
                dateTime.format(Instant.parse(task.due)),
                color =
                    if (
                        task.state == "confirmed" && Instant.parse(task.due).isBefore(Instant.now())
                    )
                        MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        trailingContent = { task.remaining_minutes?.let { Text("$it min") } },
        leadingContent = {
            val done = task.state == "done"
            Icon(
                if (done) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                null,
                tint = if (done) Tone.Mint.color else MaterialTheme.colorScheme.primary,
            )
        },
        modifier = Modifier.panel().clickable(onClick = open),
    )
}

@Composable
internal fun TaskProgress(tasks: List<Task>) {
    val total = tasks.count { it.state == "confirmed" || it.state == "done" }
    if (total == 0) return
    val done = tasks.count { it.state == "done" }
    Row(
        Modifier.padding(horizontal = 22.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(
            progress = { done.toFloat() / total },
            modifier = Modifier.size(38.dp),
            trackColor = MaterialTheme.colorScheme.outlineVariant,
            strokeWidth = 4.dp,
        )
        Spacer(Modifier.width(14.dp))
        Column {
            Text("${total - done} remaining", style = MaterialTheme.typography.titleMedium)
            Text(
                "$done of $total completed",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private val stages = mapOf("confirmed" to "To do", "suggested" to "Suggested", "done" to "Done")

@Composable
internal fun Tasks(api: Workspace) {
    var stage by rememberSaveable { mutableStateOf("confirmed") }
    var selected by remember { mutableStateOf<Task?>(null) }
    var adding by remember { mutableStateOf(false) }
    Column {
        TaskHeader(stage, { adding = true }) { stage = it }
        Load(api, "tasks", api::tasks) { tasks, reload ->
            TaskProgress(tasks)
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
                Button(
                    modifier = Modifier.clip(MaterialTheme.shapes.medium).voxGlass(),
                    shape = MaterialTheme.shapes.medium,
                    onClick = { save("confirmed") },
                    enabled = title.isNotBlank() && !busy,
                ) {
                    Text("Add task")
                }
            } else {
                Text("Due " + dateTime.format(Instant.parse(task.due)))
                task.description?.takeIf { it.isNotBlank() }?.let { Text(it) }
                val target = if (task.state == "confirmed") "done" else "confirmed"
                Button(
                    modifier = Modifier.clip(MaterialTheme.shapes.medium).voxGlass(),
                    shape = MaterialTheme.shapes.medium,
                    onClick = { save(target) },
                    enabled = !busy,
                ) {
                    Text(if (target == "done") "Mark done" else "Move to To do")
                }
            }
            if (busy) LinearProgressIndicator()
            if (failed) Text("Couldn’t save. Try again.", color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
internal fun TaskHeader(stage: String, add: () -> Unit, select: (String) -> Unit) {
    PageTitle("Tasks") {
        FilledIconButton(onClick = add, shape = MaterialTheme.shapes.medium) {
            Icon(Icons.Outlined.Add, "New task")
        }
    }
    Switcher(stages.keys.toList(), stage, stages::getValue, select)
}
