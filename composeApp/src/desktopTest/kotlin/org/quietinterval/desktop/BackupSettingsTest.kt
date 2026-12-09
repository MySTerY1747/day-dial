package org.quietinterval.desktop

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import org.quietinterval.BackupFiles
import org.quietinterval.JsonFileKind
import org.quietinterval.BlockKind
import org.quietinterval.FocusController
import org.quietinterval.LocalBackupFiles
import org.quietinterval.QuietIntervalApp
import org.quietinterval.SnapshotStore
import org.quietinterval.decodeBackup
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class BackupSettingsTest {
    @Test fun settingsExportsAndRequiresConfirmationBeforeReplacingData() = runDesktopComposeUiTest(width = 320, height = 780) {
        var stored: String? = null
        var exported: String? = null
        var selected: String? = null
        val files = object : BackupFiles {
            override suspend fun save(name: String, text: String): Boolean {
                assertTrue(name.startsWith("day-dial-backup-") && name.endsWith(".json"))
                exported = text
                return true
            }
            override suspend fun open(kind: JsonFileKind): String? = selected
        }
        val timer = FocusController(object : SnapshotStore {
            override fun read() = stored
            override fun write(snapshot: String) { stored = snapshot }
        })
        setContent { CompositionLocalProvider(LocalBackupFiles provides files) { QuietIntervalApp(timer) } }
        onNodeWithTag("settings").performClick()
        onNodeWithText("Export backup").performScrollTo().performClick()
        onNodeWithText("Backup exported.").performScrollTo().assertIsDisplayed()
        val backup = assertNotNull(exported)
        assertEquals(25, decodeBackup(backup).preferences.focusMinutes)
        runOnIdle { assertTrue(timer.start(BlockKind.Focus, 42)) }
        val original = timer.journal.value
        val originalText = stored

        onNodeWithText("Restore backup").performScrollTo().performClick()
        assertEquals(original, timer.journal.value)
        runOnIdle { selected = "{}" }
        onNodeWithText("Restore backup").performScrollTo().performClick()
        val invalid = "Choose a readable Day Dial backup compatible with this version."
        waitUntil(timeoutMillis = 5_000) { onAllNodesWithText(invalid).fetchSemanticsNodes().isNotEmpty() }
        assertEquals(originalText, stored)

        runOnIdle { selected = backup }
        onNodeWithText("Restore backup").performScrollTo().performClick()
        waitUntil(timeoutMillis = 5_000) { onAllNodesWithText("Restore this backup?").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(original, timer.journal.value)
        onNodeWithText("Cancel").performClick()
        assertEquals(originalText, stored)

        onNodeWithText("Restore backup").performScrollTo().performClick()
        waitUntil(timeoutMillis = 5_000) { onAllNodesWithText("Replace data").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithText("Replace data").performClick()
        onNodeWithText("Backup restored.").performScrollTo().assertIsDisplayed()
        assertEquals(decodeBackup(backup), timer.journal.value)
    }
}
