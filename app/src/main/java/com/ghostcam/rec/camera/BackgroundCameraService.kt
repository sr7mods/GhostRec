package com.ghostcam.rec.camera

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.PowerManager
import android.util.Log
import android.util.Range
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.ghostcam.rec.MainActivity
import com.ghostcam.rec.R
import com.ghostcam.rec.coordinator.SessionCoordinator
import com.ghostcam.rec.data.CameraFacing
import com.ghostcam.rec.data.MediaLibraryRepository
import com.ghostcam.rec.data.SettingsDataStore
import com.ghostcam.rec.data.UserSettings
import com.ghostcam.rec.data.VideoResolution
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.TimeUnit
import javax.inject.Inject

@AndroidEntryPoint
class BackgroundCameraService : LifecycleService() {

    @Inject lateinit var sessionCoordinator: SessionCoordinator
    @Inject lateinit var settingsDataStore: SettingsDataStore
    @Inject lateinit var mediaLibraryRepository: MediaLibraryRepository

    private var cameraProvider: ProcessCameraProvider? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var previewUseCase: Preview? = null
    private var activeRecording: Recording? = null

    private var currentFacing: CameraFacing = CameraFacing.BACK
    private var currentSettings: UserSettings = UserSettings()
    private var segmentIndex: Int = 1
    private var totalElapsedSeconds: Long = 0L
    private var segmentElapsedSeconds: Long = 0L
    private var isStopping: Boolean = false
    private var rolloverInProgress: Boolean = false
    private var retryAttempted: Boolean = false
    private var timerJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_STOP -> {
                stopCaptureAndSelf()
                return START_NOT_STICKY
            }
            ACTION_START, null -> {
                val facingName = intent?.getStringExtra(EXTRA_FACING)
                val requestedFacing = facingName?.let {
                    runCatching { CameraFacing.valueOf(it) }.getOrNull()
                } ?: CameraFacing.BACK

                if (!sessionCoordinator.hasCameraPermission()) {
                    sessionCoordinator.updateCameraState(
                        recording = false,
                        starting = false,
                        error = "Camera permission is missing."
                    )
                    stopSelf()
                    return START_NOT_STICKY
                }

                promoteToForeground(requestedFacing, 0L, 1)

                if (activeRecording != null && currentFacing == requestedFacing) {
                    return START_STICKY
                }

                currentFacing = requestedFacing
                isStopping = false
                retryAttempted = false
                segmentIndex = 1
                totalElapsedSeconds = 0L
                segmentElapsedSeconds = 0L

                lifecycleScope.launch {
                    currentSettings = settingsDataStore.settingsFlow.first()
                    acquireWakeLock()
                    bindCameraAndStartRecording()
                }
            }
        }
        return START_STICKY
    }

    private fun promoteToForeground(facing: CameraFacing, elapsedSec: Long, segment: Int) {
        val notification = buildNotification(facing, elapsedSec, segment)
        val hasMic = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (hasMic) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA or
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            } else {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
            }
        } else {
            0
        }

        try {
            ServiceCompat.startForeground(
                this,
                SessionCoordinator.CAMERA_NOTIFICATION_ID,
                notification,
                serviceType
            )
        } catch (e: SecurityException) {
            Log.e(TAG, "Foreground service start rejected", e)
            sessionCoordinator.updateCameraState(
                recording = false,
                starting = false,
                error = "Unable to start foreground camera service: ${e.localizedMessage}"
            )
            stopSelf()
        }
    }

    private fun bindCameraAndStartRecording() {
        val providerFuture = ProcessCameraProvider.getInstance(this)
        providerFuture.addListener({
            if (isStopping) return@addListener
            try {
                val provider = providerFuture.get()
                cameraProvider = provider
                bindUseCasesAndStart(provider)
            } catch (e: Exception) {
                Log.e(TAG, "CameraProvider initialization failed", e)
                handleCameraBusyOrError("Camera unavailable: ${e.localizedMessage ?: "in use"}")
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun bindUseCasesAndStart(provider: ProcessCameraProvider) {
        val selector = if (currentFacing == CameraFacing.FRONT) {
            CameraSelector.DEFAULT_FRONT_CAMERA
        } else {
            CameraSelector.DEFAULT_BACK_CAMERA
        }

        if (!provider.hasCamera(selector)) {
            sessionCoordinator.updateCameraState(
                recording = false,
                starting = false,
                error = "${currentFacing.label} camera is unavailable on this device."
            )
            stopCaptureAndSelf()
            return
        }

        val targetQuality = when (currentSettings.videoResolution) {
            VideoResolution.P480 -> Quality.SD
            VideoResolution.P720 -> Quality.HD
            VideoResolution.P1080 -> Quality.FHD
            VideoResolution.UHD_4K -> Quality.UHD
        }

        val qualitySelector = QualitySelector.from(
            targetQuality,
            FallbackStrategy.lowerQualityOrHigherThan(Quality.SD)
        )

        val recorder = Recorder.Builder()
            .setQualitySelector(qualitySelector)
            .setTargetVideoEncodingBitRate(currentSettings.videoBitrateMbps * 1_000_000)
            .build()

        val fps = currentSettings.videoFps.coerceIn(24, 60)
        val videoCaptureInstance = VideoCapture.Builder(recorder)
            .setTargetFrameRate(Range(fps, fps))
            .build()

        val preview = Preview.Builder().build()
        previewUseCase = preview
        videoCapture = videoCaptureInstance

        try {
            provider.unbindAll()
            provider.bindToLifecycle(this, selector, preview, videoCaptureInstance)
            sessionCoordinator.bindServiceSurfaceListener { surfaceProvider ->
                previewUseCase?.surfaceProvider = surfaceProvider
            }
            startNextSegmentRecording()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to bind CameraX use cases", e)
            handleCameraBusyOrError("Camera is busy or used by another app.")
        }
    }

    @SuppressLint("MissingPermission")
    private fun startNextSegmentRecording() {
        val vc = videoCapture ?: return
        if (isStopping) return

        val outputFile: File = mediaLibraryRepository.createVideoSegmentFile(
            facing = currentFacing,
            resolution = currentSettings.videoResolution,
            segmentIndex = segmentIndex,
            watermark = currentSettings.timestampWatermark
        )
        val outputOptions = FileOutputOptions.Builder(outputFile).build()
        val hasMic = sessionCoordinator.hasRecordAudioPermission()

        var pending = vc.output.prepareRecording(this, outputOptions)
        if (hasMic) {
            pending = pending.withAudioEnabled()
        }

        segmentElapsedSeconds = 0L
        activeRecording = pending.start(ContextCompat.getMainExecutor(this)) { event ->
            when (event) {
                is VideoRecordEvent.Start -> {
                    retryAttempted = false
                    sessionCoordinator.updateCameraState(
                        recording = true,
                        starting = false,
                        facing = currentFacing,
                        durationSeconds = totalElapsedSeconds,
                        segmentIndex = segmentIndex,
                        resolutionLabel = currentSettings.videoResolution.shortLabel,
                        error = null
                    )
                    startDurationTicker()
                }
                is VideoRecordEvent.Status -> {
                    val nanos = event.recordingStats.recordedDurationNanos
                    segmentElapsedSeconds = TimeUnit.NANOSECONDS.toSeconds(nanos)
                    val maxSegmentSec = currentSettings.segmentDurationMinutes * 60L
                    if (maxSegmentSec > 0 && segmentElapsedSeconds >= maxSegmentSec &&
                        !rolloverInProgress && !isStopping
                    ) {
                        rolloverInProgress = true
                        activeRecording?.stop()
                    }
                }
                is VideoRecordEvent.Finalize -> {
                    if (event.hasError()) {
                        Log.e(TAG, "VideoRecordEvent error=${event.error}", event.cause)
                        if (outputFile.exists() && outputFile.length() == 0L) {
                            outputFile.delete()
                        }
                        if (!isStopping && !rolloverInProgress) {
                            handleCameraBusyOrError("Recording interrupted (code ${event.error}).")
                            return@start
                        }
                    }

                    lifecycleScope.launch {
                        mediaLibraryRepository.refreshMedia()
                    }

                    if (rolloverInProgress && !isStopping) {
                        rolloverInProgress = false
                        segmentIndex += 1
                        startNextSegmentRecording()
                    } else if (isStopping) {
                        finishCleanupAndStop()
                    }
                }
            }
        }
    }

    private fun startDurationTicker() {
        timerJob?.cancel()
        timerJob = lifecycleScope.launch {
            while (!isStopping) {
                delay(1000L)
                totalElapsedSeconds += 1L
                sessionCoordinator.updateCameraState(
                    recording = true,
                    starting = false,
                    facing = currentFacing,
                    durationSeconds = totalElapsedSeconds,
                    segmentIndex = segmentIndex,
                    resolutionLabel = currentSettings.videoResolution.shortLabel
                )
                updateNotification(currentFacing, totalElapsedSeconds, segmentIndex)
            }
        }
    }

    private fun handleCameraBusyOrError(message: String) {
        if (!retryAttempted && !isStopping) {
            retryAttempted = true
            lifecycleScope.launch {
                delay(500L)
                if (!isStopping) {
                    bindCameraAndStartRecording()
                }
            }
        } else {
            sessionCoordinator.updateCameraState(
                recording = false,
                starting = false,
                error = message
            )
            stopCaptureAndSelf()
        }
    }

    private fun stopCaptureAndSelf() {
        if (isStopping) return
        isStopping = true
        timerJob?.cancel()
        val recording = activeRecording
        if (recording != null) {
            runCatching { recording.stop() }.onFailure { finishCleanupAndStop() }
        } else {
            finishCleanupAndStop()
        }
    }

    private fun finishCleanupAndStop() {
        timerJob?.cancel()
        activeRecording = null
        sessionCoordinator.bindServiceSurfaceListener(null)
        runCatching { cameraProvider?.unbindAll() }
        previewUseCase = null
        videoCapture = null
        releaseWakeLock()
        sessionCoordinator.updateCameraState(recording = false, starting = false)
        lifecycleScope.launch {
            withContext(Dispatchers.IO) { mediaLibraryRepository.refreshMedia() }
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    override fun onDestroy() {
        timerJob?.cancel()
        runCatching { activeRecording?.stop() }
        sessionCoordinator.bindServiceSurfaceListener(null)
        runCatching { cameraProvider?.unbindAll() }
        releaseWakeLock()
        super.onDestroy()
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(PowerManager::class.java) ?: return
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "GhostRec::CameraCapture").apply {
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
                SessionCoordinator.CAMERA_CHANNEL_ID,
                getString(R.string.notif_channel_camera),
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

    private fun updateNotification(facing: CameraFacing, elapsedSec: Long, segment: Int) {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        manager.notify(
            SessionCoordinator.CAMERA_NOTIFICATION_ID,
            buildNotification(facing, elapsedSec, segment)
        )
    }

    private fun buildNotification(facing: CameraFacing, elapsedSec: Long, segment: Int): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            101,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            102,
            Intent(this, BackgroundCameraService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val mins = elapsedSec / 60
        val secs = elapsedSec % 60
        val clock = "%02d:%02d".format(mins, secs)

        return NotificationCompat.Builder(this, SessionCoordinator.CAMERA_CHANNEL_ID)
            .setSmallIcon(
                if (facing == CameraFacing.FRONT) R.drawable.ic_tile_front_cam
                else R.drawable.ic_tile_back_cam
            )
            .setContentTitle("${facing.label} Capture Active")
            .setContentText("Elapsed $clock • Seg #$segment")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openIntent)
            .addAction(0, "Stop", stopIntent)
            .build()
    }

    companion object {
        private const val TAG = "BackgroundCamService"
        const val ACTION_START = "com.ghostcam.rec.camera.ACTION_START"
        const val ACTION_STOP = "com.ghostcam.rec.camera.ACTION_STOP"
        const val EXTRA_FACING = "extra_facing"
    }
}
