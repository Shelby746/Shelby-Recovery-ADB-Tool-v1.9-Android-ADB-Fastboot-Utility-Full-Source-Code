package com.shelby.adb.tool.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shelby.adb.tool.core.Config

/**
 * Home.
 *
 * Everything on this screen sits on the same [ShelbyDimens.Gutter] left edge: the wordmark,
 * the status strip, the MODES label and the tiles. Vertical rhythm is one scale
 * (20 / 12 / 8) so the eye reads three clean groups instead of seven arbitrary gaps.
 */
@Composable
fun HomeScreen(vm: ShelbyViewModel, state: UiState) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        // ---- wordmark
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = ShelbyDimens.Gutter,
                    end = ShelbyDimens.Gutter,
                    top = ShelbyDimens.SpaceLg,
                    bottom = ShelbyDimens.SpaceMd
                ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = Config.APP_NAME,
                style = MaterialTheme.typography.displaySmall,
                color = ShelbyColors.TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = "${Config.APP_VERSION}  ·  Android native build",
                style = MaterialTheme.typography.labelSmall,
                color = ShelbyColors.TextMuted,
                maxLines = 1,
                textAlign = TextAlign.Center
            )
        }

        HairLine()

        // ---- status strip
        StatusStrip(
            cells = listOf(
                StatusCell(
                    label = "USB",
                    value = state.devices.size.toString(),
                    color = if (state.devices.isEmpty()) ShelbyColors.TextMuted else ShelbyColors.Info
                ),
                StatusCell(
                    label = "ADB",
                    value = if (state.adbConnected) "LINK" else "—",
                    color = if (state.adbConnected) ShelbyColors.Accent else ShelbyColors.TextMuted
                ),
                StatusCell(
                    label = "FASTBOOT",
                    value = if (state.fastbootConnected) "LINK" else "—",
                    color = if (state.fastbootConnected) ShelbyColors.Accent else ShelbyColors.TextMuted
                ),
                StatusCell(
                    label = "TRANSFER",
                    value = if (state.busy) "BUSY" else "IDLE",
                    color = if (state.busy) ShelbyColors.Warning else ShelbyColors.TextMuted
                )
            ),
            modifier = Modifier.padding(
                start = ShelbyDimens.Gutter,
                end = ShelbyDimens.Gutter,
                top = ShelbyDimens.SpaceMd
            )
        )

        // ---- modes
        Spacer(Modifier.height(ShelbyDimens.SpaceLg))
        Box(modifier = Modifier.padding(horizontal = ShelbyDimens.Gutter)) {
            SectionLabel("MODES MENU")
        }
        Spacer(Modifier.height(ShelbyDimens.SpaceMd))

        Column(
            modifier = Modifier.padding(horizontal = ShelbyDimens.Gutter),
            verticalArrangement = Arrangement.spacedBy(ShelbyDimens.SpaceSm)
        ) {
            ModeTile(
                title = "USB Device Manager",
                description = "Detect, classify and inspect connected targets",
                badge = state.devices.size.takeIf { it > 0 }?.toString(),
                onClick = { vm.navigate(Screen.USB) }
            )
            ModeTile(
                title = "ADB Mode",
                description = "Properties, reboot, push and pull over the ADB protocol",
                badge = if (state.adbConnected) "LINKED" else null,
                onClick = { vm.navigate(Screen.ADB) }
            )
            ModeTile(
                title = "Fastboot Mode",
                description = "Variables, slots, flash, erase, reboot",
                badge = if (state.fastbootConnected) "LINKED" else null,
                onClick = { vm.navigate(Screen.FASTBOOT) }
            )
            ModeTile(
                title = "Fastboot Flasher",
                description = "Transsion stock ROM analysis and partition flashing",
                onClick = { vm.navigate(Screen.FLASHER) }
            )
            ModeTile(
                title = "GSI Flash",
                description = "Generic system image with boot and vbmeta",
                onClick = { vm.navigate(Screen.GSI) }
            )
            ModeTile(
                title = "Root / Unroot",
                description = "Stock boot, patched boot and vbmeta",
                onClick = { vm.navigate(Screen.ROOT) }
            )
            ModeTile(
                title = "Empty Partition",
                description = "Free product and system_ext, then flash the GSI",
                onClick = { vm.navigate(Screen.EMPTY) }
            )
            ModeTile(
                title = "About",
                description = "Build info, developer and updates",
                onClick = { vm.navigate(Screen.ABOUT) }
            )
        }

        // ---- active targets
        if (state.devices.isNotEmpty()) {
            Spacer(Modifier.height(ShelbyDimens.SpaceXl))
            Box(modifier = Modifier.padding(horizontal = ShelbyDimens.Gutter)) {
                SectionCard {
                    SectionLabel("ACTIVE TARGETS")
                    Spacer(Modifier.height(ShelbyDimens.SpaceSm))
                    state.devices.forEachIndexed { index, device ->
                        if (index > 0) {
                            Spacer(Modifier.height(ShelbyDimens.SpaceSm))
                            HairLine()
                            Spacer(Modifier.height(ShelbyDimens.SpaceSm))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(
                                        when (device.deviceType.name) {
                                            "ADB" -> ShelbyColors.Info
                                            "FASTBOOT", "FASTBOOTD" -> ShelbyColors.Warning
                                            else -> ShelbyColors.TextMuted
                                        }
                                    )
                            )
                            Spacer(Modifier.width(ShelbyDimens.SpaceMd))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = device.serial,
                                    style = MonoValue,
                                    color = ShelbyColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${device.vidPid}  ·  ${device.vendorLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ShelbyColors.TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(ShelbyDimens.SpaceSm))
                            Pill(device.deviceType.label, typeColor(device.deviceType))
                        }
                    }
                }
            }
        }

        // ---- advisory
        Spacer(Modifier.height(ShelbyDimens.SpaceXl))
        Box(modifier = Modifier.padding(horizontal = ShelbyDimens.Gutter)) {
            DangerNote(
                "Flashing writes partitions. Everything here talks to real hardware - " +
                    "confirm the target model before you commit a flash."
            )
        }

        Spacer(Modifier.height(ShelbyDimens.SpaceXl))
    }
}
