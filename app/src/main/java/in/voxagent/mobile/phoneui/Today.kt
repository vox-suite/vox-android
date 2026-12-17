package `in`.voxagent.mobile.phoneui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.voxagent.mobile.auth.UserProfile
import `in`.voxagent.mobile.spans.Span
import `in`.voxagent.mobile.timeline.*
import `in`.voxagent.mobile.ui.*
import `in`.voxagent.mobile.ui.theme.*
import `in`.voxagent.mobile.usesCore
import java.time.*
import java.time.format.DateTimeFormatter

@Composable
internal fun Today(
    api: Workspace,
    profile: UserProfile,
    go: (Destination) -> Unit,
    talk: () -> Unit,
    bearer: () -> String,
) {
    var selected by remember { mutableStateOf<Span?>(null) }
    LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
        item { Welcome(profile, go, talk) }
        if (usesCore)
            item {
                Section("Up next") { go(Destination.Tasks) }
                Column {
                    Load(api, "tasks", api::tasks) { tasks, _ ->
                        val next =
                            tasks
                                .filter { it.state == "confirmed" }
                                .sortedBy { Instant.parse(it.due) }
                                .take(2)
                        if (next.isEmpty()) Notice("You’re caught up.")
                        next.forEach { task -> TaskLine(task) { go(Destination.Tasks) } }
                    }
                }
            }
        item {
            Section("Recent activity") { go(Destination.Timeline) }
            Column {
                Load(
                    api,
                    "activity",
                    {
                        val now = ZonedDateTime.now()
                        TimelineApi.query(
                                bearer(),
                                now.minusDays(7).toInstant().toString(),
                                now.toInstant().toString(),
                                null,
                                null,
                            )
                            .events
                            .take(4)
                    },
                ) { events, _ ->
                    if (events.isEmpty()) Notice("No activity in the last seven days.")
                    events.forEach { entry ->
                        val span = entry.asSpan()
                        EventRow(span, true) { selected = span }
                    }
                }
            }
        }
    }
    selected?.let { EventSheet(it, bearer) { selected = null } }
}

@Composable
internal fun Welcome(profile: UserProfile, go: (Destination) -> Unit, talk: () -> Unit) {
    val now = LocalDateTime.now()
    val greeting =
        when (now.hour) {
            in 5..11 -> "Good morning"
            in 12..17 -> "Good afternoon"
            else -> "Good evening"
        }
    val name = profile.displayName?.trim()?.substringBefore(' ')?.takeIf { it.isNotBlank() }
    Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            VoxLogo(size = 30.dp, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(10.dp))
            Text(
                now.format(DateTimeFormatter.ofPattern("EEEE, d MMM")),
                Modifier.weight(1f),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            IconButton(
                onClick = { go(Destination.Profile) },
                modifier = Modifier.semantics { contentDescription = "Your account" },
            ) {
                VoxUserAvatar(profile.avatarUrl, profile.displayName, size = 38.dp)
            }
        }
        Text(
            greeting + (name?.let { ", $it" } ?: ""),
            Modifier.padding(vertical = 18.dp),
            fontFamily = VoxSpaceGroteskFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 32.sp,
            lineHeight = 36.sp,
            letterSpacing = (-.7).sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Column(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF112344), Color(0xFF252451), Color(0xFF17253D))
                    )
                )
        ) {
            VoiceArt(Modifier.fillMaxWidth().height(100.dp))
            Row(
                Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = talk,
                    modifier = Modifier.weight(1f).heightIn(min = 50.dp),
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFCCDCFF),
                            contentColor = Color(0xFF102345),
                        ),
                    contentPadding = PaddingValues(10.dp),
                ) {
                    Icon(Icons.Outlined.GraphicEq, null)
                    Spacer(Modifier.width(6.dp))
                    Text("Talk to Vox")
                }
                val target = if (usesCore) Destination.Chat else Destination.Map
                FilledTonalButton(
                    onClick = { go(target) },
                    modifier = Modifier.weight(1f).heightIn(min = 50.dp),
                    colors =
                        ButtonDefaults.filledTonalButtonColors(
                            containerColor = Color.White.copy(.12f),
                            contentColor = Color.White,
                        ),
                    contentPadding = PaddingValues(10.dp),
                ) {
                    Icon(
                        if (usesCore) Icons.Outlined.ChatBubbleOutline else Icons.Outlined.Map,
                        null,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (usesCore) "Type" else "Map")
                }
            }
        }
    }
}

@Composable
internal fun Section(title: String, open: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .clickable(onClick = open)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            Modifier.weight(1f),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
        )
        Icon(
            Icons.AutoMirrored.Outlined.ArrowForward,
            "See all",
            tint = MaterialTheme.colorScheme.primary,
        )
    }
}
