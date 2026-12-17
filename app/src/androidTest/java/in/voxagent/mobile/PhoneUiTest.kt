package `in`.voxagent.mobile

import android.graphics.Bitmap
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import `in`.voxagent.mobile.auth.UserProfile
import `in`.voxagent.mobile.phoneui.*
import `in`.voxagent.mobile.spans.Span
import `in`.voxagent.mobile.timeline.*
import `in`.voxagent.mobile.ui.*
import `in`.voxagent.mobile.ui.theme.*
import java.io.File
import java.time.Instant
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class PhoneUiTest {
    @get:Rule val compose = createComposeRule()

    private fun capture(name: String) {
        compose.mainClock.advanceTimeBy(550)
        compose.waitForIdle()
        val cache = InstrumentationRegistry.getInstrumentation().targetContext.cacheDir
        val screenshot = compose.onRoot().captureToImage().asAndroidBitmap()
        File(cache, "$name.png").outputStream().use {
            screenshot.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test
    fun phoneNavigationAndActivity() {
        var dark by mutableStateOf(false)
        var accent by mutableStateOf(Accent.Blue)
        var talk = false
        var page by mutableStateOf(Destination.Home)
        val payment =
            Span(
                "demo",
                title = "Money out",
                source = "finance",
                startAt = Instant.now().toString(),
            )
        compose.setContent {
            VoxTheme(darkTheme = dark) {
                Scaffold(bottomBar = { VoxBottomNav(page, { page = it }, { talk = true }) }) {
                    insets ->
                    Column(
                        Modifier.fillMaxSize()
                            .then(
                                if (page == Destination.Home) Modifier else Modifier.padding(insets)
                            )
                    ) {
                        when (page) {
                            Destination.Home ->
                                HomeMap(
                                    UserProfile("Alex", "alex@example.com"),
                                    { page = it },
                                    false,
                                    { null },
                                    insets,
                                    Highlight("timeline", "events", 31, listOf(2, 7, 4, 6, 9, 3)),
                                )
                            Destination.Library -> Library({ page = it }, core = true)
                            Destination.Timeline -> {
                                val state =
                                    TimelineUi(
                                        loading = false,
                                        spans =
                                            listOf(
                                                payment,
                                                payment.copy(
                                                    id = "2",
                                                    title = "Weekly planning",
                                                    source = "meetings",
                                                ),
                                                payment.copy(id = "3", title = "Money in"),
                                            ),
                                    )
                                TimelineHeader({}, {})
                                DateControls(state, {}, {}, {}, {})
                                Agenda(state, {}) {}
                            }
                            Destination.Chat ->
                                Ask(Workspace("fixture"), { page = Destination.Home })
                            Destination.Profile ->
                                CompositionLocalProvider(
                                    LocalAppearance provides
                                        AppearanceSetting(
                                            if (dark) Appearance.Dark else Appearance.Light,
                                            accent,
                                            { accent = it },
                                        ) {
                                            dark = it == Appearance.Dark
                                        }
                                ) {
                                    Profile(
                                        UserProfile("Alex", "alex@example.com"),
                                        { page = Destination.Home },
                                        true,
                                        {},
                                        {},
                                        {},
                                    )
                                }
                            Destination.Tasks -> {
                                var stage by remember { mutableStateOf("confirmed") }
                                val task =
                                    Task(
                                        "demo",
                                        "Review launch notes",
                                        "confirmed",
                                        Instant.now().plusSeconds(3600).toString(),
                                        remaining_minutes = 20,
                                    )
                                val tasks =
                                    listOf(
                                        task,
                                        task.copy(id = "2", state = "done", title = "Send agenda"),
                                    )
                                TaskHeader(stage, {}) { stage = it }
                                TaskProgress(tasks)
                                tasks.filter { it.state == stage }.forEach { TaskLine(it) {} }
                            }
                            else -> Text(page.title)
                        }
                    }
                }
            }
        }
        compose.onNodeWithContentDescription("Talk to Vox").assertIsDisplayed().performClick()
        assertTrue(talk)
        compose.onNodeWithText("31 events").assertIsDisplayed()
        // The native map renders on its own GL thread, outside the Compose test clock.
        android.os.SystemClock.sleep(3000)
        compose.mainClock.advanceTimeBy(5100)
        capture("today")
        compose.onNodeWithContentDescription("Pause map rotation").performClick()
        compose.onNodeWithContentDescription("Resume map rotation").performClick()
        dark = true
        compose.waitForIdle()
        android.os.SystemClock.sleep(2500)
        capture("today-dark")
        android.os.SystemClock.sleep(2400)
        capture("orbit")
        compose.onNodeWithContentDescription("Map credits").performClick()
        compose.onNodeWithText("© OpenStreetMap contributors").assertIsDisplayed()
        androidx.test.espresso.Espresso.pressBack()
        compose.onNodeWithText("© OpenStreetMap contributors").assertDoesNotExist()
        compose.onNodeWithText("Timeline").performClick()
        compose.onNodeWithText("Money out").assertIsDisplayed()
        capture("timeline")
        compose.onNodeWithText("Library").performClick()
        compose.onNodeWithText("Meetings").assertIsDisplayed()
        capture("library")
        compose.onNodeWithText("Tasks").performClick()
        assertEquals(Destination.Tasks, page)
        compose.onNodeWithText("Review launch notes").assertIsDisplayed()
        capture("tasks")
        compose.onNodeWithText("Done").performClick()
        compose.onNodeWithText("Send agenda").assertIsDisplayed()
        compose.onNodeWithText("Today").performClick()
        compose.onNodeWithContentDescription("Your account").performClick()
        capture("account")
        compose.onNodeWithText("Red").performClick()
        compose.onNodeWithText("Red").assertIsSelected()
        compose.onNodeWithText("Orange").performClick()
        compose.onNodeWithText("Orange").assertIsSelected()
        compose.onNodeWithText("Blue").performClick()
        compose.onNodeWithText("Light").performClick()
        compose.onNodeWithText("Light").assertIsSelected()
        compose.onNodeWithText("Dark").performClick()
        compose.onNodeWithText("Dark").assertIsSelected()
        compose.onNodeWithContentDescription("Back").performClick()
        if (usesCore) {
            compose.onNodeWithContentDescription("Ask by text").performClick()
            capture("ask")
            compose.onNodeWithText("What’s due today?").performClick()
            compose.onNodeWithContentDescription("Send question").assertIsEnabled()
        }
    }

    @Test
    fun meetingSwitchesFromRecapToTranscript() {
        val record =
            kotlinx.serialization.json.Json.parseToJsonElement(
                """{"notes":"Share launch notes on Friday.","tracks":[{"segments":[{"start_ms":65000,"text":"Let’s send this on Friday."}]}]}"""
            ) as kotlinx.serialization.json.JsonObject
        compose.setContent {
            VoxTheme(darkTheme = true) {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.safeDrawingPadding()) {
                        PageTitle("Meeting", {})
                        MeetingReader(Meeting("sample", "Weekly planning", 1797480000000L), record)
                    }
                }
            }
        }
        compose.onNodeWithText("Share launch notes on Friday.").assertIsDisplayed()
        compose.onNodeWithText("Transcript").performClick()
        compose.onNodeWithText("01:05").assertIsDisplayed()
        compose.onNodeWithText("Let’s send this on Friday.").assertIsDisplayed()
        capture("meeting")
    }

    @Test
    fun narrowNavigationAndOptionalAccess() {
        var page by mutableStateOf(Destination.Home)
        var allowed = false
        var closed = false
        compose.setContent {
            VoxTheme(darkTheme = true) {
                Surface(Modifier.width(320.dp)) {
                    Column {
                        Box(Modifier.weight(1f)) {
                            PermissionsScreen(
                                false,
                                false,
                                {},
                                {},
                                {},
                                { allowed = true },
                                { closed = true },
                            )
                        }
                        VoxBottomNav(page, { page = it }, {})
                    }
                }
            }
        }
        compose.onNodeWithText("Continue without access").performScrollTo().performClick()
        assertTrue(closed)
        assertFalse(allowed)
        compose.onNodeWithContentDescription("Talk to Vox").assertIsDisplayed()
        compose.onNodeWithText("Timeline").assertIsDisplayed().performClick()
        assertEquals(Destination.Timeline, page)
    }
}
