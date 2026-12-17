package `in`.voxagent.mobile.phoneui

import `in`.voxagent.mobile.net.VoxHttp
import `in`.voxagent.mobile.net.VoxJson
import java.time.Instant
import java.time.ZoneId
import java.util.UUID
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*

@Serializable
internal data class Task(
    val id: String,
    val title: String,
    val state: String,
    val due: String,
    val description: String? = null,
    val remaining_minutes: Int? = null,
)

@Serializable internal data class Meeting(val id: String, val title: String, val created_ms: Long)

@Serializable
internal data class Account(
    val provider: String,
    val display_name: String? = null,
    val sync_state: String,
)

@Serializable private data class Accounts(val accounts: List<Account>)

internal class Workspace(private val token: String) {
    private val base = "/v1/connector-accounts"

    private suspend inline fun <reified T> read(path: String): T =
        VoxJson.decodeFromString(VoxHttp.getJson(base + path, token))

    suspend fun home(): Highlight? {
        val body = buildJsonObject { put("timezone", ZoneId.systemDefault().id) }
        return firstHighlight(
            VoxHttp.requestJson("POST", "$base/home", body.toString(), token, 12000)
        )
    }

    suspend fun tasks(): List<Task> = read("/tasks")

    suspend fun changeTask(task: Task, state: String) {
        VoxHttp.postJson(
            "$base/tasks/${UUID.fromString(task.id)}",
            buildJsonObject { put("state", state) }.toString(),
            token,
        )
    }

    suspend fun addTask(title: String, due: Instant, requestId: UUID) {
        val body = buildJsonObject {
            put("title", title.trim())
            put("due", due.toString())
            put("request_id", requestId.toString())
        }
        VoxHttp.postJson("$base/tasks", body.toString(), token)
    }

    suspend fun accounts() = read<Accounts>("").accounts

    suspend fun meetings(offset: Int): List<Meeting> =
        read("/meetings/records?offset=$offset&limit=30")

    suspend fun meeting(id: String): JsonObject = read("/meetings/records/${UUID.fromString(id)}")

    suspend fun ask(message: String): String {
        val body = buildJsonObject {
            put("message", message)
            put("timezone", ZoneId.systemDefault().id)
        }
        val result = VoxHttp.requestJson("POST", "$base/agent/chat", body.toString(), token, 90000)
        return VoxJson.parseToJsonElement(result).jsonObject.getValue("reply").jsonPrimitive.content
    }
}
