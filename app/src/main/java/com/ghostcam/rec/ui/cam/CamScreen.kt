package com.ghostcam.rec.ui.cam

import android.Manifest
import android.content.pm.PackageManager
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ghostcam.rec.data.CameraFacing
import com.ghostcam.rec.ui.components.AuroraLiquidBackdrop
import com.ghostcam.rec.ui.components.LiquidGlassCard
import com.ghostcam.rec.ui.components.LiquidGlassChip
import com.ghostcam.rec.ui.components.PulsingRecordButton
import com.ghostcam.rec.ui.theme.JetBrainsMonoFontFamily
import com.ghostcam.rec.ui.theme.LocalGlassTokens
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CamScreen(
    viewModel: CamViewModel,
    permissionRefreshKey: Int,
    onOpenRecordings: () -> Unit,
    onOpenSettings: () -> Unit,
    onRequestPermissions: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val session by viewModel.sessionState.collectAsStateWithLifecycle()
    val videos by viewModel.videos.collectAsStateWithLifecycle()
    val supportedResolutions by viewModel.supportedResolutions.collectAsStateWithLifecycle()
    val glass = LocalGlassTokens.current

    var showConfigSheet by remember { mutableStateOf(false) }
    var currentClockMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val hasCameraPermission = remember(permissionRefreshKey) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
    }

    LaunchedEffect(settings.timestampWatermark) {
        while (settings.timestampWatermark) {
            currentClockMs = System.currentTimeMillis()
            delay(1000L)
        }
    }

    LaunchedEffect(hasCameraPermission, settings.defaultCameraFacing) {
        if (hasCameraPermission) {
            viewModel.refreshSupportedQualities(settings.defaultCameraFacing)
        }
    }

    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    val activeFacing = session.activeCameraFacing ?: settings.defaultCameraFacing

    // Coordinate CameraX Preview cleanly between idle local preview and active BackgroundCameraService
    DisposableEffect(
        hasCameraPermission,
        activeFacing,
        session.isCameraRecording,
        session.isCameraStarting,
        lifecycleOwner
    ) {
        var localProvider: ProcessCameraProvider? = null
        if (hasCameraPermission) {
            if (session.isCameraRecording || session.isCameraStarting) {
                viewModel.registerServicePreviewSurface(previewView.surfaceProvider)
            } else {
                viewModel.registerServicePreviewSurface(null)
                val future = ProcessCameraProvider.getInstance(context)
                future.addListener({
                    runCatching {
                        val provider = future.get()
                        localProvider = provider
                        val selector = if (activeFacing == CameraFacing.FRONT) {
                            CameraSelector.DEFAULT_FRONT_CAMERA
                        } else {
                            CameraSelector.DEFAULT_BACK_CAMERA
                        }
                        val preview = Preview.Builder().build().apply {
                            surfaceProvider = previewView.surfaceProvider
                        }
                        provider.unbindAll()
                        if (provider.hasCamera(selector)) {
                            provider.bindToLifecycle(lifecycleOwner, selector, preview)
                        }
                    }
                }, ContextCompat.getMainExecutor(context))
            }
        }
        onDispose {
            viewModel.registerServicePreviewSurface(null)
            if (!session.isCameraRecording && !session.isCameraStarting) {
                runCatching { localProvider?.unbindAll() }
            }
        }
    }

    AuroraLiquidBackdrop {
        Box(modifier = Modifier.fillMaxSize()) {
            if (hasCameraPermission) {
                AndroidView(
                    factory = { previewView },
                    modifier = Modifier.fillMaxSize()
                )
                // Subtle top/bottom vignette scrim for frosted overlay legibility
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.56f),
                                    Color.Transparent,
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.72f)
                                )
                            )
                        )
                )
            } else {
                // Permission Empty State
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    LiquidGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 28.dp
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.VideocamOff,
                                contentDescription = "Camera permission needed",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "Camera Access Required",
                                style = MaterialTheme.typography.headlineSmall
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Grant Camera, Microphone, and Notification permissions to enable background video capture and Quick Settings tiles.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(18.dp))
                            Button(
                                onClick = onRequestPermissions,
                                modifier = Modifier.testTag("cam_grant_permission_btn")
                            ) {
                                Text("Configure Permissions")
                            }
                        }
                    }
                }
            }

            // Top Frosted Glass Control Bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 24.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Status Badge
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            val badgeColor = if (session.isCameraRecording) {
                                glass.liveCrimson
                            } else {
                                glass.emeraldLive
                            }
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(badgeColor)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = if (session.isCameraRecording) {
                                        val mins = session.cameraDurationSeconds / 60
                                        val secs = session.cameraDurationSeconds % 60
                                        "REC %02d:%02d • S%02d".format(mins, secs, session.currentSegmentIndex)
                                    } else if (session.isCameraStarting) {
                                        "STARTING..."
                                    } else {
                                        "GHOSTCAM • ${activeFacing.label.uppercase()}"
                                    },
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = if (session.isCameraRecording) glass.liveCrimson else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${settings.videoResolution.shortLabel} • ${settings.videoFps}fps • ${settings.videoBitrateMbps}Mbps",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Action Buttons with clear accessible icons & descriptions
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { viewModel.toggleFacing() },
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .testTag("cam_switch_lens_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Cameraswitch,
                                    contentDescription = "Switch front or back camera",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            Box(contentAlignment = Alignment.TopEnd) {
                                IconButton(
                                    onClick = onOpenRecordings,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .testTag("cam_gallery_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.FolderCopy,
                                        contentDescription = "Open recordings gallery",
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                if (videos.isNotEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .padding(top = 6.dp, end = 6.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary)
                                            .padding(horizontal = 5.dp, vertical = 1.dp)
                                    ) {
                                        Text(
                                            text = "${videos.size}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                    }
                                }
                            }

                            IconButton(
                                onClick = onOpenSettings,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .testTag("cam_settings_shortcut_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Settings,
                                    contentDescription = "Open Settings",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                // Optional On-Video Timestamp Watermark HUD
                AnimatedVisibility(
                    visible = hasCameraPermission && settings.timestampWatermark,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    val stamp = remember(currentClockMs) {
                        SimpleDateFormat("yyyy-MM-dd  HH:mm:ss", Locale.US).format(Date(currentClockMs))
                    }
                    Row(
                        modifier = Modifier
                            .padding(top = 10.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color.Black.copy(alpha = 0.52f))
                            .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.FiberManualRecord,
                            contentDescription = null,
                            tint = if (session.isCameraRecording) glass.liveCrimson else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(10.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stamp,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                }

                // Error Banner if camera busy / rejected
                if (session.cameraError != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    LiquidGlassCard(
                        tintColor = glass.liveCrimson,
                        cornerRadius = 18.dp,
                        onClick = { viewModel.clearCameraError() }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = session.cameraError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "Dismiss",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            // Bottom Frosted Glass Capture Dock (positioned cleanly above floating nav pill)
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, bottom = 92.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 26.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Quick Parameter Pills
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LiquidGlassChip(
                                label = settings.videoResolution.shortLabel,
                                selected = true,
                                leadingIcon = Icons.Default.HighQuality,
                                onClick = { showConfigSheet = true }
                            )
                            LiquidGlassChip(
                                label = "${settings.videoFps} FPS",
                                selected = false,
                                leadingIcon = Icons.Default.Speed,
                                onClick = { showConfigSheet = true }
                            )
                            LiquidGlassChip(
                                label = if (settings.segmentDurationMinutes == 0) {
                                    "Single File"
                                } else {
                                    "${settings.segmentDurationMinutes}m Chunks"
                                },
                                selected = settings.segmentDurationMinutes > 0,
                                leadingIcon = Icons.Default.Schedule,
                                onClick = { showConfigSheet = true }
                            )
                            LiquidGlassChip(
                                label = if (settings.timestampWatermark) "Timestamp On" else "Timestamp Off",
                                selected = settings.timestampWatermark,
                                onClick = { viewModel.toggleTimestampWatermark() }
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            // Recordings Gallery Pill
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onOpenRecordings() }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.FolderCopy,
                                    contentDescription = "Recordings",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Clips (${videos.size})",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }

                            PulsingRecordButton(
                                isRecording = session.isCameraRecording,
                                isBusy = session.isCameraStarting,
                                onClick = {
                                    if (!hasCameraPermission) {
                                        onRequestPermissions()
                                    } else {
                                        viewModel.toggleRecording()
                                    }
                                },
                                modifier = Modifier.testTag("cam_record_button")
                            )

                            // Tune Quality Pill
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { showConfigSheet = true }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Tune,
                                    contentDescription = "Capture parameters",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Capture",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }

                        if (session.isCameraRecording) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Background foreground service active — safe to lock screen or switch apps",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }

    if (showConfigSheet) {
        ModalBottomSheet(
            onDismissRequest = { showConfigSheet = false },
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Capture Parameters",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    TextButton(onClick = { showConfigSheet = false }) {
                        Text("Done")
                    }
                }

                // Resolution
                Text("Resolution (Hardware Supported)", style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    supportedResolutions.forEach { res ->
                        LiquidGlassChip(
                            label = res.label,
                            selected = settings.videoResolution == res,
                            onClick = { viewModel.setResolution(res) }
                        )
                    }
                }

                // FPS
                Text("Frame Rate (FPS)", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(24, 30, 60).forEach { fps ->
                        LiquidGlassChip(
                            label = "$fps fps",
                            selected = settings.videoFps == fps,
                            onClick = { viewModel.setFps(fps) }
                        )
                    }
                }

                // Bitrate
                Text("Video Bitrate", style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(4, 8, 16, 25).forEach { mbps ->
                        LiquidGlassChip(
                            label = "$mbps Mbps",
                            selected = settings.videoBitrateMbps == mbps,
                            onClick = { viewModel.setBitrateMbps(mbps) }
                        )
                    }
                }

                // Segment Duration
                Text("Segment / Chunk Duration", style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(0 to "Continuous", 1 to "1 min", 5 to "5 min", 15 to "15 min", 30 to "30 min").forEach { (mins, label) ->
                        LiquidGlassChip(
                            label = label,
                            selected = settings.segmentDurationMinutes == mins,
                            onClick = { viewModel.setSegmentMinutes(mins) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Timestamp Watermark", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Embeds live capture timestamp HUD and segment metadata tag",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.timestampWatermark,
                        onCheckedChange = { viewModel.toggleTimestampWatermark() }
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}
