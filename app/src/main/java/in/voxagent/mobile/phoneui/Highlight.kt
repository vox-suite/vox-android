package `in`.voxagent.mobile.phoneui

import `in`.voxagent.mobile.net.VoxJson
import `in`.voxagent.mobile.ui.Destination
import java.time.Instant
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*

@Serializable
internal data class Highlight(
    val source: String,
    val measure: String,
    val value: Int,
    val bins: List<Int>? = null,
    val title: String? = null,
    val at: String? = null,
) {
    val target
        get() =
            when (source) {
                "tasks" -> Destination.Tasks
                "meetings" -> Destination.Meetings
                else -> Destination.Timeline
            }

    fun description(): Pair<String, String>? {
        if (value < 1 || !source.matches(Regex("[a-z][a-z0-9_-]{0,63}"))) return null
        val name =
            when (source) {
                "github" -> "GitHub"
                "devrev" -> "DevRev"
                else -> source.replace('_', ' ').replaceFirstChar { it.uppercase() }
            }
        return when (measure) {
            "next" -> {
                val time = runCatching { Instant.parse(at) }.getOrNull() ?: return null
                "$name · ${dateTime.format(time)}" to
                    (title?.takeIf { it.isNotBlank() } ?: "Scheduled event")
            }
            "events" -> {
                val unit =
                    when (source) {
                        "spotify" -> "play"
                        "meetings" -> "meeting"
                        else -> "event"
                    }
                "$name · Today" to "$value $unit${if(value == 1) "" else "s"}"
            }
            "minutes" ->
                "$name · Today" to if (value < 60) "$value min" else "${value/60}h ${value%60}m"
            "due" -> "$name · Next 24h" to "$value due"
            "upcoming" -> "$name · Next 24h" to "$value upcoming"
            "suggested" -> name to "$value to review"
            "overdue" -> name to "$value overdue"
            else -> null
        }
    }
}

internal fun firstHighlight(response: String): Highlight? {
    val surface = VoxJson.parseToJsonElement(response).jsonObject
    if (surface["version"]?.jsonPrimitive?.intOrNull != 1) return null
    return surface["items"]?.jsonArray?.firstNotNullOfOrNull { item ->
        runCatching {
                val block = item.jsonObject
                val fact = VoxJson.decodeFromJsonElement<Highlight>(block.getValue("data"))
                require(fact.description() != null)
                when (block["component"]?.jsonPrimitive?.content) {
                    "agenda" -> fact.takeIf { it.measure == "next" }
                    "stat" -> fact.copy(bins = null)
                    "bars" ->
                        fact.takeIf {
                            it.bins?.run {
                                size == 6 && all { n -> n >= 0 } && sum() == it.value
                            } == true
                        }
                    else -> null
                }
            }
            .getOrNull()
    }
}
