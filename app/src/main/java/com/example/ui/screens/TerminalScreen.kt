package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Source
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.data.GitCommit
import com.example.data.TerminalExtension
import com.example.data.TerminalLine
import com.example.data.TerminalLineType
import com.example.data.Workspace
import com.example.ui.VeloCodeViewModel
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.graphics.Color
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
import com.example.ui.theme.VeloViolet

@Composable
fun TerminalScreen(
    vm: VeloCodeViewModel,
    activeWorkspace: Workspace?,
    files: List<CodeFile>,
    commits: List<GitCommit>,
    extensions: List<TerminalExtension>,
    lines: List<TerminalLine>
) {
    var section by remember { mutableIntStateOf(0) } // 0 Console, 1 Git, 2 Extensions
    var showAddExtDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VeloBg)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(VeloBgElevated)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Terminal & Git",
                        style = MaterialTheme.typography.titleLarge,
                        color = FrostWhite,
                        modifier = Modifier.weight(1f)
                    )
                    StatusPill(
                        label = activeWorkspace?.branch ?: "no-branch",
                        dotColor = VeloViolet,
                        icon = Icons.Outlined.Source
                    )
                }

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    val items = listOf("Console", "Git", "Extensions")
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
                                inactiveBorderColor = Color.White.copy(alpha = 0.085f)
                            ),
                            modifier = Modifier.testTag("terminal_tab_${label.lowercase()}")
                        ) {
                            Text(label, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
            HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
        }

        when (section) {
            0 -> ConsolePane(vm, lines)
            1 -> GitPane(vm, activeWorkspace, files, commits)
            2 -> ExtensionsPane(
                extensions = extensions,
                onAdd = { showAddExtDialog = true },
                onToggle = { ext, enabled -> vm.toggleExtension(ext, enabled) },
                onRun = { ext ->
                    section = 0
                    vm.runTerminalCommand(ext.commandPrefix)
                },
                onDelete = { vm.deleteExtension(it) }
            )
        }
    }

    if (showAddExtDialog) {
        var name by remember { mutableStateOf("") }
        var prefix by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var script by remember { mutableStateOf("pwsh ./render_threejs.ps1") }
        AlertDialog(
            onDismissRequest = { showAddExtDialog = false },
            containerColor = VeloSurface,
            title = { Text("Install Custom Extension") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true)
                    OutlinedTextField(value = prefix, onValueChange = { prefix = it.lowercase().take(16) }, label = { Text("Command trigger (e.g. build)") }, singleLine = true)
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") })
                    OutlinedTextField(value = script, onValueChange = { script = it }, label = { Text("Macro / PowerShell template") }, maxLines = 3)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank() && prefix.isNotBlank()) {
                        vm.addExtension(name, prefix, desc, "Custom", script)
                        showAddExtDialog = false
                    }
                }) { Text("Install", color = VeloEmerald) }
            },
            dismissButton = { TextButton(onClick = { showAddExtDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun ConsolePane(vm: VeloCodeViewModel, lines: List<TerminalLine>) {
    var cmdInput by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(lines.size) {
        if (lines.isNotEmpty()) listState.animateScrollToItem(lines.size - 1)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Quick command chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("setup", "sh ls -la", "termux", "ls", "git status", "git log", "pwsh render_threejs.ps1", "ext list", "sync", "help", "clear").forEach { quick ->
                FilterChip(
                    selected = false,
                    onClick = { vm.runTerminalCommand(quick) },
                    label = { Text(quick, fontFamily = JetBrainsMonoFamily, fontSize = 11.sp) }
                )
            }
        }

        // Terminal output log
        if (lines.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    EmptyStatePanel(
                        icon = Icons.Outlined.Terminal,
                        title = "Console ready",
                        subtitle = "Run workspace commands, inspect Git status, or launch PowerShell render macros right on-device."
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("help", "ls", "git status").forEach { starter ->
                            FilterChip(
                                selected = false,
                                onClick = { vm.runTerminalCommand(starter) },
                                label = { Text(starter, fontFamily = JetBrainsMonoFamily, fontSize = 11.sp) }
                            )
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                contentPadding = PaddingValues(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(lines, key = { it.id }) { line ->
                    val color = when (line.type) {
                        TerminalLineType.COMMAND -> VeloEmerald
                        TerminalLineType.SUCCESS -> VeloEmerald.copy(alpha = 0.9f)
                        TerminalLineType.ERROR -> VeloRose
                        TerminalLineType.ACCENT -> VeloCobalt
                        TerminalLineType.DIM -> VeloTextMuted
                        TerminalLineType.OUTPUT -> MaterialTheme.colorScheme.onBackground
                    }
                    Text(
                        text = line.text,
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = color
                    )
                }
            }
        }

        // Prompt bar
        Column(modifier = Modifier.fillMaxWidth().background(VeloBgElevated)) {
            HorizontalDivider(color = Color.White.copy(alpha = 0.07f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "$",
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    color = FrostWhite,
                    fontSize = 15.sp
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (cmdInput.isEmpty()) {
                        Text(
                            text = "Type command (try: help, ls, git status)",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 12.5.sp,
                            color = VeloTextMuted,
                            maxLines = 1
                        )
                    }
                    BasicTextField(
                        value = cmdInput,
                        onValueChange = { cmdInput = it },
                        textStyle = TextStyle(
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 13.sp,
                            color = FrostWhite
                        ),
                        cursorBrush = SolidColor(FrostWhite),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("terminal_command_input")
                    )
                }
                IconButton(
                    onClick = {
                        if (cmdInput.isNotBlank()) {
                            vm.runTerminalCommand(cmdInput)
                            cmdInput = ""
                        }
                    },
                    modifier = Modifier.testTag("terminal_run_button")
                ) {
                    Icon(
                        Icons.Outlined.PlayArrow,
                        contentDescription = stringResource(R.string.cd_run_command),
                        tint = FrostWhite
                    )
                }
            }
        }
    }
}

@Composable
private fun GitPane(
    vm: VeloCodeViewModel,
    workspace: Workspace?,
    files: List<CodeFile>,
    commits: List<GitCommit>
) {
    var commitMsg by remember { mutableStateOf("") }
    var newBranch by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = VeloSurface,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.085f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Commit Changes (${files.size} tracked)", style = MaterialTheme.typography.titleMedium, color = FrostWhite)
                    OutlinedTextField(
                        value = commitMsg,
                        onValueChange = { commitMsg = it },
                        label = { Text("Commit message") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { vm.generateAiCommitMessage { commitMsg = it } },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = FrostWhite, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("AI Msg", color = FrostWhite)
                        }
                        Button(
                            onClick = {
                                if (commitMsg.isNotBlank()) {
                                    vm.commitWorkspace(commitMsg)
                                    commitMsg = ""
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = FrostWhite, contentColor = VeloOnAccent),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("git_commit_button")
                        ) {
                            Text("Commit", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = VeloSurface,
                border = BorderStroke(1.dp, VeloOutline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newBranch,
                        onValueChange = { newBranch = it },
                        label = { Text("Branch (active: ${workspace?.branch ?: "main"})") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(onClick = {
                        if (newBranch.isNotBlank()) {
                            vm.checkoutBranch(newBranch.trim())
                            newBranch = ""
                        }
                    }) { Text("Switch") }
                }
            }
        }

        item {
            Text("Commit History", style = MaterialTheme.typography.titleMedium)
        }

        if (commits.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Outlined.Source,
                    title = "No commits yet",
                    subtitle = "Create your first cloud-synced commit above."
                )
            }
        } else {
            items(commits, key = { it.id }) { commit ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = VeloSurfaceHigh,
                    border = BorderStroke(1.dp, VeloOutline.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatusPill(commit.hash, VeloAmber)
                            Text(commit.branch, style = MaterialTheme.typography.labelSmall, color = VeloViolet)
                            Spacer(Modifier.weight(1f))
                            Text("${commit.filesChanged} files", style = MaterialTheme.typography.labelSmall, color = VeloTextMuted)
                        }
                        Text(commit.message, style = MaterialTheme.typography.bodyMedium)
                        Text("by ${commit.authorName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun ExtensionsPane(
    extensions: List<TerminalExtension>,
    onAdd: () -> Unit,
    onToggle: (TerminalExtension, Boolean) -> Unit,
    onRun: (TerminalExtension) -> Unit,
    onDelete: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Installed Extensions", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                OutlinedButton(onClick = onAdd, modifier = Modifier.testTag("add_extension_button")) {
                    Icon(Icons.Outlined.Add, contentDescription = stringResource(R.string.cd_add_extension), modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add")
                }
            }
        }
        if (extensions.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Outlined.Extension,
                    title = "No extensions yet",
                    subtitle = "Install reusable terminal commands & PowerShell macros."
                )
            }
        } else {
            items(extensions, key = { it.id }) { ext ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = VeloSurface,
                    border = BorderStroke(1.dp, if (ext.enabled) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.08f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Terminal, contentDescription = null, tint = FrostWhite.copy(alpha = 0.85f), modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ext.name, style = MaterialTheme.typography.titleSmall, color = FrostWhite)
                                Text("cmd: ${ext.commandPrefix}", style = MaterialTheme.typography.labelSmall, color = VeloTextSecondary)
                            }
                            Switch(checked = ext.enabled, onCheckedChange = { onToggle(ext, it) })
                        }
                        if (ext.description.isNotBlank()) {
                            Text(ext.description, style = MaterialTheme.typography.bodySmall, color = VeloTextSecondary)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { onRun(ext) }) {
                                Icon(Icons.Outlined.PlayArrow, contentDescription = null, tint = FrostWhite, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Run in Console", color = FrostWhite)
                            }
                            Spacer(Modifier.weight(1f))
                            IconButton(onClick = { onDelete(ext.id) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = stringResource(R.string.cd_delete), tint = VeloTextSecondary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
