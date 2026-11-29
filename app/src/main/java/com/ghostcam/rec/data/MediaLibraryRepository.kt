package com.ghostcam.rec.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import androidx.core.content.FileProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MediaLibraryRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val videoDir: File by lazy {
        File(context.filesDir, "recordings/video").apply { mkdirs() }
    }
    private val audioDir: File by lazy {
        File(context.filesDir, "recordings/audio").apply { mkdirs() }
    }

    private val _videos = MutableStateFlow<List<VideoRecordingItem>>(emptyList())
    val videos: StateFlow<List<VideoRecordingItem>> = _videos.asStateFlow()

    private val _audioSessions = MutableStateFlow<List<AudioSessionItem>>(emptyList())
    val audioSessions: StateFlow<List<AudioSessionItem>> = _audioSessions.asStateFlow()

    private val _storageSummary = MutableStateFlow(
        StorageSummary(storageRootPath = File(context.filesDir, "recordings").absolutePath)
    )
    val storageSummary: StateFlow<StorageSummary> = _storageSummary.asStateFlow()

    fun createVideoSegmentFile(
        facing: CameraFacing,
        resolution: VideoResolution,
        segmentIndex: Int,
        watermark: Boolean
    ): File {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val wmTag = if (watermark) "WM" else "RAW"
        val fileName = "VID_${stamp}_${facing.name}_${resolution.shortLabel}_${wmTag}_S${
            segmentIndex.toString().padStart(2, '0')
        }.mp4"
        return File(videoDir, fileName)
    }

    fun createAudioSessionFile(deviceName: String): File {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val safeDevice = deviceName
            .replace(Regex("[^A-Za-z0-9]"), "_")
            .take(18)
            .ifBlank { "Wireless" }
        val fileName = "AUD_${stamp}_${safeDevice}.wav"
        return File(audioDir, fileName)
    }

    suspend fun refreshMedia() = withContext(Dispatchers.IO) {
        val videoFiles = videoDir.listFiles { file ->
            file.isFile && file.extension.equals("mp4", ignoreCase = true) && file.length() > 0L
        }?.sortedByDescending { it.lastModified() }.orEmpty()

        val videoItems = videoFiles.map { file ->
            val durationMs = readMediaDurationMs(file)
            val parts = file.nameWithoutExtension.split("_")
            val facing = if (parts.any { it == CameraFacing.FRONT.name }) {
                CameraFacing.FRONT
            } else {
                CameraFacing.BACK
            }
            val resolutionLabel = parts.firstOrNull {
                it in listOf("480p", "720p", "1080p", "4K")
            } ?: "1080p"
            val hasWm = parts.any { it == "WM" }
            VideoRecordingItem(
                id = file.absolutePath,
                filePath = file.absolutePath,
                fileName = file.name,
                durationMs = durationMs,
                fileSizeBytes = file.length(),
                createdAtMs = file.lastModified(),
                facing = facing,
                resolutionLabel = resolutionLabel,
                hasWatermark = hasWm
            )
        }

        val audioFiles = audioDir.listFiles { file ->
            file.isFile &&
                (file.extension.equals("wav", ignoreCase = true) ||
                    file.extension.equals("m4a", ignoreCase = true)) &&
                file.length() > 44L
        }?.sortedByDescending { it.lastModified() }.orEmpty()

        val audioItems = audioFiles.map { file ->
            val durationMs = readAudioDurationMs(file)
            val nameTokens = file.nameWithoutExtension.split("_")
            val deviceLabel = if (nameTokens.size >= 4) {
                nameTokens.drop(3).joinToString(" ").trim()
            } else {
                "Bluetooth Audio"
            }
            AudioSessionItem(
                id = file.absolutePath,
                filePath = file.absolutePath,
                fileName = file.name,
                durationMs = durationMs,
                fileSizeBytes = file.length(),
                createdAtMs = file.lastModified(),
                deviceName = deviceLabel.ifBlank { "Bluetooth Audio" }
            )
        }

        val videoBytes = videoItems.sumOf { it.fileSizeBytes }
        val audioBytes = audioItems.sumOf { it.fileSizeBytes }
        val cacheBytes = dirSize(context.cacheDir)

        _videos.value = videoItems
        _audioSessions.value = audioItems
        _storageSummary.value = StorageSummary(
            videoBytes = videoBytes,
            audioBytes = audioBytes,
            cacheBytes = cacheBytes,
            videoCount = videoItems.size,
            audioCount = audioItems.size,
            storageRootPath = File(context.filesDir, "recordings").absolutePath
        )
    }

    suspend fun extractVideoThumbnail(filePath: String): Bitmap? = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(filePath)
            retriever.getFrameAtTime(500_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    suspend fun deleteFile(filePath: String): Boolean = withContext(Dispatchers.IO) {
        val deleted = runCatching { File(filePath).delete() }.getOrDefault(false)
        refreshMedia()
        deleted
    }

    suspend fun clearCache(): Long = withContext(Dispatchers.IO) {
        val freed = dirSize(context.cacheDir)
        context.cacheDir.listFiles()?.forEach { child ->
            runCatching { child.deleteRecursively() }
        }
        refreshMedia()
        freed
    }

    suspend fun pruneOrphanedTempFiles() = withContext(Dispatchers.IO) {
        val cutoff = System.currentTimeMillis() - 3_600_000L
        listOf(videoDir, audioDir).forEach { dir ->
            dir.listFiles()?.forEach { file ->
                if (file.isFile && (file.length() == 0L || file.extension == "tmp") &&
                    file.lastModified() < cutoff
                ) {
                    runCatching { file.delete() }
                }
            }
        }
        refreshMedia()
    }

    fun createShareIntent(filePath: String, mimeType: String, title: String): Intent {
        val file = File(filePath)
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        return Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    private fun readMediaDurationMs(file: File): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun readAudioDurationMs(file: File): Long {
        val metaDuration = readMediaDurationMs(file)
        if (metaDuration > 0L) return metaDuration
        // Fallback for 44.1kHz 16-bit mono PCM WAV (88,200 bytes/sec)
        val pcmBytes = (file.length() - 44L).coerceAtLeast(0L)
        return (pcmBytes * 1000L) / 88_200L
    }

    private fun dirSize(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }
}
