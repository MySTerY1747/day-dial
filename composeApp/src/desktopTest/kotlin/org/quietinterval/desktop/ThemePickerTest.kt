package org.quietinterval.desktop

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import org.quietinterval.*
import kotlin.test.*

@OptIn(ExperimentalTestApi::class)
class ThemePickerTest {
    @Test fun compactThemedNavigationHandlesTouch() = runDesktopComposeUiTest(width = 320, height = 780) {
        val controller = FocusController(object : SnapshotStore {
            override fun read(): String? = null
            override fun write(snapshot: String) = Unit
        })
        setContent { QuietIntervalApp(controller) }

        for (theme in listOf(BuiltinTheme.Nord, BuiltinTheme.Adwaita, BuiltinTheme.LiquidGlass)) {
            runOnIdle { assertTrue(controller.selectTheme(theme.id)) }
            for (destination in listOf("journal", "settings", "timer")) {
                val tab = onNodeWithTag(destination)
                tab.performTouchInput { down(center) }
                mainClock.advanceTimeBy(120)
                tab.performTouchInput { up() }
                tab.assertIsSelected()
            }
        }
    }

    @Test fun narrowSettingsSelectImportsAndRemoveWithSystemFallback() = runDesktopComposeUiTest(width = 320, height = 720) {
        var text: String? = null
        var stored: String? = null
        val picker = object : JsonFiles {
            override suspend fun save(name: String, text: String): Boolean = false
            override suspend fun open(kind: JsonFileKind): String? {
                assertEquals(JsonFileKind.Theme, kind)
                return text
            }
        }
        val controller = FocusController(object : SnapshotStore {
            override fun read() = stored
            override fun write(snapshot: String) { stored = snapshot }
        })
        setContent { CompositionLocalProvider(LocalJsonFiles provides picker) { QuietIntervalApp(controller) } }
        fun tap(label: String) = onNodeWithText(label).performScrollTo().performClick()
        onNodeWithTag("settings").performClick()
        tap("System")
        tap("Pride")
        assertEquals(BuiltinTheme.Pride.id, controller.journal.value.preferences.theme.activeId)
        onNodeWithTag("timer").performClick()
        onNodeWithTag("timer-value").assertIsDisplayed()
        onNodeWithTag("settings").performClick()
        tap("Frutiger Aero")
        assertEquals(BuiltinTheme.Aero.id, controller.journal.value.preferences.theme.activeId)
        onNodeWithTag("timer").performClick()
        onNodeWithTag("timer-value").assertIsDisplayed()
        onNodeWithTag("settings").performClick()

        tap("Import theme")
        assertEquals(BuiltinTheme.Aero.id, controller.journal.value.preferences.theme.activeId)
        runOnIdle { text = "{}" }
        tap("Import theme")
        onNodeWithText("Choose a valid Day Dial theme JSON file.").performScrollTo().assertIsDisplayed()
        assertEquals(BuiltinTheme.Aero.id, controller.journal.value.preferences.theme.activeId)
        runOnIdle {
            text = """{"version":1,"name":"Tidepool","base":"dark","colors":{"primary":"#9AE4DB"},"components":{"progressSegments":8,
                "interfaceStyle":{"navigation":{"layout":"tiles","itemHeight":68,"iconSize":24},
                "overview":{"header":"stacked","totals":"rows","trackWidth":6},
                "primary":{"label":{"font":"serif","weight":800}}}}}"""
        }
        tap("Import theme")
        onNodeWithText("Theme imported.").performScrollTo().assertIsDisplayed()
        assertEquals("Tidepool", controller.journal.value.preferences.theme.imported.single().definition.name)
        onNodeWithTag("timer").performClick()
        onAllNodesWithTag("timer-progress-segment").assertCountEquals(8)
        onNodeWithTag("add-time").performClick()
        assertEquals(30, controller.journal.value.preferences.focusMinutes)
        tap("Open journal")
        onNodeWithTag("journal").assertIsSelected()
        onNodeWithTag("settings").performClick()
        tap("Remove")
        assertEquals(ThemeSettings(), controller.journal.value.preferences.theme)
    }
}
