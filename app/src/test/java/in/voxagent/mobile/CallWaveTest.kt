package `in`.voxagent.mobile

import `in`.voxagent.mobile.recordings.CallWave
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.*
import org.junit.Test

class CallWaveTest {
    @Test
    fun interleavesAudioWithSilenceDuringMute() {
        val file = File.createTempFile("call", ".wav")
        try {
            RandomAccessFile(file, "rw").use {
                val wave = CallWave(it)
                wave.append(false, 2, shortArrayOf(1, 2))
                wave.append(true, 4, shortArrayOf(11, 12, 13, 14))
                wave.append(false, 5, shortArrayOf(5))
                wave.finish()
            }
            val bytes = ByteBuffer.wrap(file.readBytes()).order(ByteOrder.LITTLE_ENDIAN)
            assertEquals(8000, bytes.getInt(24))
            assertEquals(20, bytes.getInt(40))
            bytes.position(44)
            assertEquals(listOf(1, 11, 2, 12, 0, 13, 0, 14, 5, 0), List(10) { bytes.short.toInt() })
        } finally {
            file.delete()
        }
    }
}
