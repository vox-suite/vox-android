package `in`.voxagent.mobile.recordings

import android.content.Context
import android.os.SystemClock
import androidx.work.*
import `in`.voxagent.mobile.auth.AuthManager
import `in`.voxagent.mobile.auth.SessionStore
import `in`.voxagent.mobile.net.VoxHttp
import `in`.voxagent.mobile.timeline.TimelinePersistence
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.update
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

internal class MeetingWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params) {
    companion object {
        private val client =
            VoxHttp.client
                .newBuilder()
                .followRedirects(false)
                .callTimeout(110, TimeUnit.SECONDS)
                .readTimeout(100, TimeUnit.SECONDS)
                .build()

        fun enqueue(context: Context, file: File) {
            val job =
                OneTimeWorkRequestBuilder<MeetingWorker>()
                    .setInputData(
                        workDataOf("owner" to file.parentFile!!.name, "file" to file.name)
                    )
                    .setConstraints(
                        Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
                    )
                    .setBackoffCriteria(BackoffPolicy.LINEAR, 30, TimeUnit.SECONDS)
                    .build()
            WorkManager.getInstance(context)
                .enqueueUniqueWork(file.meetingId, ExistingWorkPolicy.KEEP, job)
        }
    }

    private class ResumeLater : Exception()

    private class Rejected(val code: Int) : Exception()

    override suspend fun doWork(): Result =
        withContext(Dispatchers.IO) {
            val owner = inputData.getString("owner") ?: return@withContext Result.failure()
            val name = inputData.getString("file") ?: return@withContext Result.failure()
            if (!owner.matches(Regex("[a-f0-9]{64}")) || name != File(name).name)
                return@withContext Result.failure()
            val file = File(applicationContext.noBackupFilesDir, "recordings/$owner/$name")
            val session = SessionStore(applicationContext)
            val job = coroutineContext.job
            val started = SystemClock.elapsedRealtime()
            fun ownsRecording() = session.getUserId()?.let(TimelinePersistence::userKey) == owner
            fun active() {
                job.ensureActive()
                if (isStopped || !file.isFile) throw CancellationException()
            }
            fun failed(message: String) = Result.failure(workDataOf("status" to message))
            fun retry(message: String) =
                if (runAttemptCount < 5) Result.retry() else failed(message)
            if (!file.isFile) return@withContext Result.failure()
            try {
                if (!ownsRecording()) return@withContext retry("Sign in again to sync")
                if (session.currentToken() == null && session.refreshToken() != null) {
                    AuthManager(applicationContext).renew()
                }
                if (session.currentToken() == null)
                    return@withContext retry("Sign in again to sync")
                val sync =
                    MeetingSync(file) { path, body ->
                        active()
                        // Leave time for a request to finish before WorkManager's execution
                        // deadline.
                        if (SystemClock.elapsedRealtime() - started > 420000L) throw ResumeLater()
                        val token = session.currentToken()
                        if (token == null || !ownsRecording() || session.currentToken() != token)
                            throw Rejected(401)
                        val type =
                            if (path == "transcriptions/chunk") "audio/wav" else "application/json"
                        val request =
                            Request.Builder()
                                .url(VoxHttp.url("/v1/connector-accounts/meetings/$path"))
                                .header("Authorization", "Bearer $token")
                                .post(body.toRequestBody(type.toMediaType()))
                                .build()
                        val call = client.newCall(request)
                        call.execute().use { response ->
                            active()
                            if (!response.isSuccessful) throw Rejected(response.code)
                            response.body?.string().orEmpty()
                        }
                    }
                sync.run({ setProgressAsync(workDataOf("status" to it)) }) {
                    decodeRecording(file, ::active, sync::chunk)
                }
                Result.success()
            } catch (e: CancellationException) {
                throw e
            } catch (_: ResumeLater) {
                Result.retry()
            } catch (_: NoSpeech) {
                failed("No speech detected")
            } catch (_: TooLong) {
                failed("Exceeds the 2-hour or transcript limit")
            } catch (e: Rejected) {
                when (e.code) {
                    401 -> retry("Sign in again to sync")
                    408,
                    429,
                    in 500..599 -> retry("Core unavailable")
                    else -> failed("Core rejected this recording (${e.code})")
                }
            } catch (_: IOException) {
                retry("Couldn’t sync. Check connection and storage")
            } catch (_: Exception) {
                failed("Couldn’t process this recording")
            } finally {
                if (!file.exists()) file.checkpoints.deleteRecursively()
                RecordingFiles.revision.update { it + 1 }
            }
        }
}
