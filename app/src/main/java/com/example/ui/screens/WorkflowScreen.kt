package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Grain
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ai.BuiltInModels
import com.example.core.LocalKeyStore
import com.example.data.CustomProviderConfig
import com.example.data.DevTask
import com.example.data.ModelOption
import com.example.data.ProviderProtocol
import com.example.data.TaskPriority
import com.example.data.TaskStatus
import com.example.data.Workspace
import com.example.BuildConfig
import com.example.security.AuditPolicyMode
import com.example.security.SecurityAuditReport
import com.example.update.AppUpdateState
import com.example.ui.VeloCodeViewModel
import com.example.ui.components.AmbientSkyMode
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.StatusPill
import com.example.ui.theme.FrostWhite
import com.example.ui.theme.VeloAmber
import com.example.ui.theme.VeloCobalt
import com.example.ui.theme.VeloEmerald
import com.example.ui.theme.VeloOnAccent
import com.example.ui.theme.VeloOutline
import com.example.ui.theme.VeloRose
import com.example.ui.theme.VeloSurface
import com.example.ui.theme.VeloSurfaceHigh
import com.example.ui.theme.VeloTextMuted
import com.example.ui.theme.VeloTextSecondary

private val FlowGlassBorder = Color.White.copy(alpha = 0.085f)
private val FlowGlassBorderActive = Color.White.copy(alpha = 0.20f)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorkflowScreen(
    vm: VeloCodeViewModel,
    userEmail: String,
    isCloudAccount: Boolean,
    accountBadgeLabel: String,
    activeWorkspace: Workspace?,
    tasks: List<DevTask>,
    providers: List<CustomProviderConfig>,
    activeProviderId: String,
    activeModelId: String,
    fetchingModelsFor: String?,
    providerTestResult: String?,
    skyMode: AmbientSkyMode,
    snowEnabled: Boolean,
    offlineMode: Boolean,
    pendingSyncCount: Int,
    isSyncing: Boolean,
    auditPolicy: AuditPolicyMode,
    lastAuditReport: SecurityAuditReport?,
    onSelectAuditPolicy: (AuditPolicyMode) -> Unit,
    onViewLastAudit: () -> Unit,
    updateJsonUrl: String = "",
    autoUpdateCheckEnabled: Boolean = true,
    updateState: AppUpdateState = AppUpdateState.Idle,
    onSaveUpdateUrlAndCheck: (String) -> Unit = {},
    onToggleAutoUpdateCheck: (Boolean) -> Unit = {},
    onReplayIntro: () -> Unit,
    onUpgradeWithGoogle: () -> Unit,
    onSignOut: () -> Unit
) {
    var section by remember { mutableIntStateOf(1) } // Default to APIs & Models or Tasks; let's keep 0 Tasks? 1 makes discovery super handy
    var showAddTask by remember { mutableStateOf(false) }
    var showAddProvider by remember { mutableStateOf(false) }
    var manualModelTarget by remember { mutableStateOf<CustomProviderConfig?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xE6141519))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    val items = listOf("Tasks", "APIs & Models", "Settings")
                    items.forEachIndexed { idx, label ->
                        SegmentedButton(
                            shape = SegmentedButtonDefaults.itemShape(idx, items.size),
                            onClick = { section = idx },
                            selected = section == idx,
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = FrostWhite,
                                activeContentColor = VeloOnAccent,
                                inactiveContainerColor = VeloSurface,
                                inactiveContentColor = VeloTextSecondary,
                                activeBorderColor = FrostWhite,
                                inactiveBorderColor = FlowGlassBorder
                            ),
                            modifier = Modifier.testTag("flow_tab_${label.lowercase().replace(" ", "_")}")
                        ) {
                            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                        }
                    }
                }
            }
            HorizontalDivider(color = Color.White.copy(alpha = 0.07f))
        }

        when (section) {
            0 -> TasksPane(
                tasks = tasks,
                onAdd = { showAddTask = true },
                onCycle = { vm.cycleTaskStatus(it) },
                onDelete = { vm.deleteTask(it) }
            )
            1 -> ProvidersPane(
                vm = vm,
                providers = providers,
                activeProviderId = activeProviderId,
                activeModelId = activeModelId,
                fetchingModelsFor = fetchingModelsFor,
                testResult = providerTestResult,
                onAdd = { showAddProvider = true },
                onAddManualModel = { manualModelTarget = it }
            )
            2 -> SettingsPane(
                userEmail = userEmail,
                isCloudAccount = isCloudAccount,
                accountBadgeLabel = accountBadgeLabel,
                activeWorkspace = activeWorkspace,
                skyMode = skyMode,
                snowEnabled = snowEnabled,
                offlineMode = offlineMode,
                pendingSyncCount = pendingSyncCount,
                isSyncing = isSyncing,
                auditPolicy = auditPolicy,
                lastAuditReport = lastAuditReport,
                onSelectAuditPolicy = onSelectAuditPolicy,
                onViewLastAudit = onViewLastAudit,
                updateJsonUrl = updateJsonUrl,
                autoUpdateCheckEnabled = autoUpdateCheckEnabled,
                updateState = updateState,
                onSaveUpdateUrlAndCheck = onSaveUpdateUrlAndCheck,
                onToggleAutoUpdateCheck = onToggleAutoUpdateCheck,
                onSelectSkyMode = { vm.setSkyMode(it) },
                onToggleSnow = { vm.toggleSnow(it) },
                onToggleOffline = { vm.setOfflineMode(it) },
                onSyncNow = { vm.syncNow() },
                onReplayIntro = onReplayIntro,
                onUpgradeWithGoogle = onUpgradeWithGoogle,
                onSignOut = onSignOut
            )
        }
    }

    if (showAddTask) {
        var title by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }
        var priority by remember { mutableStateOf(TaskPriority.MEDIUM) }
        AlertDialog(
            onDismissRequest = { showAddTask = false },
            containerColor = VeloSurface,
            title = { Text("New Task") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Task title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notes") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TaskPriority.entries.forEach { p ->
                            FilterChip(selected = priority == p, onClick = { priority = p }, label = { Text(p.label) })
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (title.isNotBlank()) {
                        vm.addTask(title, notes, priority)
                        showAddTask = false
                    }
                }) { Text("Add", color = FrostWhite, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = { TextButton(onClick = { showAddTask = false }) { Text("Cancel") } }
        )
    }

    if (showAddProvider) {
        var name by remember { mutableStateOf("") }
        var baseUrl by remember { mutableStateOf("https://openrouter.ai/api/v1") }
        var apiKey by remember { mutableStateOf("") }
        var showApiKey by remember { mutableStateOf(false) }
        var protocol by remember { mutableStateOf(ProviderProtocol.OPENAI_COMPAT) }

        AlertDialog(
            onDismissRequest = { showAddProvider = false },
            containerColor = VeloSurface,
            title = { Text("Connect API Provider") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "No model ID needed — Openwill automatically discovers all available models from this endpoint.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        PresetChip("OpenRouter") {
                            name = "OpenRouter"
                            baseUrl = "https://openrouter.ai/api/v1"
                            protocol = ProviderProtocol.OPENAI_COMPAT
                        }
                        PresetChip("OpenAI") {
                            name = "OpenAI"
                            baseUrl = "https://api.openai.com/v1"
                            protocol = ProviderProtocol.OPENAI_COMPAT
                        }
                        PresetChip("Groq") {
                            name = "Groq"
                            baseUrl = "https://api.groq.com/openai/v1"
                            protocol = ProviderProtocol.OPENAI_COMPAT
                        }
                        PresetChip("Ollama") {
                            name = "Ollama Local"
                            baseUrl = "http://10.0.2.2:11434"
                            protocol = ProviderProtocol.OLLAMA
                        }
                    }
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Provider Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("provider_name_input")
                    )
                    OutlinedTextField(
                        value = baseUrl,
                        onValueChange = { baseUrl = it },
                        label = { Text("Base URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("provider_url_input")
                    )
                    OutlinedTextField(
                        value = apiKey,
                        onValueChange = { apiKey = it },
                        label = { Text("API Key (optional, on-device only)") },
                        supportingText = {
                            Text("Stored locally on this device only. Never synced to Firebase or logged.")
                        },
                        trailingIcon = {
                            IconButton(onClick = { showApiKey = !showApiKey }) {
                                Icon(
                                    if (showApiKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = if (showApiKey) "Hide API key" else "Show API key"
                                )
                            }
                        },
                        visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("provider_key_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = protocol == ProviderProtocol.OPENAI_COMPAT,
                            onClick = { protocol = ProviderProtocol.OPENAI_COMPAT },
                            label = { Text("OpenAI API") }
                        )
                        FilterChip(
                            selected = protocol == ProviderProtocol.OLLAMA,
                            onClick = { protocol = ProviderProtocol.OLLAMA },
                            label = { Text("Ollama") }
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank() && baseUrl.isNotBlank()) {
                            vm.addCustomProviderAutoDiscover(name.trim(), baseUrl.trim(), protocol, apiKey)
                            showAddProvider = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = FrostWhite, contentColor = VeloOnAccent),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("save_provider_button")
                ) {
                    Text("Connect & Fetch", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = { TextButton(onClick = { showAddProvider = false }) { Text("Cancel") } }
        )
    }

    manualModelTarget?.let { target ->
        var modelId by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { manualModelTarget = null },
            containerColor = VeloSurface,
            title = { Text("Add Model to ${target.name}") },
            text = {
                OutlinedTextField(
                    value = modelId,
                    onValueChange = { modelId = it },
                    label = { Text("Model ID (e.g. gpt-4o-mini)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (modelId.isNotBlank()) {
                        vm.addManualModelToProvider(target, modelId)
                        manualModelTarget = null
                    }
                }) { Text("Add", color = FrostWhite, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = { TextButton(onClick = { manualModelTarget = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun PresetChip(label: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = VeloSurfaceHigh,
        border = BorderStroke(1.dp, VeloOutline),
        modifier = Modifier.minimumInteractiveComponentSize()
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = FrostWhite,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun TasksPane(
    tasks: List<DevTask>,
    onAdd: () -> Unit,
    onCycle: (DevTask) -> Unit,
    onDelete: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Tasks & Goals", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Button(
                    onClick = onAdd,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = FrostWhite, contentColor = VeloOnAccent),
                    modifier = Modifier.testTag("add_task_button")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = stringResource(R.string.cd_add_task), modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New Task", fontWeight = FontWeight.SemiBold)
                }
            }
        }
        if (tasks.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Outlined.TaskAlt,
                    title = "No tasks queued",
                    subtitle = "Track daily ideas, notes, Three.js video renders, and automation goals."
                )
            }
        } else {
            items(tasks, key = { it.id }) { task ->
                val status = TaskStatus.fromRaw(task.status)
                val priority = TaskPriority.fromRaw(task.priority)
                val priorityColor = when (priority) {
                    TaskPriority.HIGH -> VeloRose
                    TaskPriority.MEDIUM -> VeloAmber
                    TaskPriority.LOW -> VeloCobalt
                }
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = VeloSurface.copy(alpha = 0.86f),
                    border = BorderStroke(1.dp, if (status == TaskStatus.DONE) VeloEmerald.copy(alpha = 0.32f) else FlowGlassBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onCycle(task) }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = when (status) {
                                TaskStatus.DONE -> Icons.Outlined.CheckCircle
                                TaskStatus.IN_PROGRESS -> Icons.Outlined.Schedule
                                TaskStatus.TODO -> Icons.Outlined.RadioButtonUnchecked
                            },
                            contentDescription = "Cycle task status",
                            tint = when (status) {
                                TaskStatus.DONE -> VeloEmerald
                                TaskStatus.IN_PROGRESS -> VeloAmber
                                TaskStatus.TODO -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(task.title, style = MaterialTheme.typography.titleSmall, color = FrostWhite)
                            if (task.notes.isNotBlank()) {
                                Text(task.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusPill(status.label, if (status == TaskStatus.DONE) VeloEmerald else VeloCobalt)
                                StatusPill(priority.label, priorityColor)
                            }
                        }
                        IconButton(onClick = { onDelete(task.id) }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.cd_delete), tint = VeloRose, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProvidersPane(
    vm: VeloCodeViewModel,
    providers: List<CustomProviderConfig>,
    activeProviderId: String,
    activeModelId: String,
    fetchingModelsFor: String?,
    testResult: String?,
    onAdd: () -> Unit,
    onAddManualModel: (CustomProviderConfig) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Connected APIs", style = MaterialTheme.typography.titleMedium, color = FrostWhite)
                    Text(
                        "One key unlocks all models from a provider.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = onAdd,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = FrostWhite, contentColor = VeloOnAccent),
                    modifier = Modifier.testTag("add_provider_button")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = stringResource(R.string.cd_add_provider), modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add API", fontWeight = FontWeight.SemiBold)
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = VeloSurfaceHigh.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, VeloEmerald.copy(alpha = 0.28f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = VeloEmerald,
                        modifier = Modifier.size(18.dp).padding(top = 1.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            "Your keys stay on this device",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = FrostWhite
                        )
                        Text(
                            "Custom API keys are saved only in app-private local storage. They are never uploaded to Firebase, never logged, and only sent to the provider URL you choose.",
                            style = MaterialTheme.typography.bodySmall,
                            color = VeloTextSecondary
                        )
                    }
                }
            }
        }

        if (testResult != null) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = VeloSurfaceHigh.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, VeloCobalt.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(testResult, style = MaterialTheme.typography.bodySmall, color = FrostWhite, modifier = Modifier.weight(1f))
                        TextButton(onClick = { vm.clearProviderTestResult() }) { Text("Dismiss") }
                    }
                }
            }
        }

        // Built-in Gemini Models Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = VeloSurface.copy(alpha = 0.86f),
                border = BorderStroke(
                    1.dp,
                    if (activeProviderId == LocalKeyStore.BUILT_IN_PROVIDER_ID) FlowGlassBorderActive else FlowGlassBorder
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = VeloEmerald, modifier = Modifier.size(18.dp))
                        Text("Openwill Built-in Gemini", style = MaterialTheme.typography.titleSmall, color = FrostWhite, modifier = Modifier.weight(1f))
                        StatusPill("No key needed", VeloEmerald)
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(BuiltInModels.ALL, key = { it.modelId }) { option ->
                            val selected = activeProviderId == option.providerId && activeModelId == option.modelId
                            FilterChip(
                                selected = selected,
                                onClick = { vm.selectModel(option) },
                                label = { Text("${option.displayName} • ${option.badge}") }
                            )
                        }
                    }
                }
            }
        }

        // Custom Providers with Auto-Discovered Multi-Model Chips
        if (providers.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = VeloSurface.copy(alpha = 0.82f),
                    border = BorderStroke(1.dp, FlowGlassBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        EmptyStatePanel(
                            icon = Icons.Outlined.Key,
                            title = "No custom APIs yet",
                            subtitle = "Built-in Gemini works out of the box. Connect OpenRouter, OpenAI, Groq, or a local Ollama server with your own on-device key."
                        )
                        OutlinedButton(
                            onClick = onAdd,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                            modifier = Modifier.testTag("empty_add_provider_button")
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, tint = FrostWhite, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Connect Provider", color = FrostWhite)
                        }
                    }
                }
            }
        }
        items(providers, key = { it.id }) { provider ->
            val isProviderActive = activeProviderId == provider.id
            val hasKey = vm.hasLocalApiKey(provider.id)
            val isFetching = fetchingModelsFor == provider.id
            val modelList = provider.models.ifEmpty {
                if (provider.modelId.isNotBlank()) listOf(provider.modelId) else emptyList()
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = VeloSurface.copy(alpha = 0.86f),
                border = BorderStroke(
                    1.dp,
                    if (isProviderActive) FlowGlassBorderActive else FlowGlassBorder
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(provider.name, style = MaterialTheme.typography.titleSmall, color = FrostWhite, modifier = Modifier.weight(1f))
                        StatusPill("${modelList.size} models", VeloCobalt)
                    }
                    Text(
                        provider.baseUrl,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (modelList.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(modelList, key = { "${provider.id}_$it" }) { mId ->
                                val selected = activeProviderId == provider.id && activeModelId == mId
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        vm.selectModel(
                                            ModelOption(
                                                providerId = provider.id,
                                                providerName = provider.name,
                                                modelId = mId,
                                                displayName = mId.substringAfterLast('/'),
                                                isBuiltIn = false,
                                                badge = provider.name
                                            )
                                        )
                                    },
                                    label = { Text(mId.substringAfterLast('/'), maxLines = 1) }
                                )
                            }
                        }
                    } else {
                        Text(
                            "No models listed yet — tap Fetch Models or add one manually.",
                            style = MaterialTheme.typography.bodySmall,
                            color = VeloAmber
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        StatusPill(
                            if (hasKey) "Key on-device" else "No key saved",
                            if (hasKey) VeloEmerald else VeloAmber,
                            icon = Icons.Outlined.Key
                        )
                        Spacer(Modifier.weight(1f))
                        TextButton(
                            onClick = { vm.refreshProviderModels(provider) },
                            enabled = !isFetching,
                            modifier = Modifier.testTag("fetch_models_${provider.id}")
                        ) {
                            if (isFetching) {
                                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = VeloCobalt)
                            } else {
                                Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            }
                            Spacer(Modifier.width(4.dp))
                            Text("Fetch Models")
                        }
                        TextButton(onClick = { onAddManualModel(provider) }) {
                            Text("+ Model")
                        }
                        TextButton(onClick = { vm.testCustomProvider(provider) }) {
                            Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text("Test")
                        }
                        IconButton(onClick = { vm.deleteCustomProvider(provider.id) }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.cd_delete), tint = VeloRose, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsPane(
    userEmail: String,
    isCloudAccount: Boolean,
    accountBadgeLabel: String,
    activeWorkspace: Workspace?,
    skyMode: AmbientSkyMode,
    snowEnabled: Boolean,
    offlineMode: Boolean,
    pendingSyncCount: Int,
    isSyncing: Boolean,
    onSelectSkyMode: (AmbientSkyMode) -> Unit,
    onToggleSnow: (Boolean) -> Unit,
    onToggleOffline: (Boolean) -> Unit,
    onSyncNow: () -> Unit,
    onReplayIntro: () -> Unit,
    onUpgradeWithGoogle: () -> Unit,
    auditPolicy: AuditPolicyMode,
    lastAuditReport: SecurityAuditReport?,
    onSelectAuditPolicy: (AuditPolicyMode) -> Unit,
    onViewLastAudit: () -> Unit,
    updateJsonUrl: String,
    autoUpdateCheckEnabled: Boolean,
    updateState: AppUpdateState,
    onSaveUpdateUrlAndCheck: (String) -> Unit,
    onToggleAutoUpdateCheck: (Boolean) -> Unit,
    onSignOut: () -> Unit
) {
    var draftUpdateUrl by remember(updateJsonUrl) { mutableStateOf(updateJsonUrl) }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Always-On Default & Power Security Audit Guard
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = VeloSurface.copy(alpha = 0.88f),
                border = BorderStroke(1.dp, VeloEmerald.copy(alpha = 0.30f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Outlined.Shield, contentDescription = null, tint = VeloEmerald, modifier = Modifier.size(22.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Power Security Audit", style = MaterialTheme.typography.titleMedium, color = FrostWhite)
                            Text(
                                "Always scans every GitHub repo, URL, script & skill before download or install.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill("ON", VeloEmerald)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AuditPolicyMode.entries.forEach { mode ->
                            FilterChip(
                                selected = auditPolicy == mode,
                                onClick = { onSelectAuditPolicy(mode) },
                                label = { Text(mode.label) },
                                modifier = Modifier.testTag("audit_policy_${mode.name.lowercase()}")
                            )
                        }
                    }
                    Text(
                        text = auditPolicy.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = VeloTextSecondary
                    )
                    OutlinedButton(
                        onClick = onViewLastAudit,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                        modifier = Modifier.fillMaxWidth().testTag("view_last_audit_button")
                    ) {
                        Text(
                            if (lastAuditReport != null) "View Last Audit (${lastAuditReport.verdict.label} • ${lastAuditReport.riskScore}/100)"
                            else "No audits recorded yet",
                            color = FrostWhite
                        )
                    }
                }
            }
        }

        // GitHub Automatic APK Update Checker
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = VeloSurface.copy(alpha = 0.88f),
                border = BorderStroke(1.dp, FlowGlassBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Outlined.SystemUpdate, contentDescription = null, tint = FrostWhite, modifier = Modifier.size(22.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("App Updates (GitHub)", style = MaterialTheme.typography.titleMedium, color = FrostWhite)
                            Text(
                                "Auto-checks a version.json on launch and installs new APK builds.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill("v${BuildConfig.VERSION_CODE}", VeloCobalt)
                    }
                    OutlinedTextField(
                        value = draftUpdateUrl,
                        onValueChange = { draftUpdateUrl = it },
                        singleLine = true,
                        label = { Text("GitHub version.json URL") },
                        placeholder = { Text("https://raw.githubusercontent.com/user/repo/main/version.json") },
                        modifier = Modifier.fillMaxWidth().testTag("update_json_url_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "Check automatically on startup",
                                style = MaterialTheme.typography.bodySmall,
                                color = FrostWhite.copy(alpha = 0.88f)
                            )
                            Text(
                                "Paused during launch stabilization — tap Save & Check Now anytime.",
                                style = MaterialTheme.typography.labelSmall,
                                color = VeloTextMuted
                            )
                        }
                        Switch(
                            checked = autoUpdateCheckEnabled,
                            onCheckedChange = onToggleAutoUpdateCheck,
                            modifier = Modifier.testTag("auto_update_check_switch")
                        )
                    }
                    val statusText = when (updateState) {
                        is AppUpdateState.Checking -> "Checking GitHub for updates…"
                        is AppUpdateState.UpToDate -> "Up to date (Build v${updateState.currentVersionCode})"
                        is AppUpdateState.Available -> "Update available: ${updateState.info.latestVersionName} (v${updateState.info.latestVersionCode})"
                        is AppUpdateState.Downloading -> "Downloading update… ${(updateState.progress * 100).coerceAtLeast(0f).toInt()}%"
                        is AppUpdateState.NeedsInstallPermission -> "Waiting for Install unknown apps permission"
                        is AppUpdateState.ReadyToInstall -> "APK downloaded and ready to install"
                        is AppUpdateState.Error -> updateState.message
                        else -> if (updateJsonUrl.isBlank()) "Paste a raw GitHub version.json URL to enable auto-updates." else "Ready to check for updates."
                    }
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = when (updateState) {
                            is AppUpdateState.Available, is AppUpdateState.ReadyToInstall, is AppUpdateState.UpToDate -> VeloEmerald
                            is AppUpdateState.Error -> VeloRose
                            else -> VeloTextSecondary
                        }
                    )
                    Button(
                        onClick = { onSaveUpdateUrlAndCheck(draftUpdateUrl) },
                        enabled = updateState !is AppUpdateState.Checking && updateState !is AppUpdateState.Downloading,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = FrostWhite, contentColor = VeloOnAccent),
                        modifier = Modifier.fillMaxWidth().testTag("check_updates_now_button")
                    ) {
                        if (updateState is AppUpdateState.Checking) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = VeloOnAccent)
                        } else {
                            Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(17.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text("Save & Check Now", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // Anime Ambient Sky Effect Selector
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = VeloSurface.copy(alpha = 0.86f),
                border = BorderStroke(1.dp, FlowGlassBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Outlined.Grain,
                            contentDescription = null,
                            tint = if (skyMode == AmbientSkyMode.SAKURA || skyMode == AmbientSkyMode.BOTH) VeloRose else VeloEmerald,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Sakura & Starlight", style = MaterialTheme.typography.titleMedium, color = FrostWhite)
                            Text(
                                "Toggle drifting cherry-blossom petals and twinkling anime stars.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AmbientSkyMode.entries.forEach { mode ->
                            FilterChip(
                                selected = skyMode == mode,
                                onClick = { onSelectSkyMode(mode) },
                                label = { Text(mode.label) }
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onReplayIntro,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("replay_katana_intro_button")
                    ) {
                        Icon(Icons.Outlined.PlayArrow, contentDescription = null, tint = FrostWhite, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Replay Launch Sequence", color = FrostWhite)
                    }
                }
            }
        }

        // Offline Mode & Sync
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = VeloSurface.copy(alpha = 0.86f),
                border = BorderStroke(1.dp, FlowGlassBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Cloud Sync & Offline Mode", style = MaterialTheme.typography.titleMedium, color = FrostWhite)
                            Text(
                                if (isCloudAccount) "Keep chats and files cached offline. Pending queue: $pendingSyncCount item(s)."
                                else "Currently storing everything privately on this device.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isCloudAccount) {
                            Switch(checked = offlineMode, onCheckedChange = onToggleOffline, modifier = Modifier.testTag("offline_mode_switch"))
                        }
                    }
                    if (isCloudAccount) {
                        Button(
                            onClick = onSyncNow,
                            enabled = !isSyncing,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = FrostWhite, contentColor = VeloOnAccent),
                            modifier = Modifier.fillMaxWidth().testTag("sync_now_button")
                        ) {
                            Icon(Icons.Outlined.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (isSyncing) "Syncing..." else stringResource(R.string.sync_now), fontWeight = FontWeight.SemiBold)
                        }
                    } else {
                        Button(
                            onClick = onUpgradeWithGoogle,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = FrostWhite, contentColor = VeloOnAccent),
                            modifier = Modifier.fillMaxWidth().testTag("upgrade_google_button")
                        ) {
                            Text("Sign in with Google for Cloud Sync", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        if (activeWorkspace != null && isCloudAccount) {
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = VeloSurface.copy(alpha = 0.86f),
                    border = BorderStroke(1.dp, FlowGlassBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Active Collaboration Workspace", style = MaterialTheme.typography.titleMedium, color = FrostWhite)
                        Text("${activeWorkspace.name} • Invite: ${activeWorkspace.inviteCode}", style = MaterialTheme.typography.bodyMedium, color = VeloEmerald)
                        Text("Members: ${activeWorkspace.memberEmails.joinToString(", ")}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        // Account Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = VeloSurface.copy(alpha = 0.86f),
                border = BorderStroke(1.dp, FlowGlassBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(accountBadgeLabel, style = MaterialTheme.typography.labelSmall, color = VeloTextSecondary)
                        Text(userEmail.ifBlank { "Guest Profile" }, style = MaterialTheme.typography.titleSmall, color = FrostWhite)
                    }
                    OutlinedButton(
                        onClick = onSignOut,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, VeloRose.copy(alpha = 0.35f)),
                        modifier = Modifier.testTag("sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null, tint = VeloRose, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.sign_out), color = VeloRose)
                    }
                }
            }
        }
    }
}
