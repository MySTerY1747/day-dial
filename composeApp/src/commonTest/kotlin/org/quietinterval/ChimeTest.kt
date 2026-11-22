package org.quietinterval

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ChimeTest {
    @Test fun distinctChimesHaveQuietEndsAndVolumeChangesTheSamples() {
        val bell = Chime(ChimeTone.Bell, 100).samples()
        val double = Chime(ChimeTone.TwoNotes, 100).samples()
        val pulse = Chime(ChimeTone.Pulse, 100)
        val full = pulse.samples()
        val half = pulse.copy(volume = 50).samples()
        assertFalse(bell.contentEquals(double))
        assertFalse(double.contentEquals(full))
        for (samples in listOf(bell, double, full)) {
            assertEquals(CHIME_SAMPLE_RATE * CHIME_DURATION_MS / 1_000, samples.size)
            assertEquals(0, samples.first().toInt())
            assertEquals(0, samples.last().toInt())
            assertTrue(samples.any { it > 0 })
            assertTrue(samples.all { abs(it.toInt()) < Short.MAX_VALUE })
        }
        assertTrue(full.indices.all { abs(full[it].toInt() - 2 * half[it].toInt()) <= 1 })
        assertTrue(pulse.copy(volume = 0).samples().all { it.toInt() == 0 })
    }

    @Test fun theWaveContainsACompleteLittleEndianPcmPayload() {
        val chime = Chime(ChimeTone.TwoNotes, 60)
        val samples = chime.samples()
        val bytes = chime.wave()
        fun littleEndian(offset: Int, length: Int) = (0 until length).sumOf { index ->
            (bytes[offset + index].toInt() and 255) shl (8 * index)
        }
        assertEquals("RIFF", bytes.decodeToString(0, 4))
        assertEquals(bytes.size - 8, littleEndian(4, 4))
        assertEquals("WAVEfmt ", bytes.decodeToString(8, 16))
        assertEquals(1, littleEndian(20, 2))
        assertEquals(1, littleEndian(22, 2))
        assertEquals(CHIME_SAMPLE_RATE, littleEndian(24, 4))
        assertEquals(16, littleEndian(34, 2))
        assertEquals("data", bytes.decodeToString(36, 40))
        assertEquals(samples.size * 2, littleEndian(40, 4))
        assertEquals(44 + samples.size * 2, bytes.size)
        assertTrue(samples.indices.all { samples[it] == littleEndian(44 + 2 * it, 2).toShort() })
    }
}
