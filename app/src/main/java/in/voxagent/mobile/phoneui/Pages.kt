package `in`.voxagent.mobile.phoneui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import `in`.voxagent.mobile.auth.UserProfile
import `in`.voxagent.mobile.connections.ConnectionsScreen
import `in`.voxagent.mobile.map.MissionMapBackground
import `in`.voxagent.mobile.projects.ProjectsScreen
import `in`.voxagent.mobile.pulse.PulseScreen
import `in`.voxagent.mobile.spaces.SpacesScreen
import `in`.voxagent.mobile.timeline.*
import `in`.voxagent.mobile.ui.Destination
import `in`.voxagent.mobile.ui.VoxUserAvatar
import `in`.voxagent.mobile.ui.theme.LocalAppearance
import `in`.voxagent.mobile.updates.UpdatesScreen
import `in`.voxagent.mobile.usesCore

@Composable
internal fun PhonePages(
    page: Destination,
    token: String,
    profile: UserProfile,
    locationAllowed: Boolean,
    permissionsReady: Boolean,
    callActive: Boolean,
    go: (Destination) -> Unit,
    back: () -> Unit,
    homeInsets: PaddingValues,
    sync: (() -> Unit)?,
    permissions: (() -> Unit)?,
    signOut: () -> Unit,
) {
    val api = remember(token) { Workspace(token) }
    val latest by rememberUpdatedState(token)
    val bearer = remember { { latest } }
    val state = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
    state.SaveableStateProvider(page.route) {
        when (page) {
            Destination.Home -> Today(api, profile, go, locationAllowed, bearer, homeInsets)
            Destination.Timeline -> TimelineScreen(bearer)
            Destination.Tasks -> if (usesCore) Tasks(api) else ProjectsScreen(bearer, 0.dp)
            Destination.Chat -> Ask(api, back)
            Destination.Library -> Library(go)
            Destination.Profile ->
                Profile(profile, back, permissionsReady, sync, permissions, signOut)
            Destination.Meetings -> Meetings(api, back, callActive)
            Destination.Map ->
                Box(Modifier.fillMaxSize()) {
                    MissionMapBackground(Modifier.fillMaxSize(), locationAllowed, bearer)
                    FilledTonalIconButton(onClick = back, modifier = Modifier.padding(12.dp)) {
                        Icon(Icons.Outlined.Close, "Close map")
                    }
                }
            Destination.Connections ->
                if (usesCore) AccountsPage(api, back) else ConnectionsScreen(bearer, 0.dp, back)
            Destination.Projects -> ProjectsScreen(bearer, 0.dp)
            Destination.Spaces -> SpacesScreen(bearer, 0.dp)
            Destination.Pulse -> PulseScreen(bearer, 0.dp)
            Destination.Updates -> UpdatesScreen(bearer, 0.dp)
        }
    }
}

@Composable
internal fun Library(go: (Destination) -> Unit, core: Boolean = usesCore) {
    val pages = buildList {
        if (core) add(Destination.Meetings to Icons.Outlined.GraphicEq)
        add(Destination.Connections to Icons.Outlined.Link)
        add(Destination.Map to Icons.Outlined.Map)
        if (!core) {
            add(Destination.Spaces to Icons.Outlined.GridView)
            add(Destination.Pulse to Icons.Outlined.Insights)
            add(Destination.Projects to Icons.Outlined.Folder)
            add(Destination.Updates to Icons.Outlined.Notifications)
        }
        add(Destination.Profile to Icons.Outlined.Person)
    }
    LazyColumn {
        item { PageTitle("Library") }
        items(pages) { (page, icon) ->
            ListItem(
                headlineContent = { Text(page.title) },
                supportingContent = {
                    val subtitle =
                        when (page) {
                            Destination.Meetings -> "Recaps and transcripts"
                            Destination.Connections -> "Linked accounts and sync status"
                            Destination.Map -> "Explore your surroundings"
                            Destination.Profile -> "Profile and permissions"
                            else -> null
                        }
                    if (subtitle != null) Text(subtitle)
                },
                leadingContent = {
                    val tone =
                        when (page) {
                            Destination.Connections -> Tone.Violet
                            Destination.Map -> Tone.Teal
                            Destination.Profile -> Tone.Gold
                            else -> Tone.Sky
                        }
                    Glyph(icon, tone.color)
                },
                trailingContent = { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null) },
                modifier = Modifier.panel().clickable { go(page) },
            )
        }
    }
}

@Composable
internal fun Profile(
    profile: UserProfile,
    back: () -> Unit,
    permissionsReady: Boolean,
    sync: (() -> Unit)?,
    permissions: (() -> Unit)?,
    signOut: () -> Unit,
) {
    var confirm by remember { mutableStateOf(false) }
    Column(Modifier.verticalScroll(rememberScrollState())) {
        PageTitle("Settings", back)
        Text(
            "Account",
            Modifier.padding(start = 18.dp, bottom = 10.dp),
            style = MaterialTheme.typography.titleLarge,
        )
        ListItem(
            headlineContent = { Text(profile.displayName ?: "Vox account") },
            supportingContent = { Text(profile.email.orEmpty()) },
            leadingContent = {
                VoxUserAvatar(profile.avatarUrl, profile.displayName, size = 48.dp)
            },
            modifier = Modifier.panel(),
        )
        if (permissions != null)
            ListItem(
                headlineContent = { Text("Permissions") },
                supportingContent = {
                    Text(
                        if (permissionsReady) "Microphone and location enabled"
                        else "Manage microphone and location"
                    )
                },
                leadingContent = { Glyph(Icons.Outlined.Tune) },
                modifier = Modifier.panel().clickable(onClick = permissions),
            )
        if (sync != null)
            TextButton(onClick = sync, modifier = Modifier.padding(horizontal = 12.dp)) {
                Text("Refresh profile")
            }
        LocalAppearance.current?.let {
            Spacer(Modifier.height(16.dp))
            AppearancePicker(it)
        }
        OutlinedButton(
            onClick = { confirm = true },
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.padding(16.dp).fillMaxWidth().heightIn(min = 48.dp),
        ) {
            Text("Sign out", color = MaterialTheme.colorScheme.error)
        }
    }
    if (confirm)
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Sign out of Vox?") },
            confirmButton = { TextButton(onClick = signOut) { Text("Sign out") } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } },
        )
}
