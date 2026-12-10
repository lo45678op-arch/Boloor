package com.boloor.compressor.data

import android.net.Uri

enum class CompressionMode {
    TARGET_MB,
    PRESET
}

enum class QualityPreset(
    val title: String,
    val subtitle: String,
    val targetHeight: Int,
    val bitrateBps: Int,
    val badge: String
) {
    HIGH("کیفیت بالا (1080p • H.264)", "حفظ وضوح کامل تصویر بدون افت محسوس", 1080, 4_500_000, "کاهش ~۴۵٪"),
    BALANCED("متعادل و شفاف (720p HD • H.264)", "بهترین تعادل حجم و کیفیت برای موبایل", 720, 2_200_000, "کاهش ~۶۵٪"),
    COMPACT("کم‌حجم سریع (480p • H.264)", "مناسب اینترنت ضعیف و ارسال فوری", 480, 1_000_000, "کاهش ~۸۰٪")
}

enum class JobStatus {
    QUEUED,
    PROCESSING,
    COMPLETED,
    ERROR
}

data class SelectedVideo(
    val id: String,
    val uri: Uri,
    val name: String,
    val sizeBytes: Long,
    val durationMs: Long,
    val width: Int,
    val height: Int
) {
    val sizeMb: Double get() = sizeBytes / (1024.0 * 1024.0)
    val durationSec: Double get() = (durationMs / 1000.0).coerceAtLeast(1.0)
    val durationFormatted: String get() {
        val totalSec = (durationMs / 1000L).coerceAtLeast(0L)
        val m = totalSec / 60
        val s = totalSec % 60
        return String.format("%02d:%02d", m, s)
    }
}

data class CompressionJob(
    val id: String,
    val source: SelectedVideo,
    val label: String,
    val targetHeight: Int,
    val targetBitrateBps: Int,
    val status: JobStatus = JobStatus.QUEUED,
    val progress: Float = 0f,
    val outputSizeBytes: Long = 0L,
    val outputUri: String? = null,
    val savedDisplayPath: String? = null,
    val errorMessage: String? = null
) {
    val outputSizeMb: Double get() = outputSizeBytes / (1024.0 * 1024.0)
    val savedPercent: Int get() {
        if (source.sizeBytes <= 0L || outputSizeBytes <= 0L) return 0
        return (((source.sizeBytes - outputSizeBytes).toDouble() / source.sizeBytes) * 100.0)
            .toInt()
            .coerceIn(0, 99)
    }
}
