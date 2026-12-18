package `in`.voxagent.mobile.recordings

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import `in`.voxagent.mobile.auth.SessionStore
import `in`.voxagent.mobile.timeline.TimelinePersistence
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

internal object RecordingFiles {
    val revision = MutableStateFlow(0L)

    fun folder(context: Context): File {
        val id = requireNotNull(SessionStore(context.applicationContext).getUserId())
        return File(context.noBackupFilesDir, "recordings/" + TimelinePersistence.userKey(id))
    }

    fun create(folder: File, type: String, extension: String): File {
        check(folder.isDirectory || folder.mkdirs())
        return File.createTempFile(
            "$type-${System.currentTimeMillis()}-",
            ".$extension.part",
            folder,
        )
    }

    fun publish(context: Context, file: File, sync: Boolean = true) {
        val saved = File(file.parentFile, file.name.removeSuffix(".part"))
        check(file.length() > 0 && file.renameTo(saved))
        // A scheduler error must not discard a finished recording. The library also offers manual
        // sync.
        if (sync) runCatching { MeetingWorker.enqueue(context, saved) }
        revision.update { it + 1 }
    }

    fun importAudio(context: Context, folder: File, uri: Uri) {
        val file = create(folder, "Import", "audio")
        try {
            require(uri.scheme == "content")
            requireNotNull(context.contentResolver.openInputStream(uri)).use { input ->
                file.outputStream().use { out ->
                    val buffer = ByteArray(65536)
                    var total = 0L
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        total += n
                        require(total <= 512L * 1024 * 1024)
                        out.write(buffer, 0, n)
                    }
                }
            }
            val metadata = MediaMetadataRetriever()
            try {
                metadata.setDataSource(file.path)
                require(
                    metadata.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) == "yes"
                )
                require(
                    metadata.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO) != "yes"
                )
            } finally {
                metadata.release()
            }
            publish(context, file)
        } finally {
            file.delete()
        }
    }
}
