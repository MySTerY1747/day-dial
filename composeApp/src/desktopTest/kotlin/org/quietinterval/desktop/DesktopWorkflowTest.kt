package org.quietinterval.desktop

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlinx.datetime.TimeZone
import org.quietinterval.BlockKind
import org.quietinterval.FocusController
import org.quietinterval.Preferences
import org.quietinterval.QuietIntervalApp
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Instant

@OptIn(ExperimentalTestApi::class)
class DesktopWorkflowTest {
    @Test fun saveAnOvertimeBlockAndShowItAfterReopening() {
        val directory = Files.createTempDirectory("quiet-interval-test")
        var epoch = Instant.parse("2025-01-19T12:00:00Z").toEpochMilliseconds()
        try {
            FileJournal(directory).use { store ->
                val timer = FocusController(store, clock = { epoch }, zone = { TimeZone.UTC })
                assertTrue(timer.savePreferences(Preferences(focusMinutes = 1, sound = false)))
                runComposeUiTest {
                    setContent { QuietIntervalApp(timer) }
                    onNodeWithTag("analog-dial", useUnmergedTree = true).assertIsDisplayed()
                    onNodeWithTag("today-overview").assertExists()
                    onNodeWithTag("settings").performClick()
                    onNodeWithTag("clock-digital").performScrollTo().performClick()
                    onNodeWithContentDescription("Today overview").performScrollTo().performClick()
                    onNodeWithTag("timer").performClick()
                    onNodeWithTag("analog-dial", useUnmergedTree = true).assertDoesNotExist()
                    onNodeWithTag("today-overview").assertDoesNotExist()
                    onNodeWithTag("toggle-details").performScrollTo().performClick()
                    onNodeWithTag("intention").performScrollTo().performTextReplacement("Check the release")
                    onNodeWithTag("start").performScrollTo().performClick()
                    runOnIdle { epoch += 67_000; timer.refresh() }
                    onNodeWithContentDescription("Overtime, +00:07").assertIsDisplayed()
                    onNodeWithTag("add-time").performClick()
                    onNodeWithContentDescription("Focus, 05:00").assertIsDisplayed()
                    onNodeWithTag("subtract-time").performClick()
                    onNodeWithContentDescription("Overtime, +00:00").assertIsDisplayed()
                    runOnIdle { epoch += 7_000; timer.refresh() }
                    onNodeWithTag("finish").performClick()
                    assertEquals(BlockKind.ShortBreak, timer.journal.value.active?.kind)
                    onNodeWithTag("finish").performClick()
                    assertEquals(BlockKind.Focus, timer.journal.value.active?.kind)
                    onNodeWithTag("cancel-phase").performClick()
                    onNodeWithTag("journal").performClick()
                    onNodeWithText("Check the release").performScrollTo().assertIsDisplayed()
                    onNodeWithText("+7s overtime").assertIsDisplayed()
                    assertEquals(74_000L, timer.journal.value.entries.single { it.kind == BlockKind.Focus }.activeMillis)
                }
            }
            FileJournal(directory).use { reopened ->
                val restored = FocusController(reopened, clock = { epoch }, zone = { TimeZone.UTC })
                runComposeUiTest {
                    setContent { QuietIntervalApp(restored) }
                    onNodeWithTag("journal").performClick()
                    onNodeWithText("Check the release").performScrollTo().assertIsDisplayed()
                    onNodeWithText("2 completed phases").performScrollTo().assertIsDisplayed()
                    assertEquals(2, restored.journal.value.entries.size)
                }
            }
        } finally {
            directory.toFile().deleteRecursively()
        }
    }
}
