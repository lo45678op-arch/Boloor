package com.boloor.compressor.ui

import android.app.Application
import android.net.Uri
import androidx.annotation.OptIn
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.*
import com.boloor.compressor.data.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.File
import java.util.UUID
import kotlin.coroutines.resume

data class CompressorUiState(
    val mode: CompressionMode = CompressionMode.TARGET_MB,
    val targetMb: Int = 20,
    val selectedPreset: QualityPreset = QualityPreset.HIGH,
    val selectedVideos: List<SelectedVideo> = emptyList(),
    val jobs: List<CompressionJob> = emptyList(),
    val snackbarMessage: String? = null
)

class CompressorViewModel(application: Application) : AndroidViewModel(application) {
    private val _uiState = MutableStateFlow(CompressorUiState())
    val uiState: StateFlow<CompressorUiState> = _uiState.asStateFlow()

    private var queueRunnerJob: Job? = null

    fun setMode(mode: CompressionMode) {
        _uiState.update { it.copy(mode = mode) }
    }

    fun setTargetMb(mb: Int) {
        _uiState.update { it.copy(targetMb = mb.coerceIn(5, 150)) }
    }

    fun setPreset(preset: QualityPreset) {
        _uiState.update { it.copy(selectedPreset = preset) }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    fun addVideos(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val inspected = uris.map { VideoMetadataHelper.inspect(getApplication(), it) }
            _uiState.update { state ->
                val existing = state.selectedVideos.map { it.uri }.toSet()
                val fresh = inspected.filterNot { it.uri in existing }
                state.copy(
                    selectedVideos = state.selectedVideos + fresh,
                    snackbarMessage = "${fresh.size} فیلم به لیست اضافه شد"
                )
            }
        }
    }

    fun removeSelectedVideo(id: String) {
        _uiState.update { state ->
            state.copy(selectedVideos = state.selectedVideos.filterNot { it.id == id })
        }
    }

    fun startCompression() {
        val current = _uiState.value
        if (current.selectedVideos.isEmpty()) {
            _uiState.update { it.copy(snackbarMessage = "ابتدا حداقل یک فیلم از گالری انتخاب کنید") }
            return
        }

        val newJobs = current.selectedVideos.map { video ->
            val (height, bitrate, label) = if (current.mode == CompressionMode.TARGET_MB) {
                val (h, b) = VideoMetadataHelper.calculateTargetParams(video, current.targetMb)
                Triple(h, b, "هدف ${current.targetMb} MB • ${h}p H.264")
            } else {
                val p = current.selectedPreset
                Triple(p.targetHeight, p.bitrateBps, "${p.targetHeight}p • H.264")
            }

            CompressionJob(
                id = UUID.randomUUID().toString(),
                source = video,
                label = label,
                targetHeight = height,
                targetBitrateBps = bitrate
            )
        }

        _uiState.update { state ->
            state.copy(
                selectedVideos = emptyList(),
                jobs = newJobs + state.jobs,
                snackbarMessage = "کاهش حجم ${newJobs.size} فیلم با کدک H.264 شروع شد"
            )
        }

        ensureQueueRunning()
    }

    private fun ensureQueueRunning() {
        if (queueRunnerJob?.isActive == true) return
        queueRunnerJob = viewModelScope.launch {
            while (true) {
                val nextJob = _uiState.value.jobs.lastOrNull { it.status == JobStatus.QUEUED } ?: break
                runSingleCompression(nextJob)
            }
        }
    }

    @OptIn(UnstableApi::class)
    private suspend fun runSingleCompression(job: CompressionJob) {
        updateJob(job.id) { it.copy(status = JobStatus.PROCESSING, progress = 0.02f, errorMessage = null) }

        val tempDir = File(getApplication<Application>().cacheDir, "boloor_work")
        if (!tempDir.exists()) tempDir.mkdirs()
        val tempOut = File(tempDir, "${job.id}.mp4")
        if (tempOut.exists()) tempOut.delete()

        val resultError: String? = withContext(Dispatchers.Main) {
            suspendCancellableCoroutine { cont ->
                var progressPollJob: Job? = null
                val context = getApplication<Application>()

                val encoderFactory = DefaultEncoderFactory.Builder(context)
                    .setRequestedVideoEncoderSettings(
                        VideoEncoderSettings.Builder()
                            .setBitrate(job.targetBitrateBps)
                            .build()
                    )
                    .build()

                val transformer = Transformer.Builder(context)
                    .setVideoMimeType(MimeTypes.VIDEO_H264)
                    .setAudioMimeType(MimeTypes.AUDIO_AAC)
                    .setEncoderFactory(encoderFactory)
                    .addListener(object : Transformer.Listener {
                        override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                            progressPollJob?.cancel()
                            if (cont.isActive) cont.resume(null)
                        }

                        override fun onError(
                            composition: Composition,
                            exportResult: ExportResult,
                            exportException: ExportException
                        ) {
                            progressPollJob?.cancel()
                            if (cont.isActive) cont.resume(exportException.localizedMessage ?: "خطا در فشرده‌سازی ویدیو")
                        }
                    })
                    .build()

                val videoEffects = listOf(Presentation.createForHeight(job.targetHeight))
                val editedMediaItem = EditedMediaItem.Builder(MediaItem.fromUri(job.source.uri))
                    .setEffects(Effects(emptyList(), videoEffects))
                    .build()

                try {
                    transformer.start(editedMediaItem, tempOut.absolutePath)
                } catch (e: Exception) {
                    if (cont.isActive) cont.resume(e.localizedMessage ?: "خطا در شروع پردازش")
                    return@suspendCancellableCoroutine
                }

                val progressHolder = ProgressHolder()
                progressPollJob = viewModelScope.launch(Dispatchers.Main) {
                    while (isActive) {
                        val state = transformer.getProgress(progressHolder)
                        if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                            val pct = (progressHolder.progress / 100f).coerceIn(0.02f, 0.99f)
                            updateJob(job.id) { it.copy(progress = pct) }
                        }
                        delay(300)
                    }
                }

                cont.invokeOnCancellation {
                    progressPollJob?.cancel()
                    transformer.cancel()
                }
            }
        }

        if (resultError != null || !tempOut.exists() || tempOut.length() == 0L) {
            tempOut.delete()
            updateJob(job.id) {
                it.copy(
                    status = JobStatus.ERROR,
                    errorMessage = resultError ?: "فایل خروجی ساخته نشد"
                )
            }
            return
        }

        try {
            val saved = withContext(Dispatchers.IO) {
                OutputPublisher.saveToDownloads(getApplication(), tempOut, job.source.name)
            }
            tempOut.delete()
            updateJob(job.id) {
                it.copy(
                    status = JobStatus.COMPLETED,
                    progress = 1f,
                    outputSizeBytes = saved.sizeBytes,
                    outputUri = saved.contentUri,
                    savedDisplayPath = saved.displayPath
                )
            }
        } catch (e: Exception) {
            tempOut.delete()
            updateJob(job.id) {
                it.copy(status = JobStatus.ERROR, errorMessage = e.localizedMessage ?: "خطا در ذخیره فایل")
            }
        }
    }

    private fun updateJob(id: String, transform: (CompressionJob) -> CompressionJob) {
        _uiState.update { s -> s.copy(jobs = s.jobs.map { if (it.id == id) transform(it) else it }) }
    }
}
