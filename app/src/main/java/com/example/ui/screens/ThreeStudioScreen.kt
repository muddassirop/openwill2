package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Intent
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.FiberManualRecord
import androidx.compose.material.icons.outlined.MovieCreation
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.CodeFile
import com.example.studio.CustomWebMp4Exporter
import com.example.studio.ExportedVideoResult
import com.example.studio.ThreeJsTemplates
import com.example.studio.ThreePreset
import com.example.ui.NavTab
import com.example.ui.VeloCodeViewModel
import androidx.compose.foundation.border
import com.example.ui.components.AtelierPosterCanvas
import com.example.ui.components.EditorialSectionLabel
import com.example.ui.components.PosterVariant
import com.example.ui.components.SpecularGlassCard
import com.example.ui.components.StatusPill
import com.example.ui.components.SyntaxCodeCard
import com.example.ui.theme.FrostWhite
import com.example.ui.theme.SpaceGroteskFamily
import com.example.ui.theme.SpecularBorderBrush
import com.example.ui.theme.VeloAmber
import com.example.ui.theme.VeloCobalt
import com.example.ui.theme.VeloEmerald
import com.example.ui.theme.VeloOnAccent
import com.example.ui.theme.VeloOutline
import com.example.ui.theme.VeloRose
import com.example.ui.theme.VeloSurface
import com.example.ui.theme.VeloSurfaceHigh
import com.example.ui.theme.VeloTextSecondary

import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.runtime.mutableIntStateOf

private val StudioGlassBorder = Color.White.copy(alpha = 0.085f)
private val StudioGlassBorderStrong = Color.White.copy(alpha = 0.12f)

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun ThreeStudioScreen(
    vm: VeloCodeViewModel,
    files: List<CodeFile>,
    preset: ThreePreset,
    playing: Boolean,
    fps: Int,
    durationSeconds: Int,
    resolution: String,
    statusMessage: String?,
    isExporting: Boolean,
    exportProgress: Float,
    exportedVideo: ExportedVideoResult?,
    studioMode: Int = 0,
    selectedStudioFileName: String = ""
) {
    val context = LocalContext.current
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var captionText by remember { mutableStateOf("") }

    val renderableFiles = remember(files) {
        files.filter {
            val lower = it.name.lowercase()
            lower.endsWith(".html") || lower.endsWith(".js") || lower.endsWith(".mjs")
        }
    }
    val selectedCustomFile = remember(renderableFiles, selectedStudioFileName) {
        renderableFiles.firstOrNull { it.name.equals(selectedStudioFileName, ignoreCase = true) }
            ?: renderableFiles.firstOrNull { it.name.equals("scene.html", ignoreCase = true) || it.name.equals("index.html", ignoreCase = true) || it.name.equals("scene.js", ignoreCase = true) }
            ?: renderableFiles.firstOrNull()
    }

    val targetDims = remember(resolution) {
        when (resolution) {
            "1080x1920" -> 544 to 960
            "1080x1080" -> 640 to 640
            else -> 960 to 544
        }
    }

    val previewHtml = remember(studioMode, preset, fps, durationSeconds, selectedCustomFile?.id, selectedCustomFile?.content, targetDims) {
        if (studioMode == 1 && selectedCustomFile != null) {
            CustomWebMp4Exporter.wrapCodeForPreviewAndCapture(
                fileName = selectedCustomFile.name,
                sourceCode = selectedCustomFile.content,
                width = targetDims.first,
                height = targetDims.second
            )
        } else {
            ThreeJsTemplates.buildInteractivePreviewHtml(
                preset = preset,
                playing = playing,
                fps = fps,
                durationSeconds = durationSeconds
            )
        }
    }

    val psPreviewScript = remember(preset, fps, durationSeconds, resolution) {
        val parts = resolution.split("x")
        ThreeJsTemplates.generatePowerShellRenderScript(
            sceneFileName = "scene.js",
            outputName = "openwill_${preset.id}.mp4",
            fps = fps,
            durationSeconds = durationSeconds,
            width = parts.getOrNull(0)?.toIntOrNull() ?: 1920,
            height = parts.getOrNull(1)?.toIntOrNull() ?: 1080
        )
    }

    val shareMp4: (ExportedVideoResult) -> Unit = { result ->
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            result.file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share MP4 Video"))
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // High-energy manga studio key visual header banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(114.dp)
            ) {
                Image(
                    painter = painterResource(R.drawable.anime_studio_manga_1798084584264),
                    contentDescription = "Openwill anime manga studio banner",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0x280B0C0F), Color(0xF00B0C0F))
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Openwill Studio",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = SpaceGroteskFamily,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = FrostWhite
                        )
                        Text(
                            "Preview animated 3D/WebGL scenes and export MP4 on-device",
                            style = MaterialTheme.typography.labelSmall,
                            color = VeloTextSecondary
                        )
                    }
                    StatusPill("MP4 Ready", VeloRose, icon = Icons.Outlined.MovieCreation)
                }
            }
        }

        // Studio Source Mode: Presets vs Custom Three.js / HTML Code
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    val modes = listOf("Presets", "Custom Code (WebGL)")
                    modes.forEachIndexed { idx, label ->
                        SegmentedButton(
                            shape = SegmentedButtonDefaults.itemShape(idx, modes.size),
                            onClick = { vm.setStudioMode(idx) },
                            selected = studioMode == idx,
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = FrostWhite,
                                activeContentColor = VeloOnAccent,
                                inactiveContainerColor = VeloSurface,
                                inactiveContentColor = VeloTextSecondary,
                                activeBorderColor = FrostWhite,
                                inactiveBorderColor = StudioGlassBorder
                            ),
                            modifier = Modifier.testTag("studio_mode_${idx}")
                        ) {
                            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                        }
                    }
                }

                if (studioMode == 1) {
                    if (renderableFiles.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = VeloSurface.copy(alpha = 0.85f),
                            border = BorderStroke(1.dp, StudioGlassBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    "No .html or .js scenes in this workspace yet. Generate a starter scene.js to edit in Files, or switch to ready-made Presets.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = VeloTextSecondary
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { vm.setStudioMode(0) },
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, StudioGlassBorder),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Browse Presets", fontSize = 12.sp, color = FrostWhite)
                                    }
                                    Button(
                                        onClick = { vm.saveStudioPresetToWorkspace() },
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = FrostWhite, contentColor = VeloOnAccent),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Create scene.js", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(renderableFiles, key = { it.id }) { file ->
                                val isSelected = selectedCustomFile?.id == file.id
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { vm.selectStudioFileName(file.name) },
                                    label = { Text(file.name, maxLines = 1) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = VeloRose.copy(alpha = 0.22f),
                                        selectedLabelColor = FrostWhite
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        // Live Interactive 3D Canvas Preview
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = VeloSurface.copy(alpha = 0.88f),
                border = BorderStroke(1.dp, StudioGlassBorderStrong),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(224.dp)
                        .clip(RoundedCornerShape(22.dp))
                ) {
                    AndroidView(
                        factory = { ctx ->
                            WebView(ctx).apply {
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                addJavascriptInterface(
                                    object {
                                        @JavascriptInterface
                                        fun onRecordStatus(message: String) {
                                            post { vm.updateStudioStatus(message) }
                                        }
                                    },
                                    "VeloBridge"
                                )
                                loadDataWithBaseURL("https://openwill.local/", previewHtml, "text/html", "UTF-8", null)
                                webViewRef = this
                            }
                        },
                        update = { wv ->
                            if (wv.tag != previewHtml) {
                                wv.tag = previewHtml
                                wv.loadDataWithBaseURL("https://openwill.local/", previewHtml, "text/html", "UTF-8", null)
                            }
                            wv.evaluateJavascript("window.__setPlaying && window.__setPlaying($playing)", null)
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        // Primary Actions: Play/Pause + Real On-Device MP4 Export
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { vm.toggleStudioPlay() },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, StudioGlassBorderStrong),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("studio_play_pause_button")
                ) {
                    Icon(
                        if (playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                        contentDescription = stringResource(R.string.cd_play_pause),
                        tint = FrostWhite,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(if (playing) "Pause" else "Play", color = FrostWhite)
                }

                Button(
                    onClick = {
                        if (studioMode == 1 && selectedCustomFile != null) {
                            vm.exportCustomWebMp4(context, webViewRef, selectedCustomFile.name)
                        } else {
                            vm.exportStudioMp4(context, captionText)
                        }
                    },
                    enabled = !isExporting && (studioMode == 0 || selectedCustomFile != null),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = VeloRose, contentColor = VeloOnAccent),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("studio_export_mp4_button")
                ) {
                    Icon(
                        Icons.Outlined.VideoFile,
                        contentDescription = stringResource(R.string.cd_record_video),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        when {
                            isExporting -> "Rendering ${(exportProgress * 100).toInt()}%"
                            studioMode == 1 -> "Render Code → MP4"
                            else -> "Render MP4"
                        },
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        if (isExporting) {
            item {
                LinearProgressIndicator(
                    progress = { exportProgress.coerceIn(0f, 1f) },
                    color = VeloRose,
                    trackColor = VeloSurfaceHigh,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                )
            }
        }

        // Real Playable & Shareable Exported MP4 Card
        if (exportedVideo != null) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = VeloSurface.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, VeloEmerald.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            StatusPill("MP4 Exported", VeloEmerald, icon = Icons.Outlined.VideoFile)
                            Spacer(Modifier.weight(1f))
                            Text(
                                "${exportedVideo.width}×${exportedVideo.height} • ${exportedVideo.sizeBytes / 1024} KB",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.Black)
                        ) {
                            AndroidView(
                                factory = { ctx ->
                                    VideoView(ctx).apply {
                                        val mc = MediaController(ctx)
                                        mc.setAnchorView(this)
                                        setMediaController(mc)
                                        setVideoPath(exportedVideo.file.absolutePath)
                                        setOnPreparedListener { mp ->
                                            mp.isLooping = true
                                            start()
                                        }
                                        tag = exportedVideo.file.absolutePath
                                    }
                                },
                                update = { vv ->
                                    if (vv.tag != exportedVideo.file.absolutePath) {
                                        vv.tag = exportedVideo.file.absolutePath
                                        vv.setVideoPath(exportedVideo.file.absolutePath)
                                        vv.start()
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Button(
                            onClick = { shareMp4(exportedVideo) },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = FrostWhite, contentColor = VeloOnAccent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("share_mp4_button")
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save / Share MP4 Video", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        if (statusMessage != null) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, VeloEmerald.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                ) {
                    Text(
                        text = statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = VeloEmerald,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        // Visual Art-Backed Scene Presets
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                EditorialSectionLabel(
                    text = "Scene Presets",
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(ThreePreset.entries) { item ->
                        val selected = item == preset
                        val presetRes = when (item) {
                            ThreePreset.SAKURA_NIGHTFALL -> R.drawable.anime_shonen_hero_1798084583827
                            ThreePreset.MECHA_AURORA -> R.drawable.anime_studio_manga_1798084584264
                            ThreePreset.NEON_ORBIT -> R.drawable.anime_director_city_1798084602774
                            ThreePreset.CYBER_VORTEX -> R.drawable.anime_studio_manga_1798084584264
                            ThreePreset.CRYSTAL_GRID -> R.drawable.anime_shonen_hero_1798084583827
                            ThreePreset.WAVE_TERRAIN -> R.drawable.anime_director_city_1798084602774
                        }
                        SpecularGlassCard(
                            shape = RoundedCornerShape(12.dp),
                            borderBrush = if (selected) {
                                Brush.verticalGradient(listOf(VeloRose, VeloRose.copy(alpha = 0.45f)))
                            } else {
                                SpecularBorderBrush
                            },
                            onClick = { vm.setStudioPreset(item) },
                            modifier = Modifier
                                .width(148.dp)
                                .height(88.dp)
                        ) {
                            Image(
                                painter = painterResource(presetRes),
                                contentDescription = item.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(
                                                Color.Transparent,
                                                if (selected) Color(0xD82E1505) else Color(0xD80B0C0F)
                                            )
                                        )
                                    )
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .align(Alignment.BottomStart)
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                if (selected) {
                                    Box(
                                        modifier = Modifier
                                            .size(5.dp)
                                            .clip(androidx.compose.foundation.shape.CircleShape)
                                            .background(VeloRose)
                                    )
                                }
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontSize = 11.5.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = FrostWhite,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // Video Settings & Title Overlay Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = VeloSurface.copy(alpha = 0.86f),
                border = BorderStroke(1.dp, StudioGlassBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Video Settings", style = MaterialTheme.typography.titleMedium, color = FrostWhite)

                    OutlinedTextField(
                        value = captionText,
                        onValueChange = { captionText = it },
                        label = { Text("Title overlay (optional, e.g. Episode 01)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("studio_caption_input")
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("1920x1080" to "16:9", "1080x1920" to "9:16 Reel", "1080x1080" to "1:1").forEach { (res, label) ->
                            FilterChip(
                                selected = resolution == res,
                                onClick = { vm.setStudioResolution(res) },
                                label = { Text(label) }
                            )
                        }
                        FilterChip(
                            selected = fps == 30,
                            onClick = { vm.setStudioFps(30) },
                            label = { Text("30 FPS") }
                        )
                    }

                    Column {
                        Text(
                            "Duration: ${durationSeconds}s",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Slider(
                            value = durationSeconds.toFloat(),
                            onValueChange = { vm.setStudioDuration(it.toInt()) },
                            valueRange = 3f..12f,
                            steps = 8,
                            colors = SliderDefaults.colors(thumbColor = VeloRose, activeTrackColor = VeloRose)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { vm.saveStudioPresetToWorkspace() },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, StudioGlassBorderStrong),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.Save, contentDescription = null, tint = FrostWhite, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Save scene.js", color = FrostWhite)
                        }
                        Button(
                            onClick = { vm.generatePowerShellPipelineFile() },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = FrostWhite, contentColor = VeloOnAccent),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("generate_powershell_button")
                        ) {
                            Text("Save .ps1 Bundle", fontWeight = FontWeight.SemiBold)
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "render_threejs.ps1")
                                putExtra(Intent.EXTRA_TEXT, psPreviewScript)
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Export PowerShell MP4 Script"))
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, StudioGlassBorderStrong),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("export_powershell_button")
                    ) {
                        Text("Share render_threejs.ps1 to Desktop", color = FrostWhite)
                    }

                    OutlinedButton(
                        onClick = {
                            webViewRef?.evaluateJavascript("window.__recordClip && window.__recordClip($durationSeconds)", null)
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, StudioGlassBorderStrong),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.FiberManualRecord, contentDescription = null, tint = VeloTextSecondary, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Record WebM Clip (Preview)", color = VeloTextSecondary)
                    }

                    OutlinedButton(
                        onClick = {
                            vm.selectTab(NavTab.AGENT)
                            vm.sendAiPrompt(
                                "Create a custom anime-style Three.js ${preset.title} animated video scene ($resolution, ${fps}fps, ${durationSeconds}s) and a Windows PowerShell Puppeteer + FFmpeg script to render it to MP4.",
                                includeActiveFileContext = false
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, VeloRose.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = VeloRose, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Ask AI to Design Custom Scene", color = FrostWhite)
                    }
                }
            }
        }

        // Generated PowerShell script preview
        item {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Desktop PowerShell Pipeline", style = MaterialTheme.typography.titleMedium, color = FrostWhite)
                    StatusPill("pwsh + FFmpeg", VeloAmber)
                }
                SyntaxCodeCard(
                    language = "powershell",
                    code = psPreviewScript,
                    onApplyCode = { script -> vm.applyCodeBlockToEditor(script, "render_threejs.ps1") }
                )
            }
        }
    }
}
