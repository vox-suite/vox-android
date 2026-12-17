package `in`.voxagent.mobile

import android.graphics.Bitmap
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import `in`.voxagent.mobile.ui.theme.VoxTheme
import java.io.File
import java.time.Instant
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class PhoneUiTest {
    @get:Rule val compose = createComposeRule()

    private fun capture(name: String) {
        val cache = InstrumentationRegistry.getInstrumentation().targetContext.cacheDir
        val screenshot = compose.onRoot().captureToImage().asAndroidBitmap()
        File(cache, "$name.png").outputStream().use {
            screenshot.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test
    fun phoneNavigationAndActivity() {
        var dark by mutableStateOf(false)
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
                    Column(Modifier.fillMaxSize().padding(insets)) {
                        when (page) {
                            Destination.Home ->
                                Column(Modifier.verticalScroll(rememberScrollState())) {
                                    Welcome(
                                        UserProfile("Alex", "alex@example.com"),
                                        { page = it },
                                        { talk = true },
                                    )
                                    Section("Up next") { page = Destination.Tasks }
                                    TaskLine(
                                        Task(
                                            "demo",
                                            "Review the launch notes",
                                            "confirmed",
                                            Instant.now().toString(),
                                            remaining_minutes = 20,
                                        )
                                    ) {}
                                    Section("Recent activity") { page = Destination.Timeline }
                                    EventRow(payment, true) {}
                                    EventRow(
                                        payment.copy(
                                            title = "Weekly planning",
                                            source = "meetings",
                                        ),
                                        true,
                                    ) {}
                                }
                            Destination.Library -> Library({ page = it }, core = true)
                            Destination.Timeline ->
                                Agenda(TimelineUi(loading = false, spans = listOf(payment)), {}) {}
                            else -> Text(page.title)
                        }
                    }
                }
            }
        }
        compose.onNodeWithText("Talk to Vox").assertIsDisplayed().performClick()
        assertTrue(talk)
        capture("today")
        dark = true
        compose.waitForIdle()
        capture("today-dark")
        compose.onNodeWithText("Timeline").performClick()
        compose.onNodeWithText("Money out").assertIsDisplayed()
        compose.onNodeWithText("Library").performClick()
        compose.onNodeWithText("Meetings").assertIsDisplayed()
        capture("library")
        compose.onNodeWithText("Tasks").performClick()
        assertEquals(Destination.Tasks, page)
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
