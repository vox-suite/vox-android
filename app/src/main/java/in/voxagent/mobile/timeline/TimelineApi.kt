package `in`.voxagent.mobile.timeline

import `in`.voxagent.mobile.contracts.*
import `in`.voxagent.mobile.net.VoxHttp
import `in`.voxagent.mobile.net.VoxJson
import kotlinx.serialization.encodeToString

object TimelineApi {
    private val base =
        if (`in`.voxagent.mobile.usesCore) "/v1/connector-accounts/timeline" else "/v1/timeline"

    internal suspend fun transaction(token: String, id: String): Transaction =
        VoxJson.decodeFromString(
            VoxHttp.getJson("$base/events/${java.util.UUID.fromString(id)}/transaction", token)
        )

    suspend fun groups(token: String): List<TimelineGroup> =
        VoxJson.decodeFromString(VoxHttp.getJson("$base/groups", token))

    suspend fun query(
        token: String,
        from: String,
        to: String,
        group: String?,
        cursor: String?,
    ): TimelinePage =
        VoxJson.decodeFromString(
            VoxHttp.postJson(
                "$base/events/query",
                VoxJson.encodeToString(
                    TimelineQuery(
                        start_at = from,
                        end_at = to,
                        group_value = group,
                        cursor = cursor,
                        limit = 30,
                    )
                ),
                token,
            )
        )

    suspend fun filtered(
        token: String,
        filter: `in`.voxagent.mobile.control.TimelineFilter,
        cursor: String?,
    ): TimelinePage =
        VoxJson.decodeFromString(
            VoxHttp.postJson(
                "$base/events/query",
                VoxJson.encodeToString(
                    TimelineQuery(
                        start_at = filter.startAt,
                        end_at = filter.endAt,
                        event_type_value = "transaction",
                        spending_only = filter.spendingOnly,
                        merchant = filter.merchant,
                        category = filter.category,
                        cursor = cursor,
                        limit = 30,
                    )
                ),
                token,
            )
        )

    suspend fun days(
        token: String,
        from: String,
        to: String,
        group: String?,
        timezone: String,
    ): TimelineDaysResponse =
        VoxJson.decodeFromString(
            VoxHttp.postJson(
                "$base/events/days",
                VoxJson.encodeToString(
                    TimelineCountsQuery(
                        start_at = from,
                        end_at = to,
                        group_value = group,
                        timezone = timezone,
                    )
                ),
                token,
            )
        )
}
