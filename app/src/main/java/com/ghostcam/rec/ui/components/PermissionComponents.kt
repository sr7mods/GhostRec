package com.ghostcam.rec.ui.components

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import com.ghostcam.rec.ui.theme.LocalGlassTokens

data class PermissionItemStatus(
    val permission: String,
    val title: String,
    val rationale: String,
    val icon: ImageVector,
    val granted: Boolean
)

@Composable
fun rememberPermissionSnapshot(refreshKey: Int): List<PermissionItemStatus> {
    val context = LocalContext.current
    return remember(refreshKey) {
        val list = mutableListOf(
            PermissionItemStatus(
                permission = Manifest.permission.CAMERA,
                title = "Camera",
                rationale = "Required for live viewfinder and background video capture.",
                icon = Icons.Default.CameraAlt,
                granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                    PackageManager.PERMISSION_GRANTED
            ),
            PermissionItemStatus(
                permission = Manifest.permission.RECORD_AUDIO,
                title = "Microphone",
                rationale = "Required for video audio tracks and live wireless audio streaming.",
                icon = Icons.Default.Mic,
                granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                    PackageManager.PERMISSION_GRANTED
            )
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            list.add(
                PermissionItemStatus(
                    permission = Manifest.permission.BLUETOOTH_CONNECT,
                    title = "Bluetooth Devices",
                    rationale = "Required on Android 12+ to inspect paired wireless headsets and route audio.",
                    icon = Icons.Default.Bluetooth,
                    granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.BLUETOOTH_CONNECT
                    ) == PackageManager.PERMISSION_GRANTED
                )
            )
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            list.add(
                PermissionItemStatus(
                    permission = Manifest.permission.POST_NOTIFICATIONS,
                    title = "Notifications",
                    rationale = "Displays the persistent foreground indicator while recording in background.",
                    icon = Icons.Default.Notifications,
                    granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) == PackageManager.PERMISSION_GRANTED
                )
            )
        }
        list
    }
}

@Composable
fun PermissionsRationaleDialog(
    onDismiss: () -> Unit,
    onPermissionsChanged: () -> Unit
) {
    val context = LocalContext.current
    var refreshTick by remember { mutableIntStateOf(0) }
    val items = rememberPermissionSnapshot(refreshTick)
    val glass = LocalGlassTokens.current

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        refreshTick++
        onPermissionsChanged()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(26.dp),
        icon = {
            Icon(
                imageVector = Icons.Default.Security,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = "Device Permissions",
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "GhostRec needs explicit device permissions for background capture, live wireless audio routing, and active foreground notifications.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                items.forEach { item ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = if (item.granted) Icons.Default.CheckCircle else item.icon,
                            contentDescription = item.title,
                            tint = if (item.granted) glass.emeraldLive else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = item.rationale,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            val missing = items.filter { !it.granted }.map { it.permission }.toTypedArray()
            if (missing.isNotEmpty()) {
                Button(
                    onClick = { launcher.launch(missing) },
                    modifier = Modifier.testTag("grant_permissions_button")
                ) {
                    Text("Grant Access")
                }
            } else {
                Button(onClick = onDismiss) {
                    Text("All Set")
                }
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        val intent = Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null)
                        )
                        context.startActivity(intent)
                    }
                ) {
                    Text("App Settings")
                }
                TextButton(onClick = onDismiss) {
                    Text("Close")
                }
            }
        }
    )
}
