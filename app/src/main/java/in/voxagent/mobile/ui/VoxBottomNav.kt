package `in`.voxagent.mobile.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private val tabs =
    listOf(
        Destination.Home to Icons.Outlined.Home,
        Destination.Timeline to Icons.Outlined.History,
        Destination.Tasks to Icons.Outlined.CheckCircleOutline,
        Destination.Library to Icons.Outlined.GridView,
    )

@Composable
fun VoxBottomNav(
    destination: Destination,
    onDestination: (Destination) -> Unit,
    onTalk: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val selected =
        when (destination) {
            Destination.Chat -> Destination.Home
            Destination.Profile,
            Destination.Map,
            Destination.Meetings,
            Destination.Connections,
            Destination.Pulse,
            Destination.Spaces,
            Destination.Projects,
            Destination.Updates -> Destination.Library
            else -> destination
        }
    NavigationBar(
        modifier,
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
    ) {
        tabs.forEachIndexed { index, (page, icon) ->
            if (index == 2) {
                FilledIconButton(onClick = onTalk, modifier = Modifier.size(56.dp)) {
                    Icon(Icons.Outlined.Mic, "Talk to Vox", Modifier.size(28.dp))
                }
            }
            NavigationBarItem(
                selected = selected == page,
                onClick = { onDestination(page) },
                icon = { Icon(icon, null) },
                label = { Text(page.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                colors =
                    NavigationBarItemDefaults.colors(
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
            )
        }
    }
}
