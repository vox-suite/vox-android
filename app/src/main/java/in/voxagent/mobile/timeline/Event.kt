package `in`.voxagent.mobile.timeline

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import `in`.voxagent.mobile.contracts.TimelineEventWithEvidence
import `in`.voxagent.mobile.phoneui.*
import `in`.voxagent.mobile.spans.Span
import `in`.voxagent.mobile.spans.SpanStatus
import `in`.voxagent.mobile.usesCore
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.*
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.serialization.json.*

internal fun TimelineEventWithEvidence.asSpan(category: String = "personal") =
    Span(
        id = event.id,
        title = event.title,
        notes = event.summary.orEmpty(),
        category = category,
        source = evidence.firstOrNull()?.source_type ?: "timeline",
        status = SpanStatus.Done,
        startAt = event.occurred_at,
        endAt = event.ended_at,
        data = event.content,
        createdAt = event.created_at,
        version = event.revision.toInt(),
    )

private val Span.provider
    get() =
        when (source) {
            "github" -> "GitHub"
            "devrev" -> "DevRev"
            "playstation" -> "PlayStation"
            else -> source.replace('_', ' ').replaceFirstChar { it.uppercase() }
        }

@Composable
internal fun EventRow(span: Span, showDate: Boolean, open: () -> Unit) {
    val icon =
        when (span.source) {
            "finance" ->
                if (span.title == "Money in") Icons.Outlined.SouthWest else Icons.Outlined.NorthEast
            "meetings" -> Icons.Outlined.GraphicEq
            "spotify" -> Icons.Outlined.MusicNote
            "github" -> Icons.Outlined.Code
            "playstation" -> Icons.Outlined.SportsEsports
            else -> Icons.Outlined.Schedule
        }
    val stamp = span.startMs?.let { Instant.ofEpochMilli(it) }
    ListItem(
        headlineContent = { Text(span.title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        supportingContent = {
            Text(
                span.provider +
                    if (showDate && stamp != null) " · " + dateTime.format(stamp) else ""
            )
        },
        leadingContent = {
            Glyph(
                icon,
                if (span.title == "Money in") MaterialTheme.colorScheme.tertiary
                else MaterialTheme.colorScheme.primary,
            )
        },
        trailingContent = {
            if (!showDate && stamp != null)
                Text(
                    DateTimeFormatter.ofPattern("HH:mm")
                        .withZone(ZoneId.systemDefault())
                        .format(stamp)
                )
        },
        modifier =
            Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                .clip(MaterialTheme.shapes.medium)
                .clickable(onClick = open),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EventSheet(event: Span, token: () -> String?, dismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = dismiss) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(event.provider, color = MaterialTheme.colorScheme.primary)
            Text(event.title, style = MaterialTheme.typography.headlineSmall)
            event.startMs?.let { Text(dateTime.format(Instant.ofEpochMilli(it))) }
            if (event.source == "finance" && usesCore) {
                Load(
                    event.id,
                    "transaction",
                    { TimelineApi.transaction(requireNotNull(token()), event.id) },
                ) { data, _ ->
                    Text(data.formatted(), style = MaterialTheme.typography.headlineMedium)
                    Text(
                        (if (data.direction == "credit") "From " else "To ") +
                            data.merchant.ifBlank { "Unknown" }
                    )
                    Text(data.source.replaceFirstChar { it.uppercase() })
                }
            } else {
                if (event.notes.isNotBlank()) Text(event.notes)
                (event.data as? JsonObject)?.forEach { (label, value) ->
                    val text = (value as? JsonPrimitive)?.contentOrNull
                    if (!text.isNullOrBlank() && !label.endsWith("_id"))
                        Text(
                            label.replace('_', ' ').replaceFirstChar { it.uppercase() } +
                                " · " +
                                text
                        )
                }
            }
        }
    }
}

@kotlinx.serialization.Serializable
internal data class Transaction(
    val amount_minor: String,
    val currency: String,
    val merchant: String,
    val direction: String,
    val source: String,
) {
    fun formatted(): String {
        val format = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("en-IN"))
        val unit = java.util.Currency.getInstance(currency)
        format.currency = unit
        format.maximumFractionDigits = unit.defaultFractionDigits
        format.minimumFractionDigits = unit.defaultFractionDigits
        return (if (direction == "credit") "+" else "−") +
            format.format(BigDecimal(amount_minor).movePointLeft(unit.defaultFractionDigits))
    }
}
