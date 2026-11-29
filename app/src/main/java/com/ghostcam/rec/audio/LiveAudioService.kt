package com.ghostcam.rec.audio

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.ghostcam.rec.MainActivity
import com.ghostcam.rec.R
import com.ghostcam.rec.coordinator.SessionCoordinator
import com.ghostcam.rec.data.MediaLibraryRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.inject.Inject
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sqrt

@AndroidEntryPoint
class LiveAudioService : Service() {

    @Inject lateinit var sessionCoordinator: SessionCoordinator
    @Inject lateinit var bluetoothAudioRouter: BluetoothAudioRouter
    @Inject lateinit var mediaLibraryRepository: MediaLibraryRepository

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var streamingJob: Job? = null
    private var durationJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null

    @Volatile
    private var isRunning: Boolean = false
    private var activeDeviceLabel: String = "System / Wireless Audio"
    private var saveToFile: Boolean = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopStreamingAndSelf()
                return START_NOT_STICKY
            }
            ACTION_START, null -> {
                if (!sessionCoordinator.hasRecordAudioPermission()) {
                    sessionCoordinator.updateAudioState(
                        streaming = false,
                        starting = false,
                        error = "Microphone permission is required."
                    )
                    stopSelf()
                    return START_NOT_STICKY
                }

                saveToFile = intent?.getBooleanExtra(EXTRA_SAVE_TO_FILE, false) ?: false
                val targetDeviceAddr = intent?.getStringExtra(EXTRA_DEVICE_ADDRESS)

                promoteToForeground(0L)
                if (isRunning) return START_STICKY

                isRunning = true
                acquireWakeLock()
                startAudioPipeline(targetDeviceAddr)
            }
        }
        return START_STICKY
    }

    private fun promoteToForeground(elapsedSec: Long) {
        val notification = buildNotification(elapsedSec)
        val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val hasBt = bluetoothAudioRouter.hasBluetoothConnectPermission()
            if (hasBt && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE or
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
            } else {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            }
        } else {
            0
        }

        try {
            ServiceCompat.startForeground(
                this,
                SessionCoordinator.AUDIO_NOTIFICATION_ID,
                notification,
                serviceType
            )
        } catch (e: SecurityException) {
            Log.e(TAG, "Failed to start audio foreground service", e)
            sessionCoordinator.updateAudioState(
                streaming = false,
                starting = false,
                error = "Audio foreground service denied: ${e.localizedMessage}"
            )
            stopSelf()
        }
    }

    @SuppressLint("MissingPermission")
    private fun startAudioPipeline(targetDeviceAddress: String?) {
        streamingJob?.cancel()
        durationJob?.cancel()

        streamingJob = serviceScope.launch(Dispatchers.IO) {
            val sampleRate = 44_100
            val channelIn = AudioFormat.CHANNEL_IN_MONO
            val channelOut = AudioFormat.CHANNEL_OUT_MONO
            val encoding = AudioFormat.ENCODING_PCM_16BIT

            val minRecordBuf = AudioRecord.getMinBufferSize(sampleRate, channelIn, encoding)
            val minTrackBuf = AudioTrack.getMinBufferSize(sampleRate, channelOut, encoding)
            if (minRecordBuf <= 0 || minTrackBuf <= 0) {
                sessionCoordinator.updateAudioState(
                    streaming = false,
                    starting = false,
                    error = "Audio hardware returned invalid buffer size."
                )
                stopStreamingAndSelf()
                return@launch
            }

            val chunkFrames = 512
            val readBufferBytes = (chunkFrames * 2).coerceAtLeast(minRecordBuf / 2)
            val trackBufferBytes = (readBufferBytes * 2).coerceAtLeast(minTrackBuf)

            var audioRecord: AudioRecord? = null
            var audioTrack: AudioTrack? = null
            var echoCanceler: AcousticEchoCanceler? = null
            var outputWavFile: File? = null
            var wavRaf: RandomAccessFile? = null
            var totalPcmBytesWritten = 0L

            try {
                val routedDevice = bluetoothAudioRouter.routeToDevice(targetDeviceAddress)
                activeDeviceLabel = routedDevice?.productName?.toString()?.ifBlank { "Wireless Output" }
                    ?: "Device Output"

                audioRecord = createAudioRecordWithRetry(sampleRate, channelIn, encoding, readBufferBytes * 2)
                if (audioRecord == null || audioRecord.state != AudioRecord.STATE_INITIALIZED) {
                    sessionCoordinator.updateAudioState(
                        streaming = false,
                        starting = false,
                        error = "Microphone is busy or unavailable."
                    )
                    stopStreamingAndSelf()
                    return@launch
                }

                if (AcousticEchoCanceler.isAvailable()) {
                    echoCanceler = runCatching {
                        AcousticEchoCanceler.create(audioRecord.audioSessionId)?.apply {
                            enabled = true
                        }
                    }.getOrNull()
                }

                val trackBuilder = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setSampleRate(sampleRate)
                            .setChannelMask(channelOut)
                            .setEncoding(encoding)
                            .build()
                    )
                    .setBufferSizeInBytes(trackBufferBytes)
                    .setTransferMode(AudioTrack.MODE_STREAM)

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    trackBuilder.setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
                }

                audioTrack = trackBuilder.build()
                routedDevice?.let { deviceInfo ->
                    runCatching { audioTrack.setPreferredDevice(deviceInfo) }
                }

                if (saveToFile) {
                    outputWavFile = mediaLibraryRepository.createAudioSessionFile(activeDeviceLabel)
                    wavRaf = RandomAccessFile(outputWavFile, "rw").apply {
                        write(ByteArray(44)) // Placeholder RIFF header
                    }
                }

                audioRecord.startRecording()
                audioTrack.play()

                var elapsedSeconds = 0L
                sessionCoordinator.updateAudioState(
                    streaming = true,
                    starting = false,
                    savingToFile = saveToFile,
                    durationSeconds = 0L,
                    deviceName = activeDeviceLabel,
                    levelNormalized = 0.05f,
                    spectrumBars = List(20) { 0.08f },
                    error = null
                )

                durationJob = serviceScope.launch {
                    while (isActive && isRunning) {
                        delay(1000L)
                        elapsedSeconds += 1L
                        updateNotification(elapsedSeconds)
                        val cur = sessionCoordinator.sessionState.value
                        sessionCoordinator.updateAudioState(
                            streaming = true,
                            starting = false,
                            savingToFile = saveToFile,
                            durationSeconds = elapsedSeconds,
                            deviceName = activeDeviceLabel,
                            levelNormalized = cur.audioLevelNormalized,
                            spectrumBars = cur.audioSpectrumBars
                        )
                    }
                }

                val byteBuffer = ByteArray(readBufferBytes)
                var lastUiPushMs = 0L

                while (isActive && isRunning) {
                    val bytesRead = audioRecord.read(byteBuffer, 0, byteBuffer.size)
                    if (bytesRead > 0) {
                        audioTrack.write(byteBuffer, 0, bytesRead, AudioTrack.WRITE_NON_BLOCKING)
                        if (wavRaf != null) {
                            wavRaf.write(byteBuffer, 0, bytesRead)
                            totalPcmBytesWritten += bytesRead
                        }

                        val now = System.currentTimeMillis()
                        if (now - lastUiPushMs >= 55L) {
                            lastUiPushMs = now
                            val (rms, bars) = computeAudioSpectrum(byteBuffer, bytesRead)
                            sessionCoordinator.updateAudioState(
                                streaming = true,
                                starting = false,
                                savingToFile = saveToFile,
                                durationSeconds = elapsedSeconds,
                                deviceName = activeDeviceLabel,
                                levelNormalized = rms,
                                spectrumBars = bars
                            )
                        }
                    } else if (bytesRead == AudioRecord.ERROR_INVALID_OPERATION ||
                        bytesRead == AudioRecord.ERROR_DEAD_OBJECT
                    ) {
                        break
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Live audio streaming exception", e)
                sessionCoordinator.updateAudioState(
                    streaming = false,
                    starting = false,
                    error = "Audio stream stopped: ${e.localizedMessage ?: "device busy"}"
                )
            } finally {
                runCatching { echoCanceler?.release() }
                runCatching {
                    audioRecord?.stop()
                    audioRecord?.release()
                }
                runCatching {
                    audioTrack?.pause()
                    audioTrack?.flush()
                    audioTrack?.release()
                }
                if (wavRaf != null && outputWavFile != null) {
                    runCatching {
                        finalizeWavHeader(wavRaf, totalPcmBytesWritten, sampleRate, 1, 16)
                        wavRaf.close()
                    }
                    if (totalPcmBytesWritten <= 0L) {
                        runCatching { outputWavFile.delete() }
                    }
                    mediaLibraryRepository.refreshMedia()
                }
                bluetoothAudioRouter.clearRouting()
                releaseWakeLock()
                isRunning = false
                sessionCoordinator.updateAudioState(streaming = false, starting = false)
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun createAudioRecordWithRetry(
        sampleRate: Int,
        channelConfig: Int,
        encoding: Int,
        bufferSize: Int
    ): AudioRecord? {
        repeat(2) { attempt ->
            val candidate = runCatching {
                AudioRecord(
                    MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                    sampleRate,
                    channelConfig,
                    encoding,
                    bufferSize
                )
            }.getOrNull()
            if (candidate != null && candidate.state == AudioRecord.STATE_INITIALIZED) {
                return candidate
            }
            runCatching { candidate?.release() }
            if (attempt == 0) delay(400L)
        }
        return null
    }

    private fun computeAudioSpectrum(buffer: ByteArray, length: Int): Pair<Float, List<Float>> {
        val sampleCount = length / 2
        if (sampleCount <= 0) return 0f to List(20) { 0.06f }

        var sumSquares = 0.0
        val barCount = 20
        val samplesPerBar = (sampleCount / barCount).coerceAtLeast(1)
        val bars = FloatArray(barCount)

        for (i in 0 until sampleCount) {
            val lo = buffer[i * 2].toInt() and 0xFF
            val hi = buffer[i * 2 + 1].toInt()
            val sample = (hi shl 8) or lo
            val norm = abs(sample / 32768f)
            sumSquares += norm * norm
            val barIdx = min(barCount - 1, i / samplesPerBar)
            if (norm > bars[barIdx]) bars[barIdx] = norm
        }

        val rms = sqrt(sumSquares / sampleCount).toFloat().coerceIn(0f, 1f)
        val shapedRms = (rms * 3.2f).coerceIn(0.05f, 1f)
        val shapedBars = bars.mapIndexed { idx, peak ->
            val boost = 2.4f + (idx % 3) * 0.35f
            (peak * boost).coerceIn(0.07f, 1f)
        }
        return shapedRms to shapedBars
    }

    private fun finalizeWavHeader(
        raf: RandomAccessFile,
        pcmDataSize: Long,
        sampleRate: Int,
        channels: Int,
        bitsPerSample: Int
    ) {
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val blockAlign = (channels * bitsPerSample / 8).toShort()
        val totalDataLen = pcmDataSize + 36L

        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(totalDataLen.toInt())
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1)
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate)
            putShort(blockAlign)
            putShort(bitsPerSample.toShort())
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(pcmDataSize.toInt())
        }.array()

        raf.seek(0)
        raf.write(header)
    }

    private fun stopStreamingAndSelf() {
        isRunning = false
        durationJob?.cancel()
        streamingJob?.cancel()
    }

    override fun onDestroy() {
        isRunning = false
        durationJob?.cancel()
        streamingJob?.cancel()
        bluetoothAudioRouter.clearRouting()
        releaseWakeLock()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(PowerManager::class.java) ?: return
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "GhostRec::LiveAudio").apply {
            setReferenceCounted(false)
            acquire(4 * 60 * 60 * 1000L)
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        }
        wakeLock = null
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return
            val channel = NotificationChannel(
                SessionCoordinator.AUDIO_CHANNEL_ID,
                getString(R.string.notif_channel_audio),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                setShowBadge(false)
                enableLights(false)
                enableVibration(false)
                setSound(null, null)
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun updateNotification(elapsedSec: Long) {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        manager.notify(SessionCoordinator.AUDIO_NOTIFICATION_ID, buildNotification(elapsedSec))
    }

    private fun buildNotification(elapsedSec: Long): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            201,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            202,
            Intent(this, LiveAudioService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val clock = "%02d:%02d".format(elapsedSec / 60, elapsedSec % 60)
        val saveLabel = if (saveToFile) " • Saving WAV" else ""
        return NotificationCompat.Builder(this, SessionCoordinator.AUDIO_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_tile_mic)
            .setContentTitle("Audio Link Active")
            .setContentText("$activeDeviceLabel • $clock$saveLabel")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openIntent)
            .addAction(0, "Stop", stopIntent)
            .build()
    }

    companion object {
        private const val TAG = "LiveAudioService"
        const val ACTION_START = "com.ghostcam.rec.audio.ACTION_START"
        const val ACTION_STOP = "com.ghostcam.rec.audio.ACTION_STOP"
        const val EXTRA_SAVE_TO_FILE = "extra_save_to_file"
        const val EXTRA_DEVICE_ADDRESS = "extra_device_address"
    }
}
