package `in`.voxagent.mobile.spaces

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import `in`.voxagent.mobile.ui.Destination
import `in`.voxagent.mobile.ui.theme.VoxTheme
import org.junit.Rule
import org.junit.Test

class SpacesUiTest {
    @get:Rule val compose = createComposeRule()
    private val vm = SpacesViewModel { null }
    private val space =
        Space(
            "fixture-space",
            title = "Weekend getaway",
            intent =
                "A quiet weekend near Bangalore. Compare driving time, budget and places to stay.",
            created_at = "2026-10-07T06:00:00Z",
        )
    private val graph =
        SpaceGraph(
            space,
            listOf(
                SpaceNode(
                    "goal",
                    kind = "goal",
                    title = "A quiet weekend",
                    body = "Two days, a realistic budget and room to unwind.",
                ),
                SpaceNode(
                    "research",
                    kind = "research",
                    title = "Driving time",
                    body = "Compare nearby destinations within four hours.",
                ),
                SpaceNode(
                    "budget",
                    kind = "budget",
                    title = "Budget",
                    body = "Set a budget after reviewing recent expenditure.",
                ),
                SpaceNode(
                    "option",
                    kind = "option",
                    title = "Coorg",
                    body = "Coffee estates, short walks and quiet stays.",
                ),
                SpaceNode(
                    "option2",
                    kind = "option",
                    title = "Chikmagalur",
                    body = "Hill country with scenic drives and homestays.",
                ),
                SpaceNode(
                    "plan",
                    kind = "plan",
                    title = "Weekend itinerary",
                    body = "Leave Saturday morning. Return Sunday evening.",
                ),
            ),
            listOf(
                SpaceEdge("e1", "goal", "research"),
                SpaceEdge("e2", "goal", "budget"),
                SpaceEdge("e3", "goal", "option"),
                SpaceEdge("e4", "goal", "option2"),
                SpaceEdge("e5", "option", "plan"),
            ),
        )

    private fun show(ui: SpacesUiState) {
        compose.setContent {
            VoxTheme(darkTheme = true) {
                Box(Modifier.fillMaxSize()) { SpacesContent(ui, vm, 88.dp) }
            }
        }
        settle()
    }

    private fun settle() {
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(1000)
        compose.waitForIdle()
    }

    private fun screenshot(name: String) {
        settle()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val automation = instrumentation.uiAutomation
        automation.executeShellCommand("mkdir -p /sdcard/Download/vox-spaces-qa").use { descriptor
            ->
            android.os.ParcelFileDescriptor.AutoCloseInputStream(descriptor).use { it.readBytes() }
        }
        automation
            .executeShellCommand("screencap -p /sdcard/Download/vox-spaces-qa/$name.png")
            .use { descriptor ->
                android.os.ParcelFileDescriptor.AutoCloseInputStream(descriptor).use {
                    it.readBytes()
                }
            }
    }

    @Test
    fun libraryOpensSpacesOnNarrowPhone() {
        var destination by mutableStateOf(Destination.Library)
        compose.setContent {
            VoxTheme(darkTheme = true) {
                Box(Modifier.width(320.dp)) {
                    `in`.voxagent.mobile.phoneui.Library({ destination = it }, core = false)
                }
            }
        }
        compose.onNodeWithText("Spaces").performScrollTo().assertIsDisplayed().performClick()
        org.junit.Assert.assertEquals(Destination.Spaces, destination)
    }

    @Test
    fun emptyLibraryOpensCreateSheetAndRequiresIntent() {
        show(SpacesUiState(loading = false))
        compose.onNodeWithText("Think it through, layer by layer.").assertIsDisplayed()
        screenshot("empty")
        compose.onNodeWithText("Create a space").performClick()
        settle()
        compose.onNodeWithText("Create plan").assertIsNotEnabled()
        compose
            .onNode(hasSetTextAction() and hasText("What are you thinking about?"))
            .performTextInput("Compare quiet places nearby and plan a two-day trip.")
        settle()
        compose.onNodeWithText("Create plan").assertIsEnabled()
        screenshot("create")
    }

    @Test
    fun dependencyCanvasCardsAndNodeEditingWorkOnPhone() {
        show(SpacesUiState(selectedId = space.id, graph = graph, loading = false))
        compose.onNodeWithText("Fit canvas").assertIsDisplayed()
        screenshot("map")
        compose.onNodeWithText("+").performClick()
        settle()
        compose.onNodeWithText("A quiet weekend").assertIsDisplayed().performClick()
        settle()
        compose.onNodeWithText("SELECTED / GOAL").assertIsDisplayed()
        compose.onNodeWithText("Close").performClick()
        settle()
        compose.onNodeWithText("Show cards").performClick()
        settle()
        compose.onNodeWithText("A quiet weekend").assertIsDisplayed().performClick()
        settle()
        compose
            .onNode(hasSetTextAction() and hasText("Title"))
            .performTextReplacement("A relaxed weekend")
        settle()
        compose.onNodeWithText("Save changes").assertIsEnabled()
        compose.onNodeWithText("Reject").assertIsDisplayed()
        compose.onNodeWithText("Dig deeper").assertIsDisplayed()
        screenshot("node")
    }

    @Test
    fun committedSpaceDisablesEditingAndCommit() {
        show(
            SpacesUiState(
                selectedId = space.id,
                graph = graph.copy(space = space.copy(state = "committed")),
                loading = false,
            )
        )
        compose.onNodeWithText("Read-only").assertIsNotEnabled()
        compose.onNodeWithText("Show cards").performClick()
        settle()
        compose.onNodeWithText("A quiet weekend").performClick()
        settle()
        compose.onNodeWithText("This Plan is read-only.").assertIsDisplayed()
        compose.onNodeWithText("Reject").assertDoesNotExist()
        screenshot("committed")
    }

    @Test
    fun chatShowsHistoryAndRetainsUnsentDraft() {
        show(
            SpacesUiState(
                selectedId = space.id,
                graph = graph,
                loading = false,
                messages =
                    listOf(
                        SpaceMessage(
                            "message",
                            "assistant",
                            "I’m comparing nearby destinations and a realistic budget.",
                            "2026-10-07T06:15:00Z",
                        )
                    ),
            )
        )
        compose.onNodeWithContentDescription("Plan chat").performClick()
        settle()
        compose
            .onNodeWithText("I’m comparing nearby destinations and a realistic budget.")
            .assertIsDisplayed()
        compose.onNode(hasSetTextAction()).performTextInput("Make it a day trip")
        settle()
        compose.onNodeWithContentDescription("Send message").assertIsEnabled()
        compose.onNodeWithText("Make it a day trip").assertIsDisplayed()
        screenshot("chat")
    }

    @Test
    fun commitDialogExplainsTimelineEffect() {
        show(SpacesUiState(selectedId = space.id, graph = graph, loading = false))
        compose.onNodeWithText("Commit plan").performClick()
        settle()
        compose.onNodeWithText("Commit this plan?").assertIsDisplayed()
        compose
            .onNodeWithText(
                "Create a collection and 1 planned timeline items from the completed plan and step cards. This Plan becomes read-only."
            )
            .assertIsDisplayed()
        screenshot("commit")
    }

    @Test
    fun libraryCardsAndAbandonConfirmation() {
        show(SpacesUiState(spaces = listOf(space), loading = false))
        compose.onNodeWithText(space.title).assertIsDisplayed()
        screenshot("library")
        compose.onNodeWithContentDescription("Drop ${space.title}").performClick()
        settle()
        compose.onNodeWithText("Abandon this Plan?").assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()
        settle()
        compose.onNodeWithText(space.title).assertIsDisplayed()
    }
}
