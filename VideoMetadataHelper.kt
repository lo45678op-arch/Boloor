package com.boloor.compressor.data

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import java.util.UUID

object VideoMetadataHelper {
    fun inspect(context: Context, uri: Uri): SelectedVideo {
        var name = "video_${System.currentTimeMillis()}.mp4"
        var size = 0L

        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (cursor.moveToFirst()) {
                if (nameIdx >= 0) name = cursor.getString(nameIdx) ?: name
                if (sizeIdx >= 0) size = cursor.getLong(sizeIdx)
            }
        }

        var durationMs = 10_000L
        var width = 1920
        var height = 1080
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 10_000L
            width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 1920
            height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 1080
        } catch (_: Exception) {
        } finally {
            try { retriever.release() } catch (_: Exception) {}
        }

        return SelectedVideo(
            id = UUID.randomUUID().toString(),
            uri = uri,
            name = name,
            sizeBytes = size,
            durationMs = durationMs,
            width = width,
            height = height
        )
    }

    fun calculateTargetParams(video: SelectedVideo, targetMb: Int): Pair<Int, Int> {
        val totalBits = targetMb.toDouble() * 8.0 * 1024.0 * 1024.0 * 0.92
        val audioBitrate = 128_000.0
        val rawVideoBitrate = (totalBits / video.durationSec) - audioBitrate
        val videoBitrate = rawVideoBitrate.toInt().coerceIn(350_000, 12_000_000)

        val srcShortSide = minOf(video.width, video.height).coerceAtLeast(360)
        val idealHeight = when {
            videoBitrate >= 2_600_000 -> minOf(1080, srcShortSide)
            videoBitrate >= 1_050_000 -> minOf(720, srcShortSide)
            else -> minOf(480, srcShortSide)
        }
        return idealHeight to videoBitrate
    }

    fun qualityGuardAdvice(videos: List<SelectedVideo>, targetMb: Int): Pair<Boolean, String> {
        if (videos.isEmpty()) {
            return true to "فیلمی انتخاب کنید تا نگهبان کیفیت بهترین تنظیم H.264 را محاسبه کند."
        }
        val longest = videos.maxByOrNull { it.durationSec } ?: videos.first()
        val (height, bitrate) = calculateTargetParams(longest, targetMb)
        return if (bitrate < 850_000) {
            val recommendedMb = (((longest.durationSec * 1_400_000.0) / 8.0) / (1024.0 * 1024.0)).toInt().coerceAtLeast(targetMb + 5)
            false to "هشدار نگهبان کیفیت: برای حفظ وضوح این فیلم (${longest.durationFormatted}) پیشنهاد می‌شود حجم هدف را حدود $recommendedMb MB بگذارید."
        } else {
            true to "حفظ کیفیت هوشمند: خروجی با رزولوشن ${height}p و کدک H.264 کاملاً شفاف و واضح خواهد بود."
        }
    }
}
