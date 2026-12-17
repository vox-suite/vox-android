package `in`.voxagent.mobile.phoneui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun Ask(api: Workspace, back: () -> Unit) {
    val scope = rememberCoroutineScope()
    val messages = remember(api) { mutableStateListOf<String>() }
    var draft by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val list = rememberLazyListState()
    LaunchedEffect(messages.size, busy) {
        if (messages.isNotEmpty()) list.animateScrollToItem(messages.lastIndex)
    }
    Column {
        PageTitle("Ask Vox", back)
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            list,
            contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (messages.isEmpty())
                item {
                    Text("What can I help with?", style = MaterialTheme.typography.headlineSmall)
                    listOf(
                            "What’s due today?",
                            "Summarize my latest meeting",
                            "What did I do yesterday?",
                        )
                        .forEach { SuggestionChip(onClick = { draft = it }, label = { Text(it) }) }
                }
            items(messages.size) { index ->
                val mine = index % 2 == 0
                Column(
                    Modifier.fillMaxWidth(),
                    horizontalAlignment = if (mine) Alignment.End else Alignment.Start,
                ) {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color =
                            if (mine) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surface,
                    ) {
                        Text(messages[index], Modifier.padding(16.dp))
                    }
                }
            }
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (failed) Text("Couldn’t reach Vox. Try again.", Modifier.padding(horizontal = 18.dp))
        OutlinedTextField(
            draft,
            { draft = it.take(2000) },
            Modifier.fillMaxWidth().padding(12.dp),
            enabled = !busy,
            maxLines = 4,
            placeholder = { Text("Ask a question") },
            shape = MaterialTheme.shapes.large,
            trailingIcon = {
                IconButton(
                    enabled = !busy && draft.isNotBlank(),
                    onClick = {
                        val question = draft.trim()
                        busy = true
                        failed = false
                        draft = ""
                        messages.add(question)
                        scope.launch {
                            try {
                                messages.add(api.ask(question))
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                messages.removeAt(messages.lastIndex)
                                draft = question
                                failed = true
                            } finally {
                                busy = false
                            }
                        }
                    },
                ) {
                    Icon(Icons.AutoMirrored.Outlined.Send, "Send question")
                }
            },
        )
    }
}
