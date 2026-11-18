package org.quietinterval.desktop

import org.quietinterval.SnapshotStore
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.nio.file.StandardOpenOption.CREATE
import java.nio.file.StandardOpenOption.WRITE

internal class FileJournal(directory: Path) : SnapshotStore, AutoCloseable {
    private val file = directory.resolve("journal.json")
    private val lock = FileChannel.open(Files.createDirectories(directory).resolve("journal.json.lock"), CREATE, WRITE)

    init {
        try {
            check(lock.tryLock() != null) { "Journal is open in another process." }
        } catch (error: Exception) {
            lock.close()
            throw error
        }
    }

    override fun read(): String? =
        if (Files.notExists(file)) null else Files.readString(file)

    override fun write(snapshot: String) {
        val temporary = Files.createTempFile(file.parent, "journal-", ".tmp")
        try {
            Files.writeString(temporary, snapshot)
            FileChannel.open(temporary, WRITE).use { it.force(true) }
            Files.move(temporary, file, ATOMIC_MOVE, REPLACE_EXISTING)
        } finally {
            Files.deleteIfExists(temporary)
        }
    }

    override fun close() = lock.close()
}

internal fun journalDirectory(osName: String): Path {
    System.getProperty("quietInterval.dataDir")?.let { return Path.of(it) }
    val home = Path.of(System.getProperty("user.home"))
    return when {
        osName.startsWith("Mac") -> home.resolve("Library/Application Support/Quiet Interval")
        osName.startsWith("Windows") -> (System.getenv("LOCALAPPDATA")?.let { Path.of(it) } ?: home.resolve("AppData/Local"))
            .resolve("Quiet Interval")
        else -> (System.getenv("XDG_DATA_HOME")?.takeIf { it.isNotBlank() }?.let { Path.of(it) }
            ?: home.resolve(".local/share")).resolve("quiet-interval")
    }
}
