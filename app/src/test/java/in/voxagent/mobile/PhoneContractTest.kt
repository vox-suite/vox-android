package `in`.voxagent.mobile

import `in`.voxagent.mobile.net.VoxJson
import `in`.voxagent.mobile.phoneui.firstHighlight
import `in`.voxagent.mobile.timeline.TimelineUi
import `in`.voxagent.mobile.timeline.Transaction
import `in`.voxagent.mobile.ui.Destination
import `in`.voxagent.mobile.voice.VoiceServerMessage
import `in`.voxagent.mobile.voice.bridgeVoiceUrl
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class PhoneContractTest {
    @Test
    fun homeUsesOneUsableDesktopHighlight() {
        val result =
            firstHighlight(
                """{"version":1, "items":[
          {"component":"bars","data":{"source":"spotify","measure":"events","value":2,"bins":[1,1]}},
          {"component":"stat","data":{"source":"tasks","measure":"due","value":3}},
          {"component":"stat","data":{"source":"timeline","measure":"events","value":8}}
        ]}"""
            )
        assertEquals("3 due", result?.description()?.second)
        assertEquals(Destination.Tasks, result?.target)
        assertNull(firstHighlight("""{"version":1,"items":[]}"""))
    }

    @Test
    fun homeKeepsChartBinsAndUpcomingAgenda() {
        val bars =
            firstHighlight(
                """{"version":1,"items":[{"component":"bars","data":{"source":"spotify","measure":"events","value":6,"bins":[1,2,3,0,0,0]}}]}"""
            )
        assertEquals("6 plays", bars?.description()?.second)
        assertEquals(6, bars?.bins?.size)
        val agenda =
            firstHighlight(
                """{"version":1,"items":[{"component":"agenda","data":{"source":"meetings","measure":"next","value":1,"at":"2026-12-17T14:00:00Z","title":"Weekly sync"}}]}"""
            )
        assertEquals("Weekly sync", agenda?.description()?.second)
        assertEquals(Destination.Meetings, agenda?.target)
    }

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
