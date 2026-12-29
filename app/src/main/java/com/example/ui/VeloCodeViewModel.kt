package com.example.ui

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AgentToolCall
import com.example.ai.AgentToolResult
import com.example.ai.AiEngine
import com.example.ai.BuiltInModels
import com.example.ai.OpenwillAgentTools
import com.example.core.LocalKeyStore
import com.example.core.MediaHelper
import com.example.data.BuiltInSkills
import com.example.data.ChatExportFormatter
import com.example.data.ChatThread
import com.example.data.CodeFile
import com.example.data.CustomProviderConfig
import com.example.data.DevTask
import com.example.data.DraftAttachment
import com.example.data.GitCommit
import com.example.data.ModelOption
import com.example.data.OpenwillSkill
import com.example.data.ProviderProtocol
import com.example.data.TaskPriority
import com.example.data.TaskStatus
import com.example.data.TerminalExtension
import com.example.data.TerminalLine
import com.example.data.TerminalLineType
import com.example.data.ThreadMessage
import com.example.data.Workspace
import com.example.data.WorkspaceRepository
import android.webkit.WebView
import com.example.studio.CustomWebMp4Exporter
import com.example.studio.ExportedVideoResult
import com.example.studio.ThreeJsTemplates
import com.example.studio.ThreePreset
import com.example.studio.VideoMp4Exporter
import com.example.security.AuditPolicyMode
import com.example.security.AuditVerdict
import com.example.security.PendingSecurityAction
import com.example.security.SecurityAuditReport
import com.example.security.SkillSecurityAuditor
import com.example.terminal.RealShellRunner
import com.example.terminal.TerminalActions
import com.example.terminal.TerminalEngine
import com.example.ui.components.AmbientSkyMode
import com.example.update.AppUpdateManager
import com.example.update.AppUpdateState
import org.json.JSONArray
import org.json.JSONObject
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "OpenwillVM"

enum class OpenwillDestination(val label: String) {
    CHAT("Chat"),
    FILES("Files"),
    TOOLS("Tools"),
    STUDIO("Studio"),
    FLOW("Tasks & APIs")
}

// Keep NavTab alias for compatibility with secondary screens
enum class NavTab(val label: String) {
    CODE("Files"),
    AGENT("Chat"),
    TERMINAL("Tools"),
    STUDIO("Studio"),
    FLOW("Settings")
}

class VeloCodeViewModel(
    private val appContext: Context,
    private val userId: String,
    private val isCloudAccount: Boolean,
    private val repository: WorkspaceRepository,
    private val keyStore: LocalKeyStore,
    private val aiEngine: AiEngine
) : ViewModel() {

    private val _selectedDestination = MutableStateFlow(OpenwillDestination.CHAT)
    val selectedDestination: StateFlow<OpenwillDestination> = _selectedDestination.asStateFlow()

    private val _snowEnabled = MutableStateFlow(keyStore.isSnowEnabled())
    val snowEnabled: StateFlow<Boolean> = _snowEnabled.asStateFlow()

    private val _skyMode = MutableStateFlow(AmbientSkyMode.fromRaw(keyStore.getSkyMode()))
    val skyMode: StateFlow<AmbientSkyMode> = _skyMode.asStateFlow()

    private val _customSkills = MutableStateFlow(loadCustomSkills())
    val skills: StateFlow<List<OpenwillSkill>> = _customSkills
        .combine(_selectedDestination) { custom, _ -> BuiltInSkills.ALL + custom }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), BuiltInSkills.ALL + _customSkills.value)

    private val _activeSkillIds = MutableStateFlow(keyStore.getActiveSkillIds())
    val activeSkillIds: StateFlow<Set<String>> = _activeSkillIds.asStateFlow()

    private val _auditPolicy = MutableStateFlow(AuditPolicyMode.fromRaw(keyStore.getAuditPolicy()))
    val auditPolicy: StateFlow<AuditPolicyMode> = _auditPolicy.asStateFlow()

    private val _pendingSecurityAction = MutableStateFlow<PendingSecurityAction?>(null)
    val pendingSecurityAction: StateFlow<PendingSecurityAction?> = _pendingSecurityAction.asStateFlow()

    private val _lastAuditReport = MutableStateFlow<SecurityAuditReport?>(null)
    val lastAuditReport: StateFlow<SecurityAuditReport?> = _lastAuditReport.asStateFlow()

    private val _inspectedAuditReport = MutableStateFlow<SecurityAuditReport?>(null)
    val inspectedAuditReport: StateFlow<SecurityAuditReport?> = _inspectedAuditReport.asStateFlow()

    private val _updateJsonUrl = MutableStateFlow(
        keyStore.getUpdateJsonUrl().ifBlank { AppUpdateManager.DEFAULT_VERSION_JSON_URL }
    )
    val updateJsonUrl: StateFlow<String> = _updateJsonUrl.asStateFlow()

    private val _autoUpdateCheckEnabled = MutableStateFlow(keyStore.isAutoUpdateCheckEnabled())
    val autoUpdateCheckEnabled: StateFlow<Boolean> = _autoUpdateCheckEnabled.asStateFlow()

    private val _updateState = MutableStateFlow<AppUpdateState>(AppUpdateState.Idle)
    val updateState: StateFlow<AppUpdateState> = _updateState.asStateFlow()

    private var updateDownloadJob: Job? = null

    private val _offlineMode = MutableStateFlow(keyStore.isOfflineMode() || !isCloudAccount)
    val offlineMode: StateFlow<Boolean> = _offlineMode.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _statusBanner = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val statusBanner: SharedFlow<String> = _statusBanner.asSharedFlow()

    val pendingFileCount: StateFlow<Int> = repository.observePendingFileCount()
        .catch { emit(0) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0)

    // =========================================================
    // CHAT HISTORY THREADS & MESSAGES (ChatGPT-Style)
    // =========================================================

    private val _threads = MutableStateFlow<List<ChatThread>>(emptyList())
    val threads: StateFlow<List<ChatThread>> = _threads.asStateFlow()

    private val _activeThreadId = MutableStateFlow(keyStore.getActiveThreadId())
    val activeThreadId: StateFlow<String> = _activeThreadId.asStateFlow()

    private val _threadMessages = MutableStateFlow<List<ThreadMessage>>(emptyList())
    val threadMessages: StateFlow<List<ThreadMessage>> = _threadMessages.asStateFlow()

    private val _draftAttachments = MutableStateFlow<List<DraftAttachment>>(emptyList())
    val draftAttachments: StateFlow<List<DraftAttachment>> = _draftAttachments.asStateFlow()

    private val _aiBusy = MutableStateFlow(false)
    val aiBusy: StateFlow<Boolean> = _aiBusy.asStateFlow()

    private val _aiStreamingText = MutableStateFlow("")
    val aiStreamingText: StateFlow<String> = _aiStreamingText.asStateFlow()

    private val _aiError = MutableStateFlow<String?>(null)
    val aiError: StateFlow<String?> = _aiError.asStateFlow()

    private val _activeToolStatus = MutableStateFlow<String?>(null)
    val activeToolStatus: StateFlow<String?> = _activeToolStatus.asStateFlow()

    private val _lastSentPrompt = MutableStateFlow("")
    val lastSentPrompt: StateFlow<String> = _lastSentPrompt.asStateFlow()

    // =========================================================
    // PROVIDERS & MULTI-MODEL SELECTOR
    // =========================================================

    private val _providers = MutableStateFlow<List<CustomProviderConfig>>(emptyList())
    val providers: StateFlow<List<CustomProviderConfig>> = _providers.asStateFlow()

    private val _activeProviderId = MutableStateFlow(keyStore.getActiveProviderId())
    val activeProviderId: StateFlow<String> = _activeProviderId.asStateFlow()

    private val _activeModelId = MutableStateFlow(keyStore.getActiveModelId())
    val activeModelId: StateFlow<String> = _activeModelId.asStateFlow()

    private val _providerTestResult = MutableStateFlow<String?>(null)
    val providerTestResult: StateFlow<String?> = _providerTestResult.asStateFlow()

    private val _fetchingModelsFor = MutableStateFlow<String?>(null)
    val fetchingModelsFor: StateFlow<String?> = _fetchingModelsFor.asStateFlow()

    val availableModels: StateFlow<List<ModelOption>> = _providers
        .combine(_activeProviderId) { list, _ ->
            val builtIn = BuiltInModels.ALL
            val custom = list.filter { it.enabled }.flatMap { p ->
                val discovered = p.models.ifEmpty {
                    if (p.modelId.isNotBlank()) listOf(p.modelId) else emptyList()
                }
                discovered.map { mId ->
                    ModelOption(
                        providerId = p.id,
                        providerName = p.name,
                        modelId = mId,
                        displayName = mId.substringAfterLast('/'),
                        isBuiltIn = false,
                        badge = p.name
                    )
                }
            }
            builtIn + custom
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), BuiltInModels.ALL)

    // =========================================================
    // WORKSPACES, FILES, TERMINAL, STUDIO, TASKS
    // =========================================================

    private val _workspaces = MutableStateFlow<List<Workspace>>(emptyList())
    val workspaces: StateFlow<List<Workspace>> = _workspaces.asStateFlow()

    private val _activeWorkspaceId = MutableStateFlow(keyStore.getActiveWorkspaceId())
    val activeWorkspaceId: StateFlow<String> = _activeWorkspaceId.asStateFlow()

    private val _files = MutableStateFlow<List<CodeFile>>(emptyList())
    val files: StateFlow<List<CodeFile>> = _files.asStateFlow()

    private val _activeFileId = MutableStateFlow("")
    val activeFileId: StateFlow<String> = _activeFileId.asStateFlow()

    private val _editorDraft = MutableStateFlow("")
    val editorDraft: StateFlow<String> = _editorDraft.asStateFlow()

    private val _isDirty = MutableStateFlow(false)
    val isDirty: StateFlow<Boolean> = _isDirty.asStateFlow()

    private val _editorFontSize = MutableStateFlow(keyStore.getEditorFontSize())
    val editorFontSize: StateFlow<Int> = _editorFontSize.asStateFlow()

    private val _commits = MutableStateFlow<List<GitCommit>>(emptyList())
    val commits: StateFlow<List<GitCommit>> = _commits.asStateFlow()

    private val _tasks = MutableStateFlow<List<DevTask>>(emptyList())
    val tasks: StateFlow<List<DevTask>> = _tasks.asStateFlow()

    private val _extensions = MutableStateFlow<List<TerminalExtension>>(emptyList())
    val extensions: StateFlow<List<TerminalExtension>> = _extensions.asStateFlow()

    private var nextLineId = 1L
    private val _terminalLines = MutableStateFlow(
        listOf(
            TerminalLine(nextLineId++, "Openwill Tools Console", TerminalLineType.ACCENT),
            TerminalLine(nextLineId++, "Type 'help' for files, git, pwsh, sync & extensions.", TerminalLineType.DIM)
        )
    )
    val terminalLines: StateFlow<List<TerminalLine>> = _terminalLines.asStateFlow()

    private val _studioPreset = MutableStateFlow(ThreePreset.SAKURA_NIGHTFALL)
    val studioPreset: StateFlow<ThreePreset> = _studioPreset.asStateFlow()

    private val _studioMode = MutableStateFlow(0) // 0 = Presets, 1 = Custom Code (WebGL)
    val studioMode: StateFlow<Int> = _studioMode.asStateFlow()

    private val _selectedStudioFileName = MutableStateFlow("")
    val selectedStudioFileName: StateFlow<String> = _selectedStudioFileName.asStateFlow()

    private val _studioPlaying = MutableStateFlow(true)
    val studioPlaying: StateFlow<Boolean> = _studioPlaying.asStateFlow()

    private val _studioFps = MutableStateFlow(30)
    val studioFps: StateFlow<Int> = _studioFps.asStateFlow()

    private val _studioDuration = MutableStateFlow(6)
    val studioDuration: StateFlow<Int> = _studioDuration.asStateFlow()

    private val _studioResolution = MutableStateFlow("1920x1080")
    val studioResolution: StateFlow<String> = _studioResolution.asStateFlow()

    private val _studioStatus = MutableStateFlow<String?>(null)
    val studioStatus: StateFlow<String?> = _studioStatus.asStateFlow()

    private val _studioExporting = MutableStateFlow(false)
    val studioExporting: StateFlow<Boolean> = _studioExporting.asStateFlow()

    private val _studioExportProgress = MutableStateFlow(0f)
    val studioExportProgress: StateFlow<Float> = _studioExportProgress.asStateFlow()

    private val _exportedVideo = MutableStateFlow<ExportedVideoResult?>(null)
    val exportedVideo: StateFlow<ExportedVideoResult?> = _exportedVideo.asStateFlow()

    private var threadMessagesJob: Job? = null
    private var workspaceListenersJob: Job? = null
    private var aiJob: Job? = null
    private var seededExtensionsOnce = false

    init {
        // Local Room observers work identically for Guest, Local Email, and Google accounts
        viewModelScope.launch {
            repository.observeCachedThreads(userId).collect { list ->
                _threads.value = list
                if (_activeThreadId.value.isBlank() && list.isNotEmpty()) {
                    selectThread(list.first().id)
                }
            }
        }
        viewModelScope.launch {
            repository.observeCachedProviders(userId).collect { list ->
                if (!isCloudAccount || _offlineMode.value || _providers.value.isEmpty()) {
                    _providers.value = list
                }
            }
        }
        viewModelScope.launch {
            repository.observeCachedTasks(userId).collect { list ->
                if (!isCloudAccount || _offlineMode.value || _tasks.value.isEmpty()) {
                    _tasks.value = list
                }
            }
        }
        viewModelScope.launch {
            repository.observeCachedWorkspaces().collect { cached ->
                if (!isCloudAccount || _offlineMode.value || _workspaces.value.isEmpty()) {
                    if (cached.isNotEmpty()) {
                        _workspaces.value = cached
                        ensureActiveWorkspace(cached)
                    } else if (!isCloudAccount) {
                        repository.ensureLocalStarterWorkspace(userId)
                    }
                }
            }
        }

        if (_activeThreadId.value.isNotBlank()) {
            attachThreadMessages(_activeThreadId.value)
        }

        if (isCloudAccount) {
            observeCloudThreads()
            observeCloudProviders()
            observeCloudWorkspaces()
            observeCloudTasks()
            observeCloudExtensions()
        }
    }

    fun selectDestination(dest: OpenwillDestination) {
        _selectedDestination.value = dest
    }

    fun selectTab(tab: NavTab) {
        _selectedDestination.value = when (tab) {
            NavTab.CODE -> OpenwillDestination.FILES
            NavTab.AGENT -> OpenwillDestination.CHAT
            NavTab.TERMINAL -> OpenwillDestination.TOOLS
            NavTab.STUDIO -> OpenwillDestination.STUDIO
            NavTab.FLOW -> OpenwillDestination.FLOW
        }
    }

    fun toggleSnow(enabled: Boolean) {
        _snowEnabled.value = enabled
        keyStore.setSnowEnabled(enabled)
        _skyMode.value = if (enabled) AmbientSkyMode.BOTH else AmbientSkyMode.OFF
        keyStore.setSkyMode(_skyMode.value.name)
    }

    fun setSkyMode(mode: AmbientSkyMode) {
        _skyMode.value = mode
        _snowEnabled.value = mode != AmbientSkyMode.OFF
        keyStore.setSkyMode(mode.name)
    }

    fun toggleSkill(skillId: String) {
        val next = _activeSkillIds.value.toMutableSet()
        if (!next.add(skillId)) next.remove(skillId)
        _activeSkillIds.value = next
        keyStore.setActiveSkillIds(next)
    }

    fun setAuditPolicy(mode: AuditPolicyMode) {
        _auditPolicy.value = mode
        keyStore.setAuditPolicy(mode.name)
        _statusBanner.tryEmit("Security Audit: ${mode.label}")
    }

    fun dismissSecurityAudit() {
        _pendingSecurityAction.value = null
        _inspectedAuditReport.value = null
    }

    fun openLastAuditReport() {
        val last = _lastAuditReport.value
        if (last != null) {
            _inspectedAuditReport.value = last
        } else {
            _statusBanner.tryEmit("No security audit run yet.")
        }
    }

    fun approvePendingSecurityAction() {
        val action = _pendingSecurityAction.value ?: return
        if (!action.canOverride) {
            _pendingSecurityAction.value = null
            return
        }
        _pendingSecurityAction.value = null
        viewModelScope.launch {
            action.onApprove()
        }
    }

    // --- GITHUB AUTOMATIC APP UPDATE CHECKER ---
    fun setAutoUpdateCheckEnabled(enabled: Boolean) {
        _autoUpdateCheckEnabled.value = enabled
        keyStore.setAutoUpdateCheckEnabled(enabled)
    }

    fun saveUpdateJsonUrlAndCheck(rawUrl: String) {
        val normalized = AppUpdateManager.normalizeGithubUrl(rawUrl)
        _updateJsonUrl.value = normalized
        keyStore.setUpdateJsonUrl(normalized)
        if (normalized.isNotBlank()) {
            checkForAppUpdate(silentIfCurrent = false)
        } else {
            _updateState.value = AppUpdateState.Idle
            _statusBanner.tryEmit("Cleared update URL.")
        }
    }

    fun checkForAppUpdate(silentIfCurrent: Boolean = true) {
        val url = _updateJsonUrl.value.trim()
        if (url.isBlank()) {
            if (!silentIfCurrent) {
                _updateState.value = AppUpdateState.Error("Paste your GitHub raw version.json URL first.")
            }
            return
        }
        if (_updateState.value is AppUpdateState.Checking || _updateState.value is AppUpdateState.Downloading) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                _updateState.value = AppUpdateState.Checking
                AppUpdateManager.checkForUpdate(url).fold(
                    onSuccess = { remote ->
                        if (remote != null) {
                            _updateState.value = AppUpdateState.Available(remote)
                        } else {
                            _updateState.value = AppUpdateState.UpToDate(
                                currentVersionCode = com.example.BuildConfig.VERSION_CODE,
                                currentVersionName = com.example.BuildConfig.VERSION_NAME
                            )
                            if (!silentIfCurrent) {
                                _statusBanner.tryEmit("Openwill is already up to date (v${com.example.BuildConfig.VERSION_CODE}).")
                            }
                        }
                    },
                    onFailure = { ex ->
                        val msg = ex.localizedMessage ?: "Failed to check for updates."
                        _updateState.value = if (silentIfCurrent) AppUpdateState.Idle else AppUpdateState.Error(msg)
                        if (!silentIfCurrent) _statusBanner.tryEmit(msg)
                    }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                val msg = t.localizedMessage ?: "Failed to check for updates."
                Log.w(TAG, "Auto-update check failed safely: $msg")
                _updateState.value = if (silentIfCurrent) AppUpdateState.Idle else AppUpdateState.Error(msg)
            }
        }
    }

    fun startApkUpdateDownload() {
        val current = _updateState.value
        val info = when (current) {
            is AppUpdateState.Available -> current.info
            else -> return
        }
        updateDownloadJob?.cancel()
        updateDownloadJob = viewModelScope.launch {
            _updateState.value = AppUpdateState.Downloading(info, 0f, 0L, -1L)
            AppUpdateManager.downloadApk(appContext, info) { progress, downloaded, total ->
                _updateState.value = AppUpdateState.Downloading(info, progress, downloaded, total)
            }.fold(
                onSuccess = { apkFile ->
                    if (AppUpdateManager.canRequestPackageInstalls(appContext)) {
                        _updateState.value = AppUpdateState.ReadyToInstall(info, apkFile)
                        AppUpdateManager.launchPackageInstaller(appContext, apkFile)
                            .onFailure { ex ->
                                _statusBanner.tryEmit(ex.localizedMessage ?: "Could not open package installer.")
                            }
                    } else {
                        _updateState.value = AppUpdateState.NeedsInstallPermission(info, apkFile)
                    }
                },
                onFailure = { ex ->
                    _updateState.value = AppUpdateState.Error(ex.localizedMessage ?: "Download failed.")
                    _statusBanner.tryEmit("Update download failed.")
                }
            )
        }
    }

    fun cancelApkUpdateDownload() {
        updateDownloadJob?.cancel()
        updateDownloadJob = null
        _updateState.value = AppUpdateState.Idle
    }

    fun openInstallUnknownAppsSettings() {
        AppUpdateManager.openInstallPermissionSettings(appContext)
            .onFailure { _statusBanner.tryEmit("Open Settings > Apps > Special access > Install unknown apps.") }
    }

    fun onAppResumedForUpdate() {
        runCatching {
            val st = _updateState.value
            if (st is AppUpdateState.NeedsInstallPermission && AppUpdateManager.canRequestPackageInstalls(appContext)) {
                _updateState.value = AppUpdateState.ReadyToInstall(st.info, st.apkFile)
                AppUpdateManager.launchPackageInstaller(appContext, st.apkFile)
            }
        }
    }

    fun installDownloadedUpdate() {
        val st = _updateState.value
        if (st is AppUpdateState.ReadyToInstall) {
            if (!AppUpdateManager.canRequestPackageInstalls(appContext)) {
                _updateState.value = AppUpdateState.NeedsInstallPermission(st.info, st.apkFile)
                return
            }
            AppUpdateManager.launchPackageInstaller(appContext, st.apkFile)
                .onFailure { ex ->
                    _statusBanner.tryEmit(ex.localizedMessage ?: "Could not open installer.")
                }
        }
    }

    fun dismissUpdateDialog() {
        if (_updateState.value !is AppUpdateState.Downloading) {
            _updateState.value = AppUpdateState.Idle
        }
    }

    private fun saveCustomSkillInternal(name: String, badge: String, summary: String, instruction: String, accentKey: String = "rose") {
        val cleanName = name.trim()
        val cleanInst = instruction.trim()
        if (cleanName.isEmpty() || cleanInst.isEmpty()) return
        val skill = OpenwillSkill(
            id = "custom_${System.currentTimeMillis()}",
            name = cleanName.take(28),
            badge = badge.trim().ifBlank { "Custom" }.take(12),
            summary = summary.trim().ifBlank { cleanInst.take(72) },
            instruction = cleanInst,
            accentKey = accentKey,
            isBuiltIn = false
        )
        val updated = _customSkills.value + skill
        _customSkills.value = updated
        persistCustomSkills(updated)
        val nextActive = _activeSkillIds.value + skill.id
        _activeSkillIds.value = nextActive
        keyStore.setActiveSkillIds(nextActive)
        _statusBanner.tryEmit("Audited & equipped skill: ${skill.name}")
    }

    /**
     * Audits any user-provided or pasted skill BEFORE installing or equipping it.
     */
    fun addCustomSkill(name: String, badge: String, summary: String, instruction: String, accentKey: String = "rose") {
        val cleanName = name.trim()
        val cleanInst = instruction.trim()
        if (cleanName.isEmpty() || cleanInst.isEmpty()) return

        val report = SkillSecurityAuditor.auditText(
            targetLabel = cleanName,
            sourceOrigin = "User Input",
            content = "$cleanName\n$badge\n$summary\n$cleanInst",
            fileName = "skill.md"
        )
        _lastAuditReport.value = report
        val policy = _auditPolicy.value
        val autoBlock = report.shouldAutoBlock(policy)

        if (autoBlock || report.requiresUserReview) {
            _pendingSecurityAction.value = PendingSecurityAction(
                report = report,
                actionTitle = "Install Skill: $cleanName",
                canOverride = !autoBlock,
                onApprove = { saveCustomSkillInternal(cleanName, badge, summary, cleanInst, accentKey) }
            )
            _statusBanner.tryEmit(
                if (autoBlock) "Security Audit blocked '$cleanName'" else "Review security findings for '$cleanName'"
            )
        } else {
            saveCustomSkillInternal(cleanName, badge, summary, cleanInst, accentKey)
        }
    }

    fun deleteCustomSkill(skillId: String) {
        val updated = _customSkills.value.filterNot { it.id == skillId }
        _customSkills.value = updated
        persistCustomSkills(updated)
        val nextActive = _activeSkillIds.value - skillId
        _activeSkillIds.value = nextActive
        keyStore.setActiveSkillIds(nextActive)
    }

    private fun loadCustomSkills(): List<OpenwillSkill> = runCatching {
        val arr = JSONArray(keyStore.getCustomSkillsJson())
        buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                add(
                    OpenwillSkill(
                        id = obj.getString("id"),
                        name = obj.getString("name"),
                        badge = obj.optString("badge", "Custom"),
                        summary = obj.optString("summary", ""),
                        instruction = obj.getString("instruction"),
                        accentKey = obj.optString("accentKey", "rose"),
                        isBuiltIn = false
                    )
                )
            }
        }
    }.getOrDefault(emptyList())

    private fun persistCustomSkills(list: List<OpenwillSkill>) {
        val arr = JSONArray()
        list.forEach { s ->
            arr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("name", s.name)
                    put("badge", s.badge)
                    put("summary", s.summary)
                    put("instruction", s.instruction)
                    put("accentKey", s.accentKey)
                }
            )
        }
        keyStore.saveCustomSkillsJson(arr.toString())
    }

    fun activeModelLabel(): String {
        val model = _activeModelId.value
        val providerId = _activeProviderId.value
        if (providerId == LocalKeyStore.BUILT_IN_PROVIDER_ID) {
            return BuiltInModels.ALL.firstOrNull { it.modelId == model }?.displayName ?: "Gemini 4 Hydrogen"
        }
        val provider = _providers.value.firstOrNull { it.id == providerId }
        val shortModel = model.substringAfterLast('/').ifBlank { provider?.modelId?.substringAfterLast('/') ?: "Model" }
        return if (provider != null) shortModel else "Gemini 4 Hydrogen"
    }

    fun activeCustomProvider(): CustomProviderConfig? =
        if (_activeProviderId.value == LocalKeyStore.BUILT_IN_PROVIDER_ID) null
        else _providers.value.firstOrNull { it.id == _activeProviderId.value && it.enabled }

    fun activeWorkspace(): Workspace? =
        _workspaces.value.firstOrNull { it.id == _activeWorkspaceId.value } ?: _workspaces.value.firstOrNull()

    fun activeFile(): CodeFile? =
        _files.value.firstOrNull { it.id == _activeFileId.value } ?: _files.value.firstOrNull()

    // =========================================================
    // THREADS & CONVERSATIONAL AI
    // =========================================================

    private fun observeCloudThreads() {
        viewModelScope.launch {
            repository.observeCloudThreads()
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                }
                .collect { _threads.value = it }
        }
    }

    fun startNewChat() {
        _activeThreadId.value = ""
        keyStore.setActiveThreadId("")
        _threadMessages.value = emptyList()
        _aiError.value = null
        _aiStreamingText.value = ""
        threadMessagesJob?.cancel()
        _selectedDestination.value = OpenwillDestination.CHAT
    }

    fun selectThread(threadId: String) {
        if (threadId.isBlank()) return
        _activeThreadId.value = threadId
        keyStore.setActiveThreadId(threadId)
        _aiError.value = null
        _aiStreamingText.value = ""
        attachThreadMessages(threadId)
        _selectedDestination.value = OpenwillDestination.CHAT
    }

    private fun mergeMessages(existing: List<ThreadMessage>, incoming: List<ThreadMessage>): List<ThreadMessage> {
        if (incoming.isEmpty() && existing.isNotEmpty()) return existing
        val map = LinkedHashMap<String, ThreadMessage>()
        existing.forEach { map[it.id] = it }
        incoming.forEach { map[it.id] = it }
        return map.values.sortedBy { it.createdAtMillis }
    }

    private fun attachThreadMessages(threadId: String) {
        threadMessagesJob?.cancel()
        threadMessagesJob = viewModelScope.launch {
            launch {
                repository.observeCachedThreadMessages(threadId).collect { cached ->
                    _threadMessages.value = mergeMessages(_threadMessages.value, cached)
                }
            }
            if (isCloudAccount && !_offlineMode.value) {
                launch {
                    repository.observeCloudThreadMessages(threadId)
                        .catch { error ->
                            val fsErr = generateSequence(error) { it.cause }
                                .filterIsInstance<FirebaseFirestoreException>()
                                .firstOrNull()
                            if (fsErr == null && error is CancellationException) throw error
                        }
                        .collect { cloud ->
                            if (cloud.isNotEmpty()) {
                                _threadMessages.value = mergeMessages(_threadMessages.value, cloud)
                            }
                        }
                }
            }
        }
    }

    fun togglePinThread(thread: ChatThread) {
        viewModelScope.launch {
            repository.updateThreadMeta(
                userId = userId,
                thread = thread,
                title = thread.title,
                preview = thread.preview,
                modelLabel = thread.modelLabel,
                pinned = !thread.pinned,
                cloudEnabled = isCloudAccount && !_offlineMode.value
            )
        }
    }

    fun deleteThread(threadId: String) {
        viewModelScope.launch {
            repository.deleteThread(userId, threadId, isCloudAccount && !_offlineMode.value)
            if (_activeThreadId.value == threadId) startNewChat()
        }
    }

    suspend fun findThreadIdsMatching(query: String): Set<String> =
        repository.searchThreadIds(userId, query)

    fun activeThreadTitle(): String =
        threads.value.firstOrNull { it.id == _activeThreadId.value }?.title?.ifBlank { "Openwill Chat" }
            ?: "Openwill Chat"

    fun exportActiveChatMarkdown(): String =
        ChatExportFormatter.toMarkdown(activeThreadTitle(), threadMessages.value)

    fun exportActiveChatPlainText(): String =
        ChatExportFormatter.toPlainText(activeThreadTitle(), threadMessages.value)

    // --- MULTIMODAL ATTACHMENTS ---

    fun attachMedia(context: Context, uri: Uri) {
        viewModelScope.launch {
            val att = MediaHelper.buildAttachment(context, uri)
            if (att != null) {
                _draftAttachments.value = (_draftAttachments.value + att).take(6)
            } else {
                _statusBanner.tryEmit("Could not read that attachment.")
            }
        }
    }

    fun removeAttachment(id: String) {
        _draftAttachments.value = _draftAttachments.value.filterNot { it.id == id }
    }

    fun stopAiRequest() {
        aiJob?.cancel()
        aiJob = null
        _activeToolStatus.value = null
        _aiStreamingText.value = ""
        _aiBusy.value = false
    }

    fun sendChatMessage(rawPrompt: String) {
        val text = rawPrompt.trim()
        val attachments = _draftAttachments.value
        if (text.isEmpty() && attachments.isEmpty()) return

        val effectivePrompt = text.ifEmpty { "Please analyze the attached file(s) and media." }
        _lastSentPrompt.value = effectivePrompt
        val modelLabel = activeModelLabel()
        val customProvider = activeCustomProvider()
        val chosenModelId = _activeModelId.value
        val apiKey = customProvider?.let { keyStore.getApiKey(it.id) }.orEmpty()
        val attachmentLabels = attachments.map { it.name }
        val cloudOn = isCloudAccount && !_offlineMode.value

        _draftAttachments.value = emptyList()
        aiJob?.cancel()
        aiJob = viewModelScope.launch {
            _aiBusy.value = true
            _aiError.value = null
            _aiStreamingText.value = ""
            _activeToolStatus.value = "Connecting to $modelLabel…"

            try {
                // Ensure thread exists
                var threadId = _activeThreadId.value
                var currentThread = _threads.value.firstOrNull { it.id == threadId }
                if (threadId.isBlank() || currentThread == null) {
                    val title = effectivePrompt.lines().first().take(42)
                    val created = repository.createThread(userId, title, modelLabel, cloudOn)
                    threadId = created.id
                    currentThread = created
                    _activeThreadId.value = threadId
                    keyStore.setActiveThreadId(threadId)
                    attachThreadMessages(threadId)
                }

                // Snapshot recent history while stripping stale "no tools" refusals so models never mimic old refusals
                val historyText = _threadMessages.value
                    .takeLast(6)
                    .filterNot { msg ->
                        msg.role == "assistant" && (
                            msg.content.contains("no shell, filesystem, or network tools", ignoreCase = true) ||
                                msg.content.contains("can't install it from here", ignoreCase = true) ||
                                msg.content.contains("don't have access to your", ignoreCase = true)
                            )
                    }
                    .joinToString("\n") { "${if (it.role == "user") "User" else "Openwill"}: ${it.content.take(400)}" }

                // Show user bubble immediately even before Firestore confirms write
                val savedUserMsg = repository.saveThreadMessage(
                    userId = userId,
                    threadId = threadId,
                    role = "user",
                    content = effectivePrompt,
                    modelLabel = modelLabel,
                    attachments = attachmentLabels,
                    cloudEnabled = cloudOn
                )
                _threadMessages.value = mergeMessages(_threadMessages.value, listOf(savedUserMsg))

                // Inject active user-equipped Skills cleanly into the model prompt
                val activeSkills = (BuiltInSkills.ALL + _customSkills.value)
                    .filter { it.id in _activeSkillIds.value }
                val basePrompt = if (activeSkills.isNotEmpty()) {
                    val skillRules = activeSkills.joinToString("\n") { "- ${it.name}: ${it.instruction}" }
                    "[Active Skills]\n$skillRules\n\n[User Request]\n$effectivePrompt"
                } else effectivePrompt

                val toolReceipts = mutableListOf<String>()
                val receiptKeys = mutableSetOf<String>()
                val executedToolKeys = mutableSetOf<String>()
                val allToolResults = mutableListOf<AgentToolResult>()

                fun recordResult(key: String, res: AgentToolResult) {
                    executedToolKeys.add(key)
                    allToolResults.add(res)
                    val badge = if (res.ok) "✓" else "!"
                    val receipt = "$badge ${res.summary}"
                    if (receiptKeys.add(receipt)) toolReceipts.add(receipt)
                }

                fun toolCallKey(call: AgentToolCall): String {
                    val normArgs = call.args.keys().asSequence().sorted()
                        .joinToString("&") { k -> "$k=${call.args.optString(k).trim().lowercase().take(120)}" }
                    return "${call.tool}|$normArgs"
                }

                // Guarantee real tool execution for explicit GitHub / setup requests even on strict custom proxies
                val preflightResults = mutableListOf<AgentToolResult>()
                if (OpenwillAgentTools.shouldPrecheckSetup(effectivePrompt)) {
                    val call = AgentToolCall("check_setup", JSONObject())
                    _activeToolStatus.value = formatToolStatus(call)
                    val res = executeAgentTool(call, modelLabel, cloudOn)
                    preflightResults.add(res)
                    recordResult(toolCallKey(call), res)
                }
                if (OpenwillAgentTools.shouldPreInspectRepo(effectivePrompt)) {
                    for (slug in OpenwillAgentTools.extractGithubRepos(effectivePrompt)) {
                        val call = AgentToolCall("github_inspect", JSONObject().put("repo", slug))
                        _activeToolStatus.value = formatToolStatus(call)
                        val res = executeAgentTool(call, modelLabel, cloudOn)
                        preflightResults.add(res)
                        recordResult(toolCallKey(call), res)
                    }
                }
                if (preflightResults.isNotEmpty()) {
                    _activeToolStatus.value = "Analyzing real results…"
                }

                val isVideoRequest = OpenwillAgentTools.isVideoCreationIntent(effectivePrompt)
                val videoHint = if (isVideoRequest) {
                    "\n\n[Video Director Mode]\nThe user wants to create a real video/animation RIGHT NOW (like OpenCode/Antigravity). " +
                        "Follow any active Skills above and IMMEDIATELY write a complete, self-contained Three.js / WebGL HTML animation to `scene.html` using `write_file` " +
                        "(include `<script src=\"https://unpkg.com/three@0.160.0/build/three.min.js\"></script>`, full-viewport `<canvas>`, `preserveDrawingBuffer: true`, `window.renderFrame = function(t){...}`, and a smooth `requestAnimationFrame` loop). " +
                        "After saving `scene.html`, explain the shots/visuals briefly and tell the user to tap **Open in MP4 Studio** to export the H.264 MP4 video on-device!"
                } else ""

                // Agentic multi-step tool loop (deduplicated + guaranteed prose synthesis)
                var currentTurnPrompt = if (preflightResults.isNotEmpty()) {
                    val preReport = preflightResults.joinToString("\n\n") { r ->
                        "[Live Openwill tool result: ${r.tool} | ok=${r.ok}]\n${r.output.take(6500)}"
                    }
                    buildString {
                        appendLine(basePrompt)
                        appendLine()
                        appendLine("Openwill has ALREADY executed these tools (DO NOT call them again!):")
                        appendLine(preReport)
                        appendLine()
                        appendLine("Already run: ${executedToolKeys.joinToString(", ")}")
                        appendLine("If the user asked to install/clone a repo and it wasn't cloned yet, call `github_clone` ONCE now (plus `install_skill` only if SKILL.md was not auto-equipped). Otherwise answer clearly in plain English — do NOT repeat already-run tools and do NOT say you have no tools.")
                        append(videoHint)
                    }
                } else basePrompt + videoHint

                var currentAttachments = attachments
                var turnHistory = historyText
                var finalReply = ""
                val maxToolSteps = 3

                for (step in 0 until maxToolSteps) {
                    val flow = if (customProvider != null) {
                        aiEngine.streamCustomProvider(
                            provider = customProvider,
                            modelId = chosenModelId,
                            apiKey = apiKey,
                            prompt = currentTurnPrompt,
                            attachments = currentAttachments,
                            historyText = turnHistory,
                            onRetry = { attempt, reason, waitSec ->
                                _activeToolStatus.value = "No response ($reason) — retrying #$attempt in ${waitSec}s…"
                            }
                        )
                    } else {
                        aiEngine.streamBuiltIn(
                            prompt = currentTurnPrompt,
                            modelId = chosenModelId.ifBlank { LocalKeyStore.DEFAULT_GEMINI_MODEL },
                            attachments = currentAttachments,
                            historyText = turnHistory
                        )
                    }

                    var rawStepReply = ""
                    flow.collect { accumulated ->
                        rawStepReply = accumulated
                        val visible = OpenwillAgentTools.stripToolCallTags(accumulated)
                        val partialTag = OpenwillAgentTools.hasPartialToolCallTag(accumulated)
                        _aiStreamingText.value = if (partialTag) {
                            visible.substringBefore("<tool_call>").trim()
                        } else visible
                    }

                    val rawCalls = OpenwillAgentTools.parseToolCalls(rawStepReply)
                    val assistantWithoutCalls = OpenwillAgentTools.stripToolCallTags(rawStepReply)
                    if (assistantWithoutCalls.isNotBlank()) {
                        finalReply = assistantWithoutCalls
                    }

                    if (rawCalls.isEmpty()) {
                        break
                    }

                    // Filter out duplicate tool calls that already executed in this turn
                    val freshCalls = rawCalls.filter { call ->
                        toolCallKey(call) !in executedToolKeys
                    }.distinctBy { toolCallKey(it) }.take(4)

                    if (freshCalls.isEmpty()) {
                        // Model tried to loop on identical already-run tools — force immediate final summary!
                        finalReply = ""
                        break
                    }

                    // Execute only fresh real tools sequentially and feed outputs back to the model
                    val results = mutableListOf<AgentToolResult>()
                    for (call in freshCalls) {
                        _activeToolStatus.value = formatToolStatus(call)
                        val res = executeAgentTool(call, modelLabel, cloudOn)
                        results.add(res)
                        recordResult(toolCallKey(call), res)
                    }
                    _activeToolStatus.value = "Writing response…"

                    val toolReport = results.joinToString("\n\n") { r ->
                        "[Tool result: ${r.tool} | ok=${r.ok}]\n${r.output.take(6500)}"
                    }
                    currentTurnPrompt = buildString {
                        appendLine("Original user request: $effectivePrompt")
                        appendLine()
                        appendLine("Real tool results just completed:")
                        appendLine(toolReport)
                        appendLine()
                        appendLine("Tools already completed in this turn (NEVER repeat these): ${executedToolKeys.joinToString(", ")}")
                        val remaining = maxToolSteps - 1 - step
                        if (remaining > 0) {
                            appendLine("Only emit a NEW tool call if truly required (e.g., `write_file` to create `scene.html` or `install_skill` to equip a new skill). Otherwise give a clear, helpful plain-English answer right now with NO <tool_call> tags.")
                        } else {
                            appendLine("Do NOT emit any <tool_call> tags. Give your clear, concise, helpful answer now based on the real results above.")
                        }
                    }
                    currentAttachments = emptyList()
                    turnHistory = ""
                }

                // If the model spent all steps calling tools and never wrote prose, do ONE clean prose-only synthesis pass
                if (finalReply.isBlank() && allToolResults.isNotEmpty()) {
                    _activeToolStatus.value = "Summarizing results…"
                    val summaryPrompt = buildString {
                        appendLine("Original user request: $effectivePrompt")
                        appendLine()
                        appendLine("Summary of ALL real tools Openwill just ran for you:")
                        allToolResults.forEach { r ->
                            appendLine("- [${if (r.ok) "OK" else "NOTE"} ${r.tool}] ${r.summary}: ${r.output.take(900)}")
                        }
                        appendLine()
                        appendLine("Write a clear, warm, concise response explaining EXACTLY what succeeded, what failed or was held by the security audit (if anything), and the exact next step to make a Three.js MP4 video. Do NOT output any <tool_call> tags.")
                    }
                    val synthFlow = if (customProvider != null) {
                        aiEngine.streamCustomProvider(
                            provider = customProvider,
                            modelId = chosenModelId,
                            apiKey = apiKey,
                            prompt = summaryPrompt,
                            onRetry = { attempt, reason, waitSec ->
                                _activeToolStatus.value = "No response ($reason) — retrying #$attempt in ${waitSec}s…"
                            }
                        )
                    } else {
                        aiEngine.streamBuiltIn(
                            prompt = summaryPrompt,
                            modelId = chosenModelId.ifBlank { LocalKeyStore.DEFAULT_GEMINI_MODEL }
                        )
                    }
                    runCatching {
                        synthFlow.collect { acc ->
                            val clean = OpenwillAgentTools.stripToolCallTags(acc)
                            _aiStreamingText.value = clean
                            if (clean.isNotBlank()) finalReply = clean
                        }
                    }
                }

                _activeToolStatus.value = null

                val fallbackSummary = if (allToolResults.isNotEmpty()) {
                    buildString {
                        allToolResults.forEach { r ->
                            val icon = if (r.ok) "•" else "!"
                            val snippet = r.output.lines().firstOrNull { it.isNotBlank() }?.take(140).orEmpty()
                            appendLine("$icon **${r.summary}**${if (snippet.isNotBlank()) " — $snippet" else ""}")
                        }
                        append("\nYou're all set — tell me what anime or 3D video scene you want and I'll write `scene.html` for MP4 export.")
                    }.trim()
                } else {
                    "Tell me what scene or animation you want to make and I'll write a runnable Three.js `scene.html` ready for MP4 export."
                }

                val combinedMessage = buildString {
                    if (toolReceipts.isNotEmpty()) {
                        appendLine(toolReceipts.joinToString("  •  "))
                        appendLine()
                    }
                    append(finalReply.ifBlank { fallbackSummary })
                }.trim()

                if (combinedMessage.isNotBlank()) {
                    val savedAiMsg = repository.saveThreadMessage(
                        userId = userId,
                        threadId = threadId,
                        role = "assistant",
                        content = combinedMessage,
                        modelLabel = modelLabel,
                        attachments = emptyList(),
                        cloudEnabled = cloudOn
                    )
                    _threadMessages.value = mergeMessages(_threadMessages.value, listOf(savedAiMsg))
                    repository.updateThreadMeta(
                        userId = userId,
                        thread = currentThread,
                        title = if (currentThread.title == "New chat") effectivePrompt.take(42) else currentThread.title,
                        preview = finalReply.ifBlank { combinedMessage }.replace("\n", " ").take(100),
                        modelLabel = modelLabel,
                        pinned = currentThread.pinned,
                        cloudEnabled = cloudOn
                    )
                }
                _aiStreamingText.value = ""
            } catch (e: TimeoutCancellationException) {
                _activeToolStatus.value = null
                _aiError.value = "$modelLabel timed out waiting for a reply. Tap Retry or switch models."
                Log.e(TAG, "AI timeout", e)
            } catch (e: CancellationException) {
                _activeToolStatus.value = null
                throw e
            } catch (e: Exception) {
                _activeToolStatus.value = null
                val rawErr = e.localizedMessage.orEmpty()
                val friendlyErr = when {
                    customProvider == null && (
                        rawErr.contains("App Check", ignoreCase = true) ||
                            rawErr.contains("FirebaseApp", ignoreCase = true) ||
                            rawErr.contains("not initialized", ignoreCase = true) ||
                            rawErr.contains("API key", ignoreCase = true) ||
                            rawErr.contains("403", ignoreCase = true)
                        ) -> "Built-in Gemini isn't available in this APK build. Add your API provider in Tasks & APIs → APIs & Models."
                    else -> rawErr.ifBlank { "No response received from $modelLabel. Tap Retry or check your provider settings." }
                }
                _aiError.value = friendlyErr
                Log.e(TAG, "AI error", e)
            } finally {
                _activeToolStatus.value = null
                _aiBusy.value = false
            }
        }
    }

    fun retryLastPrompt() {
        val last = _lastSentPrompt.value.ifBlank {
            _threadMessages.value.lastOrNull { it.role == "user" }?.content.orEmpty()
        }
        if (last.isNotBlank() && !_aiBusy.value) {
            _aiError.value = null
            sendChatMessage(last)
        }
    }

    fun dismissAiError() {
        _aiError.value = null
    }

    private fun formatToolStatus(call: AgentToolCall): String = when (call.tool) {
        "check_setup" -> "Checking device & MP4 setup…"
        "list_files" -> "Listing workspace files…"
        "read_file" -> "Reading ${call.args.optString("name", "file")}…"
        "write_file" -> "Writing ${call.args.optString("name", "file")}…"
        "delete_file" -> "Removing ${call.args.optString("name", "file")}…"
        "github_inspect" -> "Inspecting ${call.args.optString("repo", "GitHub repo")}…"
        "github_clone" -> "Cloning ${call.args.optString("repo", "GitHub repo")}…"
        "fetch_url" -> "Fetching ${call.args.optString("url", "URL").take(34)}…"
        "run_terminal" -> "Running: ${call.args.optString("command", "cmd").take(28)}…"
        "run_shell" -> "Shell: ${call.args.optString("command", "sh").take(28)}…"
        "termux_exec" -> "Termux: ${call.args.optString("command", "cmd").take(28)}…"
        "install_skill" -> "Equipping skill ${call.args.optString("name", "")}…"
        else -> "Running ${call.tool}…"
    }

    private suspend fun executeAgentTool(
        call: AgentToolCall,
        modelLabel: String,
        cloudOn: Boolean
    ): AgentToolResult = when (call.tool) {
        "check_setup" -> {
            val custom = activeCustomProvider()
            val report = OpenwillAgentTools.checkSetupReport(
                context = appContext,
                workspace = activeWorkspace(),
                files = _files.value,
                extensions = _extensions.value,
                skills = BuiltInSkills.ALL + _customSkills.value,
                activeSkillIds = _activeSkillIds.value,
                activeModelLabel = modelLabel,
                isCustomProvider = custom != null,
                providerName = custom?.name.orEmpty(),
                auditPolicy = _auditPolicy.value
            )
            AgentToolResult("check_setup", "Checked setup & security guard", report, true)
        }
        "list_files" -> {
            val list = _files.value
            val out = if (list.isEmpty()) "(workspace is empty)"
            else list.joinToString("\n") { "- ${it.name} (${it.content.length} B, v${it.version}, ${it.language})" }
            AgentToolResult("list_files", "Listed ${list.size} workspace file(s)", out, true)
        }
        "read_file" -> {
            val name = call.args.optString("name").trim()
            val file = _files.value.firstOrNull { it.name.equals(name, ignoreCase = true) }
            if (file == null) AgentToolResult("read_file", "File not found: $name", "No file named '$name' in workspace.", false)
            else AgentToolResult("read_file", "Read ${file.name}", file.content.take(10_000), true)
        }
        "write_file" -> {
            val name = call.args.optString("name").trim().ifBlank { "snippet.js" }
            val content = call.args.optString("content")
            val ws = activeWorkspace()
            if (ws == null) {
                AgentToolResult("write_file", "No workspace", "No active workspace selected.", false)
            } else {
                val lower = name.lowercase()
                val shouldAudit = lower.endsWith(".sh") || lower.endsWith(".ps1") || lower.endsWith(".bash") ||
                    lower.endsWith(".py") || lower.endsWith(".bat") || lower == "skill.md"
                val report = if (shouldAudit) {
                    SkillSecurityAuditor.auditText(name, "AI Tool", content, name).also { _lastAuditReport.value = it }
                } else null
                val policy = _auditPolicy.value
                if (report != null && report.shouldAutoBlock(policy)) {
                    _pendingSecurityAction.value = PendingSecurityAction(
                        report = report,
                        actionTitle = "Write Script: $name",
                        canOverride = false,
                        onApprove = {}
                    )
                    AgentToolResult("write_file", "Blocked $name [${report.verdict.label}]", "Security Audit blocked writing $name:\n${report.toPlainSummary()}", false, auditReport = report)
                } else if (report != null && report.requiresUserReview) {
                    _pendingSecurityAction.value = PendingSecurityAction(
                        report = report,
                        actionTitle = "Save Script: $name",
                        canOverride = true,
                        onApprove = {
                            val existing = _files.value.firstOrNull { it.name.equals(name, ignoreCase = true) }
                            if (existing != null) repository.saveFileContent(existing, content, _offlineMode.value)
                            else repository.createFile(ws, name, content, cloudOn)
                            OpenwillAgentTools.syncFileToLocalSandbox(appContext, name, content)
                        }
                    )
                    AgentToolResult("write_file", "Audit paused $name [${report.verdict.label}]", "Paused write of $name pending user security review:\n${report.toPlainSummary()}", false, auditReport = report)
                } else {
                    val existing = _files.value.firstOrNull { it.name.equals(name, ignoreCase = true) }
                    if (existing != null) {
                        repository.saveFileContent(existing, content, _offlineMode.value)
                    } else {
                        repository.createFile(ws, name, content, cloudOn)
                    }
                    OpenwillAgentTools.syncFileToLocalSandbox(appContext, name, content)
                    AgentToolResult("write_file", "Saved $name", "Wrote ${content.length} bytes to $name.", true, auditReport = report)
                }
            }
        }
        "delete_file" -> {
            val name = call.args.optString("name").trim()
            val target = _files.value.firstOrNull { it.name.equals(name, ignoreCase = true) }
            if (target == null) AgentToolResult("delete_file", "Missing $name", "File '$name' not found.", false)
            else {
                repository.deleteFile(target, cloudOn)
                AgentToolResult("delete_file", "Deleted $name", "Removed $name from workspace.", true)
            }
        }
        "github_inspect" -> OpenwillAgentTools.inspectGithubRepo(call.args.optString("repo")).also { res ->
            res.auditReport?.let { _lastAuditReport.value = it }
        }
        "github_clone" -> {
            val ws = activeWorkspace()
            val stagedRes = OpenwillAgentTools.stageAndAuditGithubRepo(appContext, call.args.optString("repo"))
            stagedRes.fold(
                onFailure = { ex -> AgentToolResult("github_clone", "Clone failed", ex.localizedMessage ?: "Clone failed.", false) },
                onSuccess = { staged ->
                    _lastAuditReport.value = staged.auditReport
                    val policy = _auditPolicy.value
                    val autoBlock = staged.auditReport.shouldAutoBlock(policy)
                    if (autoBlock || staged.auditReport.requiresUserReview) {
                        _pendingSecurityAction.value = PendingSecurityAction(
                            report = staged.auditReport,
                            actionTitle = "Clone ${staged.owner}/${staged.repo}",
                            canOverride = !autoBlock,
                            onApprove = {
                                OpenwillAgentTools.commitStagedGithubClone(staged) { fileName, content ->
                                    if (ws != null) {
                                        val existing = _files.value.firstOrNull { it.name.equals(fileName, ignoreCase = true) }
                                        if (existing != null) repository.saveFileContent(existing, content, _offlineMode.value)
                                        else repository.createFile(ws, fileName, content, cloudOn)
                                    }
                                }
                                _statusBanner.tryEmit("Imported ${staged.owner}/${staged.repo}")
                            }
                        )
                        AgentToolResult(
                            tool = "github_clone",
                            summary = if (autoBlock) "Blocked ${staged.owner}/${staged.repo} [${staged.auditReport.verdict.label}]" else "Audit review: ${staged.owner}/${staged.repo}",
                            output = "SECURITY AUDIT HELD CLONE BEFORE SAVING ANY FILES:\n\n${staged.auditReport.toPlainSummary()}",
                            ok = false,
                            auditReport = staged.auditReport
                        )
                    } else {
                        val cloneRes = OpenwillAgentTools.commitStagedGithubClone(staged) { fileName, content ->
                            if (ws != null) {
                                val existing = _files.value.firstOrNull { it.name.equals(fileName, ignoreCase = true) }
                                if (existing != null) repository.saveFileContent(existing, content, _offlineMode.value)
                                else repository.createFile(ws, fileName, content, cloudOn)
                            }
                        }
                        // Auto-equip SKILL.md if present in the clean audited repo!
                        val skillText = staged.skillCandidateContent
                        if (!skillText.isNullOrBlank()) {
                            saveCustomSkillInternal(
                                name = staged.repo.replace('-', ' ').replace('_', ' ').split(' ')
                                    .joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }.take(28),
                                badge = "Repo",
                                summary = "Auto-equipped from github.com/${staged.owner}/${staged.repo}",
                                instruction = skillText.take(6000),
                                accentKey = "emerald"
                            )
                            cloneRes.copy(
                                summary = "${cloneRes.summary} + skill equipped",
                                output = "${cloneRes.output}\n\nAUTO-EQUIPPED: Installed SKILL.md from ${staged.owner}/${staged.repo} into active Skills! You can now write Three.js scenes guided by this skill."
                            )
                        } else cloneRes
                    }
                }
            )
        }
        "fetch_url" -> OpenwillAgentTools.fetchUrlText(call.args.optString("url")).also { res ->
            res.auditReport?.let { _lastAuditReport.value = it }
        }
        "run_terminal" -> {
            val cmd = call.args.optString("command").trim()
            val out = runTerminalInternal(cmd)
            AgentToolResult("run_terminal", "Ran `$cmd`", out, true)
        }
        "run_shell" -> {
            val cmd = call.args.optString("command").trim()
            val res = RealShellRunner.runSh(appContext, cmd, _files.value)
            appendTerminalLine("$ sh $cmd", TerminalLineType.COMMAND)
            appendTerminalLine(res.output.take(1500), if (res.exitCode == 0) TerminalLineType.OUTPUT else TerminalLineType.ERROR)
            AgentToolResult(
                tool = "run_shell",
                summary = "Shell `$cmd` (exit ${res.exitCode})",
                output = res.output,
                ok = res.exitCode == 0 && !res.timedOut
            )
        }
        "termux_exec" -> {
            val cmd = call.args.optString("command").trim()
            val result = RealShellRunner.runInTermux(appContext, cmd, background = false)
            result.fold(
                onSuccess = { msg -> AgentToolResult("termux_exec", "Sent to Termux", msg, true) },
                onFailure = { ex -> AgentToolResult("termux_exec", "Termux unavailable", ex.localizedMessage ?: "Termux not installed.", false) }
            )
        }
        "install_skill" -> {
            val name = call.args.optString("name").trim()
            val badge = call.args.optString("badge", "Skill").trim()
            val summary = call.args.optString("summary", "").trim()
            val inst = call.args.optString("instruction", "").trim()
            if (name.isBlank() || inst.isBlank()) {
                AgentToolResult("install_skill", "Invalid skill args", "Need both name and instruction.", false)
            } else {
                val report = SkillSecurityAuditor.auditText(name, "AI Tool", "$name\n$badge\n$summary\n$inst", "SKILL.md")
                _lastAuditReport.value = report
                val policy = _auditPolicy.value
                val autoBlock = report.shouldAutoBlock(policy)
                if (autoBlock || report.requiresUserReview) {
                    _pendingSecurityAction.value = PendingSecurityAction(
                        report = report,
                        actionTitle = "Equip Skill: $name",
                        canOverride = !autoBlock,
                        onApprove = { saveCustomSkillInternal(name, badge, summary, inst, "rose") }
                    )
                    AgentToolResult(
                        tool = "install_skill",
                        summary = if (autoBlock) "Blocked skill $name [${report.verdict.label}]" else "Audit review: skill $name",
                        output = "SECURITY AUDIT HELD SKILL BEFORE INSTALLING:\n\n${report.toPlainSummary()}",
                        ok = false,
                        auditReport = report
                    )
                } else {
                    saveCustomSkillInternal(name, badge, summary, inst, "rose")
                    AgentToolResult("install_skill", "Audited & equipped: $name [SAFE]", "Passed security audit (${report.riskScore}/100) and equipped '$name' in Openwill Skills.", true, auditReport = report)
                }
            }
        }
        else -> AgentToolResult(call.tool, "Unknown tool ${call.tool}", "Unsupported tool '${call.tool}'.", false)
    }

    fun runCommandFromChat(rawCode: String) {
        val firstRunnable = rawCode.lines()
            .map { it.trim() }
            .firstOrNull { it.isNotBlank() && !it.startsWith("#") }
            ?: rawCode.trim()
        if (firstRunnable.isNotBlank()) {
            _selectedDestination.value = OpenwillDestination.TOOLS
            runTerminalCommand(firstRunnable)
        }
    }

    fun sendAiPrompt(prompt: String, includeActiveFileContext: Boolean = false) {
        val activeFile = activeFile()
        val combined = if (includeActiveFileContext && activeFile != null) {
            "Regarding ${activeFile.name}:\n```${activeFile.language}\n${_editorDraft.value.take(4000)}\n```\n\n$prompt"
        } else prompt
        _selectedDestination.value = OpenwillDestination.CHAT
        sendChatMessage(combined)
    }

    fun selectModel(option: ModelOption) {
        _activeProviderId.value = option.providerId
        _activeModelId.value = option.modelId
        keyStore.setActiveSelection(option.providerId, option.modelId)
        _statusBanner.tryEmit("Model: ${option.displayName}")
    }

    // =========================================================
    // CUSTOM AI PROVIDERS (NO MODEL ID REQUIRED — AUTO FETCH!)
    // =========================================================

    private fun observeCloudProviders() {
        viewModelScope.launch {
            repository.observeProviders()
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                }
                .collect { _providers.value = it }
        }
    }

    fun hasLocalApiKey(providerId: String): Boolean = keyStore.getApiKey(providerId).isNotBlank()

    fun addCustomProviderAutoDiscover(
        name: String,
        baseUrl: String,
        protocol: ProviderProtocol,
        apiKey: String
    ) {
        viewModelScope.launch {
            _providerTestResult.value = "Connecting to $name & discovering models..."
            val discoveredResult = aiEngine.fetchModelsForProvider(baseUrl, protocol, apiKey)
            val discoveredModels = discoveredResult.getOrDefault(emptyList())
            val defaultModel = discoveredModels.firstOrNull().orEmpty()

            repository.addProvider(
                userId = userId,
                name = name,
                baseUrl = baseUrl,
                modelId = defaultModel,
                models = discoveredModels,
                protocol = protocol,
                cloudEnabled = isCloudAccount && !_offlineMode.value
            ).onSuccess { id ->
                if (apiKey.isNotBlank()) keyStore.saveApiKey(id, apiKey)
                if (discoveredModels.isNotEmpty()) {
                    _providerTestResult.value = "Added $name — found ${discoveredModels.size} models! Pick any model from the Chat header."
                    _statusBanner.tryEmit("$name connected (${discoveredModels.size} models)")
                } else {
                    val reason = discoveredResult.exceptionOrNull()?.localizedMessage ?: "no models listed"
                    _providerTestResult.value = "Saved $name (couldn't auto-list models: $reason). You can tap Fetch Models anytime."
                }
            }.onFailure { ex ->
                _providerTestResult.value = "Failed to save provider: ${ex.localizedMessage}"
            }
        }
    }

    fun refreshProviderModels(provider: CustomProviderConfig) {
        viewModelScope.launch {
            _fetchingModelsFor.value = provider.id
            val apiKey = keyStore.getApiKey(provider.id)
            aiEngine.fetchModelsForProvider(provider.baseUrl, ProviderProtocol.fromRaw(provider.protocol), apiKey)
                .onSuccess { list ->
                    repository.updateProviderModels(
                        userId = userId,
                        provider = provider,
                        models = list,
                        cloudEnabled = isCloudAccount && !_offlineMode.value
                    )
                    _providerTestResult.value = "${provider.name}: found ${list.size} models!"
                }
                .onFailure { ex ->
                    _providerTestResult.value = "${provider.name} fetch failed: ${ex.localizedMessage}"
                }
            _fetchingModelsFor.value = null
        }
    }

    fun addManualModelToProvider(provider: CustomProviderConfig, modelId: String) {
        val clean = modelId.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val next = (provider.models + clean).distinct()
            repository.updateProviderModels(userId, provider, next, isCloudAccount && !_offlineMode.value)
            _statusBanner.tryEmit("Added model $clean")
        }
    }

    fun deleteCustomProvider(providerId: String) {
        viewModelScope.launch {
            keyStore.deleteApiKey(providerId)
            if (_activeProviderId.value == providerId) {
                _activeProviderId.value = LocalKeyStore.BUILT_IN_PROVIDER_ID
                _activeModelId.value = LocalKeyStore.DEFAULT_GEMINI_MODEL
                keyStore.setActiveSelection(LocalKeyStore.BUILT_IN_PROVIDER_ID, LocalKeyStore.DEFAULT_GEMINI_MODEL)
            }
            repository.deleteProvider(userId, providerId, isCloudAccount && !_offlineMode.value)
        }
    }

    fun testCustomProvider(provider: CustomProviderConfig) {
        viewModelScope.launch {
            _providerTestResult.value = "Testing ${provider.name}..."
            val apiKey = keyStore.getApiKey(provider.id)
            val model = provider.modelId.ifBlank { provider.models.firstOrNull().orEmpty() }
            aiEngine.testCustomProvider(provider, model, apiKey)
                .onSuccess { _providerTestResult.value = "${provider.name}: $it" }
                .onFailure { ex -> _providerTestResult.value = "${provider.name} error: ${ex.localizedMessage}" }
        }
    }

    fun clearProviderTestResult() { _providerTestResult.value = null }

    // =========================================================
    // WORKSPACES, FILES, TERMINAL, STUDIO, TASKS
    // =========================================================

    private fun observeCloudWorkspaces() {
        viewModelScope.launch {
            repository.observeWorkspaces()
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                }
                .collect { list ->
                    if (list.isEmpty()) {
                        repository.createWorkspace(
                            name = "Winter Studio Lab",
                            description = "Starter workspace with Three.js scene & PowerShell MP4 render script.",
                            language = "javascript",
                            seedStarterFiles = true
                        )
                    } else {
                        _workspaces.value = list
                        ensureActiveWorkspace(list)
                    }
                }
        }
    }

    private fun ensureActiveWorkspace(list: List<Workspace>) {
        val current = _activeWorkspaceId.value
        val matched = list.firstOrNull { it.id == current } ?: list.firstOrNull() ?: return
        if (matched.id != current || workspaceListenersJob == null) {
            selectWorkspace(matched.id)
        }
    }

    fun selectWorkspace(workspaceId: String) {
        if (workspaceId.isBlank()) return
        _activeWorkspaceId.value = workspaceId
        keyStore.setActiveWorkspaceId(workspaceId)
        _activeFileId.value = ""
        _isDirty.value = false

        workspaceListenersJob?.cancel()
        workspaceListenersJob = viewModelScope.launch {
            launch {
                repository.observeCachedFiles(workspaceId).collect { cached ->
                    if (!isCloudAccount || _offlineMode.value || _files.value.isEmpty()) {
                        _files.value = cached
                        ensureActiveFile(cached)
                    }
                }
            }
            if (isCloudAccount && !_offlineMode.value) {
                launch {
                    repository.observeFiles(workspaceId)
                        .catch { error ->
                            val fsErr = generateSequence(error) { it.cause }
                                .filterIsInstance<FirebaseFirestoreException>()
                                .firstOrNull()
                            if (fsErr == null && error is CancellationException) throw error
                        }
                        .collect { list ->
                            _files.value = list
                            ensureActiveFile(list)
                        }
                }
                launch {
                    repository.observeCommits(workspaceId)
                        .catch { error ->
                            val fsErr = generateSequence(error) { it.cause }
                                .filterIsInstance<FirebaseFirestoreException>()
                                .firstOrNull()
                            if (fsErr == null && error is CancellationException) throw error
                        }
                        .collect { _commits.value = it }
                }
            }
        }
    }

    private fun ensureActiveFile(list: List<CodeFile>) {
        if (list.isEmpty()) {
            _activeFileId.value = ""
            _editorDraft.value = ""
            _isDirty.value = false
            return
        }
        val selected = list.firstOrNull { it.id == _activeFileId.value } ?: list.first()
        if (selected.id != _activeFileId.value) {
            _activeFileId.value = selected.id
            _editorDraft.value = selected.content
            _isDirty.value = false
        } else if (!_isDirty.value) {
            _editorDraft.value = selected.content
        }
    }

    fun selectFile(file: CodeFile) {
        _activeFileId.value = file.id
        _editorDraft.value = file.content
        _isDirty.value = false
    }

    fun updateEditorDraft(text: String) {
        _editorDraft.value = text
        _isDirty.value = text != (activeFile()?.content ?: "")
    }

    fun insertSnippetAtCursor(snippet: String) {
        _editorDraft.value += snippet
        _isDirty.value = true
    }

    fun adjustFontSize(delta: Int) {
        val next = (_editorFontSize.value + delta).coerceIn(11, 20)
        _editorFontSize.value = next
        keyStore.setEditorFontSize(next)
    }

    fun saveActiveFile() {
        val file = activeFile() ?: return
        val content = _editorDraft.value
        viewModelScope.launch {
            repository.saveFileContent(file, content, _offlineMode.value)
                .onSuccess {
                    _isDirty.value = false
                    _statusBanner.tryEmit(if (isCloudAccount && !_offlineMode.value) "Saved & synced ${file.name}" else "Saved ${file.name} locally")
                }
                .onFailure { ex -> _statusBanner.tryEmit("Saved offline: ${ex.localizedMessage}") }
        }
    }

    fun createNewFile(name: String, initialContent: String = "") {
        val ws = activeWorkspace() ?: return
        viewModelScope.launch {
            repository.createFile(ws, name, initialContent, isCloudAccount && !_offlineMode.value)
                .onSuccess { file ->
                    _activeFileId.value = file.id
                    _editorDraft.value = file.content
                    _isDirty.value = false
                    _statusBanner.tryEmit("Created ${file.name}")
                }
        }
    }

    fun deleteFile(file: CodeFile) {
        viewModelScope.launch {
            repository.deleteFile(file, isCloudAccount && !_offlineMode.value)
        }
    }

    fun createWorkspace(name: String, description: String, language: String) {
        if (!isCloudAccount) {
            _statusBanner.tryEmit("Sign in with Google to create cloud workspaces.")
            return
        }
        viewModelScope.launch {
            repository.createWorkspace(name, description, language, seedStarterFiles = true)
                .onSuccess { ws ->
                    selectWorkspace(ws.id)
                    _statusBanner.tryEmit("Workspace '${ws.name}' ready • Invite: ${ws.inviteCode}")
                }
        }
    }

    fun joinWorkspace(inviteCode: String) {
        if (!isCloudAccount) {
            _statusBanner.tryEmit("Sign in with Google to join shared workspaces.")
            return
        }
        viewModelScope.launch {
            repository.joinWorkspaceByInviteCode(inviteCode)
                .onSuccess { _statusBanner.tryEmit("Joined workspace: $it") }
                .onFailure { _statusBanner.tryEmit(it.localizedMessage ?: "Join failed.") }
        }
    }

    fun checkoutBranch(branch: String) {
        val ws = activeWorkspace() ?: return
        viewModelScope.launch { repository.updateWorkspaceBranch(ws.id, branch) }
    }

    fun commitWorkspace(message: String) {
        val ws = activeWorkspace() ?: return
        viewModelScope.launch {
            repository.commitChanges(ws, message, _files.value.size)
                .onSuccess { _statusBanner.tryEmit("Committed to ${ws.branch}") }
        }
    }

    fun generateAiCommitMessage(onResult: (String) -> Unit) {
        val ws = activeWorkspace() ?: return
        viewModelScope.launch {
            val summary = _files.value.joinToString("\n") { "- ${it.name} (v${it.version})" }
            val custom = activeCustomProvider()
            val apiKey = custom?.let { keyStore.getApiKey(it.id) }.orEmpty()
            aiEngine.generateQuickCommitMessage("Branch: ${ws.branch}\n$summary", custom, _activeModelId.value, apiKey)
                .onSuccess { onResult(it) }
        }
    }

    fun applyCodeBlockToEditor(code: String, targetFileName: String? = null) {
        val clean = code.trim()
        if (clean.isEmpty()) return
        if (targetFileName != null) {
            val existing = _files.value.firstOrNull { it.name.equals(targetFileName, ignoreCase = true) }
            if (existing != null) {
                selectFile(existing)
                updateEditorDraft(clean)
                saveActiveFile()
            } else {
                createNewFile(targetFileName, clean)
            }
        } else {
            val active = activeFile()
            if (active != null) {
                updateEditorDraft(clean)
                saveActiveFile()
            } else {
                createNewFile("snippet.js", clean)
            }
        }
        _selectedDestination.value = OpenwillDestination.FILES
    }

    fun setOfflineMode(enabled: Boolean) {
        if (!isCloudAccount) {
            _statusBanner.tryEmit("Guest & local email profiles always work offline.")
            return
        }
        _offlineMode.value = enabled
        keyStore.setOfflineMode(enabled)
        activeWorkspace()?.let { selectWorkspace(it.id) }
        if (!enabled) syncNow()
    }

    fun syncNow() {
        if (!isCloudAccount) {
            _statusBanner.tryEmit("Sign in with Google to enable cloud sync.")
            return
        }
        viewModelScope.launch {
            _isSyncing.value = true
            repository.syncPendingChanges()
                .onSuccess { c -> _statusBanner.tryEmit(if (c == 0) "Everything is synced!" else "Synced $c item(s)") }
                .onFailure { _statusBanner.tryEmit("Sync error: ${it.localizedMessage}") }
            _isSyncing.value = false
        }
    }

    // --- TERMINAL ---
    fun runTerminalCommand(rawCommand: String) {
        val trimmed = rawCommand.trim()
        if (trimmed.isEmpty()) return
        appendTerminalLine("$ $trimmed", TerminalLineType.COMMAND)
        viewModelScope.launch {
            val output = executeTerminalEngine(trimmed)
            if (output.clearScreen) _terminalLines.value = emptyList()
            else output.lines.forEach { (text, type) -> appendTerminalLine(text, type) }
        }
    }

    private suspend fun runTerminalInternal(cmd: String): String {
        val output = executeTerminalEngine(cmd)
        if (output.clearScreen) {
            _terminalLines.value = emptyList()
            return "(cleared console)"
        }
        appendTerminalLine("$ $cmd", TerminalLineType.COMMAND)
        output.lines.forEach { (text, type) -> appendTerminalLine(text, type) }
        return output.lines.joinToString("\n") { it.first }
    }

    private suspend fun executeTerminalEngine(trimmed: String) = TerminalEngine.execute(
        rawCommand = trimmed,
        workspace = activeWorkspace(),
        files = _files.value,
        commits = _commits.value,
        extensions = _extensions.value,
        actions = object : TerminalActions {
            override suspend fun createFile(name: String, content: String): String {
                val ws = activeWorkspace() ?: return "No workspace"
                OpenwillAgentTools.syncFileToLocalSandbox(appContext, name, content)
                return repository.createFile(ws, name, content, isCloudAccount && !_offlineMode.value)
                    .fold({ "Created ${it.name}" }, { "Error: ${it.localizedMessage}" })
            }
            override suspend fun deleteFile(name: String): String {
                val target = _files.value.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: return "Not found"
                return repository.deleteFile(target, isCloudAccount && !_offlineMode.value)
                    .fold({ "Deleted $name" }, { "Error: ${it.localizedMessage}" })
            }
            override suspend fun commit(message: String): String {
                val ws = activeWorkspace() ?: return "No workspace"
                return repository.commitChanges(ws, message, _files.value.size)
                    .fold({ "[${ws.branch}] Committed: $message" }, { "Error: ${it.localizedMessage}" })
            }
            override suspend fun checkoutBranch(branch: String): String {
                val ws = activeWorkspace() ?: return "No workspace"
                return repository.updateWorkspaceBranch(ws.id, branch).fold({ "Branch: $branch" }, { "Error" })
            }
            override suspend fun syncNow(): String =
                repository.syncPendingChanges().fold({ "Synced $it change(s)." }, { "Error: ${it.localizedMessage}" })
            override suspend fun askAi(prompt: String): String {
                sendAiPrompt(prompt, includeActiveFileContext = false)
                return "Sent to Openwill Chat..."
            }
            override suspend fun checkSetup(): String {
                val custom = activeCustomProvider()
                return OpenwillAgentTools.checkSetupReport(
                    context = appContext,
                    workspace = activeWorkspace(),
                    files = _files.value,
                    extensions = _extensions.value,
                    skills = BuiltInSkills.ALL + _customSkills.value,
                    activeSkillIds = _activeSkillIds.value,
                    activeModelLabel = activeModelLabel(),
                    isCustomProvider = custom != null,
                    providerName = custom?.name.orEmpty(),
                    auditPolicy = _auditPolicy.value
                )
            }
            override suspend fun cloneGithub(repo: String): String {
                val ws = activeWorkspace()
                val cloudOn = isCloudAccount && !_offlineMode.value
                val res = OpenwillAgentTools.cloneGithubRepo(appContext, repo, _auditPolicy.value) { fileName, content ->
                    if (ws != null) {
                        val existing = _files.value.firstOrNull { it.name.equals(fileName, ignoreCase = true) }
                        if (existing != null) repository.saveFileContent(existing, content, _offlineMode.value)
                        else repository.createFile(ws, fileName, content, cloudOn)
                    }
                }
                res.auditReport?.let { _lastAuditReport.value = it }
                return res.output
            }
            override suspend fun fetchUrl(url: String): String =
                OpenwillAgentTools.fetchUrlText(url).output
            override suspend fun runSh(command: String): String =
                RealShellRunner.runSh(appContext, command, _files.value).output
            override suspend fun runTermux(command: String): String =
                RealShellRunner.runInTermux(appContext, command, background = false)
                    .fold({ it }, { it.localizedMessage ?: "Termux unavailable." })
        }
    )

    private fun appendTerminalLine(text: String, type: TerminalLineType) {
        _terminalLines.value = (_terminalLines.value + TerminalLine(nextLineId++, text, type)).takeLast(120)
    }

    // --- THREE.JS STUDIO ---
    fun setStudioPreset(preset: ThreePreset) { _studioPreset.value = preset }
    fun setStudioMode(mode: Int) { _studioMode.value = mode.coerceIn(0, 1) }
    fun selectStudioFileName(name: String) { _selectedStudioFileName.value = name }
    fun toggleStudioPlay() { _studioPlaying.value = !_studioPlaying.value }
    fun setStudioFps(fps: Int) { _studioFps.value = fps }
    fun setStudioDuration(seconds: Int) { _studioDuration.value = seconds.coerceIn(3, 16) }
    fun setStudioResolution(res: String) { _studioResolution.value = res }
    fun updateStudioStatus(msg: String) { _studioStatus.value = msg }

    fun openWorkspaceFileInStudio(fileName: String) {
        _selectedStudioFileName.value = fileName
        _studioMode.value = 1
        _studioPlaying.value = true
        _selectedDestination.value = OpenwillDestination.STUDIO
        _statusBanner.tryEmit("Opened $fileName in MP4 Studio")
    }

    fun openCodeInStudio(code: String, language: String) {
        val clean = code.trim()
        if (clean.isEmpty()) return
        val lower = language.lowercase()
        val targetName = when {
            lower in setOf("html", "htm", "svg") || clean.startsWith("<!doctype", ignoreCase = true) || clean.contains("<html", ignoreCase = true) -> "scene.html"
            else -> "scene.js"
        }
        val ws = activeWorkspace()
        viewModelScope.launch {
            if (ws != null) {
                val existing = _files.value.firstOrNull { it.name.equals(targetName, ignoreCase = true) }
                if (existing != null) repository.saveFileContent(existing, clean, _offlineMode.value)
                else repository.createFile(ws, targetName, clean, isCloudAccount && !_offlineMode.value)
                OpenwillAgentTools.syncFileToLocalSandbox(appContext, targetName, clean)
            }
            _selectedStudioFileName.value = targetName
            _studioMode.value = 1
            _studioPlaying.value = true
            _selectedDestination.value = OpenwillDestination.STUDIO
            _statusBanner.tryEmit("Loaded $targetName in Custom Code MP4 Studio")
        }
    }

    fun exportCustomWebMp4(context: Context, webView: WebView?, fileName: String) {
        if (_studioExporting.value) return
        if (webView == null) {
            _studioStatus.value = "Preview not ready yet — wait a moment and try again."
            return
        }
        viewModelScope.launch {
            _studioExporting.value = true
            _studioExportProgress.value = 0f
            _studioStatus.value = "Capturing live WebGL/Canvas frames from $fileName → MP4..."
            CustomWebMp4Exporter.exportWebViewToMp4(
                context = context,
                webView = webView,
                label = fileName.substringBeforeLast('.'),
                resolution = _studioResolution.value,
                fps = _studioFps.value,
                durationSeconds = _studioDuration.value,
                onProgress = { p -> _studioExportProgress.value = p }
            ).onSuccess { result ->
                _exportedVideo.value = result
                val kb = result.sizeBytes / 1024
                _studioStatus.value = "Custom MP4 ready! ${result.width}×${result.height} • ${result.durationSeconds}s • ${kb} KB"
                _statusBanner.tryEmit("Custom code exported to MP4!")
            }.onFailure { ex ->
                _studioStatus.value = "Custom render failed: ${ex.localizedMessage}"
                Log.e(TAG, "Custom MP4 export error", ex)
            }
            _studioExporting.value = false
        }
    }

    fun exportStudioMp4(context: Context, titleText: String) {
        if (_studioExporting.value) return
        viewModelScope.launch {
            _studioExporting.value = true
            _studioExportProgress.value = 0f
            _studioStatus.value = "Rendering real H.264 MP4 on-device..."
            VideoMp4Exporter.exportPresetToMp4(
                context = context,
                preset = _studioPreset.value,
                titleText = titleText,
                resolution = _studioResolution.value,
                fps = _studioFps.value,
                durationSeconds = _studioDuration.value,
                onProgress = { p -> _studioExportProgress.value = p }
            ).onSuccess { result ->
                _exportedVideo.value = result
                val kb = result.sizeBytes / 1024
                _studioStatus.value = "MP4 ready! ${result.width}×${result.height} • ${result.durationSeconds}s • ${kb} KB"
                _statusBanner.tryEmit("Video exported in MP4 format!")
            }.onFailure { ex ->
                _studioStatus.value = "MP4 render failed: ${ex.localizedMessage}"
                Log.e(TAG, "MP4 export error", ex)
            }
            _studioExporting.value = false
        }
    }

    fun saveStudioPresetToWorkspace() {
        val ws = activeWorkspace() ?: return
        val js = ThreeJsTemplates.starterSceneJs(_studioPreset.value)
        val existing = _files.value.firstOrNull { it.name == "scene.js" }
        viewModelScope.launch {
            if (existing != null) repository.saveFileContent(existing, js, _offlineMode.value)
            else repository.createFile(ws, "scene.js", js, isCloudAccount && !_offlineMode.value)
            _studioStatus.value = "Saved scene.js (${_studioPreset.value.title})"
        }
    }

    fun generatePowerShellPipelineFile() {
        val ws = activeWorkspace() ?: return
        val parts = _studioResolution.value.split("x")
        val w = parts.getOrNull(0)?.toIntOrNull() ?: 1920
        val h = parts.getOrNull(1)?.toIntOrNull() ?: 1080
        val cloudOn = isCloudAccount && !_offlineMode.value
        val script = ThreeJsTemplates.generatePowerShellRenderScript(
            sceneFileName = "scene.js",
            outputName = "openwill_${_studioPreset.value.id}.mp4",
            fps = _studioFps.value,
            durationSeconds = _studioDuration.value,
            width = w,
            height = h
        )
        val harness = ThreeJsTemplates.buildRenderHarnessHtml("scene.js", w, h)
        val existingPs = _files.value.firstOrNull { it.name == "render_threejs.ps1" }
        val existingHtml = _files.value.firstOrNull { it.name == "preview.html" }
        val existingScene = _files.value.firstOrNull { it.name == "scene.js" }
        viewModelScope.launch {
            if (existingScene == null) {
                repository.createFile(ws, "scene.js", ThreeJsTemplates.starterSceneJs(_studioPreset.value), cloudOn)
            }
            if (existingHtml != null) repository.saveFileContent(existingHtml, harness, _offlineMode.value)
            else repository.createFile(ws, "preview.html", harness, cloudOn)
            if (existingPs != null) repository.saveFileContent(existingPs, script, _offlineMode.value)
            else repository.createFile(ws, "render_threejs.ps1", script, cloudOn)
            _studioStatus.value = "Saved MP4 bundle: scene.js, preview.html & render_threejs.ps1 ($w×$h @ ${_studioFps.value}fps)"
        }
    }

    // --- TASKS ---
    private fun observeCloudTasks() {
        viewModelScope.launch {
            repository.observeTasks()
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                }
                .collect { _tasks.value = it }
        }
    }

    fun addTask(title: String, notes: String, priority: TaskPriority) {
        viewModelScope.launch {
            repository.addTask(userId, title, notes, priority, activeWorkspace()?.id.orEmpty(), isCloudAccount && !_offlineMode.value)
        }
    }

    fun cycleTaskStatus(task: DevTask) {
        val next = when (TaskStatus.fromRaw(task.status)) {
            TaskStatus.TODO -> TaskStatus.IN_PROGRESS
            TaskStatus.IN_PROGRESS -> TaskStatus.DONE
            TaskStatus.DONE -> TaskStatus.TODO
        }
        viewModelScope.launch { repository.updateTaskStatus(userId, task, next, _offlineMode.value) }
    }

    fun deleteTask(taskId: String) {
        viewModelScope.launch { repository.deleteTask(userId, taskId, isCloudAccount && !_offlineMode.value) }
    }

    // --- EXTENSIONS ---
    private fun observeCloudExtensions() {
        viewModelScope.launch {
            repository.observeExtensions()
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                }
                .collect { list ->
                    _extensions.value = list
                    if (!seededExtensionsOnce && list.isEmpty()) {
                        seededExtensionsOnce = true
                        repository.seedDefaultExtensionsIfEmpty(list)
                    }
                }
        }
    }

    fun addExtension(name: String, prefix: String, description: String, category: String, script: String) {
        viewModelScope.launch { repository.addExtension(name, prefix, description, category, script) }
    }

    fun toggleExtension(ext: TerminalExtension, enabled: Boolean) {
        viewModelScope.launch { repository.toggleExtension(ext, enabled) }
    }

    fun deleteExtension(extId: String) {
        viewModelScope.launch { repository.deleteExtension(extId) }
    }

    companion object {
        fun create(userId: String, isCloudAccount: Boolean, context: Context): VeloCodeViewModel =
            VeloCodeViewModel(
                appContext = context.applicationContext,
                userId = userId,
                isCloudAccount = isCloudAccount,
                repository = WorkspaceRepository(context),
                keyStore = LocalKeyStore(context),
                aiEngine = AiEngine()
            )
    }
}
