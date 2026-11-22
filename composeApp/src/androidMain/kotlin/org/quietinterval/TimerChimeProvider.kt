package org.quietinterval

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import java.io.File
import java.io.FileNotFoundException

internal fun timerChimeFile(context: Context, focus: Boolean): File =
    File(context.filesDir, if (focus) "chimes/focus.wav" else "chimes/break.wav")

class TimerChimeProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    private fun file(uri: Uri): File? = when (uri.encodedPath) {
        "/focus.wav" -> timerChimeFile(checkNotNull(context), focus = true)
        "/break.wav" -> timerChimeFile(checkNotNull(context), focus = false)
        else -> null
    }

    override fun getType(uri: Uri): String? = file(uri)?.let { "audio/wav" }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val chime = file(uri)
        if (mode != "r" || chime == null) throw FileNotFoundException("Unknown timer chime or unsupported mode")
        return ParcelFileDescriptor.open(chime, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun query(
        uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?,
    ): Cursor? {
        val chime = file(uri) ?: return null
        val columns = projection ?: arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
        return MatrixCursor(columns).apply {
            if (chime.isFile) addRow(columns.map { column ->
                when (column) {
                    OpenableColumns.DISPLAY_NAME -> chime.name
                    OpenableColumns.SIZE -> chime.length()
                    else -> null
                }
            })
        }
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = throw UnsupportedOperationException()

    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException()

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException()
}
