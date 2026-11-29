package com.ghostcam.rec.data

enum class AppThemeMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("System")
}

enum class CameraFacing(val label: String) {
    BACK("Back"),
    FRONT("Front")
}

enum class VideoResolution(
    val label: String,
    val shortLabel: String,
    val width: Int,
    val height: Int
) {
    P480("480p SD", "480p", 854, 480),
    P720("720p HD", "720p", 1280, 720),
    P1080("1080p FHD", "1080p", 1920, 1080),
    UHD_4K("4K UHD", "4K", 3840, 2160)
}

enum class TileConflictPolicy(val label: String, val description: String) {
    SWITCH_CLEANLY(
        label = "Switch Cleanly",
        description = "Stops the active camera recording before starting the newly tapped camera tile."
    ),
    REJECT_WITH_NOTICE(
        label = "Keep Active & Notify",
        description = "Keeps the current camera running and posts a brief notification."
    )
}

enum class StealthDisguise(
    val aliasClassName: String,
    val displayName: String,
    val tagline: String
) {
    GHOSTREC("com.ghostcam.rec.MainActivityAlias", "GhostRec", "Default Obsidian Emblem"),
    NOTES("com.ghostcam.rec.NotesAlias", "Notes", "Minimalist Scratchpad"),
    CALENDAR("com.ghostcam.rec.CalendarAlias", "Calendar", "Daily Agenda"),
    CALCULATOR("com.ghostcam.rec.CalculatorAlias", "Calculator", "Scientific Pad"),
    FILES("com.ghostcam.rec.FilesAlias", "Files", "Document Organizer")
}

data class UserSettings(
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val dynamicColor: Boolean = true,
    val defaultCameraFacing: CameraFacing = CameraFacing.BACK,
    val videoResolution: VideoResolution = VideoResolution.P1080,
    val videoFps: Int = 30,
    val videoBitrateMbps: Int = 8,
    val timestampWatermark: Boolean = true,
    val segmentDurationMinutes: Int = 15,
    val tileConflictPolicy: TileConflictPolicy = TileConflictPolicy.SWITCH_CLEANLY,
    val saveAudioSessionByDefault: Boolean = false,
    val selectedBluetoothAddress: String? = null,
    val stealthDisguise: StealthDisguise = StealthDisguise.GHOSTREC,
    val lastChosenDisguise: StealthDisguise = StealthDisguise.NOTES,
    val panicHideEnabled: Boolean = false,
    val appLockEnabled: Boolean = false,
    val appLockPinHash: String = "",
    val biometricUnlockEnabled: Boolean = false
)

data class VideoRecordingItem(
    val id: String,
    val filePath: String,
    val fileName: String,
    val durationMs: Long,
    val fileSizeBytes: Long,
    val createdAtMs: Long,
    val facing: CameraFacing,
    val resolutionLabel: String,
    val hasWatermark: Boolean
)

data class AudioSessionItem(
    val id: String,
    val filePath: String,
    val fileName: String,
    val durationMs: Long,
    val fileSizeBytes: Long,
    val createdAtMs: Long,
    val deviceName: String
)

data class BluetoothAudioDevice(
    val id: String,
    val name: String,
    val address: String,
    val transportLabel: String,
    val isConnected: Boolean,
    val isLowLatencyPreferred: Boolean,
    val audioDeviceInfoId: Int? = null
)

data class StorageSummary(
    val videoBytes: Long = 0L,
    val audioBytes: Long = 0L,
    val cacheBytes: Long = 0L,
    val videoCount: Int = 0,
    val audioCount: Int = 0,
    val storageRootPath: String = ""
)
