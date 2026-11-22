package org.quietinterval

import kotlinx.serialization.Serializable
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

internal const val CHIME_SAMPLE_RATE = 22_050
internal const val CHIME_DURATION_MS = 700

@Serializable
enum class ChimeTone(val title: String) {
    Bell("Bell"), TwoNotes("Double"), Pulse("Pulse"),
}

@Serializable
data class Chime(val tone: ChimeTone = ChimeTone.Bell, val volume: Int = 70)

private data class ChimeNote(val frequency: Double, val start: Double, val duration: Double, val level: Double = 1.0)

internal fun Chime.samples(): ShortArray {
    val notes = when (tone) {
        ChimeTone.Bell -> listOf(ChimeNote(523.25, 0.0, 0.68), ChimeNote(1049.0, 0.0, 0.36, 0.24))
        ChimeTone.TwoNotes -> listOf(ChimeNote(440.0, 0.0, 0.3), ChimeNote(587.33, 0.21, 0.47))
        ChimeTone.Pulse -> listOf(ChimeNote(349.23, 0.0, 0.22), ChimeNote(349.23, 0.31, 0.22, 0.8))
    }
    val amplitude = Short.MAX_VALUE * .44 * (volume.coerceIn(0, 100) / 100.0)
    return ShortArray(CHIME_SAMPLE_RATE * CHIME_DURATION_MS / 1_000) { index ->
        val seconds = index.toDouble() / CHIME_SAMPLE_RATE
        val mix = notes.sumOf { note ->
            val t = seconds - note.start
            if (t < 0 || t >= note.duration) 0.0 else {
                val attack = minOf(t * 150, 1.0)
                val decay = 1.0 - t / note.duration
                sin(2 * PI * note.frequency * t) * attack * decay * decay * note.level
            }
        }
        (mix * amplitude).roundToInt().toShort()
    }
}

internal fun Chime.wave(): ByteArray {
    val samples = samples()
    val sampleBytes = samples.size * 2
    val bytes = ByteArray(44 + sampleBytes)

    fun littleEndian(offset: Int, value: Int, size: Int) {
        repeat(size) { index -> bytes[offset + index] = (value shr (index * 8)).toByte() }
    }

    "RIFF".encodeToByteArray().copyInto(bytes)
    littleEndian(4, bytes.size - 8, 4)
    "WAVEfmt ".encodeToByteArray().copyInto(bytes, 8)
    littleEndian(16, 16, 4)
    littleEndian(20, 1, 2)
    littleEndian(22, 1, 2)
    littleEndian(24, CHIME_SAMPLE_RATE, 4)
    littleEndian(28, CHIME_SAMPLE_RATE * 2, 4)
    littleEndian(32, 2, 2)
    littleEndian(34, 16, 2)
    "data".encodeToByteArray().copyInto(bytes, 36)
    littleEndian(40, sampleBytes, 4)
    samples.forEachIndexed { index, sample -> littleEndian(44 + 2 * index, sample.toInt(), 2) }
    return bytes
}
