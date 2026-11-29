package com.ghostcam.rec.ui.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ghostcam.rec.BuildConfig
import com.ghostcam.rec.R
import com.ghostcam.rec.data.AppThemeMode
import com.ghostcam.rec.data.StealthDisguise
import com.ghostcam.rec.data.TileConflictPolicy
import com.ghostcam.rec.data.VideoResolution
import com.ghostcam.rec.ui.components.AuroraLiquidBackdrop
import com.ghostcam.rec.ui.components.LiquidGlassCard
import com.ghostcam.rec.ui.components.LiquidGlassChip
import com.ghostcam.rec.ui.theme.JetBrainsMonoFontFamily
import com.ghostcam.rec.ui.theme.LocalGlassTokens
import java.util.Locale

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onOpenPermissions: () -> Unit
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val storage by viewModel.storageSummary.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val glass = LocalGlassTokens.current

    var showPinDialog by remember { mutableStateOf(false) }

    AuroraLiquidBackdrop {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column {
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = "Appearance, Stealth Mode, Capture Defaults & Credits",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (statusMessage != null) {
                item {
                    LiquidGlassCard(
                        tintColor = MaterialTheme.colorScheme.primary,
                        cornerRadius = 18.dp,
                        onClick = { viewModel.dismissStatusMessage() }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = statusMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            Text("OK", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            // 1. APPEARANCE
            item {
                SectionLabel("Appearance", Icons.Default.Palette)
                Spacer(modifier = Modifier.height(8.dp))
                LiquidGlassCard(cornerRadius = 24.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Theme", style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AppThemeMode.entries.forEach { mode ->
                                LiquidGlassChip(
                                    label = mode.label,
                                    selected = settings.themeMode == mode,
                                    onClick = { viewModel.setThemeMode(mode) }
                                )
                            }
                        }

                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Material You Dynamic Color", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "Adapts glass glow accents to system wallpaper",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = settings.dynamicColor,
                                    onCheckedChange = { viewModel.setDynamicColor(it) }
                                )
                            }
                        }
                    }
                }
            }

            // 2. STEALTH MODE & APP LOCK
            item {
                SectionLabel("Stealth Mode & Privacy Lock", Icons.Default.VisibilityOff)
                Spacer(modifier = Modifier.height(8.dp))
                LiquidGlassCard(cornerRadius = 24.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Non-misleading Privacy Disclosure
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                                .padding(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Default.PrivacyTip,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Personal privacy feature: changes only how this app's icon and name appear in your own device launcher.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        // Quick Panic Hide Toggle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Panic Hide", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Instantly switches launcher icon to disguised utility mode",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.panicHideEnabled,
                                onCheckedChange = { viewModel.togglePanicHide(it) },
                                modifier = Modifier.testTag("panic_hide_switch")
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                        Text("App Icon Disguise", style = MaterialTheme.typography.titleMedium)

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            StealthDisguise.entries.forEach { disguise ->
                                val selected = settings.stealthDisguise == disguise
                                StealthDisguiseOptionRow(
                                    disguise = disguise,
                                    selected = selected,
                                    onSelect = { viewModel.applyStealthDisguise(disguise) }
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                        // App Lock (PIN & Biometric)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("App Lock (PIN)", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Requires PIN or biometrics when opening UI (Quick Settings tiles remain directly toggleable)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.appLockEnabled,
                                onCheckedChange = { enabled ->
                                    if (enabled) showPinDialog = true else viewModel.disableAppLock()
                                },
                                modifier = Modifier.testTag("app_lock_switch")
                            )
                        }

                        if (settings.appLockEnabled) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(onClick = { showPinDialog = true }) {
                                    Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Change PIN")
                                }
                                if (viewModel.isBiometricAvailable) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("Biometric", style = MaterialTheme.typography.bodyMedium)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Switch(
                                            checked = settings.biometricUnlockEnabled,
                                            onCheckedChange = { viewModel.setBiometricUnlock(it) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. VIDEO, AUDIO & TILE DEFAULTS
            item {
                SectionLabel("Capture & Tile Defaults", Icons.Default.Security)
                Spacer(modifier = Modifier.height(8.dp))
                LiquidGlassCard(cornerRadius = 24.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Default Video Resolution", style = MaterialTheme.typography.titleMedium)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            VideoResolution.entries.forEach { res ->
                                LiquidGlassChip(
                                    label = res.shortLabel,
                                    selected = settings.videoResolution == res,
                                    onClick = { viewModel.setVideoResolution(res) }
                                )
                            }
                        }

                        Text("Quick Settings Tile Camera Conflict", style = MaterialTheme.typography.titleMedium)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            TileConflictPolicy.entries.forEach { policy ->
                                val selected = settings.tileConflictPolicy == policy
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(
                                            if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                        )
                                        .border(
                                            1.dp,
                                            if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                            RoundedCornerShape(16.dp)
                                        )
                                        .clickable { viewModel.setTileConflictPolicy(policy) }
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(policy.label, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            policy.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Save Audio Sessions by Default", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Automatically record WAV copy during REC live transmission",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.saveAudioSessionByDefault,
                                onCheckedChange = { viewModel.setSaveAudioByDefault(it) }
                            )
                        }

                        OutlinedButton(
                            onClick = onOpenPermissions,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Review App Permissions")
                        }
                    }
                }
            }

            // 4. STORAGE & CACHE
            item {
                SectionLabel("Storage & Cache", Icons.Default.CleaningServices)
                Spacer(modifier = Modifier.height(8.dp))
                LiquidGlassCard(cornerRadius = 24.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val videoMb = String.format(Locale.US, "%.1f MB", storage.videoBytes / (1024f * 1024f))
                        val audioMb = String.format(Locale.US, "%.1f MB", storage.audioBytes / (1024f * 1024f))
                        val cacheKb = storage.cacheBytes / 1024L

                        Text(
                            text = "App-Private Vault: ${storage.storageRootPath}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Videos (${storage.videoCount})", style = MaterialTheme.typography.bodyMedium)
                            Text(videoMb, style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Audio Sessions (${storage.audioCount})", style = MaterialTheme.typography.bodyMedium)
                            Text(audioMb, style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Temporary Cache", style = MaterialTheme.typography.bodyMedium)
                            Text("${cacheKb} KB", style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily))
                        }

                        OutlinedButton(
                            onClick = { viewModel.clearCache() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("clear_cache_btn")
                        ) {
                            Icon(Icons.Default.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Clear Temporary Cache")
                        }
                    }
                }
            }

            // 5. ABOUT & CREDITS
            item {
                SectionLabel("About & Credits", Icons.Default.Shield)
                Spacer(modifier = Modifier.height(8.dp))
                val devName = stringResource(R.string.dev_name)
                val portfolioUrl = stringResource(R.string.dev_portfolio_url)
                val repoUrl = stringResource(R.string.dev_repo_url)

                LiquidGlassCard(cornerRadius = 26.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_ghostrec_emblem_1795846244694),
                                contentDescription = "GhostRec logo",
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .border(1.dp, glass.glassBorderStart, RoundedCornerShape(16.dp))
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "GhostRec",
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Text(
                                    text = "Version ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Developer: $devName",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                        CreditLinkRow(
                            icon = Icons.Default.Language,
                            label = "Portfolio",
                            subtitle = portfolioUrl,
                            testTag = "credit_portfolio_row",
                            onClick = {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(portfolioUrl)))
                            }
                        )

                        CreditLinkRow(
                            icon = Icons.Default.Code,
                            label = "Source Code",
                            subtitle = repoUrl,
                            testTag = "credit_repo_row",
                            onClick = {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(repoUrl)))
                            }
                        )
                    }
                }
            }
        }
    }

    if (showPinDialog) {
        var pinText by remember { mutableStateOf("") }
        var pinError by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            shape = RoundedCornerShape(24.dp),
            title = { Text("Set 4-Digit App Lock PIN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Required when opening the main GhostRec interface.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = pinText,
                        onValueChange = { input ->
                            if (input.length <= 4 && input.all { it.isDigit() }) {
                                pinText = input
                                pinError = null
                            }
                        },
                        label = { Text("4-digit PIN") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        isError = pinError != null
                    )
                    if (pinError != null) {
                        Text(
                            text = pinError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (pinText.length == 4) {
                            viewModel.saveAppLockPin(pinText)
                            showPinDialog = false
                        } else {
                            pinError = "Enter exactly 4 digits."
                        }
                    }
                ) {
                    Text("Save PIN")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPinDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SectionLabel(title: String, icon: ImageVector) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(horizontal = 4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun StealthDisguiseOptionRow(
    disguise: StealthDisguise,
    selected: Boolean,
    onSelect: () -> Unit
) {
    val (iconVector, iconTint, iconBg) = when (disguise) {
        StealthDisguise.GHOSTREC -> Triple(null, Color.White, Color(0xFF0B0F1A))
        StealthDisguise.NOTES -> Triple(Icons.Default.Description, Color(0xFFB45309), Color(0xFFFEF3C7))
        StealthDisguise.CALENDAR -> Triple(Icons.Default.CalendarMonth, Color(0xFF1D4ED8), Color(0xFFDBEAFE))
        StealthDisguise.CALCULATOR -> Triple(Icons.Default.Calculate, Color(0xFF38BDF8), Color(0xFF0F172A))
        StealthDisguise.FILES -> Triple(Icons.Default.Folder, Color(0xFF0F766E), Color(0xFFCCFBF1))
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
            )
            .border(
                width = 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                shape = RoundedCornerShape(18.dp)
            )
            .testTag("disguise_option_${disguise.name}")
            .clickable(onClick = onSelect)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(iconBg),
            contentAlignment = Alignment.Center
        ) {
            if (iconVector == null) {
                Image(
                    painter = painterResource(id = R.drawable.ic_ghostrec_emblem_1795846244694),
                    contentDescription = disguise.displayName,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = iconVector,
                    contentDescription = disguise.displayName,
                    tint = iconTint,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(disguise.displayName, style = MaterialTheme.typography.titleMedium)
            Text(
                disguise.tagline,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (selected) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
            )
        }
    }
}

@Composable
private fun CreditLinkRow(
    icon: ImageVector,
    label: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
            .testTag(testTag)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.titleMedium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
            contentDescription = "Open $label",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
    }
}
