package org.quietinterval

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import platform.Foundation.NSFileHandle
import platform.Foundation.NSFileManager
import platform.Foundation.NSString
import platform.Foundation.NSURL
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.NSUUID
import platform.Foundation.create
import platform.Foundation.fileHandleForReadingFromURL
import platform.Foundation.temporaryDirectory
import platform.Foundation.writeToFile
import platform.UIKit.UIDocumentPickerDelegateProtocol
import platform.UIKit.UIDocumentPickerViewController
import platform.UIKit.UIViewController
import platform.UniformTypeIdentifiers.UTTypeJSON
import platform.darwin.NSObject
import kotlin.coroutines.resume

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
internal class IosBackupFiles(private val presenter: UIViewController) : BackupFiles {
    private var delegate: UIDocumentPickerDelegateProtocol? = null

    override suspend fun save(name: String, text: String): Boolean {
        val files = NSFileManager.defaultManager
        val directory = checkNotNull(files.temporaryDirectory.URLByAppendingPathComponent(NSUUID().UUIDString, isDirectory = true))
        val url = checkNotNull(directory.URLByAppendingPathComponent(name))
        try {
            withContext(Dispatchers.Default) {
                check(files.createDirectoryAtURL(directory, withIntermediateDirectories = true, attributes = null, error = null))
                check(NSString.create(string = text).writeToFile(checkNotNull(url.path), true, NSUTF8StringEncoding, null))
            }
            return pick(UIDocumentPickerViewController(forExportingURLs = listOf(url), asCopy = true)) != null
        } finally {
            files.removeItemAtURL(directory, error = null)
        }
    }

    override suspend fun open(kind: JsonFileKind): String? {
        val url = pick(UIDocumentPickerViewController(forOpeningContentTypes = listOf(UTTypeJSON), asCopy = true)) ?: return null
        return withContext(Dispatchers.Default) {
            val handle = checkNotNull(NSFileHandle.fileHandleForReadingFromURL(url, error = null))
            try {
                val data = checkNotNull(handle.readDataUpToLength((kind.maxBytes + 1).toULong(), error = null))
                kind.checkSize(data.length.toLong())
                checkNotNull(NSString.create(data, NSUTF8StringEncoding)).toString()
            } finally {
                handle.closeAndReturnError(null)
            }
        }
    }

    private suspend fun pick(picker: UIDocumentPickerViewController): NSURL? = suspendCancellableCoroutine { result ->
        check(delegate == null && presenter.presentedViewController == null)
        val request = object : NSObject(), UIDocumentPickerDelegateProtocol {
            override fun documentPicker(controller: UIDocumentPickerViewController, didPickDocumentsAtURLs: List<*>) =
                finish(didPickDocumentsAtURLs.firstOrNull() as? NSURL)

            override fun documentPickerWasCancelled(controller: UIDocumentPickerViewController) = finish(null)

            private fun finish(url: NSURL?) {
                if (delegate !== this) return
                picker.delegate = null
                delegate = null
                result.resume(url)
            }
        }
        delegate = request
        picker.delegate = request
        presenter.presentViewController(picker, animated = true, completion = null)
    }
}
