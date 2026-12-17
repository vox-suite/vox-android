package `in`.voxagent.mobile.timeline

import android.app.DatePickerDialog
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import `in`.voxagent.mobile.auth.SessionStore
import `in`.voxagent.mobile.control.LocalAppControl
import `in`.voxagent.mobile.net.LiveHub
import `in`.voxagent.mobile.phoneui.*
import `in`.voxagent.mobile.spans.Span
import `in`.voxagent.mobile.usesCore
import java.time.*
import java.time.format.DateTimeFormatter

@Composable
fun TimelineScreen(token: () -> String?) {
    val context = LocalContext.current
    val session = remember(context) { SessionStore(context) }
    val userId = session.getUserId() ?: session.getUserEmail()
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val vm =
        viewModel<TimelineViewModel>(
            key =
                "timeline:${userId?.let(TimelinePersistence::userKey)}:${ZoneId.systemDefault().id}:${TimelinePersistence.sessionEpoch()}",
            factory =
                viewModelFactory {
                    initializer {
                        TimelineViewModel(session::currentToken, context.noBackupFilesDir, userId)
                    }
                },
        )
    val ui by vm.ui.collectAsState()
    val control = LocalAppControl.current
    val filter = control?.context?.collectAsState()?.value?.timeline
    LaunchedEffect(filter) { vm.applyFilter(filter) }
    LaunchedEffect(ui.filter) {
        if (filter != null && vm.ui.value.filter == null) control.patch { it.copy(timeline = null) }
    }
    LaunchedEffect(vm) {
        if (!usesCore) {
            val live = LiveHub.get(token)
            live.start()
            live.events.collect {
                if (it.type == "timeline_updated" || it.type == "live_reconnected")
                    vm.scheduleRefresh()
            }
        }
    }
    DisposableEffect(owner, vm) {
        val observer =
            androidx.lifecycle.LifecycleEventObserver { _, event ->
                if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) vm.scheduleRefresh()
            }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    var selected by remember { mutableStateOf<Span?>(null) }
    Column {
        PageTitle("Timeline") {
            TextButton(onClick = vm::today) { Text("Today") }
            IconButton(
                onClick = {
                    val day = ui.selectedDay
                    DatePickerDialog(
                            context,
                            { _, y, m, d -> vm.openDay(LocalDate.of(y, m + 1, d)) },
                            day.year,
                            day.monthValue - 1,
                            day.dayOfMonth,
                        )
                        .show()
                }
            ) {
                Icon(Icons.Outlined.CalendarMonth, "Pick a date")
            }
        }
        if (filter == null) {
            DateControls(ui, vm)
        } else
            TextButton(
                onClick = {
                    control.patch { it.copy(timeline = null) }
                    vm.applyFilter(null)
                }
            ) {
                Text("Clear spending filter")
            }
        if (ui.error.isNotBlank()) Notice("Couldn’t refresh activity.", vm::reload)
        PullToRefreshBox(ui.loading, vm::reload, Modifier.weight(1f)) {
            if (ui.mode == ViewMode.Month)
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val gridHeight = maxHeight.coerceAtLeast(440.dp)
                    Box(Modifier.verticalScroll(rememberScrollState())) {
                        Box(Modifier.height(gridHeight)) {
                            MonthGrid(ui.anchor, ui.dayCounts, vm::openDay)
                        }
                    }
                }
            else
                key(ui.anchor, ui.mode, ui.groupValue) {
                    Agenda(ui, vm::loadMore) { selected = it }
                }
        }
    }
    selected?.let { EventSheet(it, token) { selected = null } }
}

@Composable
private fun DateControls(ui: TimelineUi, vm: TimelineViewModel) {
    val day = ui.anchor
    val label =
        when (ui.mode) {
            ViewMode.Day -> day.format(DateTimeFormatter.ofPattern("EEEE, d MMM"))
            ViewMode.Week ->
                day.format(DateTimeFormatter.ofPattern("d MMM")) +
                    " – " +
                    day.plusDays(6).format(DateTimeFormatter.ofPattern("d MMM"))
            ViewMode.Month -> day.format(DateTimeFormatter.ofPattern("MMMM yyyy"))
        }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        IconButton(onClick = vm::previous) { Icon(Icons.Outlined.ChevronLeft, "Previous period") }
        Text(label, style = MaterialTheme.typography.titleMedium)
        IconButton(onClick = vm::next) { Icon(Icons.Outlined.ChevronRight, "Next period") }
    }
    SingleChoiceSegmentedButtonRow(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        ViewMode.entries.forEachIndexed { i, mode ->
            SegmentedButton(
                ui.mode == mode,
                { vm.setMode(mode) },
                SegmentedButtonDefaults.itemShape(i, ViewMode.entries.size),
            ) {
                Text(mode.name)
            }
        }
    }
    if (ui.groups.size > 1)
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(ui.groupValue == null, { vm.selectGroup(null) }, { Text("All") })
            ui.groups.forEach { group ->
                FilterChip(
                    ui.groupValue == group.value,
                    { vm.selectGroup(group.value) },
                    { Text(group.label) },
                )
            }
        }
}

@Composable
internal fun Agenda(ui: TimelineUi, more: (LocalDate) -> Unit, select: (Span) -> Unit) {
    val grouped =
        remember(ui.spans) {
            ui.spans
                .sortedByDescending { it.startMs }
                .groupBy {
                    it.startMs?.let { ms ->
                        Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate()
                    }
                }
        }
    val days =
        if (ui.filter != null) grouped.keys.filterNotNull().sortedDescending()
        else if (ui.mode == ViewMode.Day) listOf(ui.anchor) else ui.days.reversed()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 12.dp)) {
        if (!ui.loading && ui.error.isBlank() && days.none { grouped[it]?.isNotEmpty() == true })
            item { Notice("No activity for this period.") }
        days.forEach { day ->
            val events = grouped[day].orEmpty()
            if (events.isNotEmpty() && days.size > 1)
                item {
                    Text(
                        day.format(DateTimeFormatter.ofPattern("EEEE, d MMM")),
                        Modifier.padding(20.dp, 12.dp),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            items(events, key = { it.id }) { span -> EventRow(span, false) { select(span) } }
            if (ui.filter == null && day in ui.moreDays)
                item {
                    TextButton(onClick = { more(day) }, modifier = Modifier.fillMaxWidth()) {
                        Text("Load earlier events")
                    }
                }
        }
        if (ui.filter != null && ui.hasMore)
            item { TextButton(onClick = { more(ui.anchor) }) { Text("Load more") } }
    }
}
