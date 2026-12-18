package `in`.voxagent.mobile

import android.Manifest
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.os.Build
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import `in`.voxagent.mobile.auth.SessionStore
import `in`.voxagent.mobile.phoneui.*
import `in`.voxagent.mobile.recordings.*
import `in`.voxagent.mobile.ui.theme.VoxTheme
import java.io.File
import java.time.Instant
import java.util.UUID
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

class RecordingTest {
    @Test
    fun decodeVoxAndImportedAudio() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = File.createTempFile("Vox-", ".wav", context.cacheDir)
        try {
            java.io.RandomAccessFile(file, "rw").use {
                val wave = CallWave(it)
                wave.append(false, 8000, ShortArray(8000) { 100 })
                wave.append(true, 8000, ShortArray(8000) { 300 })
                wave.finish()
            }
            val samples = mutableMapOf<String, Int>()
            fun read(source: String, offset: Long, data: ByteArray) {
                assertEquals(0L, offset)
                assertEquals(32044, data.size)
                samples[source] =
                    java.nio.ByteBuffer.wrap(data)
                        .order(java.nio.ByteOrder.LITTLE_ENDIAN)
                        .getShort(44)
                        .toInt()
            }
            decodeRecording(file, {}, ::read)
            assertEquals(mapOf("mic" to 100, "system" to 300), samples)
            val imported = File.createTempFile("Import-", ".audio", context.cacheDir)
            try {
                file.copyTo(imported, true)
                samples.clear()
                decodeRecording(imported, {}, ::read)
                assertEquals(mapOf("system" to 200), samples)
            } finally {
                imported.delete()
            }
        } finally {
            file.delete()
        }
    }

    @get:Rule val compose = createComposeRule()

    @Test
    fun voxCallDialogRequiresExplicitStartAndAllowsStop() {
        var started by androidx.compose.runtime.mutableStateOf(false)
        compose.setContent {
            VoxTheme(true) {
                Surface(Modifier.fillMaxWidth().safeDrawingPadding()) {
                    `in`.voxagent.mobile.voice.VoiceControls(
                        status = `in`.voxagent.mobile.voice.VoiceStatus.ACTIVE,
                        muted = false,
                        speaking = false,
                        recording = started,
                        onRecord = { started = true },
                        onStopRecording = { started = false },
                        onMute = {},
                        onStop = {},
                        onSend = { true },
                    )
                }
            }
        }
        compose.onNodeWithText("Record Vox call").performClick()
        assertFalse(started)
        compose.onNodeWithText("Start recording").performClick()
        compose.onNodeWithText("Recording · Stop and save").assertIsDisplayed().performClick()
        assertFalse(started)
    }

    @Test
    fun emulatorMeetingSavesAndReopens() {
        assumeTrue(
            InstrumentationRegistry.getArguments().getString("testRecording") == "yes" &&
                Build.MODEL.contains("sdk", ignoreCase = true) &&
                Build.VERSION.SDK_INT >= 33
        )
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val session = SessionStore(context)
        assumeTrue(
            session.getUserId() == null &&
                session.currentToken() == null &&
                session.refreshToken() == null
        )
        instrumentation.uiAutomation.grantRuntimePermission(
            context.packageName,
            Manifest.permission.RECORD_AUDIO,
        )
        instrumentation.uiAutomation.grantRuntimePermission(
            context.packageName,
            Manifest.permission.POST_NOTIFICATIONS,
        )
        session.save("test", Instant.now().plusSeconds(120), userId = UUID.randomUUID().toString())
        val folder = RecordingFiles.folder(context)
        try {
            compose.setContent {
                VoxTheme(true) {
                    Surface(Modifier.fillMaxSize()) {
                        Column(Modifier.safeDrawingPadding()) {
                            PageTitle("Meetings", {})
                            Switcher(
                                listOf(false, true),
                                true,
                                { if (it) "Recordings" else "Recaps" },
                            ) {}
                            RecordingLibrary(false)
                        }
                    }
                }
            }
            compose.onNodeWithText("Record meeting").performClick()
            compose.onNode(isToggleable()).performClick()
            compose.onNodeWithText("Start recording").performClick()
            compose.waitUntil(7000) {
                (MeetingRecorder.started.value ?: 0) > 0 || MeetingRecorder.failure.value != null
            }
            assertNull(MeetingRecorder.failure.value)
            android.os.SystemClock.sleep(1800)
            compose.mainClock.advanceTimeBy(2100)
            val image = compose.onRoot().captureToImage().asAndroidBitmap()
            File(context.cacheDir, "recording.png").outputStream().use {
                image.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
            compose.onNodeWithText("Stop and save").performClick()
            compose.waitUntil(5000) { MeetingRecorder.started.value == null }
            val audio = folder.listFiles()!!.single()
            assertEquals("m4a", audio.extension)
            var decoded = 0
            decodeRecording(audio, {}) { source, _, wav ->
                assertEquals("mic", source)
                decoded += wav.size - 44
            }
            assertTrue(decoded > 16000)
            val manager = androidx.work.WorkManager.getInstance(context)
            assertTrue(manager.getWorkInfosForUniqueWork(audio.meetingId).get().isEmpty())
            // A silent synthetic Vox call should run through the real queue without any upload.
            val pending = RecordingFiles.create(folder, "Vox", "wav")
            java.io.RandomAccessFile(pending, "rw").use {
                val wave = CallWave(it)
                wave.append(false, 8000, ShortArray(8000))
                wave.finish()
            }
            val silent = File(folder, pending.name.removeSuffix(".part"))
            RecordingFiles.publish(context, pending)
            fun result() = manager.getWorkInfosForUniqueWork(silent.meetingId).get().firstOrNull()
            compose.waitUntil(15000) { result()?.state?.isFinished == true }
            assertEquals("No speech detected", result()?.outputData?.getString("status"))
            silent.delete()
            silent.checkpoints.deleteRecursively()
            RecordingFiles.revision.value++
            val metadata = MediaMetadataRetriever()
            try {
                metadata.setDataSource(audio.absolutePath)
                assertTrue(
                    metadata
                        .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)!!
                        .toLong() > 500
                )
            } finally {
                metadata.release()
            }
            compose.waitUntil(3000) {
                compose
                    .onAllNodesWithContentDescription("Play recording")
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
            compose.onNodeWithContentDescription("Play recording").performClick()
            compose.onNodeWithContentDescription("Stop playback").assertIsDisplayed().performClick()
            compose.onNodeWithContentDescription("Delete recording").performClick()
            compose.onNodeWithText("Delete").performClick()
            compose.waitUntil(3000) { audio.exists().not() }
        } finally {
            MeetingRecorder.stop(context)
            session.clear()
            folder.deleteRecursively()
        }
    }
}
