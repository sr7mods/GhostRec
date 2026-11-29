package com.ghostcam.rec.data

import kotlinx.coroutines.delay
import javax.inject.Inject
import javax.inject.Singleton

data class AiInsightResult(
    val headline: String,
    val bulletPoints: List<String>,
    val isSamplePreview: Boolean,
    val notice: String
)

interface AiSummaryRepository {
    suspend fun summarizeRecording(
        title: String,
        kind: String,
        durationSeconds: Long,
        metadataDetails: String
    ): AiInsightResult
}

@Singleton
class PlaceholderAiSummaryRepository @Inject constructor() : AiSummaryRepository {
    override suspend fun summarizeRecording(
        title: String,
        kind: String,
        durationSeconds: Long,
        metadataDetails: String
    ): AiInsightResult {
        delay(250)
        val mins = durationSeconds / 60
        val secs = durationSeconds % 60
        val durationLabel = if (mins > 0) "${mins}m ${secs}s" else "${secs}s"
        return AiInsightResult(
            headline = "Sample Insight Preview — $title",
            bulletPoints = listOf(
                "Capture type: $kind ($durationLabel)",
                "Technical profile: $metadataDetails",
                "Storage status: Saved locally in encrypted app-private directory."
            ),
            isSamplePreview = true,
            notice = "Live Gemini AI insights require Firebase AI Logic setup. Showing local sample summary."
        )
    }
}
