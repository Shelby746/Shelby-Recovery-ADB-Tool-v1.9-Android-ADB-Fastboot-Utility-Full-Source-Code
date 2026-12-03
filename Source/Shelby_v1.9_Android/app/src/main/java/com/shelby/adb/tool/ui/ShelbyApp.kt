package com.shelby.adb.tool.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.shelby.adb.tool.core.LogEntry
import java.io.File

@Composable
fun ShelbyRoot(vm: ShelbyViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val logs by vm.logs.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var terminalExpanded by remember { mutableStateOf(false) }
    var pendingSlot by remember { mutableStateOf<ImageSlot?>(null) }

    // Hardware back is a navigation key, not an exit key. It collapses the log panel
    // first, then returns from any tool to the mode list. Only the mode list itself hands
    // control back to the system.
    BackHandler(enabled = state.screen != Screen.HOME || terminalExpanded) {
        if (terminalExpanded) {
            terminalExpanded = false
        } else {
            vm.navigate(Screen.HOME)
        }
    }

    val firmwarePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) vm.loadFirmware(null, uri)
    }

    val logExporter = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(vm.logText().toByteArray())
                }
            }
        }
    }

    // One document picker serves every image slot. The slot that asked for it is held in
    // pendingSlot, so the callback knows where the returned URI belongs.
    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        val slot = pendingSlot
        if (uri != null && slot != null) vm.stageImage(uri, slot)
        pendingSlot = null
    }

    val pickInto: (ImageSlot) -> Unit = { slot ->
        pendingSlot = slot
        imagePicker.launch(arrayOf("*/*"))
    }

    val screenHeightDp = LocalConfiguration.current.screenHeightDp
    val panelMaxHeight = (screenHeightDp * 0.24f).coerceIn(120f, 200f).dp

    // The log panel belongs to operations, not to the launcher. It is mounted on every
    // tool screen and stays off the mode list entirely, so home is just the title and the
    // menu. When the user leaves a tool the panel unmounts with it.
    val showPanel = state.screen != Screen.HOME

    Box(modifier = Modifier.fillMaxSize().background(ShelbyColors.Background)) {

        Scaffold(
            containerColor = ShelbyColors.Background,
            bottomBar = {
                if (showPanel) {
                    TerminalBar(
                        logs = logs,
                        expanded = terminalExpanded,
                        panelMaxHeight = panelMaxHeight,
                        onToggle = { terminalExpanded = !terminalExpanded },
                        onClear = { vm.clearLogs() },
                        onExport = { logExporter.launch("shelby-adb-tool-log.txt") }
                    )
                }
            }
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                when (state.screen) {
                    Screen.HOME -> HomeScreen(vm, state)
                    Screen.USB -> UsbScreen(vm, state)
                    Screen.ADB -> AdbScreen(vm, state)
                    Screen.FASTBOOT -> FastbootScreen(vm, state)
                    Screen.FLASHER -> FlasherScreen(
                        vm = vm,
                        state = state,
                        onPickFirmware = { firmwarePicker.launch(arrayOf("*/*")) }
                    )
                    Screen.GSI -> GsiScreen(vm = vm, state = state, onPick = pickInto)
                    Screen.ROOT -> RootScreen(vm = vm, state = state, onPick = pickInto)
                    Screen.EMPTY -> EmptyPartitionScreen(vm = vm, state = state, onPick = pickInto)
                    Screen.ABOUT -> AboutScreen(vm)
                }

                if (state.busy) {
                    BusyOverlay(state.busyLabel.ifBlank { "Working..." }, state.progress)
                }
            }
        }
    }
}

/**
 * Bottom activity bar for tool screens.
 *
 * Collapsed it shows the newest line and the event count; tapped it expands into the log
 * list with CLR / SAVE in the header. It is not mounted on the mode list.
 */
@Composable
private fun TerminalBar(
    logs: List<LogEntry>,
    expanded: Boolean,
    panelMaxHeight: Dp,
    onToggle: () -> Unit,
    onClear: () -> Unit,
    onExport: () -> Unit
) {
    val last = logs.lastOrNull()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ShelbyColors.Background)
            .navigationBarsPadding()
    ) {
        HairLine()

        if (expanded) {
            Box(
                modifier = Modifier.padding(
                    start = ShelbyDimens.Gutter,
                    end = ShelbyDimens.Gutter,
                    top = ShelbyDimens.SpaceSm,
                    bottom = ShelbyDimens.SpaceSm
                )
            ) {
                TerminalView(
                    logs = logs,
                    maxHeight = panelMaxHeight,
                    onClear = onClear,
                    onExport = onExport
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggle() }
                .heightIn(min = 44.dp)
                .padding(
                    start = ShelbyDimens.Gutter,
                    end = ShelbyDimens.Gutter,
                    top = ShelbyDimens.SpaceSm,
                    bottom = ShelbyDimens.SpaceSm
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(
                        if (last == null) ShelbyColors.BorderStrong else ShelbyColors.TextPrimary
                    )
            )
            Spacer(Modifier.width(ShelbyDimens.SpaceMd))
            Text(
                text = last?.message ?: "Terminal ready",
                style = MaterialTheme.typography.labelSmall,
                color = ShelbyColors.TextSecondary,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.width(ShelbyDimens.SpaceMd))
            TermChip(text = if (expanded) "HIDE" else "LOG ${logs.size}", onClick = onToggle)
            Spacer(Modifier.width(ShelbyDimens.SpaceSm))
            Icon(
                imageVector = if (expanded) {
                    Icons.Filled.KeyboardArrowDown
                } else {
                    Icons.Filled.KeyboardArrowUp
                },
                contentDescription = null,
                tint = ShelbyColors.TextMuted,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/**
 * Small fixed-height action chip for the terminal. heightIn + centred content means every
 * chip shares one baseline and one box height regardless of label length. Monochrome:
 * raised black fill, hairline edge, secondary-grey label.
 */
@Composable
fun TermChip(text: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(ShelbyDimens.RadiusChip)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(ShelbyColors.SurfaceRaised)
            .border(1.dp, ShelbyColors.BorderStrong, shape)
            .clickable { onClick() }
            .heightIn(min = 26.dp)
            .padding(horizontal = ShelbyDimens.SpaceSm),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = ShelbyColors.TextSecondary,
            maxLines = 1
        )
    }
}

/**
 * Text action button.
 *
 * Fixed 38dp height with centred content so a row of pills forms one clean horizontal
 * band, and the first (accent) action is solid-filled to read as the primary.
 */
@Composable
fun ActionPill(
    text: String,
    onClick: () -> Unit,
    accent: Boolean = false,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(ShelbyDimens.RadiusControl)
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (accent) ShelbyColors.Accent else ShelbyColors.SurfaceRaised)
            .border(
                1.dp,
                if (accent) ShelbyColors.Accent else ShelbyColors.BorderStrong,
                shape
            )
            .clickable { onClick() }
            .heightIn(min = 38.dp)
            .padding(horizontal = ShelbyDimens.SpaceMd),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = if (accent) ShelbyColors.OnAccent else ShelbyColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Equal-width action row.
 *
 * Actions are laid out two per line, so a three-action row becomes 2 + 1 instead of three
 * cramped buttons whose labels ellipsize. Each pill takes an identical share of the width,
 * which keeps their edges on the same columns as the cards above them.
 */
@Composable
fun ActionRow(vararg actions: Pair<String, () -> Unit>) {
    Column(verticalArrangement = Arrangement.spacedBy(ShelbyDimens.SpaceSm)) {
        actions.toList().chunked(2).forEachIndexed { rowIndex, line ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ShelbyDimens.SpaceSm)
            ) {
                line.forEachIndexed { index, (label, action) ->
                    ActionPill(
                        text = label,
                        onClick = action,
                        accent = rowIndex == 0 && index == 0,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

fun File.humanSize(): String {
    val bytes = length()
    return when {
        bytes >= 1024L * 1024L * 1024L -> String.format("%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
        bytes >= 1024L * 1024L -> String.format("%.1f MB", bytes / (1024.0 * 1024.0))
        bytes >= 1024L -> String.format("%.1f KB", bytes / 1024.0)
        else -> "$bytes B"
    }
}
