package org.quietinterval

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlin.test.*

class ThemeSettingsTest {
    private val sample = """{"version":1,"name":"Tidepool","base":"dark","colors":{"primary":"#9AE4DB"}}"""

    private class Store(var text: String? = null) : SnapshotStore {
        var fail = false
        override fun read(): String? = text
        override fun write(snapshot: String) {
            check(!fail)
            text = snapshot
        }
    }

    @Test fun importUsesTheDeclaredBaseAndUnknownSelectionsUseSystem() {
        val definition = decodeTheme(sample)
        val store = Store()
        val controller = FocusController(store)
        assertNull(controller.importTheme(definition))
        val theme = FocusController(store).journal.value.preferences.theme
        assertEquals(theme.imported.single().id, theme.activeId)
        val colors = themeColors(theme, darkSystem = false)
        assertEquals(Color(0xFF9AE4DB), colors.primary)
        assertEquals(themeColors(ThemeSettings(), darkSystem = true).surface, colors.surface)
        val missing = theme.copy(selectedId = "imported:missing")
        assertEquals(BuiltinTheme.System.id, missing.activeId)
        assertEquals(themeColors(ThemeSettings(), darkSystem = false).background, themeColors(missing, darkSystem = false).background)
        assertNotEquals(themeColors(missing, darkSystem = true).background, themeColors(missing, darkSystem = false).background)
    }

    @Test fun rejectsUnsupportedAndOversizedFiles() {
        val invalid = listOf(
            "{}", sample.replace("1,", "2,"), sample.replace("dark", "neon"),
            sample.replace("Tidepool", " "), sample.replace("Tidepool", "a".repeat(41)),
            sample.replace("primary", "font"), sample.replace("#9AE4DB", "#FF9AE4DB"),
            sample.replace("#9AE4DB", "#ZZZZZZ"), sample.replace("""{"primary":"#9AE4DB"}""", "{}"),
            sample.dropLast(1) + ""","url":"example"}""",
        )
        invalid.forEach { assertFails(it) { decodeTheme(it) } }
        assertFailsWith<JsonFileTooLarge> { decodeTheme(sample + " ".repeat(JsonFileKind.Theme.maxBytes)) }
        assertEquals("Tidepool", decodeTheme("\uFEFF" + sample).name)
    }

    @Test fun duplicatesFailedWritesAndRemovalKeepSelectionConsistent() {
        val store = Store()
        val controller = FocusController(store)
        val definition = decodeTheme(sample)
        assertTrue(controller.selectTheme(BuiltinTheme.Aero.id))
        assertEquals(BuiltinTheme.Aero.id, FocusController(store).journal.value.preferences.theme.activeId)
        assertNull(controller.importTheme(definition))
        val before = controller.journal.value.preferences.theme
        assertNotNull(controller.importTheme(definition.copy(name = "TIDEPOOL")))
        assertNotNull(controller.importTheme(definition.copy(name = "Nord")))
        store.fail = true
        assertNotNull(controller.importTheme(definition.copy(name = "Other")))
        assertFalse(controller.removeTheme(before.activeId))
        assertEquals(before, controller.journal.value.preferences.theme)
        store.fail = false
        assertTrue(controller.removeTheme(before.activeId))
        assertEquals(ThemeSettings(), FocusController(store).journal.value.preferences.theme)
    }

    @Test fun backupsReadLegacyPreferencesAndRoundTripTheSelectedImport() {
        val legacy = """{"format":"day-dial-backup","journal":{"schemaVersion":2,"entries":[],"categories":[],"preferences":{"focusMinutes":40}}}"""
        val original = decodeBackup(legacy)
        assertEquals(ThemeSettings(), original.preferences.theme)
        val controller = FocusController(Store())
        assertTrue(controller.restoreBackup(original))
        assertNull(controller.importTheme(decodeTheme(sample)))
        val restored = decodeBackup(controller.exportBackup()).preferences
        assertEquals(40, restored.focusMinutes)
        assertEquals(controller.journal.value.preferences.theme, restored.theme)
    }

    @Test fun componentStylesRoundTripAndMissingFieldsKeepTheOriginalDefaults() {
        val controller = FocusController(Store())
        val json = """{"version":1,"name":"Components","base":"light","colors":{"primary":"#445588"},
            "components":{"panelRadius":32,"buttonFinish":"glossy","dialMarks":"dots","progressSegments":8}}"""
        val definition = decodeTheme(json)
        assertNull(controller.importTheme(definition))
        val saved = decodeBackup(controller.exportBackup()).preferences.theme
        assertEquals(
            ThemeComponents(panelRadius = 32, buttonFinish = ThemeFinish.Glossy, dialMarks = DialMarks.Dots, progressSegments = 8),
            saved.resolveComponents(),
        )
        assertNull(decodeTheme(sample).components)
        assertEquals(ThemeComponents(), ThemeSettings().resolveComponents())
        assertFails { decodeTheme(json.replace("glossy", "animated")) }
        assertFails { decodeTheme(json.replace("32", "300")) }
        assertFails { decodeTheme(json.replace("segments", "width", ignoreCase = true)) }
    }

    @Test fun interfaceLayoutAndControlStylesSurviveImportAndBackupWithoutChangingThePalette() {
        val json = """{"version":1,"name":"Rail","base":"dark","colors":{"primary":"#445588"},
            "components":{"interfaceStyle":{"navigation":{"layout":"tiles","railWidth":220,"selection":"outline"},
            "overview":{"totals":"rows","duration":{"font":"mono","size":22},"trackWidth":8},
            "primary":{"hovered":{"fill":"#333333"},"focused":{"outline":"#FFFFFF"}}}}}"""
        val controller = FocusController(Store())
        val definition = decodeTheme(json)
        assertNull(controller.importTheme(definition))
        val saved = decodeBackup(controller.exportBackup()).preferences.theme
        val components = saved.resolveComponents()
        assertEquals(NavLayout.Tiles, components.interfaceStyle?.navigation?.layout)
        assertEquals(220, components.interfaceStyle?.navigation?.railWidth)
        assertEquals(TotalsLayout.Rows, components.interfaceStyle?.overview?.totals)
        assertEquals(definition.components, components)
        val plain = saved.copy(imported = saved.imported.map { it.copy(definition = it.definition.copy(components = null)) })
        assertEquals(themeColors(plain, false).primary, themeColors(saved, false).primary)
        assertEquals(themeColors(plain, false).background, themeColors(saved, false).background)
        assertNull(plain.resolveComponents().interfaceStyle)
        assertFails { decodeTheme(json.replace("220", "400")) }
        assertFails { decodeTheme(json.replace("333333", "invalid")) }
        assertFails { decodeTheme(json.replace("22}", "90}")) }
        assertFails { decodeTheme(json.replaceFirst("outline", "dashed")) }
    }

    @Test fun focusedOutlineSurvivesPressAndDisabledPaintStandsAlone() {
        val normal = ControlPaint(fill = "#FFFFFF")
        val selected = ControlPaint(ink = "#002244")
        val hovered = ControlPaint(fill = "#DDEEFF")
        val focused = ControlPaint(outline = "#001122")
        val pressed = ControlPaint(fill = "#BBDDFF")
        val disabled = ControlPaint(ink = "#555555")
        val style = ControlStyle(normal = normal, selected = selected, hovered = hovered, focused = focused,
            pressed = pressed, disabled = disabled)
        assertEquals(listOf(normal, selected, hovered, focused, pressed), style.paints(true, true, true, true, true))
        assertEquals(listOf(disabled), style.paints(false, true, true, true, true))
    }

    @Test fun bundledThemesUseDistinctComponentStyles() {
        val styles = BuiltinTheme.entries.map { ThemeSettings(it.id).resolveComponents() }
        assertEquals(ThemeComponents(), styles.first())
        assertEquals(BuiltinTheme.entries.size, styles.distinct().size)
        assertTrue(styles.all { it.isValid })
    }

    @Test fun bundledThemesKeepTextAndPhaseLabelsReadable() {
        for (theme in BuiltinTheme.entries.filterNot { it == BuiltinTheme.System }) {
            val palette = themeColors(ThemeSettings(theme.id), darkSystem = false)
            val pairs = listOf(
                palette.onSurface to palette.surface, palette.onSurface to palette.background,
                palette.onSurfaceVariant to palette.surface, palette.onPrimary to palette.primary,
                palette.onPrimaryContainer to palette.primaryContainer, palette.primary to palette.primaryContainer,
                palette.secondary to palette.secondaryContainer, palette.tertiary to palette.tertiaryContainer,
            )
            pairs.forEach { (text, background) ->
                val light = maxOf(text.luminance(), background.luminance())
                val dark = minOf(text.luminance(), background.luminance())
                val ratio = (light + .05f) / (dark + .05f)
                assertTrue(ratio >= 4.5f, "${theme.title}: $text on $background has contrast $ratio")
            }
        }
    }
}
