package `in`.voxagent.mobile.recordings

import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.time.Instant
import java.time.ZoneId
import java.util.UUID
import kotlinx.serialization.json.*

internal val File.meetingId: String
    get() = UUID.nameUUIDFromBytes((parentFile!!.name + "/" + name).toByteArray()).toString()
internal val File.checkpoints: File
    get() = File(parentFile, ".$meetingId")
internal val File.createdMs: Long
    get() = name.split('-')[1].toLong()
internal val File.recordingTitle: String
    get() =
        when (name.substringBefore('-')) {
            "Vox" -> "Vox call"
            "Import" -> "Imported audio"
            else -> "Meeting"
        }

private fun JsonElement.hash() =
    MessageDigest.getInstance("SHA-256").digest(toString().toByteArray()).joinToString("") {
        "%02x".format(it)
    }

internal class NoSpeech : Exception()

/**
 * Commit each response before continuing. A lost acknowledgement replays identical record bytes.
 */
internal class MeetingSync(
    private val file: File,
    private val post: (String, ByteArray) -> String,
) {
    private val dir = file.checkpoints
    private val segments = mutableListOf<JsonObject>()

    private fun cached(name: String, produce: () -> String): String {
        val target = File(dir, name)
        if (target.exists()) return target.readText()
        val value = produce()
        val temp = File(dir, "$name.part")
        temp.writeText(value)
        if (!temp.renameTo(target)) throw IOException()
        return value
    }

    fun chunk(source: String, offset: Long, wav: ByteArray) {
        val raw =
            cached("$source-$offset") {
                if ((44 until wav.size).all { wav[it].toInt() == 0 }) "[]"
                else
                    Json.parseToJsonElement(post("transcriptions/chunk", wav))
                        .jsonObject
                        .getValue("segments")
                        .jsonArray
                        .toString()
            }
        Json.parseToJsonElement(raw).jsonArray.forEachIndexed { i, item ->
            val turn = item.jsonObject
            val text = turn.getValue("text").jsonPrimitive.content.trim()
            if (text.isNotEmpty())
                segments += buildJsonObject {
                    // Field order is part of the shared Rust TranscriptSegment fingerprint.
                    put("id", "$source-$offset-$i")
                    put("source", source)
                    put("start_ms", offset + turn.getValue("start_ms").jsonPrimitive.long)
                    put("end_ms", offset + turn.getValue("end_ms").jsonPrimitive.long)
                    put("text", text)
                }
        }
        if (segments.size > 5000) throw TooLong()
    }

    fun run(stage: (String) -> Unit, decode: () -> Unit) {
        if (!dir.isDirectory && !dir.mkdirs()) throw IOException()
        if (File(dir, "synced").exists()) return
        if (!File(dir, "transcript").exists()) {
            stage("Transcribing…")
            decode()
            if (segments.isEmpty()) throw NoSpeech()
            segments.sortBy { it.getValue("start_ms").jsonPrimitive.long }
            val turns = JsonArray(segments)
            val input = buildJsonObject {
                put("schema_version", 1)
                put("meeting_id", file.meetingId)
                put("transcript_hash", turns.hash())
                put("started_at", Instant.ofEpochMilli(file.createdMs).toString())
                put("timezone", ZoneId.systemDefault().id)
                put("my_names", JsonArray(emptyList()))
                put("segments", turns)
            }
            cached("input") { input.toString() }
            cached("transcript") { snapshot(input, null) }
        }
        if (!File(dir, "published").exists()) {
            stage("Syncing transcript…")
            cached("published") {
                post("records", File(dir, "transcript").readBytes())
                "ok"
            }
        }
        cached("recap") {
            stage("Creating AI summary…")
            val input = Json.parseToJsonElement(File(dir, "input").readText()).jsonObject
            val response =
                Json.parseToJsonElement(
                        post("analyze?include_title=true", input.toString().toByteArray())
                    )
                    .jsonObject
            snapshot(input, response)
        }
        stage("Syncing summary…")
        post("records", File(dir, "recap").readBytes())
        cached("synced") { "ok" }
        dir.listFiles()?.filter { it.name != "synced" }?.forEach { it.delete() }
    }

    private fun snapshot(input: JsonObject, response: JsonObject?): String {
        val turns = input.getValue("segments").jsonArray.map { it.jsonObject }
        val transcript = turns.joinToString("\n") { it.getValue("text").jsonPrimitive.content }
        if (
            transcript.toByteArray().size > 800000 ||
                turns.sumOf {
                    it.getValue("text").jsonPrimitive.content.toByteArray().size +
                        it.getValue("id").jsonPrimitive.content.length
                } > 800000
        )
            throw TooLong()
        val now = System.currentTimeMillis()
        val recap = response?.getValue("analysis")?.jsonObject
        val summary =
            recap
                ?.getValue("overview")
                ?.jsonArray
                ?.joinToString("\n") { it.jsonObject.getValue("text").jsonPrimitive.content }
                .orEmpty()
        val title =
            response?.get("suggested_title")?.jsonPrimitive?.contentOrNull?.trim()?.takeIf {
                it.isNotEmpty() && it.length <= 200
            } ?: file.recordingTitle
        return buildJsonObject {
                putJsonObject("meeting") {
                    put("id", file.meetingId)
                    put("title", title)
                    put("created_ms", file.createdMs)
                    put("updated_ms", now)
                    put("revision", if (response == null) 1 else 2)
                    put("state", "transcript_ready")
                    put("notes", "")
                    put("audio_available", false)
                    put("audio_cleanup_pending", false)
                    put("cross_source_alignment_verified", file.name.startsWith("Vox-"))
                    put("mic_frames", 0)
                    put("system_frames", 0)
                    putJsonArray("action_reviews") {}
                    putJsonArray("tracks") {
                        turns
                            .groupBy { it.getValue("source") }
                            .forEach { (source, lines) ->
                                addJsonObject {
                                    put("source", source)
                                    put(
                                        "segments",
                                        JsonArray(lines.map { JsonObject(it - "source") }),
                                    )
                                }
                            }
                    }
                    if (response != null)
                        putJsonObject("analysis") {
                            put("input_hash", input.hash())
                            put("transcript_hash", input.getValue("transcript_hash"))
                            put("created_ms", now)
                            put("response", JsonObject(response - "suggested_title"))
                            put("stale", false)
                            putJsonArray("action_keys") {}
                            putJsonArray("my_names") {}
                        }
                }
                put("transcript", transcript)
                put("summary", summary)
            }
            .toString()
    }
}
