package `in`.voxagent.mobile.phoneui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import kotlinx.coroutines.CancellationException

@Composable
internal fun <T : Any> Load(
    key: Any,
    label: String,
    request: suspend () -> T,
    content: @Composable (T, () -> Unit) -> Unit,
) {
    var value by remember(key) { mutableStateOf<T?>(null) }
    var failed by remember(key) { mutableStateOf(false) }
    var attempt by remember(key) { mutableIntStateOf(0) }
    var loading by remember(key) { mutableStateOf(true) }
    LaunchedEffect(key, attempt) {
        failed = false
        loading = true
        try {
            value = request()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            failed = true
        } finally {
            loading = false
        }
    }
    if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
    if (failed) Notice("Couldn’t load $label.") { attempt++ }
    value?.let { content(it) { attempt++ } }
}
