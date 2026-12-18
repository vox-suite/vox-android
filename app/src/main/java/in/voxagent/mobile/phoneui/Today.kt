package `in`.voxagent.mobile.phoneui

import `in`.voxagent.mobile.ui.voxGlass
import android.animation.ValueAnimator
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import `in`.voxagent.mobile.auth.UserProfile
import `in`.voxagent.mobile.map.MissionMapBackground
import `in`.voxagent.mobile.ui.*
import `in`.voxagent.mobile.ui.theme.VoxSpaceGroteskFontFamily
import `in`.voxagent.mobile.usesCore
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

@Composable
internal fun Today(
    api: Workspace,
    profile: UserProfile,
    go: (Destination) -> Unit,
    location: Boolean,
    bearer: () -> String?,
    insets: PaddingValues,
) {
    var highlight by remember(api) { mutableStateOf<Highlight?>(null) }
    var loading by remember(api) { mutableStateOf(usesCore) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(api, lifecycle) {
        if (usesCore)
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    try {
                        highlight = api.home()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        highlight = null
                    }
                    loading = false
                    delay(if (highlight == null) 300_000L else 10_800_000L)
                }
            }
    }
    HomeMap(profile, go, location, bearer, insets, highlight, loading)
}

@Composable
internal fun HomeMap(
    profile: UserProfile,
    go: (Destination) -> Unit,
    location: Boolean,
    bearer: () -> String?,
    insets: PaddingValues,
    highlight: Highlight?,
    loading: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    var rotating by rememberSaveable { mutableStateOf(ValueAnimator.areAnimatorsEnabled()) }
    var showCredits by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(showCredits) {
        if (showCredits) {
            delay(5000)
            showCredits = false
        }
    }
    Box(Modifier.fillMaxSize()) {
        MissionMapBackground(
            Modifier.fillMaxSize(),
            location,
            bearer,
            home = true,
            rotating = rotating,
            onGesture = {
                rotating = false
                showCredits = false
            },
        )
        Box(
            Modifier.matchParentSize()
                .background(
                    Brush.verticalGradient(
                        0f to colors.background,
                        .15f to colors.background.copy(alpha = .89f),
                        .39f to Color.Transparent,
                        .60f to Color.Transparent,
                        .90f to colors.background.copy(alpha = .72f),
                        1f to colors.background,
                    )
                )
        )
        BoxWithConstraints(Modifier.fillMaxSize().padding(insets).padding(horizontal = 18.dp)) {
            val room = maxHeight
            val compact = room < 370.dp
            Row(
                Modifier.fillMaxWidth().padding(top = if (compact) 0.dp else 18.dp),
                verticalAlignment = Alignment.Top,
            ) {
                HomeClock(profile.displayName, Modifier.weight(1f), compact)
                IconButton(
                    onClick = { go(Destination.Profile) },
                    modifier = Modifier.semantics { contentDescription = "Your account" },
                ) {
                    VoxUserAvatar(profile.avatarUrl, profile.displayName, size = 40.dp)
                }
            }
            Column(
                Modifier.align(Alignment.BottomCenter).widthIn(max = 540.dp).padding(bottom = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) {
                        if (showCredits)
                            Text(
                                "OpenFreeMap · © OpenMapTiles\n© OpenStreetMap contributors",
                                style = MaterialTheme.typography.labelSmall,
                                modifier =
                                    Modifier.background(
                                            colors.surface.copy(alpha = .84f),
                                            MaterialTheme.shapes.small,
                                        )
                                        .padding(6.dp),
                            )
                    }
                    MapInfo { showCredits = false }
                    if (ValueAnimator.areAnimatorsEnabled())
                        FilledTonalIconButton(onClick = { rotating = !rotating }) {
                            Icon(
                                if (rotating) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                if (rotating) "Pause map rotation" else "Resume map rotation",
                            )
                        }
                    if (usesCore)
                        FilledTonalIconButton(onClick = { go(Destination.Chat) }) {
                            Icon(Icons.Rounded.ChatBubbleOutline, "Ask by text")
                        }
                }
                if (!compact || room > 205.dp) InsightCard(highlight, loading, go)
            }
        }
    }
}

@Composable
private fun HomeClock(name: String?, modifier: Modifier, compact: Boolean) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                now = LocalDateTime.now()
                delay(60000 - System.currentTimeMillis() % 60000)
            }
        }
    }
    val period =
        when (now.hour) {
            in 5..11 -> "morning"
            in 12..16 -> "afternoon"
            else -> "evening"
        }
    val first = name?.trim()?.substringBefore(' ')?.takeIf { it.isNotBlank() }
    Column(modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                if (now.hour in 5..18) Icons.Rounded.WbSunny else Icons.Rounded.NightsStay,
                null,
                Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            Text(
                "Good $period" + (first?.let { ", $it" } ?: ""),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        val size = if (compact) 32.sp else 56.sp
        Text(
            now.format(DateTimeFormatter.ofPattern("h:mm a")),
            fontFamily = VoxSpaceGroteskFontFamily,
            fontSize = size,
            lineHeight = size * 1.16f,
            letterSpacing = (-2).sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
        if (!compact)
            Text(
                now.format(DateTimeFormatter.ofPattern("EEEE, d MMMM")),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
    }
}

@Composable
private fun InsightCard(highlight: Highlight?, loading: Boolean, go: (Destination) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val (caption, value) = highlight?.description() ?: ("Timeline" to "View today’s activity")
    Surface(
        onClick = { go(highlight?.target ?: Destination.Timeline) },
        enabled = !loading,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, colors.outlineVariant),
        color = colors.surface.copy(alpha = .96f),
        shadowElevation = 5.dp,
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 90.dp).voxGlass().padding(18.dp, 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (loading) {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Box(Modifier.size(100.dp, 12.dp).background(colors.surfaceVariant, CircleShape))
                    Box(Modifier.size(156.dp, 20.dp).background(colors.surfaceVariant, CircleShape))
                }
            } else {
                Column(Modifier.weight(1f)) {
                    Text(
                        caption,
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Text(
                        value,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                highlight?.bins?.let { bins ->
                    Row(
                        Modifier.height(38.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        val peak = bins.maxOrNull()?.coerceAtLeast(1) ?: 1
                        bins.forEach { n ->
                            Box(
                                Modifier.size(7.dp, (4 + 34f * n / peak).dp)
                                    .background(
                                        if (n == 0) colors.outline else colors.primary,
                                        CircleShape,
                                    )
                            )
                        }
                    }
                }
                Icon(
                    Icons.Rounded.NorthEast,
                    null,
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun MapInfo(onOpen: () -> Unit) {
    val uri = LocalUriHandler.current
    var open by remember { mutableStateOf(false) }
    Box {
        FilledTonalIconButton(
            onClick = {
                onOpen()
                open = true
            }
        ) {
            Icon(Icons.Rounded.Info, "Map credits", Modifier.size(20.dp))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            fun visit(url: String) {
                open = false
                uri.openUri(url)
            }
            DropdownMenuItem(
                text = { Text("OpenFreeMap") },
                onClick = { visit("https://openfreemap.org/") },
            )
            DropdownMenuItem(
                text = { Text("© OpenMapTiles") },
                onClick = { visit("https://openmaptiles.org/") },
            )
            DropdownMenuItem(
                text = { Text("© OpenStreetMap contributors") },
                onClick = { visit("https://www.openstreetmap.org/copyright") },
            )
        }
    }
}
