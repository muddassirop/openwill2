package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material.icons.outlined.MovieCreation
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.TextDecrease
import androidx.compose.material.icons.outlined.TextIncrease
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.CodeFile
import com.example.data.Workspace
import com.example.editor.CodeSyntaxVisualTransformation
import com.example.ui.NavTab
import com.example.ui.VeloCodeViewModel
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.StatusPill
import com.example.ui.theme.FrostWhite
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.VeloAmber
import com.example.ui.theme.VeloBg
import com.example.ui.theme.VeloBgElevated
import com.example.ui.theme.VeloCobalt
import com.example.ui.theme.VeloEmerald
import com.example.ui.theme.VeloOnAccent
import com.example.ui.theme.VeloOutline
import com.example.ui.theme.VeloRose
import com.example.ui.theme.VeloSurface
import com.example.ui.theme.VeloSurfaceHigh
import com.example.ui.theme.VeloTextMuted
import com.example.ui.theme.VeloTextSecondary
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.graphics.Color

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CodeEditorScreen(
    vm: VeloCodeViewModel,
    workspaces: List<Workspace>,
    activeWorkspace: Workspace?,
    files: List<CodeFile>,
    activeFile: CodeFile?,
    editorDraft: String,
    isDirty: Boolean,
    fontSizeSp: Int,
    offlineMode: Boolean,
    pendingSyncCount: Int
) {
    var showFileSheet by remember { mutableStateOf(false) }
    var showWorkspaceSheet by remember { mutableStateOf(false) }
    var showNewFileDialog by remember { mutableStateOf(false) }
    var showNewWorkspaceDialog by remember { mutableStateOf(false) }
    var showJoinDialog by remember { mutableStateOf(false) }

    val visualTransformation = remember(activeFile?.language) {
        CodeSyntaxVisualTransformation(activeFile?.language ?: "javascript")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VeloBg)
    ) {
        // Top IDE Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(VeloBgElevated)
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        onClick = { showWorkspaceSheet = true },
                        shape = RoundedCornerShape(12.dp),
                        color = VeloSurface,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.09f)),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("workspace_switcher_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Outlined.FolderOpen,
                                contentDescription = stringResource(R.string.cd_workspace_menu),
                                tint = FrostWhite.copy(alpha = 0.85f),
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = activeWorkspace?.name ?: "Loading workspace...",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = FrostWhite,
                                    maxLines = 1
                                )
                                Text(
                                    text = "${activeWorkspace?.branch ?: "main"} • ${activeWorkspace?.memberUids?.size ?: 1} member(s)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VeloTextSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = { showFileSheet = true },
                        modifier = Modifier.testTag("open_files_button")
                    ) {
                        Icon(
                            Icons.Outlined.Description,
                            contentDescription = stringResource(R.string.cd_files_drawer),
                            tint = FrostWhite.copy(alpha = 0.85f)
                        )
                    }

                    IconButton(
                        onClick = { vm.saveActiveFile() },
                        modifier = Modifier.testTag("save_file_button")
                    ) {
                        Icon(
                            Icons.Outlined.Save,
                            contentDescription = stringResource(R.string.cd_save_file),
                            tint = if (isDirty) VeloAmber else FrostWhite.copy(alpha = 0.85f)
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))

                // Sync & Collaboration status row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusPill(
                        label = when {
                            offlineMode -> if (pendingSyncCount > 0) "Offline ($pendingSyncCount)" else "Offline"
                            pendingSyncCount > 0 -> "Syncing $pendingSyncCount"
                            else -> "Live Sync"
                        },
                        dotColor = if (offlineMode) VeloAmber else VeloEmerald,
                        icon = if (offlineMode) Icons.Outlined.CloudOff else Icons.Outlined.CloudDone
                    )
                    if (activeFile != null) {
                        val lineCount = remember(editorDraft) {
                            if (editorDraft.isEmpty()) 0 else editorDraft.count { it == '\n' } + 1
                        }
                        Text(
                            text = "${activeFile.lastEditedByName} • v${activeFile.version} • $lineCount ln",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            modifier = Modifier.weight(1f)
                        )
                        val lowerName = activeFile.name.lowercase()
                        val isRenderable = lowerName.endsWith(".html") || lowerName.endsWith(".htm") ||
                            lowerName.endsWith(".js") || lowerName.endsWith(".mjs")
                        if (isRenderable) {
                            Surface(
                                onClick = { vm.openWorkspaceFileInStudio(activeFile.name) },
                                shape = RoundedCornerShape(999.dp),
                                color = FrostWhite,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("editor_render_mp4_pill")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        Icons.Outlined.MovieCreation,
                                        contentDescription = "Render MP4 in Studio",
                                        tint = VeloOnAccent,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        "Render MP4",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = VeloOnAccent
                                    )
                                }
                            }
                        }
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                    IconButton(
                        onClick = {
                            vm.selectTab(NavTab.AGENT)
                            if (activeFile != null) {
                                vm.sendAiPrompt("Review ${activeFile.name} and suggest improvements with updated code.")
                            }
                        },
                        modifier = Modifier.testTag("ai_assist_file_button")
                    ) {
                        Icon(
                            Icons.Outlined.AutoAwesome,
                            contentDescription = stringResource(R.string.cd_ai_assist),
                            tint = VeloRose,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
            HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
        }

        // File Tab Strip
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .background(VeloBg)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items(files, key = { it.id }) { file ->
                val selected = file.id == activeFile?.id
                FilterChip(
                    selected = selected,
                    onClick = { vm.selectFile(file) },
                    label = {
                        Text(
                            text = if (selected && isDirty) "${file.name} •" else file.name,
                            style = MaterialTheme.typography.labelMedium
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = FrostWhite,
                        selectedLabelColor = VeloOnAccent,
                        containerColor = VeloSurface,
                        labelColor = VeloTextSecondary
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = Color.White.copy(alpha = 0.08f),
                        selectedBorderColor = FrostWhite
                    ),
                    modifier = Modifier.testTag("file_tab_${file.name}")
                )
            }
            item {
                IconButton(
                    onClick = { showNewFileDialog = true },
                    modifier = Modifier.testTag("new_file_chip_button")
                ) {
                    Icon(
                        Icons.Outlined.Add,
                        contentDescription = stringResource(R.string.cd_new_file),
                        tint = FrostWhite,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
        HorizontalDivider(color = Color.White.copy(alpha = 0.06f))

        // Main Syntax-Highlighted Editor Area
        if (activeFile == null) {
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Column(
                    modifier = Modifier.padding(horizontal = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    EmptyStatePanel(
                        icon = Icons.Outlined.Description,
                        title = "No file open",
                        subtitle = "Edit HTML, Three.js, Kotlin, or PowerShell files with syntax highlighting and live sync."
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = { showFileSheet = true },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                            modifier = Modifier.testTag("empty_editor_open_files_button")
                        ) {
                            Icon(Icons.Outlined.FolderOpen, contentDescription = null, tint = FrostWhite, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Open Files", color = FrostWhite)
                        }
                        Surface(
                            onClick = { showNewFileDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            color = FrostWhite,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("empty_editor_new_file_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = null, tint = VeloOnAccent, modifier = Modifier.size(16.dp))
                                Text("New File", color = VeloOnAccent, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
        } else {
            val lineCount = remember(editorDraft) {
                maxOf(1, editorDraft.count { it == '\n' } + 1)
            }
            val verticalScroll = rememberScrollState()
            val horizontalScroll = rememberScrollState()

            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(VeloBg)
                    .verticalScroll(verticalScroll)
                    .padding(vertical = 10.dp)
            ) {
                // Line number gutter
                Column(
                    modifier = Modifier
                        .padding(start = 8.dp, end = 8.dp)
                        .background(VeloBgElevated.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    for (line in 1..lineCount) {
                        Text(
                            text = line.toString(),
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = fontSizeSp.sp,
                            lineHeight = (fontSizeSp * 1.48f).sp,
                            color = VeloTextMuted
                        )
                    }
                }

                // Editable code field with live syntax highlighting
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(horizontalScroll)
                        .padding(end = 16.dp)
                ) {
                    BasicTextField(
                        value = editorDraft,
                        onValueChange = { vm.updateEditorDraft(it) },
                        textStyle = TextStyle(
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = fontSizeSp.sp,
                            lineHeight = (fontSizeSp * 1.48f).sp,
                            color = MaterialTheme.colorScheme.onBackground
                        ),
                        cursorBrush = SolidColor(VeloEmerald),
                        visualTransformation = visualTransformation,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp)
                            .testTag("code_editor_input")
                    )
                }
            }

            // Quick coding symbol accessory bar + font size steppers
            Surface(
                color = VeloBgElevated,
                border = BorderStroke(1.dp, VeloOutline.copy(alpha = 0.7f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    val symbols = listOf("  ", "{", "}", "(", ")", "=>", ";", "//", "'", "\"", "\$")
                    symbols.forEach { sym ->
                        val label = if (sym == "  ") "Tab" else sym
                        Surface(
                            onClick = { vm.insertSnippetAtCursor(sym) },
                            shape = RoundedCornerShape(8.dp),
                            color = VeloSurfaceHigh,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .padding(horizontal = 2.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = label,
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                    IconButton(onClick = { vm.adjustFontSize(-1) }) {
                        Icon(
                            Icons.Outlined.TextDecrease,
                            contentDescription = "Decrease font size",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = { vm.adjustFontSize(1) }) {
                        Icon(
                            Icons.Outlined.TextIncrease,
                            contentDescription = "Increase font size",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }

    // File Explorer Sheet
    if (showFileSheet) {
        ModalBottomSheet(
            onDismissRequest = { showFileSheet = false },
            containerColor = VeloSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Workspace Files",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = {
                        showFileSheet = false
                        showNewFileDialog = true
                    }) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New File")
                    }
                }
                Spacer(Modifier.height(8.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(files, key = { it.id }) { file ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (file.id == activeFile?.id) MaterialTheme.colorScheme.primaryContainer else VeloSurfaceHigh,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    vm.selectFile(file)
                                    showFileSheet = false
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = file.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${file.language} • ${file.content.length} B • by ${file.lastEditedByName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { vm.deleteFile(file) }) {
                                    Icon(
                                        Icons.Outlined.DeleteOutline,
                                        contentDescription = stringResource(R.string.cd_delete),
                                        tint = VeloRose,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    // Workspace Switcher Sheet
    if (showWorkspaceSheet) {
        ModalBottomSheet(
            onDismissRequest = { showWorkspaceSheet = false },
            containerColor = VeloSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Workspaces & Collaboration", style = MaterialTheme.typography.titleLarge)
                if (activeWorkspace != null) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, VeloEmerald.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "Invite Code: ${activeWorkspace.inviteCode}",
                                style = MaterialTheme.typography.titleMedium,
                                color = VeloEmerald
                            )
                            Text(
                                text = "Share this code so collaborators can join & edit in real time.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            showWorkspaceSheet = false
                            showNewWorkspaceDialog = true
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New")
                    }
                    OutlinedButton(
                        onClick = {
                            showWorkspaceSheet = false
                            showJoinDialog = true
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.GroupAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Join Code")
                    }
                }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(workspaces, key = { it.id }) { ws ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (ws.id == activeWorkspace?.id) VeloSurfaceHigh else VeloBgElevated,
                            border = BorderStroke(
                                1.dp,
                                if (ws.id == activeWorkspace?.id) VeloEmerald else VeloOutline
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    vm.selectWorkspace(ws.id)
                                    showWorkspaceSheet = false
                                }
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(ws.name, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${ws.branch} • ${ws.memberUids.size} collaborator(s) • Code ${ws.inviteCode}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }

    if (showNewFileDialog) {
        var fileName by remember { mutableStateOf("helper.js") }
        AlertDialog(
            onDismissRequest = { showNewFileDialog = false },
            containerColor = VeloSurface,
            title = { Text("Create New File") },
            text = {
                OutlinedTextField(
                    value = fileName,
                    onValueChange = { fileName = it },
                    label = { Text("File name (e.g. main.kt, script.ps1)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (fileName.isNotBlank()) {
                        vm.createNewFile(fileName.trim(), "// ${fileName.trim()}\n")
                        showNewFileDialog = false
                    }
                }) { Text("Create", color = VeloEmerald) }
            },
            dismissButton = {
                TextButton(onClick = { showNewFileDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showNewWorkspaceDialog) {
        var name by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var lang by remember { mutableStateOf("javascript") }
        AlertDialog(
            onDismissRequest = { showNewWorkspaceDialog = false },
            containerColor = VeloSurface,
            title = { Text("New Workspace") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true)
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") })
                    OutlinedTextField(value = lang, onValueChange = { lang = it }, label = { Text("Stack (js, kt, ps1)") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank()) {
                        vm.createWorkspace(name, desc, lang)
                        showNewWorkspaceDialog = false
                    }
                }) { Text("Create", color = VeloEmerald) }
            },
            dismissButton = { TextButton(onClick = { showNewWorkspaceDialog = false }) { Text("Cancel") } }
        )
    }

    if (showJoinDialog) {
        var code by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showJoinDialog = false },
            containerColor = VeloSurface,
            title = { Text("Join Collaborative Workspace") },
            text = {
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it.uppercase().take(12) },
                    label = { Text("6-character Invite Code") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (code.isNotBlank()) {
                        vm.joinWorkspace(code)
                        showJoinDialog = false
                    }
                }) { Text("Join", color = VeloEmerald) }
            },
            dismissButton = { TextButton(onClick = { showJoinDialog = false }) { Text("Cancel") } }
        )
    }
}
