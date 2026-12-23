package com.example.qwenaichat

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

data class ModelSpec(
    val id: String,
    val name: String,
    val description: String,
    val fileName: String,
    val downloadUrl: String,
    val approximateBytes: Long
) {
    fun localFile(directory: File) = File(directory, fileName)
    fun partialFile(directory: File) = File(directory, "$fileName.part")
}

object QwenModelCatalog {
    val models = listOf(
        ModelSpec(
            id = "qwen25-05b",
            name = "Qwen2.5 0.5B Instruct",
            description = "Small model • Q4_K_M • about 491 MB",
            fileName = "qwen2.5-0.5b-instruct-q4_k_m.gguf",
            downloadUrl = "https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct-GGUF/resolve/main/qwen2.5-0.5b-instruct-q4_k_m.gguf?download=true",
            approximateBytes = 491_000_000L
        ),
        ModelSpec(
            id = "qwen25-15b",
            name = "Qwen2.5 1.5B Instruct",
            description = "Larger model • Q4_K_M • about 1.12 GB",
            fileName = "qwen2.5-1.5b-instruct-q4_k_m.gguf",
            downloadUrl = "https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct-GGUF/resolve/main/qwen2.5-1.5b-instruct-q4_k_m.gguf?download=true",
            approximateBytes = 1_120_000_000L
        )
    )
}

sealed interface ModelDownloadStatus {
    data object NotDownloaded : ModelDownloadStatus
    data class Downloading(val downloaded: Long, val total: Long?) : ModelDownloadStatus
    data class Paused(val downloaded: Long) : ModelDownloadStatus
    data class Downloaded(val file: File) : ModelDownloadStatus
    data class Failed(val message: String, val downloaded: Long) : ModelDownloadStatus
}

class ModelManager(context: Context) {
    private val appContext = context.applicationContext
    val modelDirectory: File = File(appContext.filesDir, "models").apply { mkdirs() }

    private val managerScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val jobs = ConcurrentHashMap<String, Job>()
    private val mutableStates = MutableStateFlow<Map<String, ModelDownloadStatus>>(emptyMap())
    val states: StateFlow<Map<String, ModelDownloadStatus>> = mutableStates.asStateFlow()

    fun status(spec: ModelSpec): ModelDownloadStatus {
        val installed = spec.localFile(modelDirectory)
        if (installed.isFile && installed.length() > 0L) {
            return ModelDownloadStatus.Downloaded(installed)
        }
        return mutableStates.value[spec.id] ?: run {
            val partial = spec.partialFile(modelDirectory)
            if (partial.isFile && partial.length() > 0L) ModelDownloadStatus.Paused(partial.length())
            else ModelDownloadStatus.NotDownloaded
        }
    }

    fun startDownload(spec: ModelSpec) {
        if (jobs[spec.id]?.isActive == true || spec.localFile(modelDirectory).exists()) return
        val job = managerScope.launch {
            download(spec)
        }
        jobs[spec.id] = job
        job.invokeOnCompletion { jobs.remove(spec.id, job) }
    }

    fun pauseDownload(spec: ModelSpec) {
        jobs[spec.id]?.cancel()
    }

    fun deleteModel(spec: ModelSpec) {
        jobs[spec.id]?.cancel()
        spec.localFile(modelDirectory).delete()
        spec.partialFile(modelDirectory).delete()
        update(spec.id, ModelDownloadStatus.NotDownloaded)
    }

    private suspend fun download(spec: ModelSpec) {
        val target = spec.localFile(modelDirectory)
        val partial = spec.partialFile(modelDirectory)
        var connection: HttpURLConnection? = null
        try {
            withContext(Dispatchers.IO) {
                var existing = if (partial.exists()) partial.length() else 0L
                connection = (URL(spec.downloadUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 20_000
                    readTimeout = 30_000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "QwenAIChatAndroid/0.3")
                    if (existing > 0L) setRequestProperty("Range", "bytes=$existing-")
                    connect()
                }

                val response = connection!!.responseCode
                if (response != HttpURLConnection.HTTP_OK &&
                    response != HttpURLConnection.HTTP_PARTIAL) {
                    throw IllegalStateException("Download server returned HTTP $response")
                }

                if (existing > 0L && response == HttpURLConnection.HTTP_OK) {
                    partial.delete()
                    existing = 0L
                }

                val responseLength = connection!!.contentLengthLong
                val total = if (response == HttpURLConnection.HTTP_PARTIAL) {
                    connection!!.getHeaderField("Content-Range")
                        ?.substringAfterLast("/")
                        ?.toLongOrNull()
                        ?: if (responseLength > 0L) existing + responseLength else null
                } else responseLength.takeIf { it > 0L }

                val startAt = existing
                connection!!.inputStream.use { input ->
                    FileOutputStream(partial, response == HttpURLConnection.HTTP_PARTIAL).use { output ->
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                        var downloaded = startAt
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val count = input.read(buffer)
                            if (count < 0) break
                            output.write(buffer, 0, count)
                            downloaded += count
                            update(spec.id, ModelDownloadStatus.Downloading(downloaded, total))
                        }
                        output.fd.sync()
                    }
                }

                if (!partial.isFile || partial.length() == 0L) {
                    throw IllegalStateException("The downloaded model file is empty.")
                }
                if (total != null && partial.length() != total) {
                    throw IllegalStateException("Download incomplete: ${partial.length()} of $total bytes.")
                }
                if (target.exists()) target.delete()
                if (!partial.renameTo(target)) {
                    throw IllegalStateException("Could not move the completed model into storage.")
                }
                update(spec.id, ModelDownloadStatus.Downloaded(target))
            }
        } catch (cancelled: CancellationException) {
            val size = partial.length()
            update(spec.id, ModelDownloadStatus.Paused(size))
            throw cancelled
        } catch (error: Exception) {
            update(spec.id, ModelDownloadStatus.Failed(error.message ?: "Download failed.", partial.length()))
        } finally {
            connection?.disconnect()
        }
    }

    private fun update(id: String, status: ModelDownloadStatus) {
        mutableStates.value = mutableStates.value.toMutableMap().apply { put(id, status) }
    }

    fun close() {
        managerScope.cancel()
    }
}
