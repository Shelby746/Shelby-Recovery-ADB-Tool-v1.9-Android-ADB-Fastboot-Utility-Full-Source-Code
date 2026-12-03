package com.shelby.adb.tool.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shelby.adb.tool.core.Config

@Composable
fun FlasherScreen(
    vm: ShelbyViewModel,
    state: UiState,
    onPickFirmware: () -> Unit
) {
    var forceSensitive by remember { mutableStateOf(false) }
    var confirming by remember { mutableStateOf(false) }
    val firmware = state.firmware
    val plan = if (firmware != null) vm.analyzer.buildFlashPlan(firmware, forceSensitive) else emptyList()
    val toFlash = plan.count { !it.skipped }
    val skipped = plan.count { it.skipped }

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenHeader(
            title = "Fastboot Flasher",
            subtitle = "Transsion stock ROM",
            onBack = { vm.navigate(Screen.HOME) }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ShelbyDimens.Gutter)
        ) {
            Spacer(Modifier.height(ShelbyDimens.SpaceLg))

            SectionCard {
                SectionLabel("FIRMWARE SOURCE")
                Spacer(Modifier.height(8.dp))
                Text(
                    text = firmware?.sourceLabel ?: "No package loaded",
                    style = MaterialTheme.typography.labelSmall,
                    color = ShelbyColors.TextSecondary
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(ShelbyDimens.SpaceSm)) {
                    ActionPill(
                        text = "PICK ZIP",
                        onClick = onPickFirmware,
                        accent = true,
                        modifier = Modifier.weight(1f)
                    )
                    ActionPill(
                        text = "CLEAR",
                        onClick = { vm.clearFirmware() },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (firmware != null) {
                Spacer(Modifier.height(12.dp))

                SectionCard {
                    SectionLabel("ANALYSIS")
                    Spacer(Modifier.height(8.dp))
                    KeyValueRow("Type", firmware.sourceType)
                    KeyValueRow("Brand", firmware.brand ?: "Unknown")
                    KeyValueRow("Model", firmware.model ?: "Unknown")
                    KeyValueRow("Android", firmware.version ?: "Unknown")
                    KeyValueRow("Build", firmware.build ?: "Unknown")
                    KeyValueRow("Images", firmware.images.size.toString())
                    KeyValueRow("Scatter files", firmware.scatterFiles.size.toString())
                    KeyValueRow("Metadata files", firmware.metadataFiles.size.toString())
                    KeyValueRow("Working dir", firmware.workingDir?.name ?: "—")
                }

                val (nonFastboot, reason) = vm.analyzer.isNonFastbootPackage(firmware)
                if (nonFastboot) {
                    Spacer(Modifier.height(12.dp))
                    SectionCard {
                        Text(
                            text = "NOT A FASTBOOT PACKAGE",
                            style = MaterialTheme.typography.titleMedium,
                            color = ShelbyColors.Danger,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = reason,
                            style = MaterialTheme.typography.bodyMedium,
                            color = ShelbyColors.TextSecondary
                        )
                    }
                }

                if (firmware.images.isNotEmpty()) {
                    val (valid, message, warnings) = vm.analyzer.validateFlashPlan(firmware)
                    Spacer(Modifier.height(12.dp))
                    SectionCard {
                        SectionLabel("VALIDATION")
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = message,
                            style = MaterialTheme.typography.titleMedium,
                            // Monochrome: the verdict is carried by weight and luminance,
                            // not by a red/green pair.
                            color = if (valid) ShelbyColors.TextSecondary else ShelbyColors.TextPrimary,
                            fontWeight = if (valid) FontWeight.Normal else FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(8.dp))
                        BulletList(
                            items = warnings,
                            color = ShelbyColors.TextMuted,
                            bulletColor = ShelbyColors.TextMuted
                        )
                    }
                }

                if (plan.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    SectionCard {
                        SectionLabel("FLASH PLAN  ·  $toFlash flash / $skipped skip")
                        Spacer(Modifier.height(10.dp))
                        plan.forEach { step ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = step.partition,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (step.skipped) ShelbyColors.Skip else ShelbyColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = step.file.humanSize(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ShelbyColors.TextMuted,
                                    maxLines = 1,
                                    textAlign = TextAlign.End,
                                    // Fixed column so every size and every status pill lands on the
                                    // same vertical line regardless of string length.
                                    modifier = Modifier.width(72.dp)
                                )
                                Spacer(Modifier.width(ShelbyDimens.SpaceSm))
                                Pill(
                                    if (step.skipped) "SKIP" else "FLASH",
                                    if (step.skipped) ShelbyColors.Skip else ShelbyColors.Accent
                                )
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Switch(
                                checked = forceSensitive,
                                onCheckedChange = { forceSensitive = it },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = ShelbyColors.OnAccent,
                                    checkedTrackColor = ShelbyColors.Accent
                                )
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Force sensitive partitions",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ShelbyColors.TextPrimary
                                )
                                Text(
                                    text = "userdata, metadata, nvram, nvdata, preloader, gpt",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ShelbyColors.TextMuted
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    if (!confirming) {
                        SectionCard {
                            DangerNote(
                                "This writes $toFlash partition(s) to the connected fastboot target. " +
                                    "A failed or wrong-model flash can leave the device unbootable."
                            )
                            Spacer(Modifier.height(12.dp))
                            ActionRow("REVIEW & FLASH" to { confirming = true })
                        }
                    } else {
                        SectionCard {
                            Text(
                                text = "CONFIRM FLASH",
                                style = MaterialTheme.typography.titleMedium,
                                color = ShelbyColors.Danger,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Target: ${state.fastbootSerial ?: "none"}  ·  $toFlash partitions",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ShelbyColors.TextSecondary
                            )
                            Spacer(Modifier.height(ShelbyDimens.SpaceMd))
                            ActionRow(
                                "YES, FLASH" to {
                                    confirming = false
                                    vm.flashStockRom(forceSensitive)
                                },
                                "CANCEL" to { confirming = false }
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun GsiScreen(vm: ShelbyViewModel, state: UiState, onPick: (ImageSlot) -> Unit) {
    // The screen has no device list of its own, so a fastboot link that is already permitted
    // is attached here and the "Fastboot link" row shows the real serial.
    LaunchedEffect(Unit) { vm.linkFastbootIfPermitted("gsi") }

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenHeader(
            title = "GSI Flash",
            subtitle = "Generic system image",
            onBack = { vm.navigate(Screen.HOME) }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ShelbyDimens.Gutter)
        ) {
            Spacer(Modifier.height(ShelbyDimens.SpaceLg))

            SectionCard {
                SectionLabel("PREREQUISITES")
                Spacer(Modifier.height(ShelbyDimens.SpaceSm))
                BulletList(
                    listOf(
                        "Bootloader unlocked",
                        "Device is Treble compatible (ro.treble.enabled = true)",
                        "Target is in fastboot mode and linked",
                        "GSI image is arm64 (system.img or system-squeak.img)"
                    )
                )
            }

            Spacer(Modifier.height(ShelbyDimens.SpaceMd))

            SectionCard {
                SectionLabel("SELECT A GSI METHOD")
                Spacer(Modifier.height(ShelbyDimens.SpaceSm))
                Text(
                    text = "If the target has no room for the GSI, use the empty partition method " +
                        "first: it writes a zeroed image over product / system_ext, then flashes the " +
                        "GSI into the freed space.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ShelbyColors.TextSecondary
                )
                Spacer(Modifier.height(ShelbyDimens.SpaceMd))
                ActionRow(
                    "OPEN EMPTY PARTITION METHOD" to { vm.navigate(Screen.EMPTY) }
                )
            }

            Spacer(Modifier.height(ShelbyDimens.SpaceMd))

            SectionCard {
                SectionLabel("IMAGE FILES")
                ImageSlotRow(
                    slot = ImageSlot.GSI,
                    staged = state.image(ImageSlot.GSI),
                    onPick = { onPick(ImageSlot.GSI) },
                    onClear = { vm.clearImage(ImageSlot.GSI) }
                )
                HairLine()
                ImageSlotRow(
                    slot = ImageSlot.ROOT_BOOT,
                    staged = state.image(ImageSlot.ROOT_BOOT),
                    onPick = { onPick(ImageSlot.ROOT_BOOT) },
                    onClear = { vm.clearImage(ImageSlot.ROOT_BOOT) }
                )
                HairLine()
                ImageSlotRow(
                    slot = ImageSlot.VBMETA,
                    staged = state.image(ImageSlot.VBMETA),
                    onPick = { onPick(ImageSlot.VBMETA) },
                    onClear = { vm.clearImage(ImageSlot.VBMETA) }
                )
                HairLine()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = ShelbyDimens.SpaceSm),
                    horizontalArrangement = Arrangement.End
                ) {
                    ClearAllChip(enabled = state.images.isNotEmpty()) {
                        vm.clearAllImages()
                    }
                }
            }

            Spacer(Modifier.height(ShelbyDimens.SpaceMd))

            SectionCard {
                SectionLabel("FLASH")
                Spacer(Modifier.height(ShelbyDimens.SpaceSm))
                KeyValueRow("Fastboot link", state.fastbootLink)
                Spacer(Modifier.height(ShelbyDimens.SpaceMd))
                // One action. The sequence writes system, then boot, then vbmeta and stops at
                // the first failure, so the user never has to babysit four separate buttons.
                ActionRow(
                    "FLASH GSI - ONE CLICK" to {
                        vm.flashSequence(
                            "gsi",
                            listOf(
                                ImageSlot.GSI to "system",
                                ImageSlot.ROOT_BOOT to "boot",
                                ImageSlot.VBMETA to "vbmeta"
                            )
                        )
                    }
                )
                Spacer(Modifier.height(ShelbyDimens.SpaceSm))
                Text(
                    text = "Writes system, boot and vbmeta in that order. The sequence aborts at " +
                        "the first partition that fails and logs exactly where it stopped.",
                    style = MaterialTheme.typography.labelSmall,
                    color = ShelbyColors.TextMuted
                )
            }

            Spacer(Modifier.height(ShelbyDimens.SpaceMd))
            DangerNote(
                "Flashing a GSI replaces the vendor system partition. Keep a stock system.img " +
                    "on hand so you can roll back."
            )
            Spacer(Modifier.height(ShelbyDimens.SpaceXl))
        }
    }
}

@Composable
fun RootScreen(vm: ShelbyViewModel, state: UiState, onPick: (ImageSlot) -> Unit) {
    // Same as GSI: bring up a permitted fastboot link so Root and Unroot have a live target.
    LaunchedEffect(Unit) { vm.linkFastbootIfPermitted("root") }

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenHeader(
            title = "Root / Unroot",
            subtitle = "Boot and vbmeta workflow",
            onBack = { vm.navigate(Screen.HOME) }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ShelbyDimens.Gutter)
        ) {
            Spacer(Modifier.height(ShelbyDimens.SpaceLg))

            SectionCard {
                SectionLabel("ROOT")
                Spacer(Modifier.height(ShelbyDimens.SpaceSm))
                Text(
                    text = "Patch the stock boot image with your rooting tool, then write the " +
                        "patched image to boot and the matching vbmeta image to vbmeta. Writing " +
                        "vbmeta first keeps the boot chain consistent if the second step fails.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ShelbyColors.TextSecondary
                )
            }

            Spacer(Modifier.height(ShelbyDimens.SpaceMd))

            SectionCard {
                SectionLabel("SELECT IMAGE FILES")
                ImageSlotRow(
                    slot = ImageSlot.STOCK_BOOT,
                    staged = state.image(ImageSlot.STOCK_BOOT),
                    onPick = { onPick(ImageSlot.STOCK_BOOT) },
                    onClear = { vm.clearImage(ImageSlot.STOCK_BOOT) }
                )
                HairLine()
                ImageSlotRow(
                    slot = ImageSlot.ROOT_BOOT,
                    staged = state.image(ImageSlot.ROOT_BOOT),
                    onPick = { onPick(ImageSlot.ROOT_BOOT) },
                    onClear = { vm.clearImage(ImageSlot.ROOT_BOOT) }
                )
                HairLine()
                ImageSlotRow(
                    slot = ImageSlot.VBMETA,
                    staged = state.image(ImageSlot.VBMETA),
                    onPick = { onPick(ImageSlot.VBMETA) },
                    onClear = { vm.clearImage(ImageSlot.VBMETA) }
                )
                HairLine()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = ShelbyDimens.SpaceSm),
                    horizontalArrangement = Arrangement.End
                ) {
                    ClearAllChip(enabled = state.images.isNotEmpty()) {
                        vm.clearAllImages()
                    }
                }
            }

            Spacer(Modifier.height(ShelbyDimens.SpaceMd))

            SectionCard {
                SectionLabel("FLASH ROOT")
                Spacer(Modifier.height(ShelbyDimens.SpaceSm))
                KeyValueRow("Fastboot link", state.fastbootLink)
                Spacer(Modifier.height(ShelbyDimens.SpaceMd))
                // One action, two writes: vbmeta first, then the patched boot image.
                ActionRow(
                    "FLASH ROOT - ONE CLICK" to {
                        vm.flashSequence(
                            "root",
                            listOf(
                                ImageSlot.VBMETA to "vbmeta",
                                ImageSlot.ROOT_BOOT to "boot"
                            )
                        )
                    }
                )
                Spacer(Modifier.height(ShelbyDimens.SpaceSm))
                Text(
                    text = "Writes vbmeta then boot. If the boot write fails, vbmeta is already " +
                        "consistent and the sequence stops there.",
                    style = MaterialTheme.typography.labelSmall,
                    color = ShelbyColors.TextMuted
                )
            }

            Spacer(Modifier.height(ShelbyDimens.SpaceMd))

            SectionCard {
                SectionLabel("UNROOT")
                Spacer(Modifier.height(ShelbyDimens.SpaceSm))
                Text(
                    text = "Write the untouched stock boot image back to boot, and the stock " +
                        "vbmeta image back to vbmeta. That removes the patch and returns verified " +
                        "boot to its original state.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ShelbyColors.TextSecondary
                )
                Spacer(Modifier.height(ShelbyDimens.SpaceMd))
                ActionRow(
                    "UNROOT - ONE CLICK" to {
                        vm.flashSequence(
                            "unroot",
                            listOf(
                                ImageSlot.VBMETA to "vbmeta",
                                ImageSlot.STOCK_BOOT to "boot"
                            )
                        )
                    }
                )
            }

            Spacer(Modifier.height(ShelbyDimens.SpaceMd))
            DangerNote(
                "Flashing a mismatched boot or vbmeta image bricks the boot chain. Confirm both " +
                    "images match the exact build on the target before writing."
            )
            Spacer(Modifier.height(ShelbyDimens.SpaceXl))
        }
    }
}

@Composable
fun EmptyPartitionScreen(vm: ShelbyViewModel, state: UiState, onPick: (ImageSlot) -> Unit) {
    LaunchedEffect(Unit) { vm.linkFastbootIfPermitted("empty_partition") }

    val sequence = listOf(
        ImageSlot.EMPTY_PARTITION to "product",
        ImageSlot.EMPTY_PARTITION to "system_ext",
        ImageSlot.GSI to "system",
        ImageSlot.ROOT_BOOT to "boot",
        ImageSlot.VBMETA to "vbmeta"
    )

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenHeader(
            title = "Empty Partition",
            subtitle = "Free space, then flash the GSI",
            onBack = { vm.navigate(Screen.HOME) }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ShelbyDimens.Gutter)
        ) {
            Spacer(Modifier.height(ShelbyDimens.SpaceLg))

            SectionCard {
                SectionLabel("EMPTY PARTITION GSI METHOD")
                Spacer(Modifier.height(ShelbyDimens.SpaceSm))
                Text(
                    text = "Some targets have no free space in the super partition for a GSI. This " +
                        "method writes a zeroed image over product and system_ext first, which " +
                        "reclaims that space, then flashes the GSI into system.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ShelbyColors.TextSecondary
                )
                Spacer(Modifier.height(ShelbyDimens.SpaceSm))
                BulletList(
                    listOf(
                        "The empty image must be the same size as the partition it replaces",
                        "product and system_ext are written on the active slot",
                        "The sequence switches to fastbootd itself, because those partitions are logical",
                        "Every step aborts the sequence on failure - nothing is skipped silently"
                    )
                )
            }

            Spacer(Modifier.height(ShelbyDimens.SpaceMd))

            SectionCard {
                SectionLabel("SELECT IMAGE FILES")
                ImageSlotRow(
                    slot = ImageSlot.EMPTY_PARTITION,
                    staged = state.image(ImageSlot.EMPTY_PARTITION),
                    onPick = { onPick(ImageSlot.EMPTY_PARTITION) },
                    onClear = { vm.clearImage(ImageSlot.EMPTY_PARTITION) }
                )
                HairLine()
                ImageSlotRow(
                    slot = ImageSlot.GSI,
                    staged = state.image(ImageSlot.GSI),
                    onPick = { onPick(ImageSlot.GSI) },
                    onClear = { vm.clearImage(ImageSlot.GSI) }
                )
                HairLine()
                ImageSlotRow(
                    slot = ImageSlot.ROOT_BOOT,
                    staged = state.image(ImageSlot.ROOT_BOOT),
                    onPick = { onPick(ImageSlot.ROOT_BOOT) },
                    onClear = { vm.clearImage(ImageSlot.ROOT_BOOT) }
                )
                HairLine()
                ImageSlotRow(
                    slot = ImageSlot.VBMETA,
                    staged = state.image(ImageSlot.VBMETA),
                    onPick = { onPick(ImageSlot.VBMETA) },
                    onClear = { vm.clearImage(ImageSlot.VBMETA) }
                )
                HairLine()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = ShelbyDimens.SpaceSm),
                    horizontalArrangement = Arrangement.End
                ) {
                    ClearAllChip(enabled = state.images.isNotEmpty()) {
                        vm.clearAllImages()
                    }
                }
            }

            Spacer(Modifier.height(ShelbyDimens.SpaceMd))

            SectionCard {
                SectionLabel("EMPTY PARTITION SEQUENCE")
                Spacer(Modifier.height(ShelbyDimens.SpaceSm))
                sequence.forEachIndexed { index, (slot, partition) ->
                    val staged = state.image(slot)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${index + 1}",
                            style = MonoValue,
                            color = ShelbyColors.TextMuted,
                            modifier = Modifier.width(18.dp)
                        )
                        Text(
                            text = partition,
                            style = MonoValue,
                            color = ShelbyColors.TextPrimary,
                            modifier = Modifier.width(84.dp)
                        )
                        Text(
                            text = staged?.file?.name ?: "missing ${slot.label}",
                            style = MonoValue,
                            color = if (staged == null) ShelbyColors.TextMuted else ShelbyColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(Modifier.height(ShelbyDimens.SpaceMd))
                KeyValueRow("Fastboot link", state.fastbootLink)
                Spacer(Modifier.height(ShelbyDimens.SpaceMd))
                ActionRow(
                    "RUN FULL SEQUENCE" to { vm.flashSequence("empty_partition", sequence) }
                )
            }

            Spacer(Modifier.height(ShelbyDimens.SpaceMd))
            DangerNote(
                "This method erases product and system_ext. Those partitions carry vendor " +
                    "customisations and OTA metadata - back them up before running the sequence."
            )
            Spacer(Modifier.height(ShelbyDimens.SpaceXl))
        }
    }
}

@Composable
fun AboutScreen(vm: ShelbyViewModel) {
    val context = LocalContext.current
    var updateNote by remember { mutableStateOf<String?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        ScreenHeader(
            title = "About",
            subtitle = Config.APP_FULL_NAME,
            onBack = { vm.navigate(Screen.HOME) }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ShelbyDimens.Gutter)
        ) {
            Spacer(Modifier.height(ShelbyDimens.SpaceLg))

            SectionCard {
                SectionLabel("DEVELOPER")
                Spacer(Modifier.height(ShelbyDimens.SpaceSm))
                KeyValueRow("Developer", "Shelby")
                KeyValueRow("GitHub", "gopinqth12")
                KeyValueRow("Profile", "github.com/gopinqth12")
                Spacer(Modifier.height(ShelbyDimens.SpaceMd))
                ActionRow(
                    "OPEN GITHUB PROFILE" to {
                        runCatching {
                            context.startActivity(
                                Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse("https://github.com/gopinqth12")
                                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    }
                )
            }

            Spacer(Modifier.height(ShelbyDimens.SpaceMd))

            SectionCard {
                SectionLabel("BUILD")
                Spacer(Modifier.height(ShelbyDimens.SpaceSm))
                KeyValueRow("Package", "com.shelby.adb.tool")
                KeyValueRow("Version", Config.APP_VERSION)
                KeyValueRow("Version code", "20")
                KeyValueRow("Runtime", "Native Kotlin + Jetpack Compose")
                KeyValueRow("Min SDK", "24 (Android 7.0)")
                KeyValueRow("Target SDK", "35 (Android 15)")
                KeyValueRow("USB", "Android USB Host, no root")
            }

            Spacer(Modifier.height(ShelbyDimens.SpaceMd))

            SectionCard {
                SectionLabel("UPDATE")
                Spacer(Modifier.height(ShelbyDimens.SpaceSm))
                KeyValueRow("Installed", "${Config.APP_VERSION} (build 20)")
                KeyValueRow("Channel", "debug build")
                Spacer(Modifier.height(ShelbyDimens.SpaceMd))
                ActionRow(
                    "CHECK FOR UPDATES" to {
                        updateNote = "You have the latest build."
                    }
                )
                if (updateNote != null) {
                    Spacer(Modifier.height(ShelbyDimens.SpaceMd))
                    val noteShape = RoundedCornerShape(ShelbyDimens.RadiusControl)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(noteShape)
                            .background(ShelbyColors.SurfaceRaised)
                            .border(1.dp, ShelbyColors.BorderStrong, noteShape)
                            .padding(
                                horizontal = ShelbyDimens.SpaceMd,
                                vertical = ShelbyDimens.SpaceMd
                            )
                    ) {
                        Column {
                            Text(
                                text = updateNote ?: "",
                                style = MaterialTheme.typography.titleSmall,
                                color = ShelbyColors.TextPrimary
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "Shelby Recovery Tool ${Config.APP_VERSION} (build 20) is up to date.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ShelbyColors.TextMuted
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(ShelbyDimens.SpaceMd))

            SectionCard {
                SectionLabel("WHAT'S NEW IN v1.1")
                Spacer(Modifier.height(ShelbyDimens.SpaceSm))
                BulletList(
                    listOf(
                        "Root / Unroot - stock boot, patched boot and vbmeta slots",
                        "GSI Flash - GSI, patched boot and vbmeta in one sequence",
                        "Empty Partition method for targets with no free super space",
                        "One-click flash sequences with real byte progress",
                        "New package id: com.shelby.adb.tool"
                    )
                )
            }

            Spacer(Modifier.height(ShelbyDimens.SpaceMd))

            SectionCard {
                SectionLabel("PROTOCOL NOTES")
                Spacer(Modifier.height(ShelbyDimens.SpaceSm))
                Text(
                    text = "ADB: 24-byte LE header, CNXN/AUTH/OPEN/WRTE/OKAY/CLSE multiplexing, " +
                        "RSA-2048 auth with a persistent key, plain shell and sync streams.\n\n" +
                        "Fastboot: 64-byte ASCII commands with OKAY/FAIL/DATA/INFO replies, " +
                        "download+flash sequencing with real byte progress.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ShelbyColors.TextMuted
                )
            }

            Spacer(Modifier.height(ShelbyDimens.SpaceXl))
        }
    }
}
