package `in`.voxagent.mobile.recordings

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/** One writer owns the file. A slow disk must never stall live audio. */
internal class CallRecording(
    private val context: android.content.Context,
    private val file: File,
    private val finished: (Boolean) -> Unit,
) {
    private data class Block(val remote: Boolean, val end: Long, val samples: ShortArray)

    private val blocks = ArrayBlockingQueue<Block>(256)
    private val stopped = AtomicBoolean()
    private val start = System.nanoTime()
    @Volatile private var overflow = false

    init {
        kotlin.concurrent.thread(name = "vox-call-save") {
            val saved =
                runCatching {
                        RandomAccessFile(file, "rw").use { stream ->
                            val wave = CallWave(stream)
                            while (!stopped.get() || blocks.isNotEmpty()) {
                                val block = blocks.poll(80, TimeUnit.MILLISECONDS) ?: continue
                                wave.append(block.remote, block.end, block.samples)
                            }
                            wave.finish()
                        }
                        RecordingFiles.publish(context, file)
                    }
                    .isSuccess
            stopped.set(true)
            if (!saved) file.delete()
            finished(saved && !overflow)
        }
    }

    fun capture(remote: Boolean, samples: ShortArray) {
        if (stopped.get()) return
        val end = (System.nanoTime() - start) / 125000 // 8 kHz
        if (!blocks.offer(Block(remote, end, samples))) {
            overflow = true
            stop()
        }
    }

    fun stop() {
        stopped.set(true)
    }
}

/** Interleave the two 8 kHz PCM streams, leaving silence for gaps and muted periods. */
internal class CallWave(private val stream: RandomAccessFile) {
    private val cursor = LongArray(2)

    fun append(remote: Boolean, end: Long, samples: ShortArray) {
        val channel = if (remote) 1 else 0
        val start = maxOf(end - samples.size, cursor[channel])
        val position = 44 + start * 4
        require(position + samples.size * 4 < Int.MAX_VALUE)
        val buffer = ByteBuffer.allocate(samples.size * 4).order(ByteOrder.LITTLE_ENDIAN)
        if (stream.length() > position) {
            stream.seek(position)
            stream.readFully(
                buffer.array(),
                0,
                minOf(stream.length() - position, buffer.capacity().toLong()).toInt(),
            )
        }
        samples.forEachIndexed { i, value -> buffer.putShort(i * 4 + channel * 2, value) }
        stream.seek(position)
        stream.write(buffer.array())
        cursor[channel] = start + samples.size
    }

    fun finish() {
        val size = stream.length().toInt() - 44
        require(size > 0)
        val header =
            ByteBuffer.allocate(44)
                .order(ByteOrder.LITTLE_ENDIAN)
                .put("RIFF".toByteArray())
                .putInt(36 + size)
                .put("WAVEfmt ".toByteArray())
                .putInt(16)
                .putShort(1)
                .putShort(2)
                .putInt(8000)
                .putInt(32000)
                .putShort(4)
                .putShort(16)
                .put("data".toByteArray())
                .putInt(size)
        stream.seek(0)
        stream.write(header.array())
    }
}
