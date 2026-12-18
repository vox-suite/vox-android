package `in`.voxagent.mobile.recordings

import android.media.*
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder.LITTLE_ENDIAN

/** Stream the first audio track. Only Vox's own WAVs have known speaker channels. */
internal fun decodeRecording(
    file: File,
    active: () -> Unit,
    send: (String, Long, ByteArray) -> Unit,
) {
    val extractor = MediaExtractor()
    try {
        extractor.setDataSource(file.path)
        val track =
            (0 until extractor.trackCount).first {
                extractor
                    .getTrackFormat(it)
                    .getString(MediaFormat.KEY_MIME)
                    ?.startsWith("audio/") == true
            }
        extractor.selectTrack(track)
        val format = extractor.getTrackFormat(track)
        if (
            format.containsKey(MediaFormat.KEY_DURATION) &&
                format.getLong(MediaFormat.KEY_DURATION) > 7200000000L
        )
            throw TooLong()
        val split = file.name.startsWith("Vox-")
        val first = PcmChunks(if (file.name.startsWith("Import-")) "system" else "mic", send)
        val second = if (split) PcmChunks("system", send) else null
        fun consume(data: ByteBuffer, fmt: MediaFormat) {
            val rate = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            val channels = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            require(rate > 0 && channels in 1..32 && (!split || channels == 2))
            require(
                !fmt.containsKey(MediaFormat.KEY_PCM_ENCODING) ||
                    fmt.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_16BIT
            )
            data.order(LITTLE_ENDIAN)
            while (data.remaining() >= 2 * channels) {
                if (second != null) {
                    first.add(data.short.toInt(), rate)
                    second.add(data.short.toInt(), rate)
                } else {
                    var total = 0
                    repeat(channels) { total += data.short }
                    first.add(total / channels, rate)
                }
            }
        }
        val mime = requireNotNull(format.getString(MediaFormat.KEY_MIME))
        if (mime == "audio/raw") {
            val buffer = ByteBuffer.allocate(1024 * 1024)
            while (true) {
                active()
                buffer.clear()
                val size = extractor.readSampleData(buffer, 0)
                if (size < 0) break
                buffer.limit(size)
                consume(buffer, format)
                if (!extractor.advance()) break
            }
        } else {
            val decoder = MediaCodec.createDecoderByType(mime)
            try {
                decoder.configure(format, null, null, 0)
                decoder.start()
                val info = MediaCodec.BufferInfo()
                var ended = false
                while (true) {
                    active()
                    val input = if (ended) -1 else decoder.dequeueInputBuffer(5000)
                    if (input >= 0) {
                        val size = extractor.readSampleData(decoder.getInputBuffer(input)!!, 0)
                        ended = size < 0
                        if (ended)
                            decoder.queueInputBuffer(
                                input,
                                0,
                                0,
                                0,
                                MediaCodec.BUFFER_FLAG_END_OF_STREAM,
                            )
                        else {
                            decoder.queueInputBuffer(input, 0, size, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                    val output = decoder.dequeueOutputBuffer(info, 5000)
                    if (output >= 0) {
                        try {
                            if (info.size > 0)
                                consume(decoder.getOutputBuffer(output)!!, decoder.outputFormat)
                        } finally {
                            decoder.releaseOutputBuffer(output, false)
                        }
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
                    }
                }
            } finally {
                decoder.release()
            }
        }
        first.flush()
        second?.flush()
    } finally {
        extractor.release()
    }
}

internal class TooLong : Exception()

/** Box-filter downsampling with fractional carry, capped at Core's 30 second WAV limit. */
internal class PcmChunks(
    private val source: String,
    private val send: (String, Long, ByteArray) -> Unit,
) {
    private val buffer =
        ByteBuffer.allocate(44 + 30 * 32000).order(LITTLE_ENDIAN).apply { position(44) }
    private var phase = 0
    private var sum = 0L
    private var offset = 0L

    fun add(value: Int, rate: Int) {
        var remaining = 16000
        while (remaining > 0) {
            val weight = minOf(remaining, rate - phase)
            sum += value.toLong() * weight
            phase += weight
            remaining -= weight
            if (phase == rate) {
                buffer.putShort((sum / rate).toInt().toShort())
                phase = 0
                sum = 0
                if (!buffer.hasRemaining()) flush()
            }
        }
    }

    fun flush() {
        val size = buffer.position() - 44
        if (size == 0) return
        if (offset >= 7200000L) throw TooLong()
        buffer.position(0)
        buffer
            .put("RIFF".toByteArray())
            .putInt(36 + size)
            .put("WAVEfmt ".toByteArray())
            .putInt(16)
            .putShort(1)
            .putShort(1)
            .putInt(16000)
            .putInt(32000)
            .putShort(2)
            .putShort(16)
            .put("data".toByteArray())
            .putInt(size)
        send(source, offset, buffer.array().copyOf(44 + size))
        offset += size / 32
    }
}
