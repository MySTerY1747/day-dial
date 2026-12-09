package org.quietinterval

import android.content.ContentResolver
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

@Composable
internal fun rememberAndroidBackupFiles(resolver: ContentResolver): BackupFiles {
    val picker = remember { BackupDocumentPicker() }
    val openDocument = rememberLauncherForActivityResult(OpenDocument(), picker::complete)
    val createDocument = rememberLauncherForActivityResult(CreateDocument("application/json"), picker::complete)

    return remember(resolver, openDocument, createDocument) {
        object : BackupFiles {
            override suspend fun save(name: String, text: String): Boolean {
                val uri = picker.launch { createDocument.launch(name) } ?: return false
                withContext(Dispatchers.IO) {
                    checkNotNull(resolver.openOutputStream(uri, "wt")).use { it.write(text.encodeToByteArray()) }
                }
                return true
            }

            override suspend fun open(kind: JsonFileKind): String? {
                val uri = picker.launch { openDocument.launch(arrayOf("*/*")) } ?: return null
                return withContext(Dispatchers.IO) {
                    checkNotNull(resolver.openInputStream(uri)).use { input ->
                        val output = ByteArrayOutputStream()
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            kind.checkSize(output.size().toLong() + count)
                            output.write(buffer, 0, count)
                        }
                        output.toByteArray().jsonText(kind)
                    }
                }
            }
        }
    }
}

private class BackupDocumentPicker {
    private var pending: CancellableContinuation<Uri?>? = null

    suspend fun launch(open: () -> Unit): Uri? = suspendCancellableCoroutine { result ->
        check(pending == null)
        pending = result
        try {
            open()
        } catch (error: Exception) {
            pending = null
            result.resumeWithException(error)
        }
    }

    fun complete(uri: Uri?) {
        val result = pending
        pending = null
        result?.resume(uri)
    }
}
