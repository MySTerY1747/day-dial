package org.quietinterval

import androidx.compose.runtime.staticCompositionLocalOf

/** Opens a bounded UTF-8 document. A cancelled picker returns null or false. */
internal interface JsonFiles {
    suspend fun save(name: String, text: String): Boolean
    suspend fun open(kind: JsonFileKind): String?
}

internal val LocalJsonFiles = staticCompositionLocalOf<JsonFiles?> { null }

internal enum class JsonFileKind(val title: String, val maxBytes: Int) {
    Backup("Restore backup", 64 * 1024 * 1024),
    Theme("Import theme", 8 * 1024);

    fun checkSize(bytes: Long) {
        if (bytes > maxBytes) throw JsonFileTooLarge()
    }
}

internal class JsonFileTooLarge : Exception()

internal fun ByteArray.jsonText(kind: JsonFileKind): String {
    kind.checkSize(size.toLong())
    return decodeToString(throwOnInvalidSequence = true)
}
