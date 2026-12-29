package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.MovieCreation
import androidx.compose.material.icons.outlined.NorthEast
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.LocalKeyStore
import com.example.data.AttachmentKind
import com.example.data.DraftAttachment
import com.example.data.ModelOption
import com.example.data.OpenwillSkill
import com.example.data.ThreadMessage
import com.example.ui.OpenwillDestination
import com.example.ui.VeloCodeViewModel
import com.example.ui.components.AtelierPosterCanvas
import com.example.ui.components.EditorialSectionLabel
import com.example.ui.components.MarkdownSegment
import com.example.ui.components.OpenwillMark
import com.example.ui.components.PosterVariant
import com.example.ui.components.SpecularGlassCard
import com.example.ui.components.SyntaxCodeCard
import com.example.ui.components.formatInlineMarkdown
import com.example.ui.components.parseMarkdownSegments
import com.example.ui.theme.FrostWhite
import com.example.ui.theme.GlassDockBrush
import com.example.ui.theme.InterFamily
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SpaceGroteskFamily
import com.example.ui.theme.SpecularBorderBrush
import com.example.ui.theme.SpecularBorderSoftBrush
import com.example.ui.theme.VeloBg
import com.example.ui.theme.VeloBgElevated
import com.example.ui.theme.VeloEmerald
import com.example.ui.theme.VeloOnAccent
import com.example.ui.theme.VeloRose
import com.example.ui.theme.VeloSurface
import com.example.ui.theme.VeloSurfaceHigh
import com.example.ui.theme.VeloTextMuted
import com.example.ui.theme.VeloTextSecondary

private val Hairline = Color.White.copy(alpha = 0.065f)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OpenwillChatScreen(
    vm: VeloCodeViewModel,
    messages: List<ThreadMessage>,
    attachments: List<DraftAttachment>,
    availableModels: List<ModelOption>,
    skills: List<OpenwillSkill>,
    activeSkillIds: Set<String>,
    activeModelId: String,
    activeProviderId: String,
    activeModelLabel: String,
    aiBusy: Boolean,
    streamingText: String,
    activeToolStatus: String?,
    aiError: String?,
    onOpenDrawer: () -> Unit
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val keyStore = remember(context) { LocalKeyStore(context) }
    var onboardingDismissed by remember { mutableStateOf(keyStore.isOnboardingDismissed()) }
    var prompt by remember { mutableStateOf("") }
    var showModelSheet by remember { mutableStateOf(false) }
    var showAttachSheet by remember { mutableStateOf(false) }
    var showSkillsSheet by remember { mutableStateOf(false) }
    var showCreateSkillDialog by remember { mutableStateOf(false) }
    var showChatSearch by remember { mutableStateOf(false) }
    var chatSearchQuery by remember { mutableStateOf("") }
    var showExportSheet by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    val listState = rememberLazyListState()
    val equippedSkills = remember(skills, activeSkillIds) { skills.filter { it.id in activeSkillIds } }
    val isEmptyHome = messages.isEmpty() && !aiBusy && streamingText.isEmpty()
    val displayedMessages = remember(messages, chatSearchQuery, showChatSearch) {
        val q = chatSearchQuery.trim().lowercase()
        if (!showChatSearch || q.isEmpty()) messages
        else messages.filter { it.content.lowercase().contains(q) }
    }

    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) vm.attachMedia(context, uri) }

    val videoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) vm.attachMedia(context, uri) }

    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) vm.attachMedia(context, uri) }

    var elapsedSeconds by remember { mutableStateOf(0) }
    LaunchedEffect(aiBusy) {
        if (aiBusy) {
            elapsedSeconds = 0
            while (true) {
                kotlinx.coroutines.delay(1000L)
                elapsedSeconds++
            }
        } else {
            elapsedSeconds = 0
        }
    }

    LaunchedEffect(messages.size, streamingText.isNotEmpty(), aiBusy) {
        val total = messages.size + if (streamingText.isNotEmpty() || aiBusy) 1 else 0
        if (total > 0) listState.animateScrollToItem(total - 1)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (isEmptyHome) {
            // Bold cel-shaded anime rooftop protagonist hero melting into cinema black
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(350.dp)
                    .align(Alignment.TopCenter)
            ) {
                Image(
                    painter = painterResource(R.drawable.anime_shonen_hero_1798084583827),
                    contentDescription = "Openwill anime sunset rooftop hero",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0.00f to Color(0x400B0C0F),
                                    0.35f to Color(0x1E0B0C0F),
                                    0.66f to Color(0xCC0B0C0F),
                                    0.90f to Color(0xFA0B0C0F),
                                    1.00f to VeloBg
                                )
                            )
                        )
                )
            }
        }

        Column(modifier = Modifier.fillMaxSize()) {
            // Minimalist floating top bar over art (or quiet solid fade during chat)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassCircleIconButton(
                    icon = Icons.Outlined.Menu,
                    contentDescription = stringResource(R.string.cd_open_drawer),
                    onClick = onOpenDrawer,
                    showBackdrop = isEmptyHome,
                    modifier = Modifier.testTag("open_drawer_button")
                )

                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    SpecularGlassCard(
                        shape = RoundedCornerShape(999.dp),
                        borderBrush = SpecularBorderBrush,
                        backgroundBrush = Brush.verticalGradient(
                            if (isEmptyHome) listOf(Color(0xD91D1E24), Color(0xD9141519))
                            else listOf(Color(0xF01D1E24), Color(0xF0141519))
                        ),
                        onClick = { showModelSheet = true },
                        modifier = Modifier.testTag("model_selector_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(VeloEmerald)
                            )
                            Text(
                                text = activeModelLabel,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Medium
                                ),
                                color = FrostWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Icon(
                                Icons.Outlined.KeyboardArrowDown,
                                contentDescription = null,
                                tint = VeloTextSecondary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }

                if (messages.isNotEmpty()) {
                    GlassCircleIconButton(
                        icon = Icons.Outlined.Search,
                        contentDescription = stringResource(R.string.cd_search_chat),
                        onClick = {
                            showChatSearch = !showChatSearch
                            if (!showChatSearch) chatSearchQuery = ""
                        },
                        showBackdrop = false,
                        modifier = Modifier.testTag("chat_search_toggle_button")
                    )
                    GlassCircleIconButton(
                        icon = Icons.Outlined.Share,
                        contentDescription = stringResource(R.string.cd_export_chat),
                        onClick = { showExportSheet = true },
                        showBackdrop = false,
                        modifier = Modifier.testTag("chat_export_button")
                    )
                }

                GlassCircleIconButton(
                    icon = Icons.Outlined.Add,
                    contentDescription = stringResource(R.string.cd_new_chat),
                    onClick = {
                        showChatSearch = false
                        chatSearchQuery = ""
                        vm.startNewChat()
                    },
                    showBackdrop = isEmptyHome,
                    modifier = Modifier.testTag("new_chat_button")
                )
            }

            AnimatedVisibility(visible = showChatSearch && messages.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = VeloSurface,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Outlined.Search,
                            contentDescription = null,
                            tint = VeloTextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                        Box(modifier = Modifier.weight(1f).padding(vertical = 8.dp)) {
                            if (chatSearchQuery.isEmpty()) {
                                Text(
                                    text = "Search in this chat…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = VeloTextMuted
                                )
                            }
                            BasicTextField(
                                value = chatSearchQuery,
                                onValueChange = { chatSearchQuery = it },
                                singleLine = true,
                                textStyle = TextStyle(
                                    fontFamily = InterFamily,
                                    fontSize = 14.sp,
                                    color = FrostWhite
                                ),
                                cursorBrush = SolidColor(FrostWhite),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("chat_search_input")
                            )
                        }
                        if (chatSearchQuery.isNotBlank()) {
                            Text(
                                text = "${displayedMessages.size} match${if (displayedMessages.size == 1) "" else "es"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = VeloTextSecondary
                            )
                        }
                        IconButton(
                            onClick = {
                                if (chatSearchQuery.isNotEmpty()) {
                                    chatSearchQuery = ""
                                } else {
                                    showChatSearch = false
                                }
                            },
                            modifier = Modifier.testTag("chat_search_clear_button")
                        ) {
                            Icon(
                                Icons.Outlined.Close,
                                contentDescription = stringResource(R.string.cd_clear_search),
                                tint = VeloTextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Main body
            if (isEmptyHome) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    // Editorial Hero Lockup seated directly over the melting horizon
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 22.dp, end = 22.dp, top = 74.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(VeloRose)
                            )
                            Text(
                                text = "OPENWILL  //  オープンウィル",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 2.0.sp
                                ),
                                color = FrostWhite.copy(alpha = 0.90f)
                            )
                        }
                        Text(
                            text = "Ready to roll\nthe next arc?",
                            style = MaterialTheme.typography.displayMedium.copy(
                                fontSize = 36.sp,
                                lineHeight = 39.sp,
                                letterSpacing = (-1.1).sp
                            ),
                            color = FrostWhite
                        )
                        Text(
                            text = "Anime storyboards, AI chat, shader coding, and 1080p MP4 export.",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, lineHeight = 20.sp),
                            color = FrostWhite.copy(alpha = 0.78f),
                            modifier = Modifier.widthIn(max = 320.dp)
                        )
                    }

                    // Dismissible first-run workspace guide explaining Chat, Editor, Terminal & 3D Studio
                    AnimatedVisibility(visible = !onboardingDismissed) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = VeloSurface.copy(alpha = 0.94f),
                            border = BorderStroke(1.dp, VeloRose.copy(alpha = 0.30f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 22.dp)
                                .testTag("onboarding_tour_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Quick tour",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = FrostWhite
                                        )
                                        Text(
                                            text = "Works offline in Guest mode. Tap any area to jump in.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = VeloTextSecondary
                                        )
                                    }
                                    TextButton(
                                        onClick = {
                                            keyStore.setOnboardingDismissed(true)
                                            onboardingDismissed = true
                                        },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("onboarding_dismiss_button")
                                    ) {
                                        Text("Got it", color = VeloRose, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                                HorizontalDivider(color = Hairline)
                                QuickTourRow(
                                    icon = Icons.Outlined.AutoAwesome,
                                    title = "Chat & AI Models",
                                    subtitle = "Brainstorm shots, shaders, and code. Built-in Gemini works without a key.",
                                    onClick = { showModelSheet = true }
                                )
                                QuickTourRow(
                                    icon = Icons.Outlined.Description,
                                    title = "Files (Code Editor)",
                                    subtitle = "Edit HTML, Three.js, Kotlin, and scripts with syntax highlighting.",
                                    onClick = { vm.selectDestination(OpenwillDestination.FILES) }
                                )
                                QuickTourRow(
                                    icon = Icons.Outlined.Terminal,
                                    title = "Tools (Terminal & Git)",
                                    subtitle = "Run workspace commands, track commits, and launch macros.",
                                    onClick = { vm.selectDestination(OpenwillDestination.TOOLS) }
                                )
                                QuickTourRow(
                                    icon = Icons.Outlined.MovieCreation,
                                    title = "3D Studio",
                                    subtitle = "Preview WebGL scenes live and export MP4 clips on-device.",
                                    onClick = { vm.selectDestination(OpenwillDestination.STUDIO) }
                                )
                            }
                        }
                    }

                    // Horizontal Full-Art Cel-Shaded Anime Showcase Carousel
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.padding(horizontal = 22.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(12.dp)
                                    .background(VeloRose)
                            )
                            EditorialSectionLabel(text = "Anime Studio  •  アニメ")
                        }
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 22.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            item(key = "showcase_mp4") {
                                ShowcaseArtCard(
                                    imageRes = R.drawable.anime_studio_manga_1798084584264,
                                    eyebrow = "MP4 エンジン",
                                    title = "Scene Forge",
                                    subtitle = "Export 1080p anime clips",
                                    dotColor = VeloRose,
                                    modifier = Modifier.testTag("bento_mp4_forge"),
                                    onClick = { vm.selectDestination(OpenwillDestination.STUDIO) }
                                )
                            }
                            item(key = "showcase_sensei") {
                                ShowcaseArtCard(
                                    imageRes = R.drawable.anime_shonen_hero_1798084583827,
                                    eyebrow = "コード先生",
                                    title = "Code Sensei",
                                    subtitle = "Three.js & cel shaders",
                                    dotColor = VeloEmerald,
                                    modifier = Modifier.testTag("bento_sensei"),
                                    onClick = {
                                        vm.sendChatMessage("Teach me step by step how to code a cel-shaded sunset Tokyo sky and wind streak loop in Three.js.")
                                    }
                                )
                            }
                            item(key = "showcase_story") {
                                ShowcaseArtCard(
                                    imageRes = R.drawable.anime_director_city_1798084602774,
                                    eyebrow = "監督・絵コンテ",
                                    title = "Shot Director",
                                    subtitle = "Framing, cuts & palettes",
                                    dotColor = Color(0xFF4DA3FF),
                                    modifier = Modifier.testTag("bento_story"),
                                    onClick = {
                                        vm.sendChatMessage("Write a 12-second anime golden-hour train crossing storyboard with camera cuts, lighting colors, and pacing cues.")
                                    }
                                )
                            }
                        }
                    }

                    // Open Manga Index Action List
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 22.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(12.dp)
                                    .background(VeloRose)
                            )
                            EditorialSectionLabel(text = "Quick Starts  •  スキル")
                        }
                        HorizontalDivider(color = Hairline)

                        // Signature Skills Row
                        EditorialListRow(
                            title = "Skills & Workflows",
                            subtitle = if (equippedSkills.isEmpty()) "Equip custom personas & tools"
                            else "${equippedSkills.size} skill(s) equipped",
                            leadingDot = if (equippedSkills.isNotEmpty()) VeloRose else null,
                            trailingIcon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            modifier = Modifier.testTag("bento_skills"),
                            onClick = { showSkillsSheet = true }
                        )
                        HorizontalDivider(color = Hairline)

                        EditorialListRow(
                            title = "Opening sequence storyboard",
                            subtitle = "15-second anime OP shot list",
                            trailingIcon = Icons.Outlined.NorthEast,
                            onClick = {
                                vm.sendChatMessage("Design a high-energy 15-second anime opening sequence storyboard with speedline transitions, color script, and shot timings.")
                            }
                        )
                        HorizontalDivider(color = Hairline)

                        EditorialListRow(
                            title = "Twilight sky & cloud shader",
                            subtitle = "GLSL cel-shading & rim light",
                            trailingIcon = Icons.Outlined.NorthEast,
                            onClick = {
                                vm.sendChatMessage("Write a Three.js twilight gradient sky shader with warm golden cloud rim lighting and subtle twinkling stars.")
                            }
                        )
                        HorizontalDivider(color = Hairline)

                        EditorialListRow(
                            title = "Desktop FFmpeg export script",
                            subtitle = "Puppeteer + FFmpeg 60fps MP4",
                            trailingIcon = Icons.Outlined.NorthEast,
                            onClick = {
                                vm.sendChatMessage("Give me a clean PowerShell script to capture HTML canvas frames and encode a 60fps anime MP4 with FFmpeg.")
                            }
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                }
            } else {
                val chatScope = rememberCoroutineScope()
                val showScrollToLatest by remember {
                    derivedStateOf {
                        val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                        val totalItems = listState.layoutInfo.totalItemsCount
                        totalItems > 2 && lastVisible < totalItems - 2
                    }
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(22.dp)
                    ) {
                        if (showChatSearch && chatSearchQuery.isNotBlank() && displayedMessages.isEmpty()) {
                            item(key = "chat_search_empty") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 36.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "No messages match \"$chatSearchQuery\".",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = VeloTextSecondary
                                    )
                                }
                            }
                        }
                        items(displayedMessages, key = { it.id }) { msg ->
                            Box(modifier = Modifier.animateItem()) {
                                ConversationalMessageRow(
                                    msg = msg,
                                    onSaveCode = { code -> vm.applyCodeBlockToEditor(code) },
                                    onRunCode = { code -> vm.runCommandFromChat(code) },
                                    onRenderVideo = { code, lang -> vm.openCodeInStudio(code, lang) },
                                    onOpenSceneFile = { fileName -> vm.openWorkspaceFileInStudio(fileName) },
                                    onRegenerate = if (!aiBusy && msg.id == messages.lastOrNull { it.role == "assistant" }?.id) {
                                        { vm.retryLastPrompt() }
                                    } else null
                                )
                            }
                        }
                    if (aiBusy || streamingText.isNotEmpty()) {
                        item(key = "openwill_streaming") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                val timerLabel = remember(elapsedSeconds) {
                                    val mins = elapsedSeconds / 60
                                    val secs = elapsedSeconds % 60
                                    String.format(java.util.Locale.US, "%d:%02d", mins, secs)
                                }
                                if (streamingText.isEmpty()) {
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = VeloSurface,
                                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.09f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("tool_status_row")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(11.dp)
                                        ) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(16.dp),
                                                color = if (activeToolStatus != null) VeloRose else FrostWhite,
                                                strokeWidth = 2.dp
                                            )
                                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(
                                                    text = activeToolStatus ?: "Thinking…",
                                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                                    color = FrostWhite.copy(alpha = 0.92f),
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "$activeModelLabel • $timerLabel",
                                                    fontFamily = JetBrainsMonoFamily,
                                                    fontSize = 10.5.sp,
                                                    color = VeloTextMuted
                                                )
                                                if (elapsedSeconds >= 10) {
                                                    Text(
                                                        text = "Still working — reasoning or slow API endpoints can take a moment.",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = VeloTextSecondary
                                                    )
                                                }
                                            }
                                            TextButton(
                                                onClick = { vm.stopAiRequest() },
                                                modifier = Modifier.minimumInteractiveComponentSize()
                                            ) {
                                                Text("Stop", color = VeloRose, style = MaterialTheme.typography.labelMedium)
                                            }
                                        }
                                    }
                                } else {
                                    if (activeToolStatus != null) {
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = VeloSurfaceHigh,
                                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
                                            modifier = Modifier.testTag("tool_status_pill")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(6.dp)
                                                        .clip(CircleShape)
                                                        .background(VeloRose)
                                                )
                                                Text(
                                                    text = "$activeToolStatus • $timerLabel",
                                                    fontFamily = JetBrainsMonoFamily,
                                                    fontSize = 11.sp,
                                                    color = FrostWhite.copy(alpha = 0.88f)
                                                )
                                            }
                                        }
                                    }
                                    ConversationalMessageRow(
                                        msg = ThreadMessage(
                                            id = "streaming",
                                            role = "assistant",
                                            content = streamingText,
                                            modelLabel = activeModelLabel
                                        ),
                                        onSaveCode = { code -> vm.applyCodeBlockToEditor(code) },
                                        onRunCode = { code -> vm.runCommandFromChat(code) },
                                        onRenderVideo = { code, lang -> vm.openCodeInStudio(code, lang) },
                                        onOpenSceneFile = { fileName -> vm.openWorkspaceFileInStudio(fileName) },
                                        onRegenerate = null
                                    )
                                }
                            }
                        }
                    }
                }

                    // Subtle top edge fade under the floating model pill
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(16.dp)
                            .align(Alignment.TopCenter)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(VeloBg.copy(alpha = 0.85f), Color.Transparent)
                                )
                            )
                    )

                    // Floating specular Scroll-to-Latest pill
                    androidx.compose.animation.AnimatedVisibility(
                        visible = showScrollToLatest,
                        enter = fadeIn() + scaleIn(initialScale = 0.88f),
                        exit = fadeOut() + scaleOut(targetScale = 0.88f),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 16.dp, bottom = 10.dp)
                    ) {
                        Surface(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                chatScope.launch {
                                    val target = (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                                    listState.animateScrollToItem(target)
                                }
                            },
                            shape = CircleShape,
                            color = VeloSurfaceHigh.copy(alpha = 0.94f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                            shadowElevation = 6.dp,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("scroll_to_latest_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Rounded.ArrowDownward,
                                    contentDescription = "Scroll to latest message",
                                    tint = FrostWhite,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (aiError != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                        .testTag("chat_error_card")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Outlined.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp).padding(top = 1.dp)
                            )
                            Text(
                                text = aiError,
                                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                                color = FrostWhite,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    vm.retryLastPrompt()
                                },
                                shape = RoundedCornerShape(999.dp),
                                color = FrostWhite,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("chat_retry_button")
                            ) {
                                Text(
                                    "Retry",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = VeloOnAccent,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                )
                            }
                            Surface(
                                onClick = { vm.selectDestination(OpenwillDestination.FLOW) },
                                shape = RoundedCornerShape(999.dp),
                                color = VeloSurfaceHigh,
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text(
                                    "Open APIs",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = FrostWhite,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                )
                            }
                            Spacer(Modifier.weight(1f))
                            IconButton(onClick = { vm.dismissAiError() }) {
                                Icon(
                                    Icons.Outlined.Close,
                                    contentDescription = "Dismiss error",
                                    tint = VeloTextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Flagship Floating Top-Lit Smoked-Glass Composer Dock
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isEmptyHome && equippedSkills.isEmpty()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val quickPrompts = listOf(
                            "Comet sky loop" to "Create an anime twilight comet sky with drifting sakura petals in Three.js and save it to scene.html for MP4 export.",
                            "Check setup" to "Check my setup and tell me what's ready for MP4 rendering and skills.",
                            "Festival scene" to "Write a glowing Japanese festival lantern night scene in Three.js for scene.html."
                        )
                        items(quickPrompts) { (label, fullPrompt) ->
                            Surface(
                                onClick = { vm.sendChatMessage(fullPrompt) },
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xE61D1E24),
                                border = BorderStroke(1.dp, FrostWhite.copy(alpha = 0.14f))
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = FrostWhite.copy(alpha = 0.88f),
                                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
                if (equippedSkills.isNotEmpty()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(equippedSkills, key = { it.id }) { sk ->
                            Surface(
                                onClick = { vm.toggleSkill(sk.id) },
                                shape = RoundedCornerShape(999.dp),
                                color = Color(0xFF171B26),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(5.dp)
                                            .clip(CircleShape)
                                            .background(VeloRose)
                                    )
                                    Text(sk.name, style = MaterialTheme.typography.labelSmall, color = FrostWhite)
                                    Icon(Icons.Outlined.Close, contentDescription = "Unequip skill", tint = VeloTextSecondary, modifier = Modifier.size(12.dp))
                                }
                            }
                        }
                    }
                }

                if (attachments.isNotEmpty()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(attachments, key = { it.id }) { att ->
                            AttachmentChip(att = att, onRemove = { vm.removeAttachment(att.id) })
                        }
                    }
                }

                val dockShape = RoundedCornerShape(30.dp)
                val canSend = (prompt.isNotBlank() || attachments.isNotEmpty()) && !aiBusy
                val sendBg by animateColorAsState(
                    targetValue = if (canSend) FrostWhite else Color(0xFF1E2330),
                    animationSpec = spring(stiffness = 500f),
                    label = "send_bg"
                )
                val sendFg by animateColorAsState(
                    targetValue = if (canSend) VeloOnAccent else VeloTextMuted,
                    animationSpec = spring(stiffness = 500f),
                    label = "send_fg"
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(dockShape)
                        .background(GlassDockBrush)
                        .border(1.dp, SpecularBorderBrush, dockShape)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 4.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { showAttachSheet = true },
                            modifier = Modifier.testTag("attach_media_button")
                        ) {
                            Icon(
                                Icons.Outlined.Add,
                                contentDescription = stringResource(R.string.cd_attach_media),
                                tint = FrostWhite.copy(alpha = 0.85f),
                                modifier = Modifier.size(21.dp)
                            )
                        }

                        IconButton(
                            onClick = { showSkillsSheet = true },
                            modifier = Modifier.testTag("open_skills_button")
                        ) {
                            Icon(
                                Icons.Outlined.AutoAwesome,
                                contentDescription = "Open Skills",
                                tint = if (equippedSkills.isNotEmpty()) VeloRose else VeloTextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(vertical = 10.dp)
                        ) {
                            if (prompt.isEmpty()) {
                                Text(
                                    text = "Message Openwill...",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = VeloTextMuted
                                )
                            }
                            BasicTextField(
                                value = prompt,
                                onValueChange = { prompt = it },
                                textStyle = TextStyle(
                                    fontFamily = InterFamily,
                                    fontSize = 15.sp,
                                    lineHeight = 21.sp,
                                    color = FrostWhite
                                ),
                                maxLines = 5,
                                cursorBrush = SolidColor(FrostWhite),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("chat_prompt_input")
                            )
                        }

                        Spacer(Modifier.width(4.dp))

                        val actionActive = aiBusy || canSend
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(
                                    enabled = actionActive,
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        if (aiBusy) {
                                            vm.stopAiRequest()
                                        } else {
                                            vm.sendChatMessage(prompt)
                                            prompt = ""
                                        }
                                    }
                                )
                                .testTag(if (aiBusy) "chat_stop_button" else "chat_send_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(if (aiBusy) VeloRose else sendBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    if (aiBusy) Icons.Rounded.Stop else Icons.Rounded.ArrowUpward,
                                    contentDescription = if (aiBusy) "Stop request" else stringResource(R.string.cd_send_prompt),
                                    tint = if (aiBusy) VeloOnAccent else sendFg,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Export / Share Chat Sheet
    if (showExportSheet) {
        ModalBottomSheet(
            onDismissRequest = { showExportSheet = false },
            containerColor = VeloBgElevated
        ) {
            val chatTitle = remember(messages) { vm.activeThreadTitle() }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Export conversation", style = MaterialTheme.typography.headlineSmall, color = FrostWhite)
                    Text(
                        text = "$chatTitle • ${messages.size} message${if (messages.size == 1) "" else "s"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = VeloTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AttachOptionTile(
                        icon = Icons.Outlined.Description,
                        label = "Markdown",
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_markdown_button"),
                        onClick = {
                            showExportSheet = false
                            val md = vm.exportActiveChatMarkdown()
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/markdown"
                                putExtra(Intent.EXTRA_SUBJECT, chatTitle)
                                putExtra(Intent.EXTRA_TEXT, md)
                            }
                            runCatching { context.startActivity(Intent.createChooser(intent, "Share chat as Markdown")) }
                        }
                    )
                    AttachOptionTile(
                        icon = Icons.Outlined.Share,
                        label = "Plain Text",
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_text_button"),
                        onClick = {
                            showExportSheet = false
                            val txt = vm.exportActiveChatPlainText()
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, chatTitle)
                                putExtra(Intent.EXTRA_TEXT, txt)
                            }
                            runCatching { context.startActivity(Intent.createChooser(intent, "Share chat as Text")) }
                        }
                    )
                    AttachOptionTile(
                        icon = Icons.Outlined.ContentCopy,
                        label = "Copy MD",
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_copy_md_button"),
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            clipboard.setText(AnnotatedString(vm.exportActiveChatMarkdown()))
                            showExportSheet = false
                        }
                    )
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // Attachment Picker Sheet
    if (showAttachSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAttachSheet = false },
            containerColor = VeloBgElevated
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("Add to chat", style = MaterialTheme.typography.headlineSmall, color = FrostWhite)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AttachOptionTile(
                        icon = Icons.Outlined.Image,
                        label = "Photo",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            showAttachSheet = false
                            imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                    )
                    AttachOptionTile(
                        icon = Icons.Outlined.Videocam,
                        label = "Video",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            showAttachSheet = false
                            videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                        }
                    )
                    AttachOptionTile(
                        icon = Icons.Outlined.Description,
                        label = "File",
                        modifier = Modifier.weight(1f),
                        onClick = {
                            showAttachSheet = false
                            filePicker.launch(arrayOf("*/*"))
                        }
                    )
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // Multi-Model Selector Sheet
    if (showModelSheet) {
        ModalBottomSheet(
            onDismissRequest = { showModelSheet = false },
            containerColor = Color(0xFF141519)
        ) {
            val grouped = remember(availableModels) { availableModels.groupBy { it.providerName } }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Models", style = MaterialTheme.typography.headlineSmall, color = FrostWhite)
                        Text(
                            text = "Active: $activeModelLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = VeloTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TextButton(onClick = {
                        showModelSheet = false
                        vm.selectDestination(OpenwillDestination.FLOW)
                    }) {
                        Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(15.dp), tint = FrostWhite)
                        Spacer(Modifier.width(5.dp))
                        Text("Manage APIs", color = FrostWhite)
                    }
                }
                LazyColumn(
                    modifier = Modifier.heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    grouped.forEach { (providerName, options) ->
                        item(key = "header_$providerName") {
                            EditorialSectionLabel(
                                text = providerName,
                                modifier = Modifier.padding(top = 10.dp, bottom = 4.dp, start = 4.dp)
                            )
                        }
                        items(options, key = { "${it.providerId}_${it.modelId}" }) { opt ->
                            val selected = opt.providerId == activeProviderId && opt.modelId == activeModelId
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) VeloSurfaceHigh else Color.Transparent,
                                border = if (selected) BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)) else null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clickable {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        vm.selectModel(opt)
                                        showModelSheet = false
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(opt.displayName, style = MaterialTheme.typography.titleSmall, color = FrostWhite)
                                        Text(
                                            text = if (opt.isBuiltIn) "${opt.badge} • Built-in • No key needed" else "${opt.modelId} • On-device key",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = VeloTextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (selected) {
                                        Icon(Icons.Outlined.Check, contentDescription = "Selected model", tint = VeloEmerald, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    // Skills & Magic Sheet
    if (showSkillsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSkillsSheet = false },
            containerColor = Color(0xFF141519)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Skills & Magic", style = MaterialTheme.typography.headlineSmall, color = FrostWhite)
                        Text(
                            "Shape how Openwill thinks, writes & directs.",
                            style = MaterialTheme.typography.bodySmall,
                            color = VeloTextSecondary
                        )
                    }
                    Surface(
                        onClick = { showCreateSkillDialog = true },
                        shape = RoundedCornerShape(999.dp),
                        color = FrostWhite,
                        modifier = Modifier.testTag("create_skill_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(15.dp), tint = VeloOnAccent)
                            Text("New", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = VeloOnAccent)
                        }
                    }
                }
                LazyColumn(
                    modifier = Modifier.height(340.dp)
                ) {
                    items(skills, key = { it.id }) { sk ->
                        val active = sk.id in activeSkillIds
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { vm.toggleSkill(sk.id) }
                                    .padding(vertical = 13.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(if (active) VeloRose else VeloTextMuted.copy(alpha = 0.4f))
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(sk.name, style = MaterialTheme.typography.titleSmall, color = FrostWhite)
                                        Text(
                                            sk.badge.uppercase(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = VeloTextMuted
                                        )
                                    }
                                    Text(sk.summary, style = MaterialTheme.typography.bodySmall, color = VeloTextSecondary, maxLines = 2)
                                }
                                if (active) {
                                    Icon(Icons.Outlined.Check, contentDescription = null, tint = FrostWhite, modifier = Modifier.size(18.dp))
                                } else if (!sk.isBuiltIn) {
                                    IconButton(onClick = { vm.deleteCustomSkill(sk.id) }) {
                                        Icon(Icons.Outlined.Close, contentDescription = "Delete skill", tint = VeloTextMuted, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                            HorizontalDivider(color = Hairline)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    if (showCreateSkillDialog) {
        var skillName by remember { mutableStateOf("") }
        var skillBadge by remember { mutableStateOf("Custom") }
        var skillInst by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateSkillDialog = false },
            containerColor = VeloSurface,
            title = { Text("Create Skill", color = FrostWhite) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = skillName,
                        onValueChange = { skillName = it },
                        label = { Text("Skill name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = skillBadge,
                        onValueChange = { skillBadge = it },
                        label = { Text("Tag (e.g. Video)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = skillInst,
                        onValueChange = { skillInst = it },
                        label = { Text("Instructions for Openwill...") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (skillName.isNotBlank() && skillInst.isNotBlank()) {
                            vm.addCustomSkill(skillName, skillBadge, skillInst.take(72), skillInst, "rose")
                            showCreateSkillDialog = false
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = FrostWhite, contentColor = VeloOnAccent)
                ) {
                    Text("Save & Equip", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateSkillDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun GlassCircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    showBackdrop: Boolean,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 550f),
        label = "icon_btn_scale"
    )

    Box(
        modifier = modifier
            .size(48.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = FrostWhite.copy(alpha = 0.16f)),
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .then(
                    if (showBackdrop) {
                        Modifier
                            .background(Color(0xB8141519))
                            .border(1.dp, FrostWhite.copy(alpha = 0.18f), CircleShape)
                    } else {
                        Modifier
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = FrostWhite.copy(alpha = 0.92f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun ShowcaseArtCard(
    imageRes: Int,
    eyebrow: String,
    title: String,
    subtitle: String,
    dotColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    SpecularGlassCard(
        shape = RoundedCornerShape(14.dp),
        borderBrush = SpecularBorderBrush,
        onClick = onClick,
        modifier = modifier
            .width(226.dp)
            .height(148.dp)
    ) {
        Image(
            painter = painterResource(imageRes),
            contentDescription = title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Transparent,
                            0.42f to Color(0x1E0B0C0F),
                            1.0f to Color(0xEE0B0C0F)
                        )
                    )
                )
        )

        // Punchy Crunchyroll-style top badge
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(11.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0xD9141519))
                .border(0.75.dp, dotColor.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = eyebrow,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.sp,
                    letterSpacing = 1.sp
                ),
                color = FrostWhite.copy(alpha = 0.92f)
            )
        }

        // Bottom typography + action glyph
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomStart)
                .padding(13.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = title,
                    fontFamily = SpaceGroteskFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 17.sp,
                    letterSpacing = (-0.3).sp,
                    color = FrostWhite,
                    maxLines = 1
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                    color = FrostWhite.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Color(0xB8F6F7FA)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = VeloOnAccent,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
private fun EditorialListRow(
    title: String,
    subtitle: String,
    trailingIcon: ImageVector,
    leadingDot: Color? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            })
            .padding(vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (leadingDot != null) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(leadingDot)
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                color = FrostWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = VeloTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = trailingIcon,
            contentDescription = null,
            tint = VeloTextMuted,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun AttachOptionTile(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    SpecularGlassCard(
        shape = RoundedCornerShape(18.dp),
        borderBrush = SpecularBorderSoftBrush,
        onClick = onClick,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = label, tint = FrostWhite, modifier = Modifier.size(23.dp))
            Text(label, style = MaterialTheme.typography.titleSmall, color = FrostWhite)
        }
    }
}

@Composable
private fun AttachmentChip(att: DraftAttachment, onRemove: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF171B26),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f))
    ) {
        Row(
            modifier = Modifier.padding(start = 6.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (att.thumbnail != null) {
                Image(
                    bitmap = att.thumbnail.asImageBitmap(),
                    contentDescription = att.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                )
            } else {
                Icon(
                    imageVector = when (att.kind) {
                        AttachmentKind.VIDEO -> Icons.Outlined.MovieCreation
                        AttachmentKind.IMAGE -> Icons.Outlined.Image
                        AttachmentKind.FILE -> Icons.Outlined.Description
                    },
                    contentDescription = null,
                    tint = FrostWhite,
                    modifier = Modifier.size(19.dp)
                )
            }
            Text(
                text = att.name.take(16),
                style = MaterialTheme.typography.bodySmall,
                color = FrostWhite,
                maxLines = 1
            )
            IconButton(onClick = onRemove) {
                Icon(Icons.Outlined.Close, contentDescription = "Remove attachment", tint = VeloTextSecondary, modifier = Modifier.size(15.dp))
            }
        }
    }
}

private val SAVED_SCENE_REGEX = Regex(
    "Saved\\s+([A-Za-z0-9._-]+\\.(?:html|htm|js|mjs))",
    RegexOption.IGNORE_CASE
)

@Composable
private fun ConversationalMessageRow(
    msg: ThreadMessage,
    onSaveCode: (String) -> Unit,
    onRunCode: (String) -> Unit,
    onRenderVideo: (code: String, language: String) -> Unit,
    onOpenSceneFile: (fileName: String) -> Unit,
    onRegenerate: (() -> Unit)? = null
) {
    val clipboard = LocalClipboardManager.current
    val isUser = msg.role == "user"
    if (isUser) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (msg.attachments.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    msg.attachments.take(3).forEach { name ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = VeloSurfaceHigh
                        ) {
                            Text(
                                text = name.take(18),
                                style = MaterialTheme.typography.labelSmall,
                                color = VeloTextSecondary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
            val shape = RoundedCornerShape(22.dp, 22.dp, 6.dp, 22.dp)
            Box(
                modifier = Modifier
                    .widthIn(max = 310.dp)
                    .clip(shape)
                    .background(Color(0xFF1A1F2D))
                    .border(1.dp, SpecularBorderSoftBrush, shape)
            ) {
                Text(
                    text = msg.content,
                    style = MaterialTheme.typography.bodyLarge,
                    color = FrostWhite,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp)
                )
            }
        }
    } else {
        val segments = remember(msg.content) { parseMarkdownSegments(msg.content) }
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Image(
                    painter = painterResource(R.drawable.openwill_anime_icon_1798084569863),
                    contentDescription = "Openwill",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(22.dp)
                        .clip(RoundedCornerShape(6.dp))
                )
                Text(
                    text = msg.modelLabel,
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.6.sp),
                    color = VeloTextSecondary
                )
            }

            val savedSceneFile = remember(msg.content) {
                SAVED_SCENE_REGEX.find(msg.content)?.groupValues?.getOrNull(1)
            }
            if (segments.isEmpty()) {
                AssistantTextBlock(text = msg.content)
            } else {
                segments.forEach { seg ->
                    when (seg) {
                        is MarkdownSegment.TextBlock -> AssistantTextBlock(text = seg.text)
                        is MarkdownSegment.CodeBlock -> SyntaxCodeCard(
                            language = seg.language,
                            code = seg.code,
                            onApplyCode = onSaveCode,
                            onRunCode = onRunCode,
                            onRenderVideo = onRenderVideo
                        )
                    }
                }
            }
            if (!savedSceneFile.isNullOrBlank()) {
                Surface(
                    onClick = { onOpenSceneFile(savedSceneFile) },
                    shape = RoundedCornerShape(12.dp),
                    color = FrostWhite,
                    modifier = Modifier.testTag("open_scene_in_studio_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Outlined.MovieCreation,
                            contentDescription = "Open in MP4 Studio",
                            tint = VeloOnAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Open $savedSceneFile in MP4 Studio",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = VeloOnAccent
                        )
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = VeloOnAccent,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
            if (msg.id != "streaming") {
                val msgHaptics = LocalHapticFeedback.current
                val actionScope = rememberCoroutineScope()
                var copied by remember(msg.id) { mutableStateOf(false) }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = {
                            msgHaptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            clipboard.setText(AnnotatedString(msg.content))
                            copied = true
                            actionScope.launch {
                                kotlinx.coroutines.delay(1500L)
                                copied = false
                            }
                        },
                        modifier = Modifier.testTag("copy_message_button")
                    ) {
                        Icon(
                            if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                            contentDescription = if (copied) "Copied" else "Copy response",
                            tint = if (copied) VeloEmerald else VeloTextMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    if (copied) {
                        Text(
                            text = "Copied",
                            style = MaterialTheme.typography.labelSmall,
                            color = VeloEmerald
                        )
                    }
                    if (onRegenerate != null) {
                        IconButton(
                            onClick = {
                                msgHaptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onRegenerate()
                            },
                            modifier = Modifier.testTag("regenerate_message_button")
                        ) {
                            Icon(
                                Icons.Outlined.Refresh,
                                contentDescription = "Regenerate response",
                                tint = VeloTextMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AssistantTextBlock(text: String) {
    val lines = remember(text) { text.split('\n') }
    val receiptLines = remember(lines) {
        lines.takeWhile { line ->
            val trimmed = line.trimStart()
            trimmed.startsWith("✓ ") || trimmed.startsWith("! ")
        }
    }
    val prose = remember(lines, receiptLines) {
        lines.drop(receiptLines.size).joinToString("\n").trim()
    }
    val formattedProse = remember(prose) { formatInlineMarkdown(prose) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (receiptLines.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = VeloBgElevated,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    receiptLines.forEach { line ->
                        val trimmed = line.trimStart()
                        val isError = trimmed.startsWith("! ")
                        Text(
                            text = trimmed,
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 11.sp,
                            lineHeight = 16.sp,
                            color = if (isError) VeloRose else VeloEmerald
                        )
                    }
                }
            }
        }
        if (prose.isNotEmpty()) {
            Text(
                text = formattedProse,
                style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 25.5.sp),
                color = FrostWhite.copy(alpha = 0.94f)
            )
        }
    }
}

@Composable
private fun QuickTourRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = VeloSurfaceHigh,
            modifier = Modifier.size(36.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = VeloRose,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = FrostWhite
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = VeloTextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = VeloTextMuted,
            modifier = Modifier.size(18.dp)
        )
    }
}

