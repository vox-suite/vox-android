package `in`.voxagent.mobile

import `in`.voxagent.mobile.net.VoxJson
import `in`.voxagent.mobile.timeline.TimelineUi
import `in`.voxagent.mobile.timeline.Transaction
import `in`.voxagent.mobile.voice.VoiceServerMessage
import `in`.voxagent.mobile.voice.bridgeVoiceUrl
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class PhoneContractTest {
    @Test
    fun rupeePaymentsKeepPaiseAndDirection() {
        val debit = Transaction("1050", "INR", "Cafe", "debit", "fold")
        assertEquals("−₹10.50", debit.formatted())
        assertEquals("+₹0.01", debit.copy(direction = "credit", amount_minor = "1").formatted())
    }

    @Test
    fun dayAgendaOnlyLoadsSelectedDate() {
        val date = LocalDate.of(2026, 12, 31)
        assertEquals(listOf(date), TimelineUi(anchor = date).days)
    }

    @Test
    fun coreVoiceAcceptsTicketBasedHandshake() {
        assertEquals(
            "wss://example.org/twilio/media?transport=desktop",
            bridgeVoiceUrl("https://example.org/", true),
        )
        val handshake =
            VoxJson.decodeFromString<VoiceServerMessage>(
                """{"type":"connected","audio_format":"mulaw","sample_rate":8000,"input_mode":"stream"}"""
            )
        assertTrue((handshake as VoiceServerMessage.Connected).isSupported())
        val mark = VoxJson.decodeFromString<VoiceServerMessage>("""{"type":"mark","name":"end"}""")
        assertEquals(VoiceServerMessage.Mark("end"), mark)
    }
}
