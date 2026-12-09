package org.quietinterval

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private const val MAX_IMPORTED_THEMES = 24

internal enum class BuiltinTheme(val id: String, val title: String) {
    System("builtin:system", "System"),
    Nord("builtin:nord", "Nord"),
    Adwaita("builtin:adwaita", "GTK-Adwaita"),
    LiquidGlass("builtin:liquid-glass", "macOS Liquid Glass"),
    Aero("builtin:frutiger-aero", "Frutiger Aero"),
    Pride("builtin:pride", "Pride"),
}

@Serializable
enum class ThemeBase {
    @SerialName("light") Light,
    @SerialName("dark") Dark,
}

@Serializable
data class ThemeDefinition(
    val version: Int,
    val name: String,
    val base: ThemeBase,
    val colors: Map<String, String>,
    val components: ThemeComponents? = null,
) {
    internal val isValid: Boolean get() =
        version == 1 && name.length in 1..40 && name.isNotBlank() && name == name.trim() &&
            name.none { it.isISOControl() } && components?.isValid != false &&
            colors.isNotEmpty() &&
            colors.all { (key, value) -> key in themeTokenKeys && rgbHex.matches(value) }
}

@Serializable
data class ImportedTheme(val id: String, val definition: ThemeDefinition)

@Serializable
data class ThemeSettings(
    val selectedId: String = BuiltinTheme.System.id,
    val imported: List<ImportedTheme> = emptyList(),
) {
    internal val isValid: Boolean get() =
        imported.size <= MAX_IMPORTED_THEMES &&
            imported.all { importedThemeId.matches(it.id) && it.definition.isValid && !isReservedName(it.definition.name) } &&
            imported.distinctBy { it.id }.size == imported.size &&
            imported.distinctBy { it.definition.name.lowercase() }.size == imported.size

    internal val activeId: String get() =
        selectedId.takeIf(::contains) ?: BuiltinTheme.System.id

    internal fun contains(id: String): Boolean = BuiltinTheme.entries.any { it.id == id } || imported.any { it.id == id }

    internal fun importProblem(name: String): String? = when {
        isReservedName(name) || imported.any { it.definition.name.equals(name, ignoreCase = true) } ->
            "A theme with that name already exists."
        imported.size >= MAX_IMPORTED_THEMES -> "Remove an imported theme before adding another (limit: 24)."
        else -> null
    }
}

private fun isReservedName(name: String) = BuiltinTheme.entries.any { it.title.equals(name, ignoreCase = true) }

internal val rgbHex = Regex("#[0-9a-fA-F]{6}")
private val importedThemeId = Regex("imported:[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}")

internal enum class ThemeToken {
    Primary, OnPrimary, PrimaryContainer, OnPrimaryContainer,
    Secondary, SecondaryContainer, Tertiary, TertiaryContainer,
    Background, Surface, OnSurface, SurfaceVariant, OnSurfaceVariant,
    Outline, OutlineVariant, SurfaceContainer, SurfaceContainerHigh, Error;

    val key: String get() = name.replaceFirstChar { it.lowercaseChar() }
}

private val themeTokenKeys = ThemeToken.entries.map { it.key }.toSet()

internal fun decodeTheme(text: String): ThemeDefinition {
    JsonFileKind.Theme.checkSize(text.encodeToByteArray().size.toLong())
    return Json.decodeFromString<ThemeDefinition>(text.removePrefix("\uFEFF")).also { require(it.isValid) }
}
