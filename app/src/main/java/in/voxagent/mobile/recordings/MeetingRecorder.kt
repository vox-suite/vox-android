package `in`.voxagent.mobile.recordings

import android.app.*
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.MediaRecorder
import android.os.Build
import android.os.SystemClock
import `in`.voxagent.mobile.MainActivity
import `in`.voxagent.mobile.R
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow

class MeetingRecorder : Service() {
    companion object {
        private const val CHANNEL = "meeting_audio"
        private const val STOP = "stop"
        internal val started = MutableStateFlow<Long?>(null)
        internal val failure = MutableStateFlow<String?>(null)

        fun start(context: Context, sync: Boolean) {
            if (started.value != null) return
            failure.value = null
            started.value = 0
            try {
                context.startForegroundService(
                    Intent(context, MeetingRecorder::class.java)
                        .putExtra("sync", sync)
                        .putExtra("account", RecordingFiles.folder(context).name)
                )
            } catch (_: Exception) {
                started.value = null
                failure.value = "Couldn’t start recording. Check microphone access."
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, MeetingRecorder::class.java))
            if (started.value == 0L) started.value = null
        }
    }

    private var sync = false
    private var recorder: MediaRecorder? = null
    private var pending: File? = null

    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == STOP || intent == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (recorder != null) return START_NOT_STICKY
        try {
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL,
                    "Meeting recording",
                    NotificationManager.IMPORTANCE_LOW,
                )
            )
            val stop =
                PendingIntent.getService(
                    this,
                    0,
                    Intent(this, MeetingRecorder::class.java).setAction(STOP),
                    PendingIntent.FLAG_IMMUTABLE,
                )
            val open =
                PendingIntent.getActivity(
                    this,
                    0,
                    Intent(this, MainActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                    PendingIntent.FLAG_IMMUTABLE,
                )
            val notification =
                Notification.Builder(this, CHANNEL)
                    .setSmallIcon(R.drawable.ic_mic)
                    .setContentTitle("Recording meeting")
                    .setContentText("Vox is using your microphone")
                    .setContentIntent(open)
                    .setUsesChronometer(true)
                    .setOngoing(true)
                    .addAction(Notification.Action.Builder(null, "Stop and save", stop).build())
                    .build()
            startForeground(43, notification)
            sync = intent.getBooleanExtra("sync", false)
            val folder = RecordingFiles.folder(this)
            check(folder.name == intent.getStringExtra("account"))
            val mode = getSystemService(AudioManager::class.java).mode
            check(mode != AudioManager.MODE_IN_CALL && mode != AudioManager.MODE_IN_COMMUNICATION)
            val file = RecordingFiles.create(folder, "Meeting", "m4a")
            pending = file
            @Suppress("DEPRECATION")
            val audio = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(this) else MediaRecorder()
            recorder = audio
            audio.setAudioSource(MediaRecorder.AudioSource.MIC)
            audio.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            audio.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            audio.setAudioSamplingRate(44100)
            audio.setAudioEncodingBitRate(96000)
            audio.setOutputFile(file)
            audio.setOnErrorListener { _, _, _ ->
                failure.value = "Microphone interrupted."
                stopSelf()
            }
            audio.prepare()
            audio.start()
            started.value = SystemClock.elapsedRealtime()
        } catch (_: Exception) {
            failure.value =
                "Couldn’t record. Check microphone access, available space and other calls."
            stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        stopSelf()
    }

    override fun onDestroy() {
        val audio = recorder
        val file = pending
        try {
            audio?.stop()
            if (audio != null && file != null) RecordingFiles.publish(this, file, sync)
        } catch (_: Exception) {
            if (failure.value == null)
                failure.value =
                    "Couldn’t save the recording. Try a longer recording or check storage."
        } finally {
            runCatching { audio?.release() }
            file?.delete()
            started.value = null
            stopForeground(STOP_FOREGROUND_REMOVE)
            super.onDestroy()
        }
    }
}
