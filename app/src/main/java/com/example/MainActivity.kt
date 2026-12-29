package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Grain
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.MovieCreation
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.LocalKeyStore
import com.example.core.onGoogleSignInClicked
import com.example.core.signOut
import com.example.data.ChatThread
import com.example.ui.OpenwillDestination
import com.example.ui.VeloCodeViewModel
import androidx.compose.ui.draw.clip
import com.example.ui.components.AppUpdateDialog
import com.example.ui.components.AuroraBackdrop
import com.example.ui.components.KatanaStartupSplash
import com.example.ui.components.OpenwillMark
import com.example.ui.components.SecurityAuditGateSheet
import com.example.ui.components.SnowOverlay
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CodeEditorScreen
import com.example.ui.screens.OpenwillChatScreen
import com.example.ui.screens.TerminalScreen
import com.example.ui.screens.ThreeStudioScreen
import com.example.ui.screens.WorkflowScreen
import com.example.ui.theme.FrostWhite
import com.example.ui.theme.InterFamily
import com.example.ui.theme.VeloAmber
import com.example.ui.theme.VeloBg
import com.example.ui.theme.VeloBgElevated
import com.example.ui.theme.VeloCobalt
import com.example.ui.theme.VeloCodeTheme
import com.example.ui.theme.VeloEmerald
import com.example.ui.theme.VeloOnAccent
import com.example.ui.theme.VeloOutline
import com.example.ui.theme.VeloRose
import com.example.ui.theme.VeloSurface
import com.example.ui.theme.VeloSurfaceHigh
import com.example.ui.theme.VeloTextMuted
import com.example.ui.theme.VeloTextSecondary
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        try {
            runCatching { enableEdgeToEdge() }
            // Non-essential startup SDK/Firebase/App Check/Update init intentionally disabled
            // during launch stabilization so the app opens straight to the UI on Android 16.
            setContent {
                VeloCodeTheme {
                    OpenwillRoot()
                }
            }
        } catch (t: Throwable) {
            CrashReportActivity.show(applicationContext, Thread.currentThread().name, t)
            finish()
        }
    }
}

@Composable
private fun OpenwillRoot() {
    val context = LocalContext.current
    val keyStore = remember(context) { LocalKeyStore(context) }

    var firebaseAuth by remember { mutableStateOf<FirebaseAuth?>(null) }
    var currentUser by remember { mutableStateOf<com.google.firebase.auth.FirebaseUser?>(null) }
    var localSessionMode by remember { mutableStateOf(keyStore.getLocalSessionMode()) }
    var localEmail by remember { mutableStateOf(keyStore.getLocalProfileEmail()) }
    var showKatanaIntro by remember { mutableStateOf(false) }

    // Hard independent safeguard whenever user replays the intro animation
    LaunchedEffect(showKatanaIntro) {
        if (showKatanaIntro) {
            delay(1_750L)
            showKatanaIntro = false
        }
    }

    DisposableEffect(firebaseAuth) {
        val authInstance = firebaseAuth
        if (authInstance == null) {
            onDispose {}
        } else {
            val listener = FirebaseAuth.AuthStateListener { auth ->
                currentUser = runCatching { auth.currentUser }.getOrNull()
            }
            runCatching { authInstance.addAuthStateListener(listener) }
            onDispose { runCatching { authInstance.removeAuthStateListener(listener) } }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        val user = currentUser
        when {
            user != null -> {
                key(user.uid) {
                    OpenwillAppShell(
                        uid = user.uid,
                        isCloudAccount = true,
                        userEmail = user.email.orEmpty(),
                        accountBadgeLabel = "Google • Cloud Sync",
                        onReplayIntro = { showKatanaIntro = true },
                        onSignedOut = {
                            keyStore.clearLocalSession()
                            localSessionMode = ""
                            localEmail = ""
                        }
                    )
                }
            }
            localSessionMode == LocalKeyStore.SESSION_GUEST -> {
                key("local_guest") {
                    OpenwillAppShell(
                        uid = "local_guest",
                        isCloudAccount = false,
                        userEmail = "",
                        accountBadgeLabel = "Guest • On-device",
                        onReplayIntro = { showKatanaIntro = true },
                        onSignedOut = {
                            keyStore.clearLocalSession()
                            localSessionMode = ""
                            localEmail = ""
                        }
                    )
                }
            }
            localSessionMode == LocalKeyStore.SESSION_EMAIL_LOCAL && localEmail.isNotBlank() -> {
                val localUid = "local_email_${localEmail.lowercase().hashCode()}"
                key(localUid) {
                    OpenwillAppShell(
                        uid = localUid,
                        isCloudAccount = false,
                        userEmail = localEmail,
                        accountBadgeLabel = "Email Profile • On-device",
                        onReplayIntro = { showKatanaIntro = true },
                        onSignedOut = {
                            keyStore.clearLocalSession()
                            localSessionMode = ""
                            localEmail = ""
                        }
                    )
                }
            }
            else -> {
                AuthScreen(
                    onGoogleAuthSuccess = {
                        val auth = runCatching { FirebaseAuth.getInstance() }.getOrNull()
                        firebaseAuth = auth
                        currentUser = runCatching { auth?.currentUser }.getOrNull()
                    },
                    onContinueGuest = {
                        keyStore.setLocalSessionMode(LocalKeyStore.SESSION_GUEST)
                        keyStore.setLocalProfileEmail("")
                        localSessionMode = LocalKeyStore.SESSION_GUEST
                        localEmail = ""
                    },
                    onContinueLocalEmail = { email ->
                        keyStore.setLocalSessionMode(LocalKeyStore.SESSION_EMAIL_LOCAL)
                        keyStore.setLocalProfileEmail(email)
                        localSessionMode = LocalKeyStore.SESSION_EMAIL_LOCAL
                        localEmail = email
                    }
                )
            }
        }

        if (showKatanaIntro) {
            KatanaStartupSplash(onFinished = { showKatanaIntro = false })
        }
    }
}

@Composable
private fun OpenwillAppShell(
    uid: String,
    isCloudAccount: Boolean,
    userEmail: String,
    accountBadgeLabel: String,
    onReplayIntro: () -> Unit,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { runCatching { CredentialManager.create(context) }.getOrNull() }

    val vm: VeloCodeViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer { VeloCodeViewModel.create(uid, isCloudAccount, context) }
        }
    )

    val selectedDestination by vm.selectedDestination.collectAsStateWithLifecycle()
    val snowEnabled by vm.snowEnabled.collectAsStateWithLifecycle()
    val skyMode by vm.skyMode.collectAsStateWithLifecycle()
    val skills by vm.skills.collectAsStateWithLifecycle()
    val activeSkillIds by vm.activeSkillIds.collectAsStateWithLifecycle()
    val auditPolicy by vm.auditPolicy.collectAsStateWithLifecycle()
    val pendingSecurityAction by vm.pendingSecurityAction.collectAsStateWithLifecycle()
    val lastAuditReport by vm.lastAuditReport.collectAsStateWithLifecycle()
    val inspectedAuditReport by vm.inspectedAuditReport.collectAsStateWithLifecycle()
    val updateJsonUrl by vm.updateJsonUrl.collectAsStateWithLifecycle()
    val autoUpdateCheckEnabled by vm.autoUpdateCheckEnabled.collectAsStateWithLifecycle()
    val updateState by vm.updateState.collectAsStateWithLifecycle()
    val threads by vm.threads.collectAsStateWithLifecycle()
    val activeThreadId by vm.activeThreadId.collectAsStateWithLifecycle()
    val threadMessages by vm.threadMessages.collectAsStateWithLifecycle()
    val draftAttachments by vm.draftAttachments.collectAsStateWithLifecycle()
    val availableModels by vm.availableModels.collectAsStateWithLifecycle()
    val activeModelId by vm.activeModelId.collectAsStateWithLifecycle()
    val activeProviderId by vm.activeProviderId.collectAsStateWithLifecycle()
    val fetchingModelsFor by vm.fetchingModelsFor.collectAsStateWithLifecycle()
    val aiBusy by vm.aiBusy.collectAsStateWithLifecycle()
    val aiStreamingText by vm.aiStreamingText.collectAsStateWithLifecycle()
    val activeToolStatus by vm.activeToolStatus.collectAsStateWithLifecycle()
    val aiError by vm.aiError.collectAsStateWithLifecycle()

    val workspaces by vm.workspaces.collectAsStateWithLifecycle()
    val activeWorkspaceId by vm.activeWorkspaceId.collectAsStateWithLifecycle()
    val files by vm.files.collectAsStateWithLifecycle()
    val activeFileId by vm.activeFileId.collectAsStateWithLifecycle()
    val editorDraft by vm.editorDraft.collectAsStateWithLifecycle()
    val isDirty by vm.isDirty.collectAsStateWithLifecycle()
    val fontSizeSp by vm.editorFontSize.collectAsStateWithLifecycle()
    val commits by vm.commits.collectAsStateWithLifecycle()
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    val extensions by vm.extensions.collectAsStateWithLifecycle()
    val providers by vm.providers.collectAsStateWithLifecycle()
    val providerTestResult by vm.providerTestResult.collectAsStateWithLifecycle()
    val terminalLines by vm.terminalLines.collectAsStateWithLifecycle()
    val studioPreset by vm.studioPreset.collectAsStateWithLifecycle()
    val studioMode by vm.studioMode.collectAsStateWithLifecycle()
    val selectedStudioFileName by vm.selectedStudioFileName.collectAsStateWithLifecycle()
    val studioPlaying by vm.studioPlaying.collectAsStateWithLifecycle()
    val studioFps by vm.studioFps.collectAsStateWithLifecycle()
    val studioDuration by vm.studioDuration.collectAsStateWithLifecycle()
    val studioResolution by vm.studioResolution.collectAsStateWithLifecycle()
    val studioStatus by vm.studioStatus.collectAsStateWithLifecycle()
    val studioExporting by vm.studioExporting.collectAsStateWithLifecycle()
    val studioExportProgress by vm.studioExportProgress.collectAsStateWithLifecycle()
    val exportedVideo by vm.exportedVideo.collectAsStateWithLifecycle()
    val offlineMode by vm.offlineMode.collectAsStateWithLifecycle()
    val pendingSyncCount by vm.pendingFileCount.collectAsStateWithLifecycle()
    val isSyncing by vm.isSyncing.collectAsStateWithLifecycle()

    val activeWorkspace = workspaces.firstOrNull { it.id == activeWorkspaceId } ?: workspaces.firstOrNull()
    val activeFile = files.firstOrNull { it.id == activeFileId } ?: files.firstOrNull()
    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    LaunchedEffect(Unit) {
        vm.statusBanner.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Resume into Android package installer right after user grants Install unknown apps
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                runCatching { vm.onAppResumedForUpdate() }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Back from secondary screens returns smoothly to Chat
    BackHandler(enabled = selectedDestination != OpenwillDestination.CHAT) {
        vm.selectDestination(OpenwillDestination.CHAT)
    }

    val performSignOut: () -> Unit = {
        if (isCloudAccount) {
            signOut(
                credentialManager = credentialManager,
                scope = scope,
                onSignOutComplete = onSignedOut
            )
        } else {
            onSignedOut()
        }
    }

    val upgradeWithGoogle: () -> Unit = {
        val cm = credentialManager
        if (cm == null) {
            scope.launch { snackbarHostState.showSnackbar("Google Sign-In is unavailable on this device.") }
        } else {
            onGoogleSignInClicked(
                context = context,
                credentialManager = cm,
                onAuthSuccess = { },
                onAuthError = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
                scope = scope
            )
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            OpenwillHistoryDrawer(
                threads = threads,
                activeThreadId = activeThreadId,
                selectedDestination = selectedDestination,
                snowEnabled = snowEnabled,
                userEmail = userEmail,
                accountBadgeLabel = accountBadgeLabel,
                onNewChat = {
                    vm.startNewChat()
                    scope.launch { drawerState.close() }
                },
                onSelectThread = { id ->
                    vm.selectThread(id)
                    scope.launch { drawerState.close() }
                },
                onTogglePin = { vm.togglePinThread(it) },
                onDeleteThread = { vm.deleteThread(it) },
                onSearchMessages = { query -> vm.findThreadIdsMatching(query) },
                onNavigate = { dest ->
                    vm.selectDestination(dest)
                    scope.launch { drawerState.close() }
                },
                onToggleSnow = { vm.toggleSnow(it) },
                onSignOut = {
                    scope.launch { drawerState.close() }
                    performSignOut()
                }
            )
        }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Anime twilight indigo sky with halftone corners + drifting sakura petals
            AuroraBackdrop()
            SnowOverlay(enabled = snowEnabled, mode = skyMode, flakeCount = 16)

            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) }
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    val shellHaptics = LocalHapticFeedback.current
                    if (selectedDestination != OpenwillDestination.CHAT) {
                        // Minimalist obsidian frosted top bar with 1-tap destination pills
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xE0090C13))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                    Icon(Icons.Outlined.Menu, contentDescription = stringResource(R.string.cd_open_drawer), tint = FrostWhite)
                                }
                                IconButton(onClick = {
                                    shellHaptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    vm.selectDestination(OpenwillDestination.CHAT)
                                }) {
                                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = FrostWhite)
                                }
                                Text(
                                    text = selectedDestination.label,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = FrostWhite,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            LazyRow(
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(OpenwillDestination.entries, key = { it.name }) { dest ->
                                    val active = dest == selectedDestination
                                    val shortLabel = if (dest == OpenwillDestination.FLOW) "APIs" else dest.label
                                    Surface(
                                        onClick = {
                                            if (!active) {
                                                shellHaptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                vm.selectDestination(dest)
                                            }
                                        },
                                        shape = RoundedCornerShape(999.dp),
                                        color = if (active) FrostWhite else VeloSurface,
                                        border = BorderStroke(
                                            1.dp,
                                            if (active) FrostWhite else Color.White.copy(alpha = 0.08f)
                                        ),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("quick_nav_${dest.name.lowercase()}")
                                    ) {
                                        Text(
                                            text = shortLabel,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                                            ),
                                            color = if (active) VeloOnAccent else VeloTextSecondary,
                                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
                                        )
                                    }
                                }
                            }
                            HorizontalDivider(color = Color.White.copy(alpha = 0.07f))
                        }
                    }

                    AnimatedContent(
                        targetState = selectedDestination,
                        transitionSpec = {
                            (fadeIn(animationSpec = tween(200)) + slideInVertically(animationSpec = tween(220)) { it / 28 }) togetherWith
                                (fadeOut(animationSpec = tween(140)) + slideOutVertically(animationSpec = tween(140)) { -it / 40 })
                        },
                        label = "openwill_destination_transition",
                        modifier = Modifier.weight(1f).fillMaxSize()
                    ) { dest ->
                        when (dest) {
                            OpenwillDestination.CHAT -> OpenwillChatScreen(
                                vm = vm,
                                messages = threadMessages,
                                attachments = draftAttachments,
                                availableModels = availableModels,
                                skills = skills,
                                activeSkillIds = activeSkillIds,
                                activeModelId = activeModelId,
                                activeProviderId = activeProviderId,
                                activeModelLabel = vm.activeModelLabel(),
                                aiBusy = aiBusy,
                                streamingText = aiStreamingText,
                                activeToolStatus = activeToolStatus,
                                aiError = aiError,
                                onOpenDrawer = { scope.launch { drawerState.open() } }
                            )
                            OpenwillDestination.FILES -> CodeEditorScreen(
                                vm = vm,
                                workspaces = workspaces,
                                activeWorkspace = activeWorkspace,
                                files = files,
                                activeFile = activeFile,
                                editorDraft = editorDraft,
                                isDirty = isDirty,
                                fontSizeSp = fontSizeSp,
                                offlineMode = offlineMode,
                                pendingSyncCount = pendingSyncCount
                            )
                            OpenwillDestination.TOOLS -> TerminalScreen(
                                vm = vm,
                                activeWorkspace = activeWorkspace,
                                files = files,
                                commits = commits,
                                extensions = extensions,
                                lines = terminalLines
                            )
                            OpenwillDestination.STUDIO -> ThreeStudioScreen(
                                vm = vm,
                                files = files,
                                preset = studioPreset,
                                playing = studioPlaying,
                                fps = studioFps,
                                durationSeconds = studioDuration,
                                resolution = studioResolution,
                                statusMessage = studioStatus,
                                isExporting = studioExporting,
                                exportProgress = studioExportProgress,
                                exportedVideo = exportedVideo,
                                studioMode = studioMode,
                                selectedStudioFileName = selectedStudioFileName
                            )
                            OpenwillDestination.FLOW -> WorkflowScreen(
                                vm = vm,
                                userEmail = userEmail,
                                isCloudAccount = isCloudAccount,
                                accountBadgeLabel = accountBadgeLabel,
                                activeWorkspace = activeWorkspace,
                                tasks = tasks,
                                providers = providers,
                                activeProviderId = activeProviderId,
                                activeModelId = activeModelId,
                                fetchingModelsFor = fetchingModelsFor,
                                providerTestResult = providerTestResult,
                                skyMode = skyMode,
                                snowEnabled = snowEnabled,
                                offlineMode = offlineMode,
                                pendingSyncCount = pendingSyncCount,
                                isSyncing = isSyncing,
                                auditPolicy = auditPolicy,
                                lastAuditReport = lastAuditReport,
                                onSelectAuditPolicy = { vm.setAuditPolicy(it) },
                                onViewLastAudit = { vm.openLastAuditReport() },
                                updateJsonUrl = updateJsonUrl,
                                autoUpdateCheckEnabled = autoUpdateCheckEnabled,
                                updateState = updateState,
                                onSaveUpdateUrlAndCheck = { vm.saveUpdateJsonUrlAndCheck(it) },
                                onToggleAutoUpdateCheck = { vm.setAutoUpdateCheckEnabled(it) },
                                onReplayIntro = onReplayIntro,
                                onUpgradeWithGoogle = upgradeWithGoogle,
                                onSignOut = performSignOut
                            )
                        }
                    }
                }
            }
        }
    }

    val activePending = pendingSecurityAction
    val sheetReport = activePending?.report ?: inspectedAuditReport
    if (sheetReport != null) {
        SecurityAuditGateSheet(
            report = sheetReport,
            policy = auditPolicy,
            pendingAction = activePending,
            onCancel = { vm.dismissSecurityAudit() },
            onApproveAnyway = { vm.approvePendingSecurityAction() }
        )
    }

    AppUpdateDialog(
        state = updateState,
        onStartDownload = { vm.startApkUpdateDownload() },
        onCancelDownload = { vm.cancelApkUpdateDownload() },
        onOpenInstallSettings = { vm.openInstallUnknownAppsSettings() },
        onInstallNow = { vm.installDownloadedUpdate() },
        onRetryCheck = { vm.checkForAppUpdate(silentIfCurrent = false) },
        onDismiss = { vm.dismissUpdateDialog() }
    )
}

@Composable
private fun OpenwillHistoryDrawer(
    threads: List<ChatThread>,
    activeThreadId: String,
    selectedDestination: OpenwillDestination,
    snowEnabled: Boolean,
    userEmail: String,
    accountBadgeLabel: String,
    onNewChat: () -> Unit,
    onSelectThread: (String) -> Unit,
    onTogglePin: (ChatThread) -> Unit,
    onDeleteThread: (String) -> Unit,
    onSearchMessages: suspend (String) -> Set<String>,
    onNavigate: (OpenwillDestination) -> Unit,
    onToggleSnow: (Boolean) -> Unit,
    onSignOut: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var messageMatchIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    val nowMs = remember { System.currentTimeMillis() }
    val dayMs = 24L * 60L * 60L * 1000L

    LaunchedEffect(searchQuery) {
        val clean = searchQuery.trim()
        if (clean.isEmpty()) {
            messageMatchIds = emptySet()
        } else {
            delay(150L)
            messageMatchIds = runCatching { onSearchMessages(clean) }.getOrDefault(emptySet())
        }
    }

    val filtered = remember(threads, searchQuery, messageMatchIds) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) threads
        else threads.filter {
            it.title.lowercase().contains(q) ||
                it.preview.lowercase().contains(q) ||
                it.id in messageMatchIds
        }
    }
    val pinned = remember(filtered) { filtered.filter { it.pinned } }
    val today = remember(filtered) {
        filtered.filter {
            val ts = it.updatedAt?.toDate()?.time ?: it.updatedAtMillis
            !it.pinned && (nowMs - ts) < dayMs
        }
    }
    val earlier = remember(filtered) {
        filtered.filter {
            val ts = it.updatedAt?.toDate()?.time ?: it.updatedAtMillis
            !it.pinned && (nowMs - ts) >= dayMs
        }
    }

    ModalDrawerSheet(
        drawerContainerColor = VeloBgElevated.copy(alpha = 0.98f),
        modifier = Modifier
            .widthIn(max = 320.dp)
            .safeDrawingPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Bold Anime Drawer Header backed by Makoto Shinkai train-crossing art
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = VeloSurface,
                border = BorderStroke(1.dp, FrostWhite.copy(alpha = 0.12f)),
                modifier = Modifier.fillMaxWidth().height(80.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Image(
                        painter = painterResource(R.drawable.anime_director_city_1798084602774),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color(0xE80B0C0F), Color(0x7A0B0C0F))
                                )
                            )
                    )
                    Box(
                        modifier = Modifier
                            .width(3.5.dp)
                            .fillMaxHeight()
                            .background(VeloRose)
                            .align(Alignment.CenterStart)
                    )
                    Row(
                        modifier = Modifier.fillMaxSize().padding(start = 14.dp, end = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Image(
                            painter = painterResource(R.drawable.openwill_anime_icon_1798084569863),
                            contentDescription = "Openwill logo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = FrostWhite
                            )
                            Text(
                                text = "アニメ・スタジオ",
                                style = MaterialTheme.typography.labelSmall,
                                color = VeloRose
                            )
                        }
                        Surface(
                            onClick = onNewChat,
                            shape = RoundedCornerShape(10.dp),
                            color = VeloRose,
                            modifier = Modifier.testTag("drawer_new_chat_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = null, tint = VeloOnAccent, modifier = Modifier.size(15.dp))
                                Text("New", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = VeloOnAccent)
                            }
                        }
                    }
                }
            }

            // Smoked-glass Search Bar
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = VeloSurface,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(start = 12.dp, end = if (searchQuery.isNotEmpty()) 2.dp else 12.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Outlined.Search, contentDescription = null, tint = VeloTextMuted, modifier = Modifier.size(18.dp))
                    Box(modifier = Modifier.weight(1f).padding(vertical = 7.dp)) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                "Search chats & messages...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = VeloTextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                fontFamily = InterFamily,
                                fontSize = 14.sp,
                                color = FrostWhite
                            ),
                            cursorBrush = SolidColor(FrostWhite),
                            modifier = Modifier.fillMaxWidth().testTag("drawer_search_input")
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { searchQuery = "" },
                            modifier = Modifier.testTag("drawer_clear_search_button")
                        ) {
                            Icon(
                                Icons.Outlined.Close,
                                contentDescription = stringResource(R.string.cd_clear_search),
                                tint = VeloTextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // Chat History Scroll List
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (pinned.isNotEmpty()) {
                    item(key = "hdr_pinned") { DrawerSectionHeader("Pinned") }
                    items(pinned, key = { "p_${it.id}" }) { thread ->
                        ThreadDrawerRow(thread, thread.id == activeThreadId, onSelectThread, onTogglePin, onDeleteThread)
                    }
                }
                if (today.isNotEmpty()) {
                    item(key = "hdr_today") { DrawerSectionHeader("Today") }
                    items(today, key = { "t_${it.id}" }) { thread ->
                        ThreadDrawerRow(thread, thread.id == activeThreadId, onSelectThread, onTogglePin, onDeleteThread)
                    }
                }
                if (earlier.isNotEmpty()) {
                    item(key = "hdr_earlier") { DrawerSectionHeader("Earlier") }
                    items(earlier, key = { "e_${it.id}" }) { thread ->
                        ThreadDrawerRow(thread, thread.id == activeThreadId, onSelectThread, onTogglePin, onDeleteThread)
                    }
                }
                if (filtered.isEmpty()) {
                    item(key = "empty_history") {
                        Text(
                            text = if (searchQuery.isBlank()) "Your past conversations will appear here." else "No matching chats.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 16.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.07f))

            // Compact secondary tools
            DrawerSectionHeader("Studio & Tools")
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                DrawerToolItem(Icons.Outlined.ChatBubbleOutline, "Chat & Skills", selectedDestination == OpenwillDestination.CHAT) {
                    onNavigate(OpenwillDestination.CHAT)
                }
                DrawerToolItem(Icons.Outlined.MovieCreation, "Video Studio (MP4)", selectedDestination == OpenwillDestination.STUDIO) {
                    onNavigate(OpenwillDestination.STUDIO)
                }
                DrawerToolItem(Icons.Outlined.Code, "Files & Code", selectedDestination == OpenwillDestination.FILES) {
                    onNavigate(OpenwillDestination.FILES)
                }
                DrawerToolItem(Icons.Outlined.Terminal, "Tools & Git", selectedDestination == OpenwillDestination.TOOLS) {
                    onNavigate(OpenwillDestination.TOOLS)
                }
                DrawerToolItem(Icons.Outlined.Settings, "APIs, Tasks & Sky", selectedDestination == OpenwillDestination.FLOW) {
                    onNavigate(OpenwillDestination.FLOW)
                }
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.07f))

            // Quick Sky Toggle + Account Footer
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Outlined.Grain, contentDescription = null, tint = VeloTextSecondary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text("Sakura & Stars", style = MaterialTheme.typography.bodyMedium, color = FrostWhite, modifier = Modifier.weight(1f))
                Switch(checked = snowEnabled, onCheckedChange = onToggleSnow)
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = VeloSurface,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = userEmail.ifBlank { "Guest" },
                            style = MaterialTheme.typography.labelLarge,
                            color = FrostWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = accountBadgeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = VeloTextSecondary
                        )
                    }
                    IconButton(onClick = onSignOut) {
                        Icon(
                            Icons.AutoMirrored.Outlined.Logout,
                            contentDescription = stringResource(R.string.sign_out),
                            tint = VeloTextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerSectionHeader(label: String) {
    Text(
        text = label.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp),
        color = VeloTextMuted,
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
    )
}

@Composable
private fun ThreadDrawerRow(
    thread: ChatThread,
    selected: Boolean,
    onSelect: (String) -> Unit,
    onTogglePin: (ChatThread) -> Unit,
    onDelete: (String) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) VeloSurfaceHigh else Color.Transparent,
        border = if (selected) BorderStroke(1.dp, Color.White.copy(alpha = 0.09f)) else null,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onSelect(thread.id) }
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = thread.title.ifBlank { "New chat" },
                style = MaterialTheme.typography.bodyMedium,
                color = if (selected) FrostWhite else VeloTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { onTogglePin(thread) }) {
                Icon(
                    Icons.Outlined.PushPin,
                    contentDescription = stringResource(if (thread.pinned) R.string.cd_unpin_chat else R.string.cd_pin_chat),
                    tint = if (thread.pinned) VeloAmber else VeloTextMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
            IconButton(onClick = { onDelete(thread.id) }) {
                Icon(
                    Icons.Outlined.DeleteOutline,
                    contentDescription = stringResource(R.string.cd_delete),
                    tint = VeloTextMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun DrawerToolItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) VeloSurfaceHigh else Color.Transparent,
        border = if (selected) BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)) else null,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) FrostWhite else VeloTextSecondary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = if (selected) FrostWhite else VeloTextSecondary
            )
        }
    }
}
