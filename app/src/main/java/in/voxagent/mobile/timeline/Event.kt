package `in`.voxagent.mobile.timeline

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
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
private fun EventIcon(event: Span) {
    if (event.source == "finance") {
        val credit = event.title == "Money in"
        val color = if (credit) Tone.Mint.color else Tone.Sky.color
        GlyphFrame(color) {
            Canvas(Modifier.size(24.dp)) {
                val u = size.width / 24
                drawRoundRect(
                    color,
                    Offset(1.5f * u, 5 * u),
                    Size(21 * u, 14 * u),
                    CornerRadius(2 * u),
                    Stroke(1.7f * u),
                )
                drawCircle(color, 3 * u, Offset(10 * u, 12 * u), style = Stroke(1.7f * u))
                drawCircle(color, u, Offset(5 * u, 12 * u))
                val head = if (credit) 22f else 2f
                fun line(x: Float, y: Float, x2: Float, y2: Float) =
                    drawLine(
                        color,
                        Offset(x * u, y * u),
                        Offset(x2 * u, y2 * u),
                        1.8f * u,
                        StrokeCap.Round,
                    )
                line(18f, 12f, 18f, head)
                val wing = head + if (credit) -3 else 3
                line(15f, wing, 18f, head)
                line(21f, wing, 18f, head)
            }
        }
        return
    }
    when (event.source) {
        "meetings" -> Glyph(Icons.Outlined.GraphicEq, Tone.Sky.color)
        "spotify" -> Glyph(Icons.Outlined.MusicNote, Tone.Mint.color)
        "github" -> Glyph(Icons.Outlined.Code, MaterialTheme.colorScheme.onSurface)
        "playstation" -> Glyph(Icons.Outlined.SportsEsports)
        else -> Glyph(Icons.Outlined.Schedule, Tone.Violet.color)
    }
}

@Composable
internal fun EventRow(span: Span, showDate: Boolean, open: () -> Unit) {
    val stamp = span.startMs?.let { Instant.ofEpochMilli(it) }
    Row(
        Modifier.fillMaxWidth().clickable(onClick = open).padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!showDate && stamp != null)
            Text(
                DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault()).format(stamp),
                Modifier.widthIn(min = 58.dp),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        EventIcon(span)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Column(Modifier.padding(vertical = 13.dp)) {
                Text(
                    span.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    span.provider +
                        if (showDate && stamp != null) " · " + dateTime.format(stamp) else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EventSheet(event: Span, token: () -> String?, dismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = dismiss) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                EventIcon(event)
                Spacer(Modifier.width(12.dp))
                Text(event.provider, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(event.title, style = MaterialTheme.typography.headlineSmall)
            event.startMs?.let { Text(dateTime.format(Instant.ofEpochMilli(it))) }
            if (event.source == "finance" && usesCore) {
                Load(
                    event.id,
                    "transaction",
                    { TimelineApi.transaction(requireNotNull(token()), event.id) },
                ) { data, _ ->
                    HorizontalDivider()
                    Text(
                        data.formatted(),
                        style = MaterialTheme.typography.headlineLarge,
                        color =
                            if (data.direction == "credit") Tone.Mint.color
                            else MaterialTheme.colorScheme.onSurface,
                    )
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
