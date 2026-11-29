package com.ghostcam.rec.ui.cam

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ghostcam.rec.coordinator.ActiveSessionState
import com.ghostcam.rec.coordinator.SessionCoordinator
import com.ghostcam.rec.data.AiInsightResult
import com.ghostcam.rec.data.AiSummaryRepository
import com.ghostcam.rec.data.CameraFacing
import com.ghostcam.rec.data.MediaLibraryRepository
import com.ghostcam.rec.data.SettingsDataStore
import com.ghostcam.rec.data.UserSettings
import com.ghostcam.rec.data.VideoRecordingItem
import com.ghostcam.rec.data.VideoResolution
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface AiInsightUiState {
    data object Idle : AiInsightUiState
    data object Loading : AiInsightUiState
    data class Ready(val result: AiInsightResult) : AiInsightUiState
}

@HiltViewModel
class CamViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsDataStore: SettingsDataStore,
    private val sessionCoordinator: SessionCoordinator,
    private val mediaLibraryRepository: MediaLibraryRepository,
    private val aiSummaryRepository: AiSummaryRepository
) : ViewModel() {

    val settings: StateFlow<UserSettings> = settingsDataStore.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = UserSettings()
    )

    val sessionState: StateFlow<ActiveSessionState> = sessionCoordinator.sessionState

    val videos: StateFlow<List<VideoRecordingItem>> = mediaLibraryRepository.videos

    private val _supportedResolutions = MutableStateFlow(VideoResolution.entries.toList())
    val supportedResolutions: StateFlow<List<VideoResolution>> = _supportedResolutions.asStateFlow()

    private val _aiInsightState = MutableStateFlow<AiInsightUiState>(AiInsightUiState.Idle)
    val aiInsightState: StateFlow<AiInsightUiState> = _aiInsightState.asStateFlow()

    init {
        viewModelScope.launch {
            mediaLibraryRepository.refreshMedia()
        }
    }

    fun refreshSupportedQualities(facing: CameraFacing) {
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            runCatching {
                val provider = future.get()
                val selector = if (facing == CameraFacing.FRONT) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }
                val cameraInfo = provider.availableCameraInfos.firstOrNull { info ->
                    selector.filter(listOf(info)).isNotEmpty()
                }
                if (cameraInfo != null) {
                    val supported = androidx.camera.video.Recorder.getVideoCapabilities(cameraInfo)
                        .getSupportedQualities(androidx.camera.core.DynamicRange.SDR)
                    val mapped = buildList {
                        if (Quality.SD in supported) add(VideoResolution.P480)
                        if (Quality.HD in supported) add(VideoResolution.P720)
                        if (Quality.FHD in supported) add(VideoResolution.P1080)
                        if (Quality.UHD in supported) add(VideoResolution.UHD_4K)
                    }
                    if (mapped.isNotEmpty()) {
                        _supportedResolutions.value = mapped
                    }
                }
            }
        }, ContextCompat.getMainExecutor(context))
    }

    fun registerServicePreviewSurface(provider: Preview.SurfaceProvider?) {
        sessionCoordinator.registerSurfaceProvider(provider)
    }

    fun toggleFacing() {
        viewModelScope.launch {
            val next = if (settings.value.defaultCameraFacing == CameraFacing.BACK) {
                CameraFacing.FRONT
            } else {
                CameraFacing.BACK
            }
            settingsDataStore.setDefaultCameraFacing(next)
            refreshSupportedQualities(next)
            if (sessionState.value.isCameraRecording) {
                sessionCoordinator.toggleCameraFromTileOrUi(next)
            }
        }
    }

    fun setResolution(resolution: VideoResolution) {
        viewModelScope.launch { settingsDataStore.setVideoResolution(resolution) }
    }

    fun setFps(fps: Int) {
        viewModelScope.launch { settingsDataStore.setVideoFps(fps) }
    }

    fun setBitrateMbps(mbps: Int) {
        viewModelScope.launch { settingsDataStore.setVideoBitrateMbps(mbps) }
    }

    fun toggleTimestampWatermark() {
        viewModelScope.launch {
            settingsDataStore.setTimestampWatermark(!settings.value.timestampWatermark)
        }
    }

    fun setSegmentMinutes(minutes: Int) {
        viewModelScope.launch { settingsDataStore.setSegmentDurationMinutes(minutes) }
    }

    fun toggleRecording() {
        val activeFacing = sessionState.value.activeCameraFacing ?: settings.value.defaultCameraFacing
        sessionCoordinator.toggleCameraFromTileOrUi(activeFacing)
    }

    fun clearCameraError() {
        sessionCoordinator.clearCameraError()
    }

    fun deleteVideo(item: VideoRecordingItem) {
        viewModelScope.launch {
            mediaLibraryRepository.deleteFile(item.filePath)
        }
    }

    fun createShareIntent(item: VideoRecordingItem): Intent =
        mediaLibraryRepository.createShareIntent(
            filePath = item.filePath,
            mimeType = "video/mp4",
            title = item.fileName
        )

    suspend fun loadThumbnail(filePath: String): Bitmap? =
        mediaLibraryRepository.extractVideoThumbnail(filePath)

    fun refreshRecordings() {
        viewModelScope.launch { mediaLibraryRepository.refreshMedia() }
    }

    fun requestAiSummary(item: VideoRecordingItem) {
        viewModelScope.launch {
            _aiInsightState.value = AiInsightUiState.Loading
            val result = aiSummaryRepository.summarizeRecording(
                title = item.fileName,
                kind = "${item.facing.label} Camera Video (${item.resolutionLabel})",
                durationSeconds = item.durationMs / 1000L,
                metadataDetails = "Resolution ${item.resolutionLabel}, Watermark=${item.hasWatermark}, Size=${item.fileSizeBytes / 1024} KB"
            )
            _aiInsightState.value = AiInsightUiState.Ready(result)
        }
    }

    fun clearAiInsight() {
        _aiInsightState.value = AiInsightUiState.Idle
    }
}
