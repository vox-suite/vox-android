package `in`.voxagent.mobile

import `in`.voxagent.mobile.recordings.*
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class MeetingSyncTest {
    @get:Rule val folder = TemporaryFolder()

    @Test
    fun resamplesAndSplitsAtThirtySeconds() {
        val clips = mutableListOf<Pair<Long, ByteArray>>()
        val pcm = PcmChunks("mic") { _, time, wav -> clips += time to wav }
        repeat(44100 * 31) { pcm.add(77, 44100) }
        pcm.flush()
        assertEquals(listOf(0L, 30000L), clips.map { it.first })
        assertEquals(listOf(960044, 32044), clips.map { it.second.size })
        clips.forEach { (_, wav) ->
            val data = ByteBuffer.wrap(wav).order(ByteOrder.LITTLE_ENDIAN)
            assertEquals(16000, data.getInt(24))
            assertEquals(wav.size - 44, data.getInt(40))
            assertEquals(77, data.getShort(44).toInt())
        }
    }

    @Test
    fun silenceNeverUploads() {
        val file = folder.newFile("Meeting-1750000000000-42.m4a")
        val sync = MeetingSync(file) { _, _ -> error("unexpected upload") }
        assertThrows(NoSpeech::class.java) { sync.run({}) { sync.chunk("mic", 0, ByteArray(128)) } }
    }

    @Test
    fun retryReusesChunksAndIdenticalFinalRecord() {
        val file = folder.newFile("Vox-1750000000000-42.wav")
        val records = mutableListOf<String>()
        var calls = 0
        var analyses = 0
        fun attempt() {
            val sync =
                MeetingSync(file) { path, body ->
                    when (path) {
                        "transcriptions/chunk" -> {
                            if (++calls == 2) throw IOException()
                            """{"segments":[{"start_ms":1,"end_ms":500,"text":"Hello"}]}"""
                        }
                        "analyze?include_title=true" -> {
                            val input = Json.parseToJsonElement(body.decodeToString()).jsonObject
                            assertEquals(
                                "ecb33f4c06e0bceab9d7e17baccd9b3a375bbddd4ccfd2bc98615776ad9124e1",
                                input.getValue("transcript_hash").jsonPrimitive.content,
                            )
                            if (++analyses == 1) throw IOException()
                            """{"analysis":{"overview":[{"text":"Greetings","evidence_ids":["mic-0-0"]}],"decisions":[],"actions":[],"open_questions":[]},"suggested_title":"Catch up","model":"test","prompt_revision":1}"""
                        }
                        "records" -> {
                            records += body.decodeToString()
                            if (records.size == 2) throw IOException()
                            ""
                        }
                        else -> error(path)
                    }
                }
            sync.run({}) {
                sync.chunk("mic", 0, ByteArray(128) { 1 })
                sync.chunk("system", 30000, ByteArray(128) { 2 })
            }
        }
        repeat(3) { assertThrows(IOException::class.java) { attempt() } }
        attempt()
        attempt()
        assertEquals(3, calls)
        assertEquals(2, analyses)
        assertEquals(3, records.size)
        assertEquals(records[1], records[2])
        val snapshots = records.map { Json.parseToJsonElement(it).jsonObject }
        assertEquals("Greetings", snapshots.last().getValue("summary").jsonPrimitive.content)
        val meetings = snapshots.map { it.getValue("meeting").jsonObject }
        assertEquals(listOf(1, 2, 2), meetings.map { it.getValue("revision").jsonPrimitive.int })
        assertTrue(meetings.all { it.getValue("id").jsonPrimitive.content == file.meetingId })
        assertEquals(2, meetings.last().getValue("tracks").jsonArray.size)
        assertEquals("synced", file.checkpoints.list()!!.single())
    }
}
