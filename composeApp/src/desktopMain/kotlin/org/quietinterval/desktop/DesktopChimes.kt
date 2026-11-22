package org.quietinterval.desktop

import java.io.ByteArrayInputStream
import java.util.concurrent.Executors
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.Clip
import javax.sound.sampled.LineEvent
import org.quietinterval.Chime
import org.quietinterval.wave

internal object DesktopChimes {
    private val player = Executors.newSingleThreadExecutor { task ->
        Thread(task, "Day Dial chime").apply { isDaemon = true }
    }
    private var current: Clip? = null

    fun play(chime: Chime) {
        player.execute {
            val clip = runCatching { AudioSystem.getClip() }.getOrNull() ?: return@execute
            runCatching {
                AudioSystem.getAudioInputStream(ByteArrayInputStream(chime.wave())).use { clip.open(it) }
                current?.close()
                current = clip
                clip.addLineListener { if (it.type == LineEvent.Type.STOP) clip.close() }
                clip.start()
            }.onFailure { clip.close() }
        }
    }
}
