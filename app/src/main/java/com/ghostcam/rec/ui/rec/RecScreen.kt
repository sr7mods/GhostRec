package com.ghostcam.rec.ui.rec

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothAudio
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ghostcam.rec.data.AudioSessionItem
import com.ghostcam.rec.data.BluetoothAudioDevice
import com.ghostcam.rec.ui.cam.AiInsightUiState
import com.ghostcam.rec.ui.components.AuroraLiquidBackdrop
import com.ghostcam.rec.ui.components.GlassEqualizerVisualizer
import com.ghostcam.rec.ui.components.LiquidGlassCard
import com.ghostcam.rec.ui.theme.JetBrainsMonoFontFamily
import com.ghostcam.rec.ui.theme.LocalGlassTokens
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun RecScreen(
    viewModel: RecViewModel,
    permissionRefreshKey: Int,
    onRequestPermissions: () -> Unit
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val session by viewModel.sessionState.collectAsStateWithLifecycle()
    val devices by viewModel.devices.collectAsStateWithLifecycle()
    val audioSessions by viewModel.audioSessions.collectAsStateWithLifecycle()
    val saveThisSession by viewModel.saveThisSession.collectAsStateWithLifecycle()
    val playingSessionId by viewModel.playingSessionId.collectAsStateWithLifecycle()
    val aiInsightState by viewModel.aiInsightState.collectAsStateWithLifecycle()
    val glass = LocalGlassTokens.current

    var deleteCandidate by remember { mutableStateOf<AudioSessionItem?>(null) }

    val hasMicPermission = remember(permissionRefreshKey) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
    }
    val hasBtPermission = remember(permissionRefreshKey) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    LaunchedEffect(permissionRefreshKey) {
        viewModel.refreshDevices()
    }

    AuroraLiquidBackdrop {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Wireless Audio Link",
                            style = MaterialTheme.typography.headlineMedium
                        )
                        Text(
                            text = "Live mic transmission to Bluetooth & wireless audio",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (session.isAudioStreaming) glass.emeraldLive.copy(alpha = 0.2f)
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            )
                            .border(
                                1.dp,
                                if (session.isAudioStreaming) glass.emeraldLive else MaterialTheme.colorScheme.outline,
                                RoundedCornerShape(14.dp)
                            )
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = if (session.isAudioStreaming) "LIVE" else "IDLE",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (session.isAudioStreaming) glass.emeraldLive else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Permissions Alert if Mic or Bluetooth missing
            if (!hasMicPermission || !hasBtPermission) {
                item {
                    LiquidGlassCard(
                        tintColor = glass.amberAdvisory,
                        cornerRadius = 22.dp
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Microphone & Bluetooth Permissions",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Grant Microphone and Bluetooth Connect permissions to stream live audio and inspect paired wireless headsets.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = onRequestPermissions,
                                modifier = Modifier.testTag("rec_grant_permissions_btn")
                            ) {
                                Text("Grant Access")
                            }
                        }
                    }
                }
            }

            // Error Notice
            if (session.audioError != null) {
                item {
                    LiquidGlassCard(
                        tintColor = glass.liveCrimson,
                        cornerRadius = 20.dp,
                        onClick = { viewModel.clearAudioError() }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = session.audioError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White,
                                modifier = Modifier.weight(1f)
                            )
                            Text("Dismiss", style = MaterialTheme.typography.labelLarge, color = Color.White)
                        }
                    }
                }
            }

            // Live Visualizer + Master Transmission Control Card
            item {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 26.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.GraphicEq,
                                    contentDescription = null,
                                    tint = if (session.isAudioStreaming) glass.emeraldLive else MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = session.activeBluetoothDeviceName ?: "Ready to Transmit",
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            val mins = session.audioDurationSeconds / 60
                            val secs = session.audioDurationSeconds % 60
                            Text(
                                text = "%02d:%02d".format(mins, secs),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (session.isAudioStreaming) glass.emeraldLive else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        GlassEqualizerVisualizer(
                            bars = session.audioSpectrumBars,
                            isActive = session.isAudioStreaming
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        // Save to File Toggle
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Save,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "Save this session as audio file",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = "Stores WAV copy privately while streaming",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = saveThisSession,
                                enabled = !session.isAudioStreaming,
                                onCheckedChange = { viewModel.setSaveThisSession(it) }
                            )
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        Button(
                            onClick = {
                                if (!hasMicPermission) {
                                    onRequestPermissions()
                                } else {
                                    viewModel.toggleTransmission()
                                }
                            },
                            enabled = !session.isAudioStarting,
                            shape = RoundedCornerShape(22.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (session.isAudioStreaming) {
                                    glass.liveCrimson
                                } else {
                                    MaterialTheme.colorScheme.primary
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .testTag("rec_toggle_stream_btn")
                        ) {
                            Icon(
                                imageVector = if (session.isAudioStreaming) Icons.Default.Stop else Icons.Default.Mic,
                                contentDescription = null
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = when {
                                    session.isAudioStarting -> "Initializing Audio Link..."
                                    session.isAudioStreaming -> "Stop Live Transmission"
                                    else -> "Start Live Transmission"
                                },
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                }
            }

            // Latency Advisory Card
            item {
                LiquidGlassCard(
                    tintColor = glass.amberAdvisory,
                    cornerRadius = 20.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = "Latency note",
                            tint = glass.amberAdvisory,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Wireless Latency Note (~150–250 ms)",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Standard Bluetooth A2DP buffering adds ~150–250ms delay. Use Bluetooth LE Audio (LC3), aptX Low Latency, or a wired/USB headset if available for minimal echo.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Device Picker Section
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Output Audio Devices",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedButton(
                            onClick = {
                                context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Bluetooth,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Pair")
                        }
                        IconButton(
                            onClick = { viewModel.refreshDevices() },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Refresh audio devices"
                            )
                        }
                    }
                }
            }

            if (devices.isEmpty()) {
                item {
                    LiquidGlassCard(cornerRadius = 20.dp) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Headphones,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "No external Bluetooth or wired headset detected. Transmission will route to the default audio output until connected.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(devices, key = { it.id }) { device ->
                    val isSelected = settings.selectedBluetoothAddress == device.address ||
                        (settings.selectedBluetoothAddress == null && device.isConnected)
                    BluetoothDeviceCard(
                        device = device,
                        selected = isSelected,
                        onSelect = { viewModel.selectDevice(device) }
                    )
                }
            }

            // Session History
            item {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Saved Audio Sessions (${audioSessions.size})",
                    style = MaterialTheme.typography.titleLarge
                )
            }

            if (audioSessions.isEmpty()) {
                item {
                    LiquidGlassCard(cornerRadius = 20.dp) {
                        Text(
                            text = "Enable \"Save this session as audio file\" before streaming to keep local recordings here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(audioSessions, key = { it.id }) { sessionItem ->
                    AudioSessionHistoryCard(
                        item = sessionItem,
                        isPlaying = playingSessionId == sessionItem.id,
                        onPlayToggle = { viewModel.togglePlaySession(sessionItem) },
                        onShare = {
                            val intent = viewModel.createShareIntent(sessionItem)
                            context.startActivity(Intent.createChooser(intent, "Share Audio Session"))
                        },
                        onAiInsights = { viewModel.requestAiSummary(sessionItem) },
                        onDelete = { deleteCandidate = sessionItem }
                    )
                }
            }
        }
    }

    deleteCandidate?.let { item ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            shape = RoundedCornerShape(24.dp),
            title = { Text("Delete Audio Session?") },
            text = { Text("Delete ${item.fileName} permanently?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteSession(item)
                        deleteCandidate = null
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) { Text("Cancel") }
            }
        )
    }

    when (val state = aiInsightState) {
        AiInsightUiState.Idle -> Unit
        AiInsightUiState.Loading -> {
            AlertDialog(
                onDismissRequest = { viewModel.clearAiInsight() },
                title = { Text("Analyzing Session") },
                text = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                        Text("Preparing audio summary preview...")
                    }
                },
                confirmButton = {}
            )
        }
        is AiInsightUiState.Ready -> {
            AlertDialog(
                onDismissRequest = { viewModel.clearAiInsight() },
                shape = RoundedCornerShape(24.dp),
                title = { Text(state.result.headline, style = MaterialTheme.typography.titleMedium) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.result.bulletPoints.forEach { bullet ->
                            Text("• $bullet", style = MaterialTheme.typography.bodyMedium)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = state.result.notice,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = { viewModel.clearAiInsight() }) { Text("Close") }
                }
            )
        }
    }
}

@Composable
private fun BluetoothDeviceCard(
    device: BluetoothAudioDevice,
    selected: Boolean,
    onSelect: () -> Unit
) {
    val glass = LocalGlassTokens.current
    LiquidGlassCard(
        cornerRadius = 20.dp,
        tintColor = if (selected) MaterialTheme.colorScheme.primary else null,
        onClick = onSelect
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(
                        if (device.isConnected) glass.emeraldLive.copy(alpha = 0.2f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.BluetoothAudio,
                    contentDescription = null,
                    tint = if (device.isConnected) glass.emeraldLive else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = device.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${device.transportLabel} • ${if (device.isConnected) "Active" else "Standby"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = "Selected output device",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun AudioSessionHistoryCard(
    item: AudioSessionItem,
    isPlaying: Boolean,
    onPlayToggle: () -> Unit,
    onShare: () -> Unit,
    onAiInsights: () -> Unit,
    onDelete: () -> Unit
) {
    val secs = item.durationMs / 1000L
    val clock = "%02d:%02d".format(secs / 60, secs % 60)
    val sizeKb = item.fileSizeBytes / 1024L
    val dateLabel = remember(item.createdAtMs) {
        SimpleDateFormat("MMM dd, HH:mm", Locale.US).format(Date(item.createdAtMs))
    }

    LiquidGlassCard(cornerRadius = 20.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onPlayToggle,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Default.Stop else Icons.Default.PlayArrow,
                    contentDescription = if (isPlaying) "Stop playback" else "Play audio session",
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.deviceName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$clock • $dateLabel • ${sizeKb}KB",
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(onClick = onAiInsights, modifier = Modifier.size(40.dp)) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = "Session notes preview",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(19.dp)
                )
            }
            IconButton(onClick = onShare, modifier = Modifier.size(40.dp)) {
                Icon(
                    imageVector = Icons.Default.Share,
                    contentDescription = "Share audio",
                    modifier = Modifier.size(19.dp)
                )
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(40.dp)) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Delete audio",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}
