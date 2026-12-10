package com.boloor.compressor.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boloor.compressor.data.*
import com.boloor.compressor.ui.theme.*
import kotlin.math.roundToInt

private enum class BoloorTab(val label: String, val icon: ImageVector) {
    COMPRESS("کاهش حجم", Icons.Rounded.Compress),
    QUEUE("در حال تبدیل", Icons.Rounded.Memory),
    OUTPUT("آماده ارسال", Icons.Rounded.Folder)
}

@Composable
fun BoloorScreen(viewModel: CompressorViewModel) {
    val state by viewModel.uiState.collectAsState()
    var activeTab by remember { mutableStateOf(BoloorTab.COMPRESS) }
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.addVideos(uris)
        }
    }

    LaunchedEffect(state.snackbarMessage) {
        state.snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    val activeJobs = state.jobs.filter { it.status == JobStatus.QUEUED || it.status == JobStatus.PROCESSING || it.status == JobStatus.ERROR }
    val completedJobs = state.jobs.filter { it.status == JobStatus.COMPLETED }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Box(modifier = Modifier.fillMaxSize()) {
            BoloorAuroraBackground()

            Scaffold(
                containerColor = Color.Transparent,
                snackbarHost = { SnackbarHost(snackbarHostState, modifier = Modifier.padding(bottom = 84.dp)) }
            ) { innerPadding ->
                Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        BoloorGlassHeader()

                        Box(modifier = Modifier.weight(1f)) {
                            when (activeTab) {
                                BoloorTab.COMPRESS -> CompressTabContent(
                                    state = state,
                                    onPickVideos = { videoPicker.launch(arrayOf("video/*")) },
                                    onRemoveVideo = { viewModel.removeSelectedVideo(it) },
                                    onModeChange = { viewModel.setMode(it) },
                                    onTargetMbChange = { viewModel.setTargetMb(it) },
                                    onPresetChange = { viewModel.setPreset(it) },
                                    onStart = {
                                        viewModel.startCompression()
                                        if (state.selectedVideos.isNotEmpty()) {
                                            activeTab = BoloorTab.QUEUE
                                        }
                                    }
                                )

                                BoloorTab.QUEUE -> QueueTabContent(jobs = activeJobs)

                                BoloorTab.OUTPUT -> OutputTabContent(
                                    jobs = completedJobs,
                                    onSendAsFile = { job ->
                                        job.outputUri?.let { uriStr ->
                                            try {
                                                // application/octet-stream forces messengers to send as raw File without re-compressing!
                                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                                    type = "application/octet-stream"
                                                    putExtra(Intent.EXTRA_STREAM, Uri.parse(uriStr))
                                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                }
                                                context.startActivity(Intent.createChooser(sendIntent, "ارسال به صورت فایل (بدون تغییر حجم)"))
                                            } catch (_: Exception) {
                                            }
                                        }
                                    },
                                    onPlay = { job ->
                                        job.outputUri?.let { uriStr ->
                                            try {
                                                val playIntent = Intent(Intent.ACTION_VIEW).apply {
                                                    setDataAndType(Uri.parse(uriStr), "video/mp4")
                                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                }
                                                context.startActivity(playIntent)
                                            } catch (_: Exception) {
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }

                    FloatingBoloorNavBar(
                        activeTab = activeTab,
                        queueCount = activeJobs.count { it.status == JobStatus.QUEUED || it.status == JobStatus.PROCESSING },
                        outputCount = completedJobs.size,
                        onSelectTab = { activeTab = it },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun BoloorAuroraBackground() {
    Canvas(modifier = Modifier.fillMaxSize()) {
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFFDBEAFE), Color(0xFFFAE8FF), Color(0xFFE0F2FE)),
                start = Offset.Zero,
                end = Offset(size.width, size.height)
            )
        )
        drawCircle(
            brush = Brush.radialGradient(listOf(Color(0xA638BDF8), Color.Transparent), Offset(size.width * 0.88f, size.height * 0.1f), size.width * 0.68f),
            radius = size.width * 0.68f,
            center = Offset(size.width * 0.88f, size.height * 0.1f)
        )
        drawCircle(
            brush = Brush.radialGradient(listOf(Color(0x99FB7185), Color.Transparent), Offset(size.width * 0.12f, size.height * 0.36f), size.width * 0.65f),
            radius = size.width * 0.65f,
            center = Offset(size.width * 0.12f, size.height * 0.36f)
        )
        drawCircle(
            brush = Brush.radialGradient(listOf(Color(0x9934D399), Color.Transparent), Offset(size.width * 0.82f, size.height * 0.78f), size.width * 0.68f),
            radius = size.width * 0.68f,
            center = Offset(size.width * 0.82f, size.height * 0.78f)
        )
    }
}

@Composable
private fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Int = 26,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(cornerRadius.dp),
        color = GlassWhite,
        border = BorderStroke(1.5.dp, GlassBorder),
        shadowElevation = 6.dp
    ) {
        Column(content = content)
    }
}

@Composable
private fun BoloorGlassHeader() {
    GlassCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        cornerRadius = 24
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Brush.linearGradient(listOf(IndigoAccent, SkyAccent, EmeraldAccent))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Compress, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                }
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("بلور", color = TextDark, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
                        Surface(color = Color.White.copy(alpha = 0.85f), shape = CircleShape) {
                            Text("H.264", color = IndigoAccent, fontWeight = FontWeight.Bold, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp))
                        }
                    }
                    Text("کاهش حجم آفلاین و باکیفیت فیلم", color = Color(0xFF047857), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Surface(color = Color.White.copy(alpha = 0.8f), shape = RoundedCornerShape(12.dp)) {
                Text("۱۰۰٪ آفلاین", color = IndigoAccent, fontWeight = FontWeight.Bold, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
            }
        }
    }
}

@Composable
private fun CompressTabContent(
    state: CompressorUiState,
    onPickVideos: () -> Unit,
    onRemoveVideo: (String) -> Unit,
    onModeChange: (CompressionMode) -> Unit,
    onTargetMbChange: (Int) -> Unit,
    onPresetChange: (QualityPreset) -> Unit,
    onStart: () -> Unit
) {
    val (qualityOk, guardText) = VideoMetadataHelper.qualityGuardAdvice(state.selectedVideos, state.targetMb)

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp)
    ) {
        // Step 1: Pick Videos
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 28) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("۱. انتخاب فیلم‌ها از گالری", color = TextDark, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)

                    if (state.selectedVideos.isEmpty()) {
                        Text("هنوز فیلمی انتخاب نشده است.", color = TextMuted, fontSize = 12.sp)
                    } else {
                        state.selectedVideos.forEach { vid ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = GlassInputBg,
                                border = BorderStroke(1.dp, Color.White)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Brush.linearGradient(listOf(SkyAccent, IndigoAccent))),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.Movie, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(vid.name, color = TextDark, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            String.format("%.1f MB • %dp • %s", vid.sizeMb, minOf(vid.width, vid.height), vid.durationFormatted),
                                            color = TextMuted,
                                            fontSize = 10.sp
                                        )
                                    }
                                    IconButton(onClick = { onRemoveVideo(vid.id) }, modifier = Modifier.size(30.dp)) {
                                        Icon(Icons.Rounded.Close, contentDescription = "حذف", tint = TextMuted, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }

                    Surface(
                        modifier = Modifier.fillMaxWidth().clickable(onClick = onPickVideos),
                        shape = RoundedCornerShape(18.dp),
                        color = Color.White.copy(alpha = 0.8f),
                        border = BorderStroke(1.dp, Color.White)
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, tint = IndigoAccent, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("انتخاب یک یا چند فیلم از گالری", color = TextDark, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                        }
                    }
                }
            }
        }

        // Step 2: Compression Mode
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 28) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("۲. روش کاهش حجم (کدک H.264)", color = TextDark, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)

                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.65f)).padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ModePill("حجم دلخواه (MB)", state.mode == CompressionMode.TARGET_MB, Modifier.weight(1f)) {
                            onModeChange(CompressionMode.TARGET_MB)
                        }
                        ModePill("حالت‌های باکیفیت", state.mode == CompressionMode.PRESET, Modifier.weight(1f)) {
                            onModeChange(CompressionMode.PRESET)
                        }
                    }

                    if (state.mode == CompressionMode.TARGET_MB) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("حجم نهایی هر فیلم:", color = TextDark, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Surface(color = Color.White, shape = CircleShape) {
                                Text("${state.targetMb} MB", color = IndigoAccent, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
                            }
                        }

                        Slider(
                            value = state.targetMb.toFloat(),
                            onValueChange = { onTargetMbChange(it.roundToInt()) },
                            valueRange = 5f..100f,
                            colors = SliderDefaults.colors(thumbColor = IndigoAccent, activeTrackColor = IndigoAccent)
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(10, 20, 35, 50).forEach { mb ->
                                val selected = state.targetMb == mb
                                Surface(
                                    modifier = Modifier.clickable { onTargetMbChange(mb) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) IndigoAccent else Color.White.copy(alpha = 0.75f)
                                ) {
                                    Text(
                                        "$mb MB",
                                        color = if (selected) Color.White else TextDark,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (qualityOk) EmeraldAccent.copy(alpha = 0.14f) else AmberAccent.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, if (qualityOk) EmeraldAccent.copy(alpha = 0.4f) else AmberAccent.copy(alpha = 0.5f))
                        ) {
                            Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(
                                    if (qualityOk) Icons.Rounded.Verified else Icons.Rounded.Warning,
                                    contentDescription = null,
                                    tint = if (qualityOk) Color(0xFF047857) else Color(0xFFB45309),
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(guardText, color = TextDark, fontSize = 11.sp, lineHeight = 17.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    } else {
                        QualityPreset.entries.forEach { preset ->
                            val selected = state.selectedPreset == preset
                            Surface(
                                modifier = Modifier.fillMaxWidth().clickable { onPresetChange(preset) },
                                shape = RoundedCornerShape(18.dp),
                                color = if (selected) IndigoAccent else Color.White.copy(alpha = 0.75f),
                                border = BorderStroke(1.dp, Color.White)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(preset.title, color = if (selected) Color.White else TextDark, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                                        Text(preset.badge, color = if (selected) Color.White else IndigoAccent, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                                    }
                                    Text(preset.subtitle, color = if (selected) Color.White.copy(alpha = 0.9f) else TextMuted, fontSize = 10.sp)
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Brush.horizontalGradient(listOf(IndigoAccent, FuchsiaAccent, RoseAccent)))
                            .clickable(onClick = onStart),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Bolt, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                            Text("شروع کاهش حجم با کدک H.264", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModePill(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(
                if (selected) Brush.horizontalGradient(listOf(IndigoAccent, SkyAccent))
                else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = if (selected) Color.White else TextMuted, fontWeight = FontWeight.Bold, fontSize = 12.sp)
    }
}

@Composable
private fun QueueTabContent(jobs: List<CompressionJob>) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp)
    ) {
        if (jobs.isEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 26) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Memory, contentDescription = null, tint = IndigoAccent, modifier = Modifier.size(40.dp))
                        Text("صف فشرده‌سازی خالی است", color = TextDark, fontWeight = FontWeight.ExtraBold)
                        Text("از تب «کاهش حجم» فیلم‌هایتان را انتخاب و شروع کنید", color = TextMuted, fontSize = 12.sp)
                    }
                }
            }
        } else {
            items(jobs, key = { it.id }) { job ->
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 24) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Surface(color = IndigoAccent.copy(alpha = 0.14f), shape = CircleShape) {
                                Text(job.label, color = IndigoAccent, fontWeight = FontWeight.Bold, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                            }
                            Text("${(job.progress * 100).roundToInt()}%", color = TextDark, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                        }
                        Text(job.source.name, color = TextDark, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            when (job.status) {
                                JobStatus.QUEUED -> "در صف انتظار..."
                                JobStatus.PROCESSING -> "در حال تبدیل سخت‌افزاری H.264..."
                                JobStatus.ERROR -> job.errorMessage ?: "خطا در تبدیل"
                                else -> "تکمیل شد"
                            },
                            color = if (job.status == JobStatus.ERROR) RoseAccent else TextMuted,
                            fontSize = 11.sp
                        )
                        LinearProgressIndicator(
                            progress = { job.progress },
                            modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
                            color = if (job.status == JobStatus.ERROR) RoseAccent else IndigoAccent,
                            trackColor = Color.White.copy(alpha = 0.85f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OutputTabContent(
    jobs: List<CompressionJob>,
    onSendAsFile: (CompressionJob) -> Unit,
    onPlay: (CompressionJob) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp)
    ) {
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 22) {
                Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(Brush.linearGradient(listOf(AmberAccent, RoseAccent))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Info, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                    Text(
                        "برای اینکه پیام‌رسان‌ها (بله، تلگرام، ایتا، واتساپ) دوباره حجم فیلم را زیاد نکنند، از دکمه «ارسال به صورت فایل» استفاده کنید!",
                        color = TextDark,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        if (jobs.isEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 26) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = EmeraldAccent, modifier = Modifier.size(40.dp))
                        Text("هنوز فیلمی فشرده نشده است", color = TextDark, fontWeight = FontWeight.ExtraBold)
                        Text("فایل‌های خروجی در پوشه Download/Boloor ذخیره می‌شوند", color = TextMuted, fontSize = 11.sp)
                    }
                }
            }
        } else {
            items(jobs, key = { it.id }) { job ->
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 24) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(
                                modifier = Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(Brush.linearGradient(listOf(EmeraldAccent, TealAccent))),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Color.White)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(job.source.name, color = TextDark, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        String.format("%.1f MB", job.source.sizeMb),
                                        color = TextMuted,
                                        fontSize = 11.sp,
                                        textDecoration = TextDecoration.LineThrough
                                    )
                                    Text("➔", color = TextMuted, fontSize = 11.sp)
                                    Text(
                                        String.format("%.1f MB", job.outputSizeMb),
                                        color = Color(0xFF047857),
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 12.sp
                                    )
                                    if (job.savedPercent > 0) {
                                        Surface(color = EmeraldAccent.copy(alpha = 0.16f), shape = CircleShape) {
                                            Text("${job.savedPercent}% کاهش", color = Color(0xFF047857), fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                        }
                                    }
                                }
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Brush.horizontalGradient(listOf(IndigoAccent, SkyAccent)))
                                    .clickable { onSendAsFile(job) },
                                contentAlignment = Alignment.Center
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Rounded.UploadFile, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    Text(
                                        String.format("ارسال به صورت فایل (%.1f MB)", job.outputSizeMb),
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                            Surface(
                                modifier = Modifier.height(42.dp).clickable { onPlay(job) },
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White.copy(alpha = 0.85f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = IndigoAccent, modifier = Modifier.size(18.dp))
                                    Text("پخش", color = TextDark, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingBoloorNavBar(
    activeTab: BoloorTab,
    queueCount: Int,
    outputCount: Int,
    onSelectTab: (BoloorTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = GlassWhiteStrong,
        border = BorderStroke(1.5.dp, Color.White),
        shadowElevation = 10.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            BoloorTab.entries.forEach { tab ->
                val isSelected = tab == activeTab
                val badge = when (tab) {
                    BoloorTab.QUEUE -> queueCount
                    BoloorTab.OUTPUT -> outputCount
                    else -> 0
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (isSelected) Color.White.copy(alpha = 0.92f) else Color.Transparent)
                        .clickable { onSelectTab(tab) }
                        .padding(vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box {
                            Icon(tab.icon, contentDescription = tab.label, tint = if (isSelected) IndigoAccent else TextMuted, modifier = Modifier.size(22.dp))
                            if (badge > 0) {
                                Surface(
                                    color = if (tab == BoloorTab.QUEUE) RoseAccent else EmeraldAccent,
                                    shape = CircleShape,
                                    modifier = Modifier.align(Alignment.TopEnd).offset(x = 8.dp, y = (-4).dp)
                                ) {
                                    Text("$badge", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 4.dp))
                                }
                            }
                        }
                        Text(
                            tab.label,
                            color = if (isSelected) IndigoAccent else TextMuted,
                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                            fontSize = 10.sp
                        )
                    }
                }
            }
        }
    }
}
