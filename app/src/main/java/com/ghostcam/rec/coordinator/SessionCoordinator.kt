package com.ghostcam.rec.coordinator

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.service.quicksettings.TileService
import androidx.camera.core.Preview
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.ghostcam.rec.R
import com.ghostcam.rec.audio.LiveAudioService
import com.ghostcam.rec.camera.BackgroundCameraService
import com.ghostcam.rec.data.CameraFacing
import com.ghostcam.rec.data.SettingsDataStore
import com.ghostcam.rec.data.TileConflictPolicy
import com.ghostcam.rec.tiles.BackCamTileService
import com.ghostcam.rec.tiles.FrontCamTileService
import com.ghostcam.rec.tiles.MicTileService
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

data class ActiveSessionState(
    val isCameraRecording: Boolean = false,
    val isCameraStarting: Boolean = false,
    val activeCameraFacing: CameraFacing? = null,
    val cameraDurationSeconds: Long = 0L,
    val currentSegmentIndex: Int = 1,
    val cameraResolutionLabel: String = "1080p",
    val cameraError: String? = null,
    val isAudioStreaming: Boolean = false,
    val isAudioStarting: Boolean = false,
    val isAudioSavingToFile: Boolean = false,
    val audioDurationSeconds: Long = 0L,
    val activeBluetoothDeviceName: String? = null,
    val audioLevelNormalized: Float = 0f,
    val audioSpectrumBars: List<Float> = List(20) { 0.06f },
    val audioError: String? = null
)

@Singleton
class SessionCoordinator @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsDataStore: SettingsDataStore
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val cameraMutex = Mutex()
    private val audioMutex = Mutex()

    private val _sessionState = MutableStateFlow(ActiveSessionState())
    val sessionState: StateFlow<ActiveSessionState> = _sessionState.asStateFlow()

    @Volatile
    private var previewSurfaceProvider: Preview.SurfaceProvider? = null
    private var surfaceProviderListener: ((Preview.SurfaceProvider?) -> Unit)? = null

    fun registerSurfaceProvider(
        provider: Preview.SurfaceProvider?,
        onAttach: ((Preview.SurfaceProvider?) -> Unit)? = null
    ) {
        previewSurfaceProvider = provider
        if (onAttach != null) {
            surfaceProviderListener = onAttach
        }
        surfaceProviderListener?.invoke(provider)
    }

    fun getCurrentSurfaceProvider(): Preview.SurfaceProvider? = previewSurfaceProvider

    fun bindServiceSurfaceListener(listener: ((Preview.SurfaceProvider?) -> Unit)?) {
        surfaceProviderListener = listener
        listener?.invoke(previewSurfaceProvider)
    }

    fun hasCameraPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED

    fun hasRecordAudioPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    fun hasBluetoothConnectPermission(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

    fun toggleCameraFromTileOrUi(facing: CameraFacing) {
        scope.launch {
            cameraMutex.withLock {
                val current = _sessionState.value
                if (current.isCameraRecording && current.activeCameraFacing == facing) {
                    stopCameraRecording()
                    return@withLock
                }

                if (current.isCameraRecording && current.activeCameraFacing != null &&
                    current.activeCameraFacing != facing
                ) {
                    val policy = settingsDataStore.settingsFlow.first().tileConflictPolicy
                    if (policy == TileConflictPolicy.REJECT_WITH_NOTICE) {
                        val activeLabel = current.activeCameraFacing.label
                        postConflictNotification(
                            title = "$activeLabel camera recording active",
                            body = "Stop $activeLabel recording first, or enable Switch Cleanly in Settings."
                        )
                        _sessionState.update {
                            it.copy(cameraError = "$activeLabel camera is currently recording.")
                        }
                        return@withLock
                    } else {
                        stopCameraRecording()
                        // Wait cleanly for CameraX release before binding the opposite lens
                        var waited = 0
                        while (_sessionState.value.isCameraRecording && waited < 25) {
                            delay(100)
                            waited++
                        }
                        delay(150)
                    }
                }

                startCameraRecording(facing)
            }
        }
    }

    fun startCameraRecording(facing: CameraFacing) {
        if (!hasCameraPermission()) {
            _sessionState.update { it.copy(cameraError = "Camera permission is required.") }
            return
        }
        _sessionState.update {
            it.copy(isCameraStarting = true, cameraError = null)
        }
        val intent = Intent(context, BackgroundCameraService::class.java).apply {
            action = BackgroundCameraService.ACTION_START
            putExtra(BackgroundCameraService.EXTRA_FACING, facing.name)
        }
        ContextCompat.startForegroundService(context, intent)
    }

    fun stopCameraRecording() {
        val intent = Intent(context, BackgroundCameraService::class.java).apply {
            action = BackgroundCameraService.ACTION_STOP
        }
        context.startService(intent)
    }

    fun toggleAudioTransmission(saveToFile: Boolean? = null, deviceAddress: String? = null) {
        scope.launch {
            audioMutex.withLock {
                if (_sessionState.value.isAudioStreaming) {
                    stopAudioTransmission()
                } else {
                    val settings = settingsDataStore.settingsFlow.first()
                    startAudioTransmission(
                        saveToFile = saveToFile ?: settings.saveAudioSessionByDefault,
                        deviceAddress = deviceAddress ?: settings.selectedBluetoothAddress
                    )
                }
            }
        }
    }

    fun startAudioTransmission(saveToFile: Boolean, deviceAddress: String?) {
        if (!hasRecordAudioPermission()) {
            _sessionState.update { it.copy(audioError = "Microphone permission is required.") }
            return
        }
        _sessionState.update {
            it.copy(isAudioStarting = true, audioError = null)
        }
        val intent = Intent(context, LiveAudioService::class.java).apply {
            action = LiveAudioService.ACTION_START
            putExtra(LiveAudioService.EXTRA_SAVE_TO_FILE, saveToFile)
            putExtra(LiveAudioService.EXTRA_DEVICE_ADDRESS, deviceAddress)
        }
        ContextCompat.startForegroundService(context, intent)
    }

    fun stopAudioTransmission() {
        val intent = Intent(context, LiveAudioService::class.java).apply {
            action = LiveAudioService.ACTION_STOP
        }
        context.startService(intent)
    }

    fun updateCameraState(
        recording: Boolean,
        starting: Boolean = false,
        facing: CameraFacing? = _sessionState.value.activeCameraFacing,
        durationSeconds: Long = _sessionState.value.cameraDurationSeconds,
        segmentIndex: Int = _sessionState.value.currentSegmentIndex,
        resolutionLabel: String = _sessionState.value.cameraResolutionLabel,
        error: String? = null
    ) {
        _sessionState.update {
            it.copy(
                isCameraRecording = recording,
                isCameraStarting = starting,
                activeCameraFacing = if (recording || starting) facing else null,
                cameraDurationSeconds = if (recording) durationSeconds else 0L,
                currentSegmentIndex = if (recording) segmentIndex else 1,
                cameraResolutionLabel = resolutionLabel,
                cameraError = error
            )
        }
        requestTileRefresh()
    }

    fun updateAudioState(
        streaming: Boolean,
        starting: Boolean = false,
        savingToFile: Boolean = _sessionState.value.isAudioSavingToFile,
        durationSeconds: Long = _sessionState.value.audioDurationSeconds,
        deviceName: String? = _sessionState.value.activeBluetoothDeviceName,
        levelNormalized: Float = 0f,
        spectrumBars: List<Float> = List(20) { 0.06f },
        error: String? = null
    ) {
        _sessionState.update {
            it.copy(
                isAudioStreaming = streaming,
                isAudioStarting = starting,
                isAudioSavingToFile = if (streaming) savingToFile else false,
                audioDurationSeconds = if (streaming) durationSeconds else 0L,
                activeBluetoothDeviceName = if (streaming) deviceName else null,
                audioLevelNormalized = if (streaming) levelNormalized else 0f,
                audioSpectrumBars = if (streaming) spectrumBars else List(20) { 0.06f },
                audioError = error
            )
        }
        requestTileRefresh()
    }

    fun clearCameraError() {
        _sessionState.update { it.copy(cameraError = null) }
    }

    fun clearAudioError() {
        _sessionState.update { it.copy(audioError = null) }
    }

    fun requestTileRefresh() {
        runCatching {
            TileService.requestListeningState(
                context,
                ComponentName(context, FrontCamTileService::class.java)
            )
            TileService.requestListeningState(
                context,
                ComponentName(context, BackCamTileService::class.java)
            )
            TileService.requestListeningState(
                context,
                ComponentName(context, MicTileService::class.java)
            )
        }
    }

    private fun postConflictNotification(title: String, body: String) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channelId = ALERTS_CHANNEL_ID
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                context.getString(R.string.notif_channel_alerts),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_tile_back_cam)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setTimeoutAfter(4500L)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        manager.notify(CONFLICT_NOTIFICATION_ID, notification)
    }

    companion object {
        const val CAMERA_CHANNEL_ID = "ghostrec_camera_fgs"
        const val AUDIO_CHANNEL_ID = "ghostrec_audio_fgs"
        const val ALERTS_CHANNEL_ID = "ghostrec_alerts"
        const val CAMERA_NOTIFICATION_ID = 1001
        const val AUDIO_NOTIFICATION_ID = 1002
        const val CONFLICT_NOTIFICATION_ID = 1003
    }
}
